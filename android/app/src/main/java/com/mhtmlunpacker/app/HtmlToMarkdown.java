package com.mhtmlunpacker.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HtmlToMarkdown {

    private static final class Node {
        Map<String, String> attrs;
        final List<Node> children = new ArrayList();
        String content;
        String name;
        boolean text;

        private Node() {
        }

        static Node element(String str, Map<String, String> map) {
            Node node = new Node();
            node.text = false;
            node.name = str;
            if (map == null) {
                map = new LinkedHashMap<>();
            }
            node.attrs = map;
            return node;
        }

        static Node text(String str) {
            Node node = new Node();
            node.text = true;
            node.content = str;
            return node;
        }

        String attr(String str) {
            String str2 = this.attrs.get(str);
            return str2 == null ? "" : str2;
        }
    }

    private static final class Parser {
        private final String html;
        private final int len;
        private int pos = 0;
        private static final Set<String> VOID = new HashSet(Arrays.asList("area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr"));
        private static final Set<String> RAW = new HashSet(Arrays.asList("script", "style"));
        private static final Set<String> AUTO_CLOSE_P = new HashSet(Arrays.asList("p", "div", "section", "article", "header", "footer", "main", "nav", "aside", "blockquote", "ul", "ol", "h1", "h2", "h3", "h4", "h5", "h6", "pre", "table", "form"));

        Parser(String str) {
            this.html = str;
            this.len = str.length();
        }

        private void addText(List<Node> list, String str) {
            if (str.isEmpty()) {
                return;
            }
            list.get(list.size() - 1).children.add(Node.text(HtmlToMarkdown.decodeEntities(str)));
        }

        private static boolean isAttrNameChar(char c) {
            return Character.isLetterOrDigit(c) || c == ':' || c == '-' || c == '_' || c == '.';
        }

        private static boolean isNameChar(char c) {
            return Character.isLetterOrDigit(c) || c == ':' || c == '-' || c == '_';
        }

        private void parseEndTag(List<Node> list) {
            int i = this.pos + 2;
            while (i < this.len && Character.isWhitespace(this.html.charAt(i))) {
                i++;
            }
            int i2 = i;
            while (i2 < this.len && isNameChar(this.html.charAt(i2))) {
                i2++;
            }
            String lowerCase = this.html.substring(i, i2).toLowerCase(Locale.ROOT);
            int iIndexOf = this.html.indexOf(62, i2);
            this.pos = iIndexOf < 0 ? this.len : iIndexOf + 1;
            for (int size = list.size() - 1; size >= 1; size--) {
                if (lowerCase.equals(list.get(size).name)) {
                    while (list.size() > size) {
                        list.remove(list.size() - 1);
                    }
                    return;
                }
            }
        }

        private void parseStartTag(List<Node> list) {
            boolean z;
            String strDecodeEntities;
            String strSubstring;
            int i;
            int i2;
            int i3 = this.pos + 1;
            while (i3 < this.len && Character.isWhitespace(this.html.charAt(i3))) {
                i3++;
            }
            int i4 = i3;
            while (i4 < this.len && isNameChar(this.html.charAt(i4))) {
                i4++;
            }
            if (i4 == i3) {
                this.pos++;
                addText(list, "<");
                return;
            }
            String lowerCase = this.html.substring(i3, i4).toLowerCase(Locale.ROOT);
            LinkedHashMap linkedHashMap = new LinkedHashMap();
            while (true) {
                z = false;
                if (i4 >= this.len) {
                    break;
                }
                while (i4 < this.len && Character.isWhitespace(this.html.charAt(i4))) {
                    i4++;
                }
                if (i4 >= this.len) {
                    break;
                }
                char cCharAt = this.html.charAt(i4);
                if (cCharAt != '>') {
                    if (cCharAt == '/' && (i2 = i4 + 1) < this.len && this.html.charAt(i2) == '>') {
                        i4 += 2;
                        z = true;
                        break;
                    }
                    int i5 = i4;
                    while (i5 < this.len && isAttrNameChar(this.html.charAt(i5))) {
                        i5++;
                    }
                    if (i5 == i4) {
                        i4 = i5 + 1;
                    } else {
                        String lowerCase2 = this.html.substring(i4, i5).toLowerCase(Locale.ROOT);
                        while (i5 < this.len && Character.isWhitespace(this.html.charAt(i5))) {
                            i5++;
                        }
                        if (i5 >= this.len || this.html.charAt(i5) != '=') {
                            strDecodeEntities = "";
                        } else {
                            do {
                                i5++;
                                if (i5 >= this.len) {
                                    break;
                                }
                            } while (Character.isWhitespace(this.html.charAt(i5)));
                            if (i5 >= this.len || !(this.html.charAt(i5) == '\"' || this.html.charAt(i5) == '\'')) {
                                int i6 = i5;
                                while (i6 < this.len && !Character.isWhitespace(this.html.charAt(i6)) && this.html.charAt(i6) != '>') {
                                    i6++;
                                }
                                strSubstring = this.html.substring(i5, i6);
                                i = i6;
                            } else {
                                int i7 = i5 + 1;
                                char cCharAt2 = this.html.charAt(i5);
                                i = i7;
                                while (i < this.len && this.html.charAt(i) != cCharAt2) {
                                    i++;
                                }
                                strSubstring = this.html.substring(i7, i);
                                if (i < this.len) {
                                    i++;
                                }
                            }
                            int i8 = i;
                            strDecodeEntities = HtmlToMarkdown.decodeEntities(strSubstring);
                            i5 = i8;
                        }
                        linkedHashMap.put(lowerCase2, strDecodeEntities);
                        i4 = i5;
                    }
                } else {
                    i4++;
                    break;
                }
            }
            this.pos = i4;
            if (!VOID.contains(lowerCase) && !z) {
                while (list.size() > 1) {
                    String str = list.get(list.size() - 1).name;
                    Set<String> set = AUTO_CLOSE_P;
                    if (!set.contains(str) || !set.contains(lowerCase)) {
                        break;
                    } else {
                        list.remove(list.size() - 1);
                    }
                }
            }
            Node nodeElement = Node.element(lowerCase, linkedHashMap);
            list.get(list.size() - 1).children.add(nodeElement);
            if (!RAW.contains(lowerCase)) {
                if (VOID.contains(lowerCase) || z) {
                    return;
                }
                list.add(nodeElement);
                return;
            }
            int iIndexOf = this.html.toLowerCase(Locale.ROOT).indexOf("</" + lowerCase, this.pos);
            if (iIndexOf < 0) {
                this.pos = this.len;
                return;
            }
            nodeElement.children.add(Node.text(this.html.substring(this.pos, iIndexOf)));
            this.pos = iIndexOf;
            int iIndexOf2 = this.html.indexOf(62, iIndexOf);
            this.pos = iIndexOf2 < 0 ? this.len : iIndexOf2 + 1;
        }

        private boolean startsWith(String str) {
            return this.html.regionMatches(this.pos, str, 0, str.length());
        }

        private boolean startsWithIgnoreCase(String str) {
            return this.html.regionMatches(true, this.pos, str, 0, str.length());
        }

        List<Node> parse() {
            Node nodeElement = Node.element("#root", null);
            ArrayList arrayList = new ArrayList();
            arrayList.add(nodeElement);
            while (true) {
                int i = this.pos;
                if (i >= this.len) {
                    break;
                }
                int iIndexOf = this.html.indexOf(60, i);
                if (iIndexOf < 0) {
                    addText(arrayList, this.html.substring(this.pos));
                    this.pos = this.len;
                    break;
                }
                int i2 = this.pos;
                if (iIndexOf > i2) {
                    addText(arrayList, this.html.substring(i2, iIndexOf));
                }
                this.pos = iIndexOf;
                if (startsWith("<!--")) {
                    int iIndexOf2 = this.html.indexOf("-->", this.pos + 4);
                    this.pos = iIndexOf2 < 0 ? this.len : iIndexOf2 + 3;
                } else if (startsWithIgnoreCase("<!doctype")) {
                    int iIndexOf3 = this.html.indexOf(62, this.pos);
                    this.pos = iIndexOf3 < 0 ? this.len : iIndexOf3 + 1;
                } else if (startsWith("<![CDATA[")) {
                    int iIndexOf4 = this.html.indexOf("]]>", this.pos + 9);
                    if (iIndexOf4 >= 0) {
                        addText(arrayList, this.html.substring(this.pos + 9, iIndexOf4));
                        this.pos = iIndexOf4 + 3;
                    } else {
                        this.pos = this.len;
                    }
                } else if (startsWithIgnoreCase("</")) {
                    parseEndTag(arrayList);
                } else if (startsWith("<?")) {
                    int iIndexOf5 = this.html.indexOf(62, this.pos + 2);
                    this.pos = iIndexOf5 < 0 ? this.len : iIndexOf5 + 1;
                } else {
                    parseStartTag(arrayList);
                }
            }
            return nodeElement.children;
        }
    }

    private static final class Renderer {
        private static final Pattern WS = Pattern.compile("\\s+");
        private final String baseUrl;
        private final StringBuilder out = new StringBuilder();
        private boolean atBlockStart = true;

        Renderer(String str) {
            this.baseUrl = str == null ? "" : str;
        }

        private void block(String str) {
            blockRaw(str.trim());
        }

        private void blockRaw(String str) {
            if (str == null || str.isEmpty()) {
                return;
            }
            ensureBlockBreak();
            StringBuilder sb = this.out;
            sb.append(str);
            sb.append('\n');
            this.atBlockStart = false;
        }

        private String collectCode(Node node) {
            StringBuilder sb = new StringBuilder();
            collectCodeText(node, sb);
            return sb.toString().replaceAll("\\n{3,}", "\n\n").trim();
        }

        private void collectCodeText(Node node, StringBuilder sb) {
            if (node.text) {
                sb.append(node.content);
            } else {
                if ("br".equals(node.name)) {
                    sb.append('\n');
                    return;
                }
                Iterator<Node> it = node.children.iterator();
                while (it.hasNext()) {
                    collectCodeText(it.next(), sb);
                }
            }
        }

        private void collectRows(Node node, List<List<String>> list) {
            if (node.text) {
                return;
            }
            if (!"tr".equals(node.name)) {
                Iterator<Node> it = node.children.iterator();
                while (it.hasNext()) {
                    collectRows(it.next(), list);
                }
                return;
            }
            ArrayList arrayList = new ArrayList();
            for (Node node2 : node.children) {
                if (!node2.text && ("td".equals(node2.name) || "th".equals(node2.name))) {
                    arrayList.add(inline(node2.children).trim());
                }
            }
            if (arrayList.isEmpty()) {
                return;
            }
            list.add(arrayList);
        }

        private String detectLang(Node node) {
            for (Node node2 : node.children) {
                if (!node2.text && "code".equals(node2.name)) {
                    Matcher matcher = Pattern.compile("(?:^|\\s)language-([\\w+#-]+)").matcher(node2.attr("class"));
                    if (matcher.find()) {
                        return matcher.group(1);
                    }
                }
            }
            return "";
        }

        /* JADX WARN: Code duplicated, block: B:11:0x002f  */
        private void ensureBlockBreak() {
            if (this.out.length() == 0) {
                return;
            }
            StringBuilder sb = this.out;
            if (sb.charAt(sb.length() - 1) != '\n') {
                this.out.append("\n\n");
            } else if (this.out.length() >= 2) {
                StringBuilder sb2 = this.out;
                if (sb2.charAt(sb2.length() - 2) != '\n') {
                    this.out.append('\n');
                }
            } else {
                this.out.append('\n');
            }
            this.atBlockStart = true;
        }

        private String inline(List<Node> list) {
            StringBuilder sb = new StringBuilder();
            Iterator<Node> it = list.iterator();
            while (it.hasNext()) {
                sb.append(renderInline(it.next()));
            }
            return sb.toString();
        }

        private List<Node> listItemChildren(Node node, int i) {
            ArrayList arrayList = new ArrayList();
            for (Node node2 : node.children) {
                if (node2.text || (!"ul".equals(node2.name) && !"ol".equals(node2.name))) {
                    arrayList.add(node2);
                }
            }
            return arrayList;
        }

        private String plain(List<Node> list) {
            StringBuilder sb = new StringBuilder();
            Iterator<Node> it = list.iterator();
            while (it.hasNext()) {
                plainNode(it.next(), sb);
            }
            return sb.toString();
        }

        private void plainNode(Node node, StringBuilder sb) {
            if (node.text) {
                sb.append(node.content);
            } else {
                if ("br".equals(node.name)) {
                    sb.append('\n');
                    return;
                }
                Iterator<Node> it = node.children.iterator();
                while (it.hasNext()) {
                    plainNode(it.next(), sb);
                }
            }
        }

        private void render(Node node) {
            String strFindDecorativeImage;
            String strImageAlt;
            if (node.text) {
                renderText(node.content);
            }
            String str = node.name;
            if (str == null) {
                return;
            }
            switch (str) {
                case "template":
                case "script":
                case "head":
                case "style":
                case "noscript":
                    break;
                case "figure":
                case "footer":
                case "header":
                case "address":
                case "article":
                case "p":
                case "div":
                case "nav":
                case "main":
                case "aside":
                case "figcaption":
                case "section":
                    String strTrim = inline(node.children).trim();
                    if (strTrim.isEmpty() && (strFindDecorativeImage = HtmlToMarkdown.findDecorativeImage(node)) != null) {
                        strTrim = "![" + HtmlToMarkdown.imageAlt(node, strFindDecorativeImage) + "](" + HtmlToMarkdown.resolveUrl(this.baseUrl, strFindDecorativeImage) + ")";
                    }
                    if (!strTrim.isEmpty()) {
                        block(strTrim);
                        break;
                    }
                    break;
                case "source":
                    break;
                case "strike":
                case "s":
                case "del":
                    String strInline = inline(node.children);
                    if (!strInline.trim().isEmpty()) {
                        StringBuilder sb = this.out;
                        sb.append("~~");
                        sb.append(strInline.trim());
                        sb.append("~~");
                        break;
                    }
                    break;
                case "strong":
                case "b":
                    String strInline2 = inline(node.children);
                    if (!strInline2.trim().isEmpty()) {
                        StringBuilder sb2 = this.out;
                        sb2.append("**");
                        sb2.append(strInline2.trim());
                        sb2.append("**");
                        break;
                    }
                    break;
                case "picture":
                    String strPickPictureSrc = HtmlToMarkdown.pickPictureSrc(node);
                    if (!strPickPictureSrc.isEmpty()) {
                        String strResolveUrl = HtmlToMarkdown.resolveUrl(this.baseUrl, strPickPictureSrc);
                        Node nodeFindImg = HtmlToMarkdown.findImg(node);
                        strImageAlt = nodeFindImg != null ? HtmlToMarkdown.imageAlt(nodeFindImg, strPickPictureSrc) : HtmlToMarkdown.imageTag(strPickPictureSrc);
                        String strTrim2 = nodeFindImg != null ? nodeFindImg.attr("title").trim() : "";
                        StringBuilder sb3 = this.out;
                        sb3.append("![");
                        sb3.append(strImageAlt);
                        sb3.append("](");
                        sb3.append(strResolveUrl);
                        if (!strTrim2.isEmpty() && !strTrim2.equals(strImageAlt)) {
                            StringBuilder sb4 = this.out;
                            sb4.append(" \"");
                            sb4.append(strTrim2.replace("\"", "\\\""));
                            sb4.append('\"');
                        }
                        this.out.append(')');
                        break;
                    } else {
                        renderNodes(node.children);
                        break;
                    }
                case "a":
                    String strTrim3 = inline(node.children).trim();
                    String strTrim4 = node.attr("href").trim();
                    String strTrim5 = node.attr("title").trim();
                    if (strTrim3.isEmpty()) {
                        String strFindDecorativeImage2 = HtmlToMarkdown.findDecorativeImage(node);
                        if (strFindDecorativeImage2 != null) {
                            Node nodeFindDecorativeImgNode = HtmlToMarkdown.findDecorativeImgNode(node);
                            strImageAlt = nodeFindDecorativeImgNode != null ? HtmlToMarkdown.imageAlt(nodeFindDecorativeImgNode, strFindDecorativeImage2) : HtmlToMarkdown.imageTag(strFindDecorativeImage2);
                            StringBuilder sb5 = this.out;
                            sb5.append("![");
                            sb5.append(strImageAlt);
                            sb5.append("](");
                            sb5.append(HtmlToMarkdown.resolveUrl(this.baseUrl, strFindDecorativeImage2));
                            sb5.append(')');
                        } else {
                            strTrim3 = strTrim4;
                        }
                        break;
                    }
                    if (!strTrim4.isEmpty() && !strTrim4.startsWith("#")) {
                        String strResolveUrl2 = HtmlToMarkdown.resolveUrl(this.baseUrl, strTrim4);
                        StringBuilder sb6 = this.out;
                        sb6.append('[');
                        sb6.append(strTrim3);
                        sb6.append("](");
                        sb6.append(strResolveUrl2);
                        if (!strTrim5.isEmpty()) {
                            StringBuilder sb7 = this.out;
                            sb7.append(" \"");
                            sb7.append(strTrim5.replace("\"", "\\\""));
                            sb7.append('\"');
                        }
                        this.out.append(')');
                        break;
                    } else {
                        this.out.append(strTrim3);
                        break;
                    }
                case "i":
                case "em":
                    String strInline3 = inline(node.children);
                    if (!strInline3.trim().isEmpty()) {
                        StringBuilder sb8 = this.out;
                        sb8.append('*');
                        sb8.append(strInline3.trim());
                        sb8.append('*');
                        break;
                    }
                    break;
                case "q":
                case "u":
                case "sub":
                case "sup":
                case "abbr":
                case "cite":
                case "mark":
                case "span":
                case "label":
                case "small":
                    this.out.append(inline(node.children));
                    break;
                case "br":
                    this.out.append("  \n");
                    break;
                case "dd":
                case "dl":
                case "dt":
                    String strTrim6 = inline(node.children).trim();
                    if (!strTrim6.isEmpty()) {
                        block(strTrim6);
                        break;
                    }
                    break;
                case "h1":
                case "h2":
                case "h3":
                case "h4":
                case "h5":
                case "h6":
                    block(repeat('#', str.charAt(1) - '0') + " " + inline(node.children).trim());
                    break;
                case "hr":
                    block("---");
                    break;
                case "li":
                    break;
                case "ol":
                case "ul":
                    renderList(node, 0);
                    break;
                case "img":
                    String strPickImageSrc = HtmlToMarkdown.pickImageSrc(node);
                    if (!strPickImageSrc.isEmpty()) {
                        String strResolveUrl3 = HtmlToMarkdown.resolveUrl(this.baseUrl, strPickImageSrc);
                        String strImageAlt2 = HtmlToMarkdown.imageAlt(node, strPickImageSrc);
                        String strTrim7 = node.attr("title").trim();
                        StringBuilder sb9 = this.out;
                        sb9.append("![");
                        sb9.append(strImageAlt2);
                        sb9.append("](");
                        sb9.append(strResolveUrl3);
                        if (!strTrim7.isEmpty() && !strTrim7.equals(strImageAlt2)) {
                            StringBuilder sb10 = this.out;
                            sb10.append(" \"");
                            sb10.append(strTrim7.replace("\"", "\\\""));
                            sb10.append('\"');
                        }
                        this.out.append(')');
                        break;
                    }
                    break;
                case "pre":
                    block("```" + detectLang(node) + "\n" + collectCode(node) + "\n```");
                    break;
                case "body":
                case "html":
                case "#root":
                    renderNodes(node.children);
                    break;
                case "code":
                    String strPlain = plain(node.children);
                    StringBuilder sb11 = this.out;
                    sb11.append('`');
                    sb11.append(strPlain.replace("`", "\\`"));
                    sb11.append('`');
                    break;
                case "input":
                    break;
                case "table":
                    renderTable(node);
                    break;
                case "blockquote":
                    String strTrim8 = inline(node.children).trim();
                    if (!strTrim8.isEmpty()) {
                        StringBuilder sb12 = new StringBuilder();
                        for (String str2 : strTrim8.split("\n")) {
                            sb12.append("> ");
                            sb12.append(str2);
                            sb12.append('\n');
                        }
                        block(sb12.toString().trim());
                        break;
                    }
                    break;
                default:
                    renderNodes(node.children);
                    break;
            }
        }

        private String renderInline(Node node) {
            if (node.text) {
                return (node.content == null || node.content.isEmpty()) ? "" : HtmlToMarkdown.escape(WS.matcher(node.content).replaceAll(" "));
            }
            String str = node.name;
            if (str == null) {
                return "";
            }
            switch (str) {
                case "script":
                case "head":
                case "style":
                    return "";
                case "strike":
                case "s":
                case "del":
                    String strTrim = inline(node.children).trim();
                    if (strTrim.isEmpty()) {
                        return "";
                    }
                    return "~~" + strTrim + "~~";
                case "strong":
                case "b":
                    String strTrim2 = inline(node.children).trim();
                    if (strTrim2.isEmpty()) {
                        return "";
                    }
                    return "**" + strTrim2 + "**";
                case "picture":
                    String strPickPictureSrc = HtmlToMarkdown.pickPictureSrc(node);
                    if (strPickPictureSrc.isEmpty()) {
                        return inline(node.children);
                    }
                    String strResolveUrl = HtmlToMarkdown.resolveUrl(this.baseUrl, strPickPictureSrc);
                    Node nodeFindImg = HtmlToMarkdown.findImg(node);
                    return "![" + (nodeFindImg != null ? HtmlToMarkdown.imageAlt(nodeFindImg, strPickPictureSrc) : HtmlToMarkdown.imageTag(strPickPictureSrc)) + "](" + strResolveUrl + ")";
                case "a":
                    String strTrim3 = inline(node.children).trim();
                    String strTrim4 = node.attr("href").trim();
                    String strTrim5 = node.attr("title").trim();
                    if (strTrim3.isEmpty()) {
                        String strFindDecorativeImage = HtmlToMarkdown.findDecorativeImage(node);
                        if (strFindDecorativeImage != null) {
                            Node nodeFindDecorativeImgNode = HtmlToMarkdown.findDecorativeImgNode(node);
                            return "![" + (nodeFindDecorativeImgNode != null ? HtmlToMarkdown.imageAlt(nodeFindDecorativeImgNode, strFindDecorativeImage) : HtmlToMarkdown.imageTag(strFindDecorativeImage)) + "](" + HtmlToMarkdown.resolveUrl(this.baseUrl, strFindDecorativeImage) + ")";
                        }
                        strTrim3 = strTrim4;
                    }
                    if (strTrim4.isEmpty() || strTrim4.startsWith("#")) {
                        return strTrim3;
                    }
                    String str2 = "[" + strTrim3 + "](" + HtmlToMarkdown.resolveUrl(this.baseUrl, strTrim4);
                    if (!strTrim5.isEmpty()) {
                        str2 = str2 + " \"" + strTrim5.replace("\"", "\\\"") + "\"";
                    }
                    return str2 + ")";
                case "i":
                case "em":
                    String strTrim6 = inline(node.children).trim();
                    if (strTrim6.isEmpty()) {
                        return "";
                    }
                    return "*" + strTrim6 + "*";
                case "p":
                case "div":
                    return inline(node.children) + " ";
                case "br":
                    return "  \n";
                case "img":
                    String strPickImageSrc = HtmlToMarkdown.pickImageSrc(node);
                    if (strPickImageSrc.isEmpty()) {
                        return "";
                    }
                    String strResolveUrl2 = HtmlToMarkdown.resolveUrl(this.baseUrl, strPickImageSrc);
                    String strImageAlt = HtmlToMarkdown.imageAlt(node, strPickImageSrc);
                    String strTrim7 = node.attr("title").trim();
                    String str3 = "![" + strImageAlt + "](" + strResolveUrl2;
                    if (!strTrim7.isEmpty() && !strTrim7.equals(strImageAlt)) {
                        str3 = str3 + " \"" + strTrim7.replace("\"", "\\\"") + "\"";
                    }
                    return str3 + ")";
                case "code":
                    return "`" + plain(node.children).replace("`", "\\`") + "`";
                default:
                    return inline(node.children);
            }
        }

        private void renderList(Node node, int i) {
            int i2;
            int i3;
            String string;
            boolean zEquals = "ol".equals(node.name);
            String strTrim = node.attr("start").trim();
            boolean z = true;
            if (strTrim.isEmpty()) {
                i2 = 1;
            } else {
                try {
                    i2 = Integer.parseInt(strTrim);
                } catch (NumberFormatException unused) {
                    i2 = 1;
                }
            }
            ensureBlockBreak();
            for (Node node2 : node.children) {
                if (!node2.text && "li".equals(node2.name)) {
                    String strRepeat = repeat(' ', i * 2);
                    if (zEquals) {
                        StringBuilder sb = new StringBuilder();
                        i3 = i2 + 1;
                        sb.append(i2);
                        sb.append(". ");
                        string = sb.toString();
                    } else {
                        i3 = i2;
                        string = "- ";
                    }
                    String strTrim2 = inline(listItemChildren(node2, i)).trim();
                    if (z) {
                        StringBuilder sb2 = this.out;
                        sb2.append(strRepeat + string + strTrim2);
                        sb2.append('\n');
                        z = false;
                    } else {
                        StringBuilder sb3 = this.out;
                        sb3.append(strRepeat + string + strTrim2);
                        sb3.append('\n');
                    }
                    this.atBlockStart = false;
                    for (Node node3 : node2.children) {
                        if (!node3.text && ("ul".equals(node3.name) || "ol".equals(node3.name))) {
                            renderList(node3, i + 1);
                        }
                    }
                    i2 = i3;
                }
            }
        }

        private void renderTable(Node node) {
            ArrayList arrayList = new ArrayList();
            collectRows(node, arrayList);
            if (arrayList.isEmpty()) {
                return;
            }
            Iterator<List<String>> it = arrayList.iterator();
            boolean z = false;
            int iMax = 0;
            while (it.hasNext()) {
                iMax = Math.max(iMax, it.next().size());
            }
            if (iMax == 0) {
                return;
            }
            ensureBlockBreak();
            StringBuilder sb = new StringBuilder("|");
            int i = 0;
            while (true) {
                String str = "";
                if (i >= iMax) {
                    break;
                }
                if (i < ((List<String>) arrayList.get(0)).size()) {
                    str = ((List<String>) arrayList.get(0)).get(i);
                }
                sb.append(' ');
                sb.append(str.replace("|", "\\|").replace("\n", " "));
                sb.append(" |");
                i++;
            }
            StringBuilder sb2 = this.out;
            sb2.append((CharSequence) sb);
            sb2.append('\n');
            StringBuilder sb3 = new StringBuilder("|");
            for (int i2 = 0; i2 < iMax; i2++) {
                sb3.append(" --- |");
            }
            StringBuilder sb4 = this.out;
            sb4.append((CharSequence) sb3);
            sb4.append('\n');
            int i3 = 1;
            while (i3 < arrayList.size()) {
                StringBuilder sb5 = new StringBuilder("|");
                List<String> list = (List<String>) arrayList.get(i3);
                int i4 = 0;
                while (i4 < iMax) {
                    String str2 = i4 < list.size() ? list.get(i4) : "";
                    sb5.append(' ');
                    sb5.append(str2.replace("|", "\\|").replace("\n", " "));
                    sb5.append(" |");
                    i4++;
                }
                StringBuilder sb6 = this.out;
                sb6.append((CharSequence) sb5);
                sb6.append('\n');
                i3++;
                z = false;
            }
            this.atBlockStart = z;
        }

        private void renderText(String str) {
            if (str == null || str.isEmpty()) {
                return;
            }
            String strReplaceAll = WS.matcher(str).replaceAll(" ");
            if (strReplaceAll.isEmpty()) {
                return;
            }
            this.out.append(HtmlToMarkdown.escape(strReplaceAll));
            this.atBlockStart = false;
        }

        private static String repeat(char c, int i) {
            StringBuilder sb = new StringBuilder();
            for (int i2 = 0; i2 < i; i2++) {
                sb.append(c);
            }
            return sb.toString();
        }

        String finish() {
            return this.out.toString().replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();
        }

        void renderNodes(List<Node> list) {
            Iterator<Node> it = list.iterator();
            while (it.hasNext()) {
                render(it.next());
            }
        }
    }

    private HtmlToMarkdown() {
    }

    public static String convert(String str) {
        return convert(str, (String) null);
    }

    public static String convert(String str, String str2) {
        if (str == null) {
            return "";
        }
        List<Node> list = new Parser(str).parse();
        if (str2 == null) {
            str2 = "";
        }
        Renderer renderer = new Renderer(str2);
        renderer.renderNodes(list);
        return renderer.finish();
    }

    public static String convert(byte[] bArr, String str) {
        return convert(decode(bArr, str), (String) null);
    }

    public static String convert(byte[] bArr, String str, String str2) {
        return convert(decode(bArr, str), str2);
    }

    private static String decode(byte[] bArr, String str) {
        if (str == null || str.isEmpty()) {
            str = detectCharset(bArr);
        }
        try {
            return new String(bArr, Charset.forName(str));
        } catch (Exception unused) {
            Iterator it = Arrays.asList("UTF-8", "GB18030", "ISO-8859-1").iterator();
            while (it.hasNext()) {
                try {
                    return new String(bArr, Charset.forName((String) it.next()));
                } catch (Exception unused2) {
                }
            }
            return new String(bArr, StandardCharsets.UTF_8);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String decodeEntities(String str) {
        if (str == null || str.indexOf(38) < 0) {
            return str;
        }
        StringBuilder sb = new StringBuilder(str.length());
        int i = 0;
        while (i < str.length()) {
            char cCharAt = str.charAt(i);
            if (cCharAt != '&') {
                sb.append(cCharAt);
                i++;
            } else {
                int i2 = i + 1;
                int iIndexOf = str.indexOf(59, i2);
                if (iIndexOf < 0 || iIndexOf - i > 12) {
                    sb.append(cCharAt);
                    i = i2;
                } else {
                    String strEntity = entity(str.substring(i2, iIndexOf));
                    if (strEntity != null) {
                        sb.append(strEntity);
                        i = iIndexOf + 1;
                    } else {
                        sb.append(cCharAt);
                        i = i2;
                    }
                }
            }
        }
        return sb.toString();
    }

    private static String detectCharset(byte[] bArr) {
        Matcher matcher = Pattern.compile("(?i)<meta[^>]+charset=[^A-Za-z0-9]*([A-Za-z0-9_-]+)").matcher(new String(bArr, 0, Math.min(bArr.length, 4096), StandardCharsets.ISO_8859_1));
        return matcher.find() ? matcher.group(1) : "UTF-8";
    }

    private static String entity(String str) {
        str.hashCode();
        switch (str) {
            case "divide":
                return "÷";
            case "hellip":
                return "…";
            case "middot":
                return "·";
            case "plusmn":
                return "±";
            case "gt":
                return ">";
            case "lt":
                return "<";
            case "amp":
                return "&";
            case "deg":
                return "°";
            case "reg":
                return "®";
            case "yen":
                return "¥";
            case "apos":
                return "'";
            case "bull":
                return "•";
            case "cent":
                return "¢";
            case "copy":
                return "©";
            case "euro":
                return "€";
            case "nbsp":
                return " ";
            case "para":
                return "¶";
            case "quot":
                return "\"";
            case "sect":
                return "§";
            case "laquo":
                return "«";
            case "ldquo":
                return "“";
            case "lsquo":
                return "‘";
            case "mdash":
                return "—";
            case "nbsp;":
                return " ";
            case "ndash":
                return "–";
            case "pound":
                return "£";
            case "raquo":
                return "»";
            case "rdquo":
                return "”";
            case "rsquo":
                return "’";
            case "times":
                return "×";
            case "trade":
                return "™";
            default:
                if (str.startsWith("#x") || str.startsWith("#X")) {
                    try {
                        return String.valueOf((char) Integer.parseInt(str.substring(2), 16));
                    } catch (Exception unused) {
                        return null;
                    }
                }
                if (str.startsWith("#")) {
                    try {
                        return String.valueOf((char) Integer.parseInt(str.substring(1)));
                    } catch (Exception unused2) {
                    }
                }
                return null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:17:0x0032  */
    public static String escape(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        StringBuilder sb = new StringBuilder(str.length() + 8);
        for (int i = 0; i < str.length(); i++) {
            char cCharAt = str.charAt(i);
            if (cCharAt != '*' && cCharAt != '_' && cCharAt != '`') {
                switch (cCharAt) {
                    case '[':
                    case '\\':
                    case ']':
                        sb.append('\\');
                        sb.append(cCharAt);
                        break;
                    default:
                        sb.append(cCharAt);
                        break;
                }
            } else {
                sb.append('\\');
                sb.append(cCharAt);
            }
        }
        return sb.toString();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String findDecorativeImage(Node node) {
        if (node.text) {
            return null;
        }
        String[] strArr = {"data-thumbnail", "data-background-image", "data-lazy-src", "data-echo", "data-original", "data-src", "data-image", "data-bg", "data-background", "data-actualsrc"};
        for (int i = 0; i < 10; i++) {
            String strTrim = node.attr(strArr[i]).trim();
            if (!strTrim.isEmpty() && !strTrim.startsWith("#") && !strTrim.toLowerCase(Locale.ROOT).startsWith("javascript:") && !strTrim.contains(" ") && !isPlaceholderImage(strTrim)) {
                return strTrim;
            }
        }
        Iterator<Node> it = node.children.iterator();
        while (it.hasNext()) {
            String strFindDecorativeImage = findDecorativeImage(it.next());
            if (strFindDecorativeImage != null) {
                return strFindDecorativeImage;
            }
        }
        String lowerCase = node.attr("role").trim().toLowerCase(Locale.ROOT);
        String lowerCase2 = node.attr("class").trim().toLowerCase(Locale.ROOT);
        if ("img".equals(lowerCase) || lowerCase2.contains("gallery") || lowerCase2.contains("thumb") || lowerCase2.contains("image") || lowerCase2.contains("lazyload")) {
            String strTrim2 = node.attr("href").trim();
            if (isImageUrl(strTrim2) && !isPlaceholderImage(strTrim2)) {
                return strTrim2;
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Node findDecorativeImgNode(Node node) {
        if (node.text) {
            return null;
        }
        String[] strArr = {"data-thumbnail", "data-background-image", "data-lazy-src", "data-echo", "data-original", "data-src", "data-image", "data-bg", "data-background", "data-actualsrc"};
        for (int i = 0; i < 10; i++) {
            String strTrim = node.attr(strArr[i]).trim();
            if (!strTrim.isEmpty() && !strTrim.startsWith("#") && !strTrim.contains(" ")) {
                return node;
            }
        }
        if ("img".equals(node.name)) {
            return node;
        }
        Iterator<Node> it = node.children.iterator();
        while (it.hasNext()) {
            Node nodeFindDecorativeImgNode = findDecorativeImgNode(it.next());
            if (nodeFindDecorativeImgNode != null) {
                return nodeFindDecorativeImgNode;
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static Node findImg(Node node) {
        if (node.text) {
            return null;
        }
        if ("img".equals(node.name)) {
            return node;
        }
        Iterator<Node> it = node.children.iterator();
        while (it.hasNext()) {
            Node nodeFindImg = findImg(it.next());
            if (nodeFindImg != null) {
                return nodeFindImg;
            }
        }
        return null;
    }

    /**
     * Markdown 图片语法 ![标签](地址) 中的固定标签，按资源类型区分。
     * GIF 动图写 ![gif image](...)，其余图片（png / webp / jpg / svg / bmp / avif / ico…）写 ![img](...)。
     * 不使用 alt / title / aria-label 或图片文件名（去掉扩展名的那一段）填充方括号，
     * 避免同一份 md 里出现 ![图片名] 这类不一致的声明。
     */
    public static String imageAlt(Node node, String str) {
        return imageTag(str);
    }

    /** 找不到 img 节点时的兜底标签，同样按资源地址判类型。 */
    private static String imageTag(String str) {
        return isGif(str) ? "gif image" : "img";
    }

    /** GIF 判定：扩展名、data:image/gif 内联图、CDN 后缀、格式参数或路径中的 image/gif。 */
    private static boolean isGif(String str) {
        if (str == null) {
            return false;
        }
        String lower = str.toLowerCase(Locale.ROOT).replace("%2f", "/").replace("%2e", ".");
        if (lower.startsWith("data:image/gif;") || lower.startsWith("data:image/gif,")) {
            return true;
        }
        int q = lower.indexOf('?');
        String path = q >= 0 ? lower.substring(0, q) : lower;
        String query = q >= 0 ? lower.substring(q + 1) : "";
        // 文件名本身可能含 #（如「妹妹日记#3/bQDIU.gif」），不能一概按 # 截断；
        // 仅当 # 出现在 .gif 之后时才视为 URL 片段。
        int h = path.indexOf('#');
        int gifInPath = path.indexOf(".gif");
        if (h >= 0 && (gifInPath < 0 || h > gifInPath)) {
            path = path.substring(0, h);
        }
        if (path.contains("image/gif") || path.endsWith(".gif")) {
            return true;
        }
        int idx = path.indexOf(".gif");
        while (idx >= 0) {
            int end = idx + 4;
            if (end == path.length() || !Character.isLetterOrDigit(path.charAt(end))) {
                return true;
            }
            idx = path.indexOf(".gif", end);
        }
        for (String token : query.split("&")) {
            if (token.equals("format=gif") || token.equals("fm=gif") || token.equals("type=gif")
                    || token.equals("mime=gif") || token.equals("ext=gif") || token.equals("output=gif")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isImageUrl(String str) {
        if (str == null) {
            return false;
        }
        String lowerCase = str.toLowerCase(Locale.ROOT);
        int iIndexOf = lowerCase.indexOf(63);
        if (iIndexOf >= 0) {
            lowerCase = lowerCase.substring(0, iIndexOf);
        }
        int iIndexOf2 = lowerCase.indexOf(35);
        if (iIndexOf2 >= 0) {
            lowerCase = lowerCase.substring(0, iIndexOf2);
        }
        return lowerCase.endsWith(".webp") || lowerCase.endsWith(".png") || lowerCase.endsWith(".jpg") || lowerCase.endsWith(".jpeg") || lowerCase.endsWith(".gif") || lowerCase.endsWith(".bmp") || lowerCase.endsWith(".svg") || lowerCase.endsWith(".avif") || lowerCase.endsWith(".ico");
    }

    private static boolean isPlaceholderImage(String str) {
        if (str == null) {
            return true;
        }
        String lowerCase = str.toLowerCase(Locale.ROOT);
        if (lowerCase.contains("blank.") || lowerCase.contains("placeholder") || lowerCase.contains("loading") || lowerCase.contains("spacer") || lowerCase.contains("1x1") || lowerCase.contains("transparent")) {
            return true;
        }
        return lowerCase.startsWith("data:image/gif;base64,r0lgodlhaqabaaaa");
    }

    private static boolean isWebp(String str) {
        if (str == null) {
            return false;
        }
        String lowerCase = str.toLowerCase(Locale.ROOT);
        int iIndexOf = lowerCase.indexOf(63);
        if (iIndexOf >= 0) {
            lowerCase = lowerCase.substring(0, iIndexOf);
        }
        return lowerCase.endsWith(".webp");
    }

    private static String pickFromSrcset(String str) {
        String str2 = "";
        if (str != null && !str.trim().isEmpty()) {
            boolean z = false;
            int i = -1;
            for (String str3 : str.split(",")) {
                String[] strArrSplit = str3.trim().split("\\s+");
                if (strArrSplit.length != 0 && !strArrSplit[0].isEmpty()) {
                    String str4 = strArrSplit[0];
                    boolean zIsWebp = isWebp(str4);
                    int i2 = -1;
                    for (int i3 = 1; i3 < strArrSplit.length; i3++) {
                        String str5 = strArrSplit[i3];
                        if (str5.endsWith("w")) {
                            try {
                                i2 = Integer.parseInt(str5.substring(0, str5.length() - 1));
                            } catch (NumberFormatException unused) {
                            }
                        }
                    }
                    if (str2.isEmpty() || ((zIsWebp && !z) || (zIsWebp == z && i2 > i))) {
                        str2 = str4;
                        z = zIsWebp;
                        i = i2;
                    }
                }
            }
        }
        return str2;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String pickImageSrc(Node node) {
        String strTrim = node.attr("src").trim();
        if (strTrim.isEmpty() || isPlaceholderImage(strTrim)) {
            String[] strArr = {"data-src", "data-original", "data-lazy-src", "data-echo", "data-url", "data-actualsrc", "data-img", "data-source", "data-href", "data-image", "data-thumbnail", "data-background-image", "data-bg", "data-background"};
            for (int i = 0; i < 14; i++) {
                String strTrim2 = node.attr(strArr[i]).trim();
                if (!strTrim2.isEmpty() && !isPlaceholderImage(strTrim2)) {
                    strTrim = strTrim2;
                    break;
                }
            }
        }
        String strTrim3 = node.attr("srcset").trim();
        if (strTrim3.isEmpty()) {
            strTrim3 = node.attr("data-srcset").trim();
        }
        String strPickFromSrcset = pickFromSrcset(strTrim3);
        if (strPickFromSrcset.isEmpty()) {
            return strTrim;
        }
        return (strTrim.isEmpty() || isPlaceholderImage(strTrim) || (isWebp(strPickFromSrcset) && !isWebp(strTrim))) ? strPickFromSrcset : strTrim;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String pickPictureSrc(Node node) {
        String str = "";
        String str2 = "";
        for (Node node2 : node.children) {
            if (!node2.text) {
                if ("source".equals(node2.name)) {
                    String strPickFromSrcset = pickFromSrcset(node2.attr("srcset"));
                    if (strPickFromSrcset.isEmpty()) {
                        strPickFromSrcset = node2.attr("src").trim();
                    }
                    if (isWebp(strPickFromSrcset)) {
                        if (str.isEmpty()) {
                            str = strPickFromSrcset;
                        }
                    } else if (str2.isEmpty() && !strPickFromSrcset.isEmpty()) {
                        str2 = strPickFromSrcset;
                    }
                } else if ("img".equals(node2.name)) {
                    String strPickImageSrc = pickImageSrc(node2);
                    if (str2.isEmpty() && !strPickImageSrc.isEmpty()) {
                        str2 = strPickImageSrc;
                    }
                }
            }
        }
        return !str.isEmpty() ? str : str2;
    }

    public static byte[] readAll(InputStream inputStream) throws IOException {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        byte[] bArr = new byte[16384];
        while (true) {
            int i = inputStream.read(bArr);
            if (i == -1) {
                return byteArrayOutputStream.toByteArray();
            }
            byteArrayOutputStream.write(bArr, 0, i);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String resolveUrl(String str, String str2) {
        if (str2 != null && !str2.isEmpty()) {
            String lowerCase = str2.toLowerCase(Locale.ROOT);
            if (!lowerCase.startsWith("data:") && !lowerCase.startsWith("cid:") && !lowerCase.startsWith("mailto:") && !lowerCase.startsWith("tel:") && !lowerCase.startsWith("javascript:") && !lowerCase.startsWith("http://") && !lowerCase.startsWith("https://") && !str2.startsWith("//") && str != null && !str.isEmpty()) {
                try {
                    return new URL(new URL(str), str2).toString();
                } catch (Exception unused) {
                }
            }
        }
        return str2;
    }
}
