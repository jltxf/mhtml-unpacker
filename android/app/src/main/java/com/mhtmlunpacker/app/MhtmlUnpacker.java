package com.mhtmlunpacker.app;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.SequenceInputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MhtmlUnpacker {

    private MhtmlUnpacker() {}

    public static class PartInfo {
        Map<String, String> headers = new HashMap<>();
        File file;
        String rawPath;
        String url;
        final List<String> keys = new ArrayList<>();
    }

    public static class Result {
        public String original;
        public String folder;
        public int resources;
        public boolean ok;
        public String error;
    }

    public static class UnpackResult {
        public File rootDir;
        public final Result info = new Result();
    }

    private static class Mime {
        Map<String, String> topHeaders = new HashMap<>();
        List<PartInfo> parts = new ArrayList<>();
    }

    private static class BodyResult {
        final boolean finalBoundary;
        BodyResult(boolean finalBoundary) {
            this.finalBoundary = finalBoundary;
        }
    }

    private static class LineReader {
        private final InputStream in;
        private final byte[] buffer = new byte[16384];
        private int pos = 0;
        private int len = 0;

        LineReader(InputStream in) {
            this.in = in;
        }

        private int read() throws IOException {
            if (pos >= len) {
                len = in.read(buffer);
                pos = 0;
                if (len <= 0) {
                    return -1;
                }
            }
            return buffer[pos++] & 0xff;
        }

        byte[] readLine() throws IOException {
            ByteArrayOutputStream line = new ByteArrayOutputStream(256);
            boolean any = false;
            int b;
            while ((b = read()) != -1) {
                any = true;
                line.write(b);
                if (b == '\n') {
                    break;
                }
            }
            return any ? line.toByteArray() : null;
        }
    }

    private static final Pattern BOUNDARY_PARAM =
            Pattern.compile("(?i)boundary\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s]+))");
    private static final Pattern CHARSET_PARAM =
            Pattern.compile("(?i)charset\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s]+))");
    private static final Pattern START_PARAM =
            Pattern.compile("(?i)start\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s]+))");
    private static final Pattern BASE_TAG =
            Pattern.compile("(?i)<base\\b[^>]*>");
    private static final Pattern CSS_URL =
            Pattern.compile("(?i)url\\(\\s*(['\"]?)([^)]*?)\\1\\s*\\)");
    private static final Pattern CSS_IMPORT =
            Pattern.compile("(?i)@import\\s+(['\"])(.*?)\\1");
    private static final Pattern ABS_URL_PATH =
            Pattern.compile("(?i)^https?://[^/]+(/[^#?]*)");

    private static final String[] ATTRS = {
            "src", "href", "action", "poster", "background", "cite", "data",
            "longdesc", "classid", "codebase", "archive", "manifest",
            "xlink:href", "data-src", "data-original", "data-url",
            "data-href", "data-background", "data-poster"
    };

    // -----------------------------------------------------------------------
    // 对外入口：流式解析，资源直接落盘
    // -----------------------------------------------------------------------

    public static UnpackResult unpack(InputStream input, File stagingDir,
                                      String original, String baseName) throws Exception {
        if (input == null) {
            throw new IllegalArgumentException("输入流为空");
        }
        if (!stagingDir.exists() && !stagingDir.mkdirs()) {
            throw new IllegalStateException("无法创建临时目录");
        }

        Mime mime = parseMime(input, stagingDir);
        if (mime.parts.isEmpty()) {
            throw new IllegalArgumentException("未找到任何 MIME 部件");
        }

        int rootIndex = selectRootIndex(mime);
        PartInfo root = mime.parts.get(rootIndex);

        List<PartInfo> resources = new ArrayList<>();
        for (int i = 0; i < mime.parts.size(); i++) {
            if (i != rootIndex) {
                resources.add(mime.parts.get(i));
            }
        }
        for (PartInfo part : mime.parts) {
            part.url = encodePath(baseName + "/" + part.rawPath);
        }

        Map<String, String> mapping = buildMapping(resources);

        String rootLocation = str(root.headers.get("content-location"));
        String charset = charsetFrom(str(root.headers.get("content-type")));
        rewriteHtmlToFile(root.file, new File(stagingDir, baseName + ".html"),
                mapping, rootLocation, charset);
        if (!root.file.delete()) {
            root.file.deleteOnExit();
        }

        File resourcesDir = new File(stagingDir, baseName);
        for (PartInfo res : resources) {
            File target = new File(resourcesDir, res.rawPath);
            File parent = target.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IllegalStateException("无法创建资源目录");
            }
            if (!res.file.renameTo(target)) {
                copyFile(res.file, target);
                if (!res.file.delete()) {
                    res.file.deleteOnExit();
                }
            }
        }

        UnpackResult result = new UnpackResult();
        result.rootDir = stagingDir;
        result.info.original = original;
        result.info.folder = baseName;
        result.info.resources = resources.size();
        result.info.ok = true;
        return result;
    }

    // -----------------------------------------------------------------------
    // 流式 MIME 解析
    // -----------------------------------------------------------------------

    private static Mime parseMime(InputStream input, File stagingDir) throws IOException {
        LineReader reader = new LineReader(input);
        Mime mime = new Mime();
        mime.topHeaders = readHeaders(reader);

        String contentType = str(mime.topHeaders.get("content-type"));
        Matcher boundaryMatcher = BOUNDARY_PARAM.matcher(contentType);
        Set<String> usedPaths = new HashSet<>();

        if (!boundaryMatcher.find()) {
            PartInfo part = new PartInfo();
            part.headers = mime.topHeaders;
            part.file = new File(stagingDir, "part_0.bin");
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(part.file))) {
                byte[] buffer = new byte[16384];
                int len;
                while ((len = input.read(buffer)) != -1) {
                    out.write(buffer, 0, len);
                }
            }
            initPartPaths(part, usedPaths);
            mime.parts.add(part);
            return mime;
        }

        String boundary = boundaryMatcher.group(1) != null
                ? boundaryMatcher.group(1)
                : boundaryMatcher.group(2);
        String delimiter = "--" + boundary;

        boolean foundFirst = false;
        boolean finalBoundary = false;
        String line;
        while ((line = readLineString(reader)) != null) {
            String trimmed = line.trim();
            if (delimiter.equals(trimmed)) {
                foundFirst = true;
                break;
            }
            if ((delimiter + "--").equals(trimmed)) {
                foundFirst = true;
                finalBoundary = true;
                break;
            }
        }

        int index = 0;
        while (foundFirst && !finalBoundary) {
            Map<String, String> headers = readHeaders(reader);
            if (headers.isEmpty()) {
                // 边界后可能是空行，继续读下一组头
                String next = readLineString(reader);
                if (next == null) {
                    break;
                }
                String t = next.trim();
                if (delimiter.equals(t)) {
                    continue;
                }
                if ((delimiter + "--").equals(t)) {
                    break;
                }
                // 不是边界，且没有头，作为无头部件处理
                headers = new HashMap<>();
                headers.put("content-type", "application/octet-stream");
                File f = new File(stagingDir, "part_" + index + ".bin");
                try (OutputStream out = new BufferedOutputStream(new FileOutputStream(f))) {
                    writeDecodedLine(out, next.getBytes(StandardCharsets.ISO_8859_1), "binary");
                    BodyResult br = readBody(reader, boundary, out, "binary");
                    finalBoundary = br.finalBoundary;
                }
                PartInfo part = new PartInfo();
                part.headers = headers;
                part.file = f;
                initPartPaths(part, usedPaths);
                mime.parts.add(part);
                index++;
                continue;
            }

            File partFile = new File(stagingDir, "part_" + index + ".bin");
            String cte = str(headers.get("content-transfer-encoding")).trim().toLowerCase(Locale.ROOT);
            BodyResult bodyResult;
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(partFile))) {
                bodyResult = readBody(reader, boundary, out, cte);
            }

            PartInfo part = new PartInfo();
            part.headers = headers;
            part.file = partFile;
            initPartPaths(part, usedPaths);
            mime.parts.add(part);
            index++;
            finalBoundary = bodyResult.finalBoundary;
        }

        return mime;
    }

    private static Map<String, String> readHeaders(LineReader reader) throws IOException {
        Map<String, String> headers = new HashMap<>();
        String lastKey = null;
        byte[] line;
        while ((line = reader.readLine()) != null) {
            String text = stripLineEnding(new String(line, StandardCharsets.ISO_8859_1));
            if (text.isEmpty()) {
                break;
            }
            if (text.charAt(0) == ' ' || text.charAt(0) == '\t') {
                if (lastKey != null) {
                    headers.put(lastKey, str(headers.get(lastKey)) + " " + text.trim());
                }
                continue;
            }
            int idx = text.indexOf(':');
            if (idx < 0) {
                continue;
            }
            String key = text.substring(0, idx).trim().toLowerCase(Locale.ROOT);
            String value = text.substring(idx + 1).trim();
            headers.put(key, value);
            lastKey = key;
        }
        return headers;
    }

    private static BodyResult readBody(LineReader reader, String boundary,
                                       OutputStream out, String cte) throws IOException {
        String delimiter = "--" + boundary;
        byte[] line;
        while ((line = reader.readLine()) != null) {
            String text = stripLineEnding(new String(line, StandardCharsets.ISO_8859_1));
            String trimmed = text.trim();
            if (delimiter.equals(trimmed)) {
                return new BodyResult(false);
            }
            if ((delimiter + "--").equals(trimmed)) {
                return new BodyResult(true);
            }
            writeDecodedLine(out, line, cte);
        }
        return new BodyResult(false);
    }

    private static void writeDecodedLine(OutputStream out, byte[] line, String cte) throws IOException {
        if (line.length == 0) {
            return;
        }
        if ("base64".equals(cte)) {
            byte[] clean = stripLineEndingBytes(line);
            if (clean.length == 0) {
                return;
            }
            try {
                out.write(Base64.getMimeDecoder().decode(clean));
            } catch (Exception ignored) {
                // 忽略非法 base64 行，避免单个坏行导致整体失败
            }
            return;
        }
        if ("quoted-printable".equals(cte)) {
            out.write(decodeQuotedPrintable(line));
            return;
        }
        out.write(line);
    }

    private static void initPartPaths(PartInfo part, Set<String> usedPaths) {
        String location = str(part.headers.get("content-location"));
        String cid = str(part.headers.get("content-id"));
        String filename = filenameFrom(str(part.headers.get("content-disposition")));
        String contentType = str(part.headers.get("content-type"));
        if (contentType.isEmpty()) {
            contentType = "application/octet-stream";
        }
        String rawPath = safeResourcePath(location, cid, filename, contentType, usedPaths);
        part.rawPath = rawPath;
        part.url = encodePath(rawPath);
        part.keys.add(location);
        part.keys.add(cid);
        part.keys.add(filename);
        part.keys.add(rawPath);
    }

    private static int selectRootIndex(Mime mime) {
        String contentType = str(mime.topHeaders.get("content-type"));
        Matcher startMatcher = START_PARAM.matcher(contentType);
        if (startMatcher.find()) {
            String start = startMatcher.group(1) != null
                    ? startMatcher.group(1)
                    : startMatcher.group(2);
            String norm = stripAngles(start);
            for (int i = 0; i < mime.parts.size(); i++) {
                String cid = stripAngles(str(mime.parts.get(i).headers.get("content-id")));
                if (!norm.isEmpty() && norm.equals(cid)) {
                    return i;
                }
            }
        }
        for (int i = 0; i < mime.parts.size(); i++) {
            String ct = str(mime.parts.get(i).headers.get("content-type")).toLowerCase(Locale.ROOT);
            if (ct.contains("text/html") || ct.contains("application/xhtml+xml")) {
                return i;
            }
        }
        for (int i = 0; i < mime.parts.size(); i++) {
            String ct = str(mime.parts.get(i).headers.get("content-type")).toLowerCase(Locale.ROOT);
            if (ct.startsWith("text/")) {
                return i;
            }
        }
        return 0;
    }

    // -----------------------------------------------------------------------
    // 解码
    // -----------------------------------------------------------------------

    private static byte[] decodeQuotedPrintable(byte[] input) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < input.length; i++) {
            int b = input[i] & 0xff;
            if (b == '=') {
                if (i + 2 < input.length && input[i + 1] == '\r' && input[i + 2] == '\n') {
                    i += 2;
                    continue;
                }
                if (i + 1 < input.length && input[i + 1] == '\n') {
                    i += 1;
                    continue;
                }
                if (i + 2 < input.length) {
                    int h = hex(input[i + 1]);
                    int l = hex(input[i + 2]);
                    if (h >= 0 && l >= 0) {
                        out.write((h << 4) | l);
                        i += 2;
                        continue;
                    }
                }
            }
            out.write(b);
        }
        return out.toByteArray();
    }

    private static int hex(byte b) {
        int c = b & 0xff;
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    }

    private static String charsetFrom(String contentType) {
        Matcher m = CHARSET_PARAM.matcher(contentType);
        if (m.find()) {
            return m.group(1) != null ? m.group(1) : m.group(2);
        }
        return null;
    }

    private static String detectCharset(byte[] data) {
        String head = new String(data, 0, Math.min(data.length, 4096), StandardCharsets.ISO_8859_1);
        Matcher m = Pattern.compile("(?i)<meta[^>]+charset=[^A-Za-z0-9]*([A-Za-z0-9_-]+)")
                .matcher(head);
        if (m.find()) {
            return m.group(1);
        }
        return "UTF-8";
    }

    private static String decodeText(byte[] data, String charset) {
        if (charset != null && !charset.isEmpty()) {
            try {
                return new String(data, Charset.forName(charset));
            } catch (Exception ignored) {
                // 继续尝试常见编码
            }
        }
        for (String enc : Arrays.asList("UTF-8", "GB18030", "ISO-8859-1")) {
            try {
                return new String(data, Charset.forName(enc));
            } catch (Exception ignored) {
                // 下一个
            }
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    private static byte[] readFile(File file) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
        }
        return out.toByteArray();
    }

    private static void writeFile(File file, byte[] data) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("无法创建目录");
        }
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
            out.write(data);
        }
    }

    private static void copyFile(File from, File to) throws IOException {
        File parent = to.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("无法创建目录");
        }
        try (InputStream in = new FileInputStream(from);
             OutputStream out = new BufferedOutputStream(new FileOutputStream(to))) {
            byte[] buffer = new byte[16384];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
        }
    }

    // -----------------------------------------------------------------------
    // 资源路径与映射
    // -----------------------------------------------------------------------

    private static String safeResourcePath(String location, String contentId,
                                           String filename, String contentType,
                                           Set<String> used) {
        String candidate = "";
        if (!location.isEmpty()) {
            Matcher abs = Pattern.compile("(?i)^[a-z][a-z0-9+.-]*://[^/]+(/.*)?$").matcher(location);
            String path = abs.find() ? str(abs.group(1)) : stripQueryFragment(location);
            if (!path.isEmpty()) {
                candidate = basename(percentDecode(path));
            }
        }
        if (candidate.isEmpty() && !contentId.isEmpty()) {
            String cid = stripAngles(contentId);
            candidate = basename(percentDecode(cid.split("@", 2)[0]));
        }
        if (candidate.isEmpty() && !filename.isEmpty()) {
            candidate = basename(percentDecode(filename));
        }
        String ext = guessExt(contentType);
        if (candidate.isEmpty()) {
            candidate = "resource_" + (used.size() + 1) + ext;
        }

        List<String> segments = new ArrayList<>();
        for (String raw : candidate.replace("\\", "/").split("/")) {
            String seg = sanitizeSegment(raw);
            if (seg.isEmpty() || seg.equals(".") || seg.equals("..")) {
                continue;
            }
            segments.add(seg);
        }
        if (segments.isEmpty()) {
            segments.add("resource_" + (used.size() + 1));
        }

        String path = String.join("/", segments);
        if (!path.contains(".")) {
            path += ext;
        }
        String base = path;
        int n = 1;
        while (used.contains(path)) {
            n++;
            path = base + "_" + n + ext;
        }
        used.add(path);
        return path;
    }

    private static String sanitizeSegment(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean ok = Character.isLetterOrDigit(c)
                    || c == '_' || c == '.' || c == '-' || c == '~' || c == '%'
                    || (c >= '\u4e00' && c <= '\u9fff');
            sb.append(ok ? c : '_');
        }
        return sb.toString().trim();
    }

    private static String guessExt(String contentType) {
        String ct = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        switch (ct) {
            case "text/html":
            case "application/xhtml+xml": return ".html";
            case "text/css": return ".css";
            case "text/javascript":
            case "application/javascript": return ".js";
            case "application/json": return ".json";
            case "application/xml":
            case "text/xml": return ".xml";
            case "image/jpeg": return ".jpg";
            case "image/png": return ".png";
            case "image/gif": return ".gif";
            case "image/webp": return ".webp";
            case "image/svg+xml": return ".svg";
            case "font/woff": return ".woff";
            case "font/woff2": return ".woff2";
            case "application/pdf": return ".pdf";
            default: return ".bin";
        }
    }

    private static String percentDecode(String value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '%' && i + 2 < value.length()) {
                int h = hex((byte) value.charAt(i + 1));
                int l = hex((byte) value.charAt(i + 2));
                if (h >= 0 && l >= 0) {
                    out.write((h << 4) | l);
                    i += 2;
                    continue;
                }
            }
            if (c < 128) {
                out.write(c);
            } else {
                byte[] bytes = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                out.write(bytes, 0, bytes.length);
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String encodePath(String path) {
        StringBuilder sb = new StringBuilder();
        for (String seg : path.split("/")) {
            if (seg.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(URLEncoder.encode(seg, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return sb.toString();
    }

    private static Map<String, String> buildMapping(List<PartInfo> resources) {
        Map<String, String> mapping = new LinkedHashMap<>();
        Map<String, Integer> basenameCount = new HashMap<>();
        List<Set<String>> perResourceNames = new ArrayList<>();

        for (PartInfo res : resources) {
            Set<String> names = new HashSet<>();
            for (String key : res.keys) {
                String k = stripFragment(str(key).trim());
                if (k.isEmpty()) {
                    continue;
                }
                addKey(mapping, k, res.url);
                addKey(mapping, percentDecode(k), res.url);

                String path = extractPath(k);
                if (!path.isEmpty()) {
                    addKey(mapping, path, res.url);
                    addKey(mapping, path.startsWith("/") ? path.substring(1) : path, res.url);
                    String decoded = percentDecode(path);
                    addKey(mapping, decoded, res.url);
                    addKey(mapping, decoded.startsWith("/") ? decoded.substring(1) : decoded, res.url);
                    names.add(basename(decoded));
                }

                if (k.toLowerCase(Locale.ROOT).startsWith("cid:")) {
                    String cid = k.substring(4).trim();
                    addKey(mapping, cid, res.url);
                    addKey(mapping, stripAngles(cid), res.url);
                } else if (k.startsWith("<") && k.endsWith(">")) {
                    String cid = stripAngles(k);
                    addKey(mapping, cid, res.url);
                    addKey(mapping, "cid:" + cid, res.url);
                }
                names.add(basename(percentDecode(k)));
            }
            perResourceNames.add(names);
            for (String name : names) {
                if (!name.isEmpty()) {
                    basenameCount.put(name, basenameCount.getOrDefault(name, 0) + 1);
                }
            }
        }

        for (int i = 0; i < resources.size(); i++) {
            PartInfo res = resources.get(i);
            for (String name : perResourceNames.get(i)) {
                if (!name.isEmpty() && basenameCount.get(name) == 1) {
                    mapping.putIfAbsent(name, res.url);
                }
            }
        }
        return mapping;
    }

    private static void addKey(Map<String, String> mapping, String key, String value) {
        if (key == null || key.isEmpty()) {
            return;
        }
        mapping.putIfAbsent(key, value);
    }

    private static String extractPath(String url) {
        Matcher abs = ABS_URL_PATH.matcher(url);
        if (abs.find()) {
            return abs.group(1);
        }
        String cleaned = stripFragment(url);
        int q = cleaned.indexOf('?');
        if (q >= 0) {
            cleaned = cleaned.substring(0, q);
        }
        return cleaned;
    }

    private static String basename(String path) {
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    // -----------------------------------------------------------------------
    // HTML / CSS 重写
    // -----------------------------------------------------------------------

    private static void rewriteHtmlToFile(File rootFile, File outFile,
                                          Map<String, String> mapping, String rootLocation,
                                          String headerCharset) throws IOException {
        byte[] head = new byte[4096];
        int headLen;
        try (InputStream probe = new FileInputStream(rootFile)) {
            headLen = probe.read(head);
        }
        if (headLen < 0) {
            headLen = 0;
        }

        String charset = headerCharset;
        if (charset == null || charset.isEmpty()) {
            charset = detectCharset(Arrays.copyOf(head, headLen));
        }

        final String[] baseUrl = {str(rootLocation)};
        FileInputStream tail = new FileInputStream(rootFile);
        long skipped = 0;
        while (skipped < headLen) {
            long s = tail.skip(headLen - skipped);
            if (s <= 0) {
                break;
            }
            skipped += s;
        }
        InputStream in = new SequenceInputStream(
                new ByteArrayInputStream(head, 0, headLen), tail);

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, charsetFor(charset)), 16384);
             BufferedWriter writer = new BufferedWriter(
                     new OutputStreamWriter(new FileOutputStream(outFile), StandardCharsets.UTF_8), 16384)) {
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher baseMatcher = BASE_TAG.matcher(line);
                if (baseMatcher.find()) {
                    String tag = baseMatcher.group();
                    Matcher hrefMatcher = Pattern.compile(
                            "(?i)href\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").matcher(tag);
                    if (hrefMatcher.find()) {
                        baseUrl[0] = resolveUrl(baseUrl[0], quotedValue(hrefMatcher));
                    }
                    line = BASE_TAG.matcher(line).replaceAll("");
                }
                writer.write(rewriteLine(line, mapping, baseUrl[0]));
                writer.newLine();
            }
        }
    }

    private static Charset charsetFor(String charset) {
        if (charset != null && !charset.isEmpty()) {
            try {
                return Charset.forName(charset);
            } catch (Exception ignored) {
                // 回退到 UTF-8
            }
        }
        return StandardCharsets.UTF_8;
    }

    private static String rewriteLine(String html, Map<String, String> mapping, String baseUrl) {
        String attrPattern = "(?i)\\b(" + String.join("|", ATTRS)
                + ")\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))";
        html = replaceAttr(html, Pattern.compile(attrPattern), mapping, baseUrl, false);

        html = replaceAttr(html,
                Pattern.compile("(?i)\\b(srcset|imagesrcset|data-srcset)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"),
                mapping, baseUrl, true);

        html = replaceCss(html, CSS_URL, mapping, baseUrl, false);
        html = replaceCss(html, CSS_IMPORT, mapping, baseUrl, true);

        Pattern refresh = Pattern.compile(
                "(?i)(http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*?content\\s*=\\s*)([\"'])(.*?)\\2",
                Pattern.DOTALL);
        Matcher rm = refresh.matcher(html);
        StringBuffer refreshOut = new StringBuffer();
        while (rm.find()) {
            String content = rm.group(3);
            Matcher urlMatcher = Pattern.compile("(?i)url=(.+)$").matcher(content);
            if (urlMatcher.find()) {
                String old = urlMatcher.group(1).trim().replace("'", "").replace("\"", "");
                String newUrl = rewriteValue(old, mapping, baseUrl);
                if (!newUrl.equals(old)) {
                    content = content.substring(0, urlMatcher.start(1)) + newUrl;
                }
            }
            rm.appendReplacement(refreshOut, Matcher.quoteReplacement(rm.group(1) + rm.group(2) + content + rm.group(2)));
        }
        rm.appendTail(refreshOut);
        html = refreshOut.toString();

        return html;
    }

    private static String rewriteHtml(String html, Map<String, String> mapping, String rootLocation) {
        String baseUrl = str(rootLocation);
        Matcher baseMatcher = BASE_TAG.matcher(html);
        if (baseMatcher.find()) {
            String tag = baseMatcher.group();
            Matcher hrefMatcher = Pattern.compile(
                    "(?i)href\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").matcher(tag);
            if (hrefMatcher.find()) {
                String href = quotedValue(hrefMatcher);
                baseUrl = resolveUrl(baseUrl, href);
            }
            html = BASE_TAG.matcher(html).replaceAll("");
        }

        String attrPattern = "(?i)\\b(" + String.join("|", ATTRS)
                + ")\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))";
        html = replaceAttr(html, Pattern.compile(attrPattern), mapping, baseUrl, false);

        html = replaceAttr(html,
                Pattern.compile("(?i)\\b(srcset|imagesrcset|data-srcset)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"),
                mapping, baseUrl, true);

        html = replaceCss(html, CSS_URL, mapping, baseUrl, false);
        html = replaceCss(html, CSS_IMPORT, mapping, baseUrl, true);

        Pattern refresh = Pattern.compile(
                "(?i)(http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*?content\\s*=\\s*)([\"'])(.*?)\\2",
                Pattern.DOTALL);
        Matcher rm = refresh.matcher(html);
        StringBuffer refreshOut = new StringBuffer();
        while (rm.find()) {
            String content = rm.group(3);
            Matcher urlMatcher = Pattern.compile("(?i)url=(.+)$").matcher(content);
            if (urlMatcher.find()) {
                String old = urlMatcher.group(1).trim().replace("'", "").replace("\"", "");
                String newUrl = rewriteValue(old, mapping, baseUrl);
                if (!newUrl.equals(old)) {
                    content = content.substring(0, urlMatcher.start(1)) + newUrl;
                }
            }
            rm.appendReplacement(refreshOut, Matcher.quoteReplacement(rm.group(1) + rm.group(2) + content + rm.group(2)));
        }
        rm.appendTail(refreshOut);
        html = refreshOut.toString();

        return html;
    }

    private static String replaceAttr(String html, Pattern pattern,
                                      Map<String, String> mapping, String baseUrl,
                                      boolean isSrcset) {
        Matcher m = pattern.matcher(html);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String attr = m.group(1);
            String value = quotedValue(m);
            String newValue = isSrcset ? rewriteSrcset(value, mapping, baseUrl)
                    : rewriteValue(value, mapping, baseUrl);
            if (!newValue.equals(value)) {
                String quote = quoteOf(m.group(2));
                String replacement = attr + "=" + quote + newValue + quote;
                m.appendReplacement(out, Matcher.quoteReplacement(replacement));
            } else {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
            }
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String replaceCss(String html, Pattern pattern,
                                     Map<String, String> mapping, String baseUrl,
                                     boolean importStyle) {
        Matcher m = pattern.matcher(html);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String quote = m.group(1);
            String url = m.group(2).trim();
            String newValue = rewriteValue(url, mapping, baseUrl);
            if (!newValue.equals(url)) {
                String replacement = importStyle
                        ? "@import " + quote + newValue + quote
                        : "url(" + quote + newValue + quote + ")";
                m.appendReplacement(out, Matcher.quoteReplacement(replacement));
            } else {
                m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
            }
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String rewriteValue(String value, Map<String, String> mapping, String baseUrl) {
        if (value == null) {
            return value;
        }
        String v = value.trim();
        if (v.isEmpty() || v.startsWith("#")
                || v.toLowerCase(Locale.ROOT).startsWith("data:")
                || v.toLowerCase(Locale.ROOT).startsWith("javascript:")
                || v.toLowerCase(Locale.ROOT).startsWith("mailto:")
                || v.toLowerCase(Locale.ROOT).startsWith("tel:")) {
            return value;
        }

        String resolved = resolveUrl(baseUrl, v);
        String rel = lookup(resolved, mapping);
        if (rel == null) {
            rel = lookup(v, mapping);
        }
        return rel != null ? rel : value;
    }

    private static String rewriteSrcset(String value, Map<String, String> mapping, String baseUrl) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        StringBuilder out = new StringBuilder();
        for (String raw : value.split(",")) {
            String item = raw.trim();
            if (item.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(", ");
            }
            String[] parts = item.split("\\s+");
            if (parts.length == 0) {
                out.append(item);
                continue;
            }
            String url = parts[0];
            if (!url.toLowerCase(Locale.ROOT).startsWith("data:")) {
                String newUrl = rewriteValue(url, mapping, baseUrl);
                if (!newUrl.equals(url)) {
                    parts[0] = newUrl;
                }
            }
            out.append(String.join(" ", parts));
        }
        return out.toString();
    }

    private static String lookup(String url, Map<String, String> mapping) {
        if (url == null || url.isEmpty()) {
            return null;
        }
        String u = stripFragment(url.trim());
        String lower = u.toLowerCase(Locale.ROOT);
        if (lower.startsWith("data:") || lower.startsWith("javascript:")
                || lower.startsWith("mailto:") || lower.startsWith("tel:")) {
            return null;
        }

        List<String> checks = new ArrayList<>();
        checks.add(u);
        checks.add(percentDecode(u));
        if (u.startsWith("//")) {
            checks.add("https:" + u);
            checks.add("http:" + u);
        }
        if (lower.startsWith("cid:")) {
            String cid = u.substring(4).trim();
            checks.add(cid);
            checks.add(stripAngles(cid));
        }
        String path = extractPath(u);
        if (!path.isEmpty()) {
            checks.add(path);
            checks.add(path.startsWith("/") ? path.substring(1) : path);
            String decoded = percentDecode(path);
            checks.add(decoded);
            checks.add(decoded.startsWith("/") ? decoded.substring(1) : decoded);
        }

        for (String candidate : checks) {
            String value = mapping.get(candidate);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String resolveUrl(String base, String ref) {
        if (ref == null || ref.isEmpty()) {
            return ref;
        }
        String lower = ref.toLowerCase(Locale.ROOT);
        if (lower.startsWith("#") || lower.startsWith("data:")
                || lower.startsWith("javascript:") || lower.startsWith("mailto:")
                || lower.startsWith("tel:") || lower.startsWith("cid:")) {
            return ref;
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return ref;
        }
        if (ref.startsWith("//")) {
            return "https:" + ref;
        }
        if (base == null || base.isEmpty()) {
            return ref;
        }
        try {
            return new URL(new URL(base), ref).toString();
        } catch (Exception ignored) {
            return ref;
        }
    }

    // -----------------------------------------------------------------------
    // 小工具
    // -----------------------------------------------------------------------

    private static String readLineString(LineReader reader) throws IOException {
        byte[] line = reader.readLine();
        if (line == null) {
            return null;
        }
        return stripLineEnding(new String(line, StandardCharsets.ISO_8859_1));
    }

    private static String stripLineEnding(String text) {
        int end = text.length();
        while (end > 0 && (text.charAt(end - 1) == '\n' || text.charAt(end - 1) == '\r')) {
            end--;
        }
        return text.substring(0, end);
    }

    private static byte[] stripLineEndingBytes(byte[] bytes) {
        int end = bytes.length;
        while (end > 0 && (bytes[end - 1] == '\n' || bytes[end - 1] == '\r')) {
            end--;
        }
        return Arrays.copyOf(bytes, end);
    }

    private static String quotedValue(Matcher m) {
        for (int i = 3; i <= 5 && i <= m.groupCount(); i++) {
            String value = m.group(i);
            if (value != null) {
                return value;
            }
        }
        return "";
    }

    private static String quoteOf(String raw) {
        if (raw != null && !raw.isEmpty() && (raw.charAt(0) == '"' || raw.charAt(0) == '\'')) {
            return String.valueOf(raw.charAt(0));
        }
        return "";
    }

    private static String stripFragment(String value) {
        if (value == null) {
            return "";
        }
        int idx = value.indexOf('#');
        return idx >= 0 ? value.substring(0, idx) : value;
    }

    private static String stripQueryFragment(String value) {
        String s = stripFragment(value);
        int q = s.indexOf('?');
        return q >= 0 ? s.substring(0, q) : s;
    }

    private static String stripAngles(String value) {
        String s = str(value).trim();
        if (s.startsWith("<") && s.endsWith(">")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static String str(String value) {
        return value == null ? "" : value;
    }

    private static String filenameFrom(String disposition) {
        if (disposition == null || disposition.isEmpty()) {
            return "";
        }
        Matcher m = Pattern.compile("(?i)filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?")
                .matcher(disposition);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "";
    }
}
