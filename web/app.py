import io
import mimetypes
import os
import re
import tempfile
import time
import uuid
import zipfile
from email.parser import BytesParser
from email import policy
from urllib.parse import quote, unquote, urljoin, urlsplit

from bs4 import BeautifulSoup
from flask import Flask, jsonify, render_template, request, send_file


app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 200 * 1024 * 1024

STORE_DIR = os.path.join(tempfile.gettempdir(), "mhtml-unpacker")
os.makedirs(STORE_DIR, exist_ok=True)
_results = {}

ALLOWED_EXT = (".mht", ".mhtml", ".mime")
CSS_URL_RE = re.compile(r"url\(\s*(['\"]?)([^\)]*?)\1\s*\)", re.I)
CSS_IMPORT_RE = re.compile(r"@import\s+(['\"])(.*?)\1", re.I)
REWRITE_ATTRS = [
    "src", "href", "action", "poster", "background", "cite", "data",
    "longdesc", "classid", "codebase", "archive", "manifest",
    "xlink:href", "data-src", "data-original", "data-url",
    "data-href", "data-background", "data-poster", "data-srcset",
]


# ---------------------------------------------------------------------------
# 通用工具
# ---------------------------------------------------------------------------

def safe_base_name(filename):
    base = os.path.splitext(os.path.basename(filename or ""))[0]
    base = re.sub(r'[\\/:*?"<>|]+', "_", base)
    base = re.sub(r"\s+", "_", base).strip("._")
    return base or "page"


def unique_base_name(filename, used):
    base = safe_base_name(filename)
    candidate = base
    i = 2
    while candidate.lower() in used:
        candidate = f"{base}_{i}"
        i += 1
    used.add(candidate.lower())
    return candidate


def strip_fragment(value):
    return (value or "").split("#", 1)[0]


def guess_ext(content_type):
    ctype = (content_type or "").split(";", 1)[0].strip().lower()
    ext = mimetypes.guess_extension(ctype) or ""
    if ext in (".jpe", ".jpeg"):
        ext = ".jpg"
    if ext == ".htm":
        ext = ".html"
    overrides = {
        "text/html": ".html",
        "application/xhtml+xml": ".html",
        "text/css": ".css",
        "text/javascript": ".js",
        "application/javascript": ".js",
        "image/jpeg": ".jpg",
        "image/svg+xml": ".svg",
        "application/json": ".json",
        "application/xml": ".xml",
        "text/xml": ".xml",
    }
    return overrides.get(ctype, ext or ".bin")


def decode_bytes(data, charset=None):
    encodings = []
    if charset:
        encodings.append(charset)
    encodings.extend(["utf-8", "gb18030", "latin-1"])
    for enc in encodings:
        try:
            return data.decode(enc)
        except (UnicodeDecodeError, LookupError):
            continue
    return data.decode("utf-8", errors="replace")


def part_bytes(part):
    payload = part.get_payload(decode=True)
    if payload is None:
        raw = part.get_payload()
        if isinstance(raw, str):
            payload = raw.encode("utf-8")
        elif isinstance(raw, list):
            payload = str(raw).encode("utf-8")
        else:
            payload = b""
    return payload


def header_str(part, name):
    value = part.get(name)
    return str(value) if value is not None else ""


# ---------------------------------------------------------------------------
# 资源路径与映射
# ---------------------------------------------------------------------------

def safe_resource_path(content_location, content_id, filename, content_type, used):
    candidate = ""
    if content_location:
        try:
            path = unquote(urlsplit(content_location).path)
            if path:
                candidate = os.path.basename(path.rstrip("/"))
        except Exception:
            pass

    if not candidate and content_id:
        cid = content_id.strip("<>")
        candidate = os.path.basename(unquote(cid.split("@", 1)[0]))

    if not candidate and filename:
        candidate = os.path.basename(unquote(filename))

    ext = guess_ext(content_type)
    if not candidate:
        candidate = f"resource_{len(used) + 1}{ext}"

    segments = []
    for seg in candidate.replace("\\", "/").split("/"):
        seg = re.sub(r"[^\w\u4e00-\u9fff.~%-]+", "_", seg).strip()
        if seg in ("", ".", ".."):
            continue
        segments.append(seg)

    if not segments:
        segments = [f"resource_{len(used) + 1}"]

    path = "/".join(segments)
    if not os.path.splitext(path)[1]:
        path += ext

    base, suffix = os.path.splitext(path)
    n = 1
    while path in used:
        n += 1
        path = f"{base}_{n}{suffix}"
    used.add(path)
    return path


def add_key(mapping, key, value):
    if not key:
        return
    k = strip_fragment(str(key)).strip()
    if k:
        mapping.setdefault(k, value)
        try:
            unq = unquote(k)
            if unq != k:
                mapping.setdefault(unq, value)
        except Exception:
            pass


def build_mapping(resources):
    mapping = {}
    basename_count = {}
    resource_basenames = []

    for res in resources:
        names = set()
        for key in res["keys"]:
            k = strip_fragment(str(key)).strip()
            if not k:
                continue
            add_key(mapping, k, res["url"])
            try:
                parsed = urlsplit(k)
                if parsed.path:
                    path = unquote(parsed.path)
                    add_key(mapping, parsed.path, res["url"])
                    add_key(mapping, path, res["url"])
                    add_key(mapping, path.lstrip("/"), res["url"])
                    if parsed.netloc:
                        add_key(mapping, parsed.netloc + parsed.path, res["url"])
                        add_key(mapping, parsed.netloc + path, res["url"])
                    names.add(os.path.basename(path))
            except Exception:
                pass
            if k.lower().startswith("cid:"):
                cid = k[4:].strip()
                add_key(mapping, cid, res["url"])
                add_key(mapping, cid.strip("<>"), res["url"])
            else:
                if k.startswith("<") and k.endswith(">"):
                    cid = k.strip("<>")
                    add_key(mapping, cid, res["url"])
                    add_key(mapping, "cid:" + cid, res["url"])
                names.add(os.path.basename(unquote(k)))
        resource_basenames.append(names)
        for name in names:
            if name:
                basename_count[name] = basename_count.get(name, 0) + 1

    for res, names in zip(resources, resource_basenames):
        for name in names:
            if name and basename_count.get(name) == 1:
                mapping.setdefault(name, res["url"])

    return mapping


def make_lookup(mapping):
    def lookup(url):
        if not url:
            return None
        u = strip_fragment(str(url).strip())
        if not u or u.lower().startswith(("data:", "javascript:", "mailto:", "tel:")):
            return None

        checks = [u]
        try:
            checks.append(unquote(u))
        except Exception:
            pass
        if u.startswith("//"):
            checks.extend(["https:" + u, "http:" + u])

        if u.lower().startswith("cid:"):
            cid = u[4:].strip()
            checks.extend([cid, cid.strip("<>")])

        try:
            parsed = urlsplit(u)
            if parsed.path:
                checks.extend([
                    parsed.path,
                    parsed.path.lstrip("/"),
                    unquote(parsed.path),
                    unquote(parsed.path).lstrip("/"),
                ])
        except Exception:
            pass

        for candidate in checks:
            if candidate in mapping:
                return mapping[candidate]
        return None

    return lookup


# ---------------------------------------------------------------------------
# HTML / CSS 重写
# ---------------------------------------------------------------------------

def rewrite_value(value, lookup, base_url):
    if not value or not isinstance(value, str):
        return value
    v = value.strip()
    if not v or v.startswith(("#", "data:", "javascript:", "mailto:", "tel:")):
        return value

    candidates = [v]
    if base_url and not v.startswith(("http://", "https://", "//", "cid:")):
        try:
            candidates.append(urljoin(base_url, v))
        except Exception:
            pass

    for candidate in candidates:
        rel = lookup(candidate)
        if rel:
            return rel
    return value


def rewrite_srcset(value, lookup, base_url):
    if not value:
        return value
    items = []
    for raw in value.split(","):
        item = raw.strip()
        if not item:
            continue
        parts = item.split()
        url = parts[0]
        if url.lower().startswith("data:"):
            items.append(item)
            continue
        new_url = rewrite_value(url, lookup, base_url)
        if new_url != url:
            parts[0] = new_url
        items.append(" ".join(parts))
    return ", ".join(items)


def rewrite_css(css, lookup, base_url):
    if not css:
        return css

    def url_repl(match):
        q, url = match.group(1), match.group(2).strip()
        if not url or url.lower().startswith(("data:", "javascript:")):
            return match.group(0)
        new_url = rewrite_value(url, lookup, base_url)
        if new_url != url:
            return f"url({q}{new_url}{q})"
        return match.group(0)

    def import_repl(match):
        q, url = match.group(1), match.group(2).strip()
        if url.lower().startswith("data:"):
            return match.group(0)
        new_url = rewrite_value(url, lookup, base_url)
        if new_url != url:
            return f"@import {q}{new_url}{q}"
        return match.group(0)

    css = CSS_URL_RE.sub(url_repl, css)
    css = CSS_IMPORT_RE.sub(import_repl, css)
    return css


def rewrite_html(root_bytes, charset, resources, root_url):
    text = decode_bytes(root_bytes, charset)
    soup = BeautifulSoup(text, "html.parser")

    base_url = root_url or ""
    base_tag = soup.find("base", href=True)
    if base_tag:
        href = str(base_tag.get("href") or "").strip()
        if href:
            base_url = urljoin(base_url, href) if base_url else href

    mapping = build_mapping(resources)
    lookup = make_lookup(mapping)

    for tag in soup.find_all(True):
        for attr in REWRITE_ATTRS:
            value = tag.get(attr)
            if isinstance(value, str) and value:
                new_value = rewrite_value(value, lookup, base_url)
                if new_value != value:
                    tag[attr] = new_value

        for attr in ("srcset", "imagesrcset", "data-srcset"):
            value = tag.get(attr)
            if isinstance(value, str) and value:
                new_value = rewrite_srcset(value, lookup, base_url)
                if new_value != value:
                    tag[attr] = new_value

        style = tag.get("style")
        if isinstance(style, str) and style:
            new_style = rewrite_css(style, lookup, base_url)
            if new_style != style:
                tag["style"] = new_style

        if tag.name == "style" and tag.string:
            new_css = rewrite_css(str(tag.string), lookup, base_url)
            if new_css != str(tag.string):
                tag.string = new_css

    for meta in soup.find_all("meta"):
        http_equiv = str(meta.get("http-equiv") or "").lower()
        if http_equiv == "refresh":
            content = str(meta.get("content") or "")
            match = re.search(r"url=(.+)$", content, re.I)
            if match:
                old = match.group(1).strip().strip("'\"")
                new = rewrite_value(old, lookup, base_url)
                if new != old:
                    meta["content"] = content[:match.start(1)] + new

    for base in soup.find_all("base"):
        base.decompose()

    return str(soup)


# ---------------------------------------------------------------------------
# MHTML 解包
# ---------------------------------------------------------------------------

def select_root_part(parts, message):
    start = ""
    try:
        start = str(message.get_param("start") or "").strip()
    except Exception:
        pass

    if start:
        norm = start.strip("<>")
        for part in parts:
            cid = header_str(part, "Content-ID").strip().strip("<>")
            if cid == norm:
                return part

    for part in parts:
        if part.get_content_type().lower() in ("text/html", "application/xhtml+xml"):
            return part

    for part in parts:
        if part.get_content_type().lower().startswith("text/"):
            return part

    return parts[0] if parts else None


def unpack_mhtml(data, original_name, base_name):
    if not data:
        raise ValueError("文件为空")

    message = BytesParser(policy=policy.default).parsebytes(data)
    parts = [p for p in message.walk() if not p.is_multipart()]
    if not parts:
        raise ValueError("未找到任何 MIME 部件")

    root = select_root_part(parts, message)
    if root is None:
        raise ValueError("未找到主 HTML 部件")

    root_url = header_str(root, "Content-Location")
    charset = root.get_content_charset()
    root_data = part_bytes(root)
    if not charset:
        match = re.search(
            rb"<meta[^>]+charset=[^A-Za-z0-9]*([A-Za-z0-9_-]+)",
            root_data[:4096],
            re.I,
        )
        if match:
            charset = match.group(1).decode("ascii", errors="ignore")

    used_paths = set()
    resources = []
    for part in parts:
        if part is root:
            continue
        payload = part_bytes(part)
        content_location = header_str(part, "Content-Location")
        content_id = header_str(part, "Content-ID")
        filename = header_str(part, "Content-Disposition")
        fname = ""
        if filename:
            fm = re.search(r'filename\*?=(?:UTF-8\'\')?"?([^";]+)"?', filename, re.I)
            if fm:
                fname = fm.group(1).strip()
        if not fname:
            fname = str(part.get_filename() or "")

        content_type = part.get_content_type()
        raw_path = safe_resource_path(
            content_location, content_id, fname, content_type, used_paths
        )
        local_url = quote(f"{base_name}/{raw_path}", safe="/-._~")

        keys = [content_location, content_id, fname, raw_path]
        resources.append({
            "keys": keys,
            "path": raw_path,
            "url": local_url,
            "data": payload,
        })

    html_text = rewrite_html(root_data, charset, resources, root_url)
    files = {f"{base_name}.html": html_text.encode("utf-8")}
    for res in resources:
        files[f"{base_name}/{res['path']}"] = res["data"]

    info = {
        "original": original_name,
        "folder": base_name,
        "resources": len(resources),
        "htmlBytes": len(files[f"{base_name}.html"]),
    }
    return files, info


# ---------------------------------------------------------------------------
# 路由
# ---------------------------------------------------------------------------

def cleanup_old_results():
    now = time.time()
    for token, info in list(_results.items()):
        if now - info["ts"] > 3600:
            try:
                os.remove(info["path"])
            except OSError:
                pass
            _results.pop(token, None)


@app.errorhandler(413)
def too_large(_error):
    return jsonify(error="上传文件总大小超过 200MB 限制"), 413


@app.route("/")
def index():
    return render_template("index.html")


@app.route("/api/convert", methods=["POST"])
def api_convert():
    uploads = request.files.getlist("files")
    if not uploads:
        return jsonify(error="请先选择 MHTML 文件"), 400

    cleanup_old_results()
    used_bases = set()
    details = []
    buffer = io.BytesIO()
    success_count = 0

    with zipfile.ZipFile(buffer, "w", zipfile.ZIP_DEFLATED) as archive:
        for upload in uploads:
            original = upload.filename or "untitled.mht"
            lower = original.lower()
            if not lower.endswith(ALLOWED_EXT):
                details.append({
                    "name": original,
                    "ok": False,
                    "error": "不支持的文件类型，仅支持 .mht / .mhtml / .mime",
                })
                continue

            try:
                data = upload.read()
                base_name = unique_base_name(original, used_bases)
                files, info = unpack_mhtml(data, original, base_name)
                for path, content in files.items():
                    archive.writestr(path, content)
                info["ok"] = True
                details.append(info)
                success_count += 1
            except Exception as exc:
                details.append({
                    "name": original,
                    "ok": False,
                    "error": str(exc) or "解析失败",
                })

    if success_count == 0:
        return jsonify(error="没有文件成功转换，请检查文件内容", details=details), 400

    buffer.seek(0)
    token = uuid.uuid4().hex
    output_path = os.path.join(STORE_DIR, f"{token}.zip")
    with open(output_path, "wb") as fh:
        fh.write(buffer.getvalue())

    _results[token] = {"path": output_path, "ts": time.time()}
    return jsonify({
        "token": token,
        "details": details,
        "size": os.path.getsize(output_path),
        "success": success_count,
    })


@app.route("/api/download/<token>")
def api_download(token):
    info = _results.get(token)
    if not info or not os.path.exists(info["path"]):
        return "文件不存在或已过期", 404
    return send_file(
        info["path"],
        as_attachment=True,
        download_name="mhtml-unpacked.zip",
    )


if __name__ == "__main__":
    print("MHTML 批量解包工具已启动： http://127.0.0.1:5000")
    app.run(host="127.0.0.1", port=5000, debug=False)
