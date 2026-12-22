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
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MhtmlUnpacker {
    private static final Pattern BOUNDARY_PARAM = Pattern.compile("(?i)boundary\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s]+))");
    private static final Pattern CHARSET_PARAM = Pattern.compile("(?i)charset\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s]+))");
    private static final Pattern START_PARAM = Pattern.compile("(?i)start\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s]+))");
    private static final Pattern BASE_TAG = Pattern.compile("(?i)<base\\b[^>]*>");
    private static final Pattern CSS_URL = Pattern.compile("(?i)url\\(\\s*(['\"]?)([^)]*?)\\1\\s*\\)");
    private static final Pattern CSS_IMPORT = Pattern.compile("(?i)@import\\s+(['\"])(.*?)\\1");
    private static final Pattern ABS_URL_PATH = Pattern.compile("(?i)^https?://[^/]+(/[^#?]*)");
    private static final String[] ATTRS = {"src", "href", "action", "poster", "background", "cite", "data", "longdesc", "classid", "codebase", "archive", "manifest", "xlink:href", "data-src", "data-original", "data-url", "data-href", "data-background", "data-poster", "data-thumbnail", "data-background-image", "data-image", "data-bg", "data-lazy-src", "data-echo", "data-actualsrc", "data-source", "data-src-large", "data-full", "data-original-src", "data-hires"};

    private static class BodyResult {
        final boolean finalBoundary;

        BodyResult(boolean z) {
            this.finalBoundary = z;
        }
    }

    public static class HtmlExtract {
        public byte[] bytes;
        public String charset;
    }

    private static class LineReader {
        private final InputStream in;
        private final byte[] buffer = new byte[16384];
        private int pos = 0;
        private int len = 0;

        LineReader(InputStream inputStream) {
            this.in = inputStream;
        }

        private int read() throws IOException {
            if (this.pos >= this.len) {
                int i = this.in.read(this.buffer);
                this.len = i;
                this.pos = 0;
                if (i <= 0) {
                    return -1;
                }
            }
            byte[] bArr = this.buffer;
            int i2 = this.pos;
            this.pos = i2 + 1;
            return bArr[i2] & 255;
        }

        byte[] readLine() throws IOException {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(256);
            boolean z = false;
            while (true) {
                int i = read();
                if (i == -1) {
                    break;
                }
                byteArrayOutputStream.write(i);
                if (i == 10) {
                    z = true;
                    break;
                }
                z = true;
            }
            if (z) {
                return byteArrayOutputStream.toByteArray();
            }
            return null;
        }
    }

    private static class Mime {
        List<PartInfo> parts;
        Map<String, String> topHeaders;

        private Mime() {
            this.topHeaders = new HashMap();
            this.parts = new ArrayList();
        }
    }

    public static class PartInfo {
        File file;
        Map<String, String> headers = new HashMap();
        final List<String> keys = new ArrayList();
        String rawPath;
        String url;
    }

    public static class Result {
        public String error;
        public String folder;
        public boolean ok;
        public String original;
        public int resources;
    }

    public static class UnpackResult {
        public final Result info = new Result();
        public File rootDir;
    }

    private MhtmlUnpacker() {
    }

    private static void addKey(Map<String, String> map, String str, String str2) {
        if (str == null || str.isEmpty()) {
            return;
        }
        map.putIfAbsent(str, str2);
    }

    private static String basename(String str) {
        int iLastIndexOf = str.lastIndexOf(47);
        return iLastIndexOf >= 0 ? str.substring(iLastIndexOf + 1) : str;
    }

    private static Map<String, String> buildMapping(List<PartInfo> list) {
        int i;
        LinkedHashMap linkedHashMap = new LinkedHashMap();
        HashMap map = new HashMap();
        ArrayList arrayList = new ArrayList();
        Iterator<PartInfo> it = list.iterator();
        while (true) {
            if (!it.hasNext()) {
                break;
            }
            PartInfo next = it.next();
            HashSet<String> hashSet = new HashSet();
            Iterator<String> it2 = next.keys.iterator();
            while (it2.hasNext()) {
                String strStripFragment = stripFragment(str(it2.next()).trim());
                if (!strStripFragment.isEmpty()) {
                    addKey(linkedHashMap, strStripFragment, next.url);
                    addKey(linkedHashMap, percentDecode(strStripFragment), next.url);
                    String strExtractPath = extractPath(strStripFragment);
                    if (!strExtractPath.isEmpty()) {
                        addKey(linkedHashMap, strExtractPath, next.url);
                        addKey(linkedHashMap, strExtractPath.startsWith("/") ? strExtractPath.substring(1) : strExtractPath, next.url);
                        String strPercentDecode = percentDecode(strExtractPath);
                        addKey(linkedHashMap, strPercentDecode, next.url);
                        addKey(linkedHashMap, strPercentDecode.startsWith("/") ? strPercentDecode.substring(1) : strPercentDecode, next.url);
                        hashSet.add(basename(strPercentDecode));
                    }
                    if (strStripFragment.toLowerCase(Locale.ROOT).startsWith("cid:")) {
                        String strTrim = strStripFragment.substring(4).trim();
                        addKey(linkedHashMap, strTrim, next.url);
                        addKey(linkedHashMap, stripAngles(strTrim), next.url);
                    } else if (strStripFragment.startsWith("<") && strStripFragment.endsWith(">")) {
                        String strStripAngles = stripAngles(strStripFragment);
                        addKey(linkedHashMap, strStripAngles, next.url);
                        addKey(linkedHashMap, "cid:" + strStripAngles, next.url);
                    }
                    hashSet.add(basename(percentDecode(strStripFragment)));
                }
            }
            arrayList.add(hashSet);
            for (String str : hashSet) {
                if (!str.isEmpty()) {
                    map.put(str, Integer.valueOf(((Integer) map.getOrDefault(str, 0)).intValue() + 1));
                }
            }
        }
        for (i = 0; i < list.size(); i++) {
            PartInfo partInfo = list.get(i);
            for (String str2 : (Set<String>) arrayList.get(i)) {
                if (!str2.isEmpty() && ((Integer) map.get(str2)).intValue() == 1) {
                    linkedHashMap.putIfAbsent(str2, partInfo.url);
                }
            }
        }
        return linkedHashMap;
    }

    private static boolean canDecodeStrictly(byte[] bArr, String str) {
        try {
            Charset.forName(str).newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bArr));
            return true;
        } catch (Throwable unused) {
            return false;
        }
    }

    private static Charset charsetFor(String str) {
        if (str != null && !str.isEmpty()) {
            try {
                return Charset.forName(normalizeCharset(str));
            } catch (Exception unused) {
            }
        }
        return StandardCharsets.UTF_8;
    }

    private static String charsetFrom(String str) {
        Matcher matcher = CHARSET_PARAM.matcher(str);
        if (matcher.find()) {
            return normalizeCharset(matcher.group(matcher.group(1) == null ? 2 : 1));
        }
        return null;
    }

    private static void copyFile(File file, File file2) throws IOException {
        File parentFile = file2.getParentFile();
        if (parentFile != null && !parentFile.exists() && !parentFile.mkdirs()) {
            throw new IOException("无法创建目录");
        }
        try (FileInputStream in = new FileInputStream(file);
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(file2))) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
    }

    private static byte[] decodeQuotedPrintable(byte[] bArr) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < bArr.length; i++) {
            int b = bArr[i] & 0xff;
            if (b == '=') {
                if (i + 2 < bArr.length && bArr[i + 1] == '\r' && bArr[i + 2] == '\n') {
                    i += 2;
                    continue;
                }
                if (i + 1 < bArr.length && bArr[i + 1] == '\n') {
                    i += 1;
                    continue;
                }
                if (i + 2 < bArr.length) {
                    int h = hex(bArr[i + 1]);
                    int l = hex(bArr[i + 2]);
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

    private static String decodeText(byte[] bArr, String str) {
        if (str != null && !str.isEmpty()) {
            try {
                return new String(bArr, Charset.forName(normalizeCharset(str)));
            } catch (Exception unused) {
            }
        }
        Iterator it = Arrays.asList("UTF-8", "Windows-31J", "GB18030", "ISO-8859-1").iterator();
        while (it.hasNext()) {
            try {
                return new String(bArr, Charset.forName((String) it.next()));
            } catch (Exception unused2) {
            }
        }
        return new String(bArr, StandardCharsets.UTF_8);
    }

    private static String detectCharset(byte[] bArr) {
        Matcher matcher = Pattern.compile("(?i)<meta[^>]+charset=[^A-Za-z0-9]*([A-Za-z0-9_-]+)").matcher(new String(bArr, 0, Math.min(bArr.length, 4096), StandardCharsets.ISO_8859_1));
        if (matcher.find()) {
            return normalizeCharset(matcher.group(1));
        }
        String[] strArr = {"UTF-8", "Windows-31J", "GB18030"};
        for (int i = 0; i < 3; i++) {
            String str = strArr[i];
            if (canDecodeStrictly(bArr, str)) {
                return str;
            }
        }
        return "UTF-8";
    }

    private static String encodePath(String str) {
        StringBuilder sb = new StringBuilder();
        for (String str2 : str.split("/")) {
            if (!str2.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append('/');
                }
                sb.append(URLEncoder.encode(str2, StandardCharsets.UTF_8).replace("+", "%20"));
            }
        }
        return sb.toString();
    }

    public static HtmlExtract extractMainHtml(InputStream inputStream, File file) throws Exception {
        if (!file.exists() && !file.mkdirs()) {
            throw new IllegalStateException("无法创建临时目录");
        }
        Mime mime = parseMime(inputStream, file);
        if (mime.parts.isEmpty()) {
            throw new IllegalArgumentException("未找到任何 MIME 部件");
        }
        PartInfo partInfo = mime.parts.get(selectRootIndex(mime));
        String strCharsetFrom = charsetFrom(str(partInfo.headers.get("content-type")));
        byte[] file2 = readFile(partInfo.file);
        if (strCharsetFrom == null || strCharsetFrom.isEmpty()) {
            strCharsetFrom = detectCharset(Arrays.copyOf(file2, Math.min(file2.length, 4096)));
        }
        HtmlExtract htmlExtract = new HtmlExtract();
        htmlExtract.bytes = file2;
        htmlExtract.charset = strCharsetFrom;
        return htmlExtract;
    }

    private static String extractPath(String str) {
        Matcher matcher = ABS_URL_PATH.matcher(str);
        if (matcher.find()) {
            return matcher.group(1);
        }
        String strStripFragment = stripFragment(str);
        int iIndexOf = strStripFragment.indexOf(63);
        return iIndexOf >= 0 ? strStripFragment.substring(0, iIndexOf) : strStripFragment;
    }

    private static String filenameFrom(String str) {
        if (str != null && !str.isEmpty()) {
            Matcher matcher = Pattern.compile("(?i)filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?").matcher(str);
            if (matcher.find()) {
                return matcher.group(1).trim();
            }
        }
        return "";
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Code duplicated, block: B:4:0x001f  */
    private static String guessExt(String str) {
        byte b = 2;
        String lowerCase = str.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        lowerCase.hashCode();
        switch (lowerCase.hashCode()) {
            case -1862793254:
                if (!lowerCase.equals("font/woff2")) {
                    b = -1;
                } else {
                    b = 0;
                }
                break;
            case -1584110760:
                if (!lowerCase.equals("font/woff")) {
                    b = -1;
                } else {
                    b = 1;
                }
                break;
            case -1487394660:
                if (!lowerCase.equals("image/jpeg")) {
                    b = -1;
                }
                break;
            case -1487018032:
                if (!lowerCase.equals("image/webp")) {
                    b = -1;
                } else {
                    b = 3;
                }
                break;
            case -1248334925:
                if (!lowerCase.equals("application/pdf")) {
                    b = -1;
                } else {
                    b = 4;
                }
                break;
            case -1248326952:
                if (!lowerCase.equals("application/xml")) {
                    b = -1;
                } else {
                    b = 5;
                }
                break;
            case -1082243251:
                if (!lowerCase.equals("text/html")) {
                    b = -1;
                } else {
                    b = 6;
                }
                break;
            case -1004747231:
                if (!lowerCase.equals("text/css")) {
                    b = -1;
                } else {
                    b = 7;
                }
                break;
            case -1004727243:
                if (!lowerCase.equals("text/xml")) {
                    b = -1;
                } else {
                    b = 8;
                }
                break;
            case -879267568:
                if (!lowerCase.equals("image/gif")) {
                    b = -1;
                } else {
                    b = 9;
                }
                break;
            case -879258763:
                if (!lowerCase.equals("image/png")) {
                    b = -1;
                } else {
                    b = 10;
                }
                break;
            case -227171396:
                if (!lowerCase.equals("image/svg+xml")) {
                    b = -1;
                } else {
                    b = 11;
                }
                break;
            case -43840953:
                if (!lowerCase.equals("application/json")) {
                    b = -1;
                } else {
                    b = 12;
                }
                break;
            case 603849904:
                if (!lowerCase.equals("application/xhtml+xml")) {
                    b = -1;
                } else {
                    b = 13;
                }
                break;
            case 1440428940:
                if (!lowerCase.equals("application/javascript")) {
                    b = -1;
                } else {
                    b = 14;
                }
                break;
            case 2132236175:
                if (!lowerCase.equals("text/javascript")) {
                    b = -1;
                } else {
                    b = 15;
                }
                break;
            default:
                b = -1;
                break;
        }
        switch (b) {
            case 0:
                return ".woff2";
            case 1:
                return ".woff";
            case 2:
                return ".jpg";
            case 3:
                return ".webp";
            case 4:
                return ".pdf";
            case 5:
            case 8:
                return ".xml";
            case 6:
            case 13:
                return ".html";
            case 7:
                return ".css";
            case 9:
                return ".gif";
            case 10:
                return ".png";
            case 11:
                return ".svg";
            case 12:
                return ".json";
            case 14:
            case 15:
                return ".js";
            default:
                return ".bin";
        }
    }

    private static int hex(byte b) {
        int i = b & 255;
        if (i >= 48 && i <= 57) {
            return i - 48;
        }
        if (i >= 97 && i <= 102) {
            return i - 87;
        }
        if (i < 65 || i > 70) {
            return -1;
        }
        return i - 55;
    }

    private static void initPartPaths(PartInfo partInfo, Set<String> set) {
        String str = str(partInfo.headers.get("content-location"));
        String str2 = str(partInfo.headers.get("content-id"));
        String strFilenameFrom = filenameFrom(str(partInfo.headers.get("content-disposition")));
        String str3 = str(partInfo.headers.get("content-type"));
        if (str3.isEmpty()) {
            str3 = "application/octet-stream";
        }
        String strSafeResourcePath = safeResourcePath(str, str2, strFilenameFrom, str3, set);
        partInfo.rawPath = strSafeResourcePath;
        partInfo.url = strSafeResourcePath;
        partInfo.keys.add(str);
        partInfo.keys.add(str2);
        partInfo.keys.add(strFilenameFrom);
        partInfo.keys.add(strSafeResourcePath);
    }

    private static String lookup(String str, Map<String, String> map) {
        if (str != null && !str.isEmpty()) {
            String strStripFragment = stripFragment(str.trim());
            String lowerCase = strStripFragment.toLowerCase(Locale.ROOT);
            if (!lowerCase.startsWith("data:") && !lowerCase.startsWith("javascript:") && !lowerCase.startsWith("mailto:") && !lowerCase.startsWith("tel:")) {
                ArrayList arrayList = new ArrayList();
                arrayList.add(strStripFragment);
                arrayList.add(percentDecode(strStripFragment));
                if (strStripFragment.startsWith("//")) {
                    arrayList.add("https:" + strStripFragment);
                    arrayList.add("http:" + strStripFragment);
                }
                if (lowerCase.startsWith("cid:")) {
                    String strTrim = strStripFragment.substring(4).trim();
                    arrayList.add(strTrim);
                    arrayList.add(stripAngles(strTrim));
                }
                String strExtractPath = extractPath(strStripFragment);
                if (!strExtractPath.isEmpty()) {
                    arrayList.add(strExtractPath);
                    arrayList.add(strExtractPath.startsWith("/") ? strExtractPath.substring(1) : strExtractPath);
                    String strPercentDecode = percentDecode(strExtractPath);
                    arrayList.add(strPercentDecode);
                    if (strPercentDecode.startsWith("/")) {
                        strPercentDecode = strPercentDecode.substring(1);
                    }
                    arrayList.add(strPercentDecode);
                }
                Iterator it = arrayList.iterator();
                while (it.hasNext()) {
                    String str2 = map.get((String) it.next());
                    if (str2 != null) {
                        return str2;
                    }
                }
            }
        }
        return null;
    }

    private static String normalizeCharset(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        String lowerCase = str.trim().toLowerCase(Locale.ROOT);
        if (lowerCase.equals("shift_jis") || lowerCase.equals("shift-jis") || lowerCase.equals("sjis") || lowerCase.equals("x-sjis") || lowerCase.equals("windows-31j") || lowerCase.equals("ms_kanji") || lowerCase.equals("csshiftjis")) {
            return "Windows-31J";
        }
        if (lowerCase.equals("euc_jp") || lowerCase.equals("euc-jp") || lowerCase.equals("x-euc-jp")) {
            return "EUC-JP";
        }
        if (lowerCase.equals("gb2312") || lowerCase.equals("gbk") || lowerCase.equals("cp936")) {
            return "GB18030";
        }
        return lowerCase.equals("utf8") ? "UTF-8" : str;
    }

    private static Mime parseMime(InputStream inputStream, File file) throws IOException {
        boolean z;
        LineReader lineReader = new LineReader(inputStream);
        Mime mime = new Mime();
        mime.topHeaders = readHeaders(lineReader);
        Matcher matcher = BOUNDARY_PARAM.matcher(str(mime.topHeaders.get("content-type")));
        HashSet hashSet = new HashSet();
        int i = 0;
        if (matcher.find()) {
            boolean z2 = true;
            String strGroup = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            String str = "--" + strGroup;
            while (true) {
                String lineString = readLineString(lineReader);
                if (lineString != null) {
                    String strTrim = lineString.trim();
                    if (!str.equals(strTrim)) {
                        if ((str + "--").equals(strTrim)) {
                            z = true;
                            break;
                        }
                    }
                } else {
                    z2 = false;
                }
                z = false;
                break;
            }
            while (z2 && !z) {
                Map<String, String> headers = readHeaders(lineReader);
                if (headers.isEmpty()) {
                    String lineString2 = readLineString(lineReader);
                    if (lineString2 == null) {
                        break;
                    }
                    String strTrim2 = lineString2.trim();
                    if (str.equals(strTrim2)) {
                        continue;
                    } else {
                        if ((str + "--").equals(strTrim2)) {
                            break;
                        }
                        HashMap map = new HashMap();
                        map.put("content-type", "application/octet-stream");
                        File file2 = new File(file, "part_" + i + ".bin");
                        BufferedOutputStream bufferedOutputStream = new BufferedOutputStream(new FileOutputStream(file2));
                        try {
                            writeDecodedLine(bufferedOutputStream, lineString2.getBytes(StandardCharsets.ISO_8859_1), "binary");
                            boolean z3 = readBody(lineReader, strGroup, bufferedOutputStream, "binary").finalBoundary;
                            bufferedOutputStream.close();
                            PartInfo partInfo = new PartInfo();
                            partInfo.headers = map;
                            partInfo.file = file2;
                            initPartPaths(partInfo, hashSet);
                            mime.parts.add(partInfo);
                            i++;
                            z = z3;
                        } catch (Throwable th) {
                            try {
                                bufferedOutputStream.close();
                                throw th;
                            } catch (Throwable th2) {
                                th.addSuppressed(th2);
                                throw th;
                            }
                        }
                    }
                } else {
                    File file3 = new File(file, "part_" + i + ".bin");
                    String lowerCase = str(headers.get("content-transfer-encoding")).trim().toLowerCase(Locale.ROOT);
                    BufferedOutputStream bufferedOutputStream2 = new BufferedOutputStream(new FileOutputStream(file3));
                    try {
                        BodyResult body = readBody(lineReader, strGroup, bufferedOutputStream2, lowerCase);
                        bufferedOutputStream2.close();
                        PartInfo partInfo2 = new PartInfo();
                        partInfo2.headers = headers;
                        partInfo2.file = file3;
                        initPartPaths(partInfo2, hashSet);
                        mime.parts.add(partInfo2);
                        i++;
                        z = body.finalBoundary;
                    } catch (Throwable th3) {
                        try {
                            bufferedOutputStream2.close();
                            throw th3;
                        } catch (Throwable th4) {
                            th3.addSuppressed(th4);
                            throw th3;
                        }
                    }
                }
                z2 = z2;
            }
            return mime;
        }
        PartInfo partInfo3 = new PartInfo();
        partInfo3.headers = mime.topHeaders;
        partInfo3.file = new File(file, "part_0.bin");
        BufferedOutputStream bufferedOutputStream3 = new BufferedOutputStream(new FileOutputStream(partInfo3.file));
        try {
            byte[] bArr = new byte[16384];
            while (true) {
                int i2 = inputStream.read(bArr);
                if (i2 == -1) {
                    bufferedOutputStream3.close();
                    initPartPaths(partInfo3, hashSet);
                    mime.parts.add(partInfo3);
                    return mime;
                }
                bufferedOutputStream3.write(bArr, 0, i2);
            }
        } catch (Throwable th5) {
            try {
                bufferedOutputStream3.close();
                throw th5;
            } catch (Throwable th6) {
                th5.addSuppressed(th6);
                throw th5;
            }
        }
    }

    /* JADX WARN: Code duplicated, block: B:13:0x003d  */
    /* JADX WARN: Code duplicated, block: B:15:0x0041  */
    /* JADX WARN: Code duplicated, block: B:16:0x0045  */
    private static String percentDecode(String str) {
        int i;
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        int i2 = 0;
        while (i2 < str.length()) {
            char cCharAt = str.charAt(i2);
            if (cCharAt == '%' && (i = i2 + 2) < str.length()) {
                int iHex = hex((byte) str.charAt(i2 + 1));
                int iHex2 = hex((byte) str.charAt(i));
                if (iHex >= 0 && iHex2 >= 0) {
                    byteArrayOutputStream.write((iHex << 4) | iHex2);
                    i2 = i;
                } else if (cCharAt < 128) {
                    byteArrayOutputStream.write(cCharAt);
                } else {
                    byte[] bytes = String.valueOf(cCharAt).getBytes(StandardCharsets.UTF_8);
                    byteArrayOutputStream.write(bytes, 0, bytes.length);
                }
            } else if (cCharAt < 128) {
                byteArrayOutputStream.write(cCharAt);
            } else {
                byte[] bytes2 = String.valueOf(cCharAt).getBytes(StandardCharsets.UTF_8);
                byteArrayOutputStream.write(bytes2, 0, bytes2.length);
            }
            i2++;
        }
        return new String(byteArrayOutputStream.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String quoteOf(String str) {
        if (str == null || str.isEmpty()) {
            return "";
        }
        return (str.charAt(0) == '\"' || str.charAt(0) == '\'') ? String.valueOf(str.charAt(0)) : "";
    }

    private static String quotedValue(Matcher matcher) {
        for (int i = 3; i <= 5 && i <= matcher.groupCount(); i++) {
            String strGroup = matcher.group(i);
            if (strGroup != null) {
                return strGroup;
            }
        }
        return "";
    }

    private static BodyResult readBody(LineReader lineReader, String str, OutputStream outputStream, String str2) throws IOException {
        String str3 = "--" + str;
        while (true) {
            byte[] line = lineReader.readLine();
            if (line == null) {
                return new BodyResult(false);
            }
            String strTrim = stripLineEnding(new String(line, StandardCharsets.ISO_8859_1)).trim();
            if (str3.equals(strTrim)) {
                return new BodyResult(false);
            }
            if ((str3 + "--").equals(strTrim)) {
                return new BodyResult(true);
            }
            writeDecodedLine(outputStream, line, str2);
        }
    }

    private static byte[] readFile(File file) throws IOException {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        FileInputStream fileInputStream = new FileInputStream(file);
        try {
            byte[] bArr = new byte[16384];
            while (true) {
                int i = fileInputStream.read(bArr);
                if (i == -1) {
                    fileInputStream.close();
                    return byteArrayOutputStream.toByteArray();
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
        } catch (Throwable th) {
            try {
                fileInputStream.close();
            } catch (Throwable th2) {
                th.addSuppressed(th2);
            }
            throw th;
        }
    }

    private static Map<String, String> readHeaders(LineReader lineReader) throws IOException {
        HashMap map = new HashMap();
        String lowerCase = null;
        while (true) {
            byte[] line = lineReader.readLine();
            if (line == null) {
                break;
            }
            String strStripLineEnding = stripLineEnding(new String(line, StandardCharsets.ISO_8859_1));
            if (strStripLineEnding.isEmpty()) {
                break;
            }
            if (strStripLineEnding.charAt(0) != ' ' && strStripLineEnding.charAt(0) != '\t') {
                int iIndexOf = strStripLineEnding.indexOf(58);
                if (iIndexOf >= 0) {
                    lowerCase = strStripLineEnding.substring(0, iIndexOf).trim().toLowerCase(Locale.ROOT);
                    map.put(lowerCase, strStripLineEnding.substring(iIndexOf + 1).trim());
                }
            } else if (lowerCase != null) {
                map.put(lowerCase, str((String) map.get(lowerCase)) + " " + strStripLineEnding.trim());
            }
        }
        return map;
    }

    private static String readLineString(LineReader lineReader) throws IOException {
        byte[] line = lineReader.readLine();
        if (line == null) {
            return null;
        }
        return stripLineEnding(new String(line, StandardCharsets.ISO_8859_1));
    }

    private static String replaceAttr(String str, Pattern pattern, Map<String, String> map, String str2, boolean z) {
        Matcher matcher = pattern.matcher(str);
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            String strGroup = matcher.group(1);
            String strQuotedValue = quotedValue(matcher);
            String strRewriteSrcset = z ? rewriteSrcset(strQuotedValue, map, str2) : rewriteValue(strQuotedValue, map, str2);
            if (strRewriteSrcset.equals(strQuotedValue)) {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher.group()));
            } else {
                String strQuoteOf = quoteOf(matcher.group(2));
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(strGroup + "=" + strQuoteOf + strRewriteSrcset + strQuoteOf));
            }
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private static String replaceCss(String str, Pattern pattern, Map<String, String> map, String str2, boolean z) {
        String str3;
        Matcher matcher = pattern.matcher(str);
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            String strGroup = matcher.group(1);
            String strTrim = matcher.group(2).trim();
            String strRewriteValue = rewriteValue(strTrim, map, str2);
            if (strRewriteValue.equals(strTrim)) {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher.group()));
            } else {
                if (z) {
                    str3 = "@import " + strGroup + strRewriteValue + strGroup;
                } else {
                    str3 = "url(" + strGroup + strRewriteValue + strGroup + ")";
                }
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(str3));
            }
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private static String resolveUrl(String str, String str2) {
        if (str2 != null && !str2.isEmpty()) {
            String lowerCase = str2.toLowerCase(Locale.ROOT);
            if (!lowerCase.startsWith("#") && !lowerCase.startsWith("data:") && !lowerCase.startsWith("javascript:") && !lowerCase.startsWith("mailto:") && !lowerCase.startsWith("tel:") && !lowerCase.startsWith("cid:") && !lowerCase.startsWith("http://") && !lowerCase.startsWith("https://")) {
                if (str2.startsWith("//")) {
                    return "https:" + str2;
                }
                if (str != null && !str.isEmpty()) {
                    try {
                        return new URL(new URL(str), str2).toString();
                    } catch (Exception unused) {
                    }
                }
            }
        }
        return str2;
    }

    private static String rewriteHtml(String str, Map<String, String> map, String str2) {
        String str3 = str(str2);
        Pattern pattern = BASE_TAG;
        Matcher matcher = pattern.matcher(str);
        if (matcher.find()) {
            Matcher matcher2 = Pattern.compile("(?i)href\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").matcher(matcher.group());
            if (matcher2.find()) {
                str3 = resolveUrl(str3, quotedValue(matcher2));
            }
            str = pattern.matcher(str).replaceAll("");
        }
        Matcher matcher3 = Pattern.compile("(?i)(http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*?content\\s*=\\s*)([\"'])(.*?)\\2", 32).matcher(replaceCss(replaceCss(replaceAttr(replaceAttr(str, Pattern.compile("(?i)\\b(" + String.join("|", ATTRS) + ")\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"), map, str3, false), Pattern.compile("(?i)\\b(srcset|imagesrcset|data-srcset)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"), map, str3, true), CSS_URL, map, str3, false), CSS_IMPORT, map, str3, true));
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher3.find()) {
            String strGroup = matcher3.group(3);
            Matcher matcher4 = Pattern.compile("(?i)url=(.+)$").matcher(strGroup);
            if (matcher4.find()) {
                String strReplace = matcher4.group(1).trim().replace("'", "").replace("\"", "");
                String strRewriteValue = rewriteValue(strReplace, map, str3);
                if (!strRewriteValue.equals(strReplace)) {
                    strGroup = strGroup.substring(0, matcher4.start(1)) + strRewriteValue;
                }
            }
            matcher3.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher3.group(1) + matcher3.group(2) + strGroup + matcher3.group(2)));
        }
        matcher3.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private static void rewriteHtmlToFile(File file, File file2, Map<String, String> map, String str, String str2) throws IOException {
        byte[] bArr = new byte[4096];
        FileInputStream fileInputStream = new FileInputStream(file);
        try {
            int i = fileInputStream.read(bArr);
            fileInputStream.close();
            if (i < 0) {
                i = 0;
            }
            if (str2 == null || str2.isEmpty()) {
                str2 = detectCharset(Arrays.copyOf(bArr, i));
            }
            String[] strArr = {str(str)};
            FileInputStream fileInputStream2 = new FileInputStream(file);
            long j = 0;
            while (true) {
                long j2 = i;
                if (j >= j2) {
                    break;
                }
                long jSkip = fileInputStream2.skip(j2 - j);
                if (jSkip <= 0) {
                    break;
                } else {
                    j += jSkip;
                }
            }
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(new SequenceInputStream(new ByteArrayInputStream(bArr, 0, i), fileInputStream2), charsetFor(str2)), 16384);
            try {
                BufferedWriter bufferedWriter = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file2), StandardCharsets.UTF_8), 16384);
                while (true) {
                    try {
                        String line = bufferedReader.readLine();
                        if (line == null) {
                            bufferedWriter.close();
                            bufferedReader.close();
                            return;
                        }
                        Pattern pattern = BASE_TAG;
                        Matcher matcher = pattern.matcher(line);
                        if (matcher.find()) {
                            Matcher matcher2 = Pattern.compile("(?i)href\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))").matcher(matcher.group());
                            if (matcher2.find()) {
                                strArr[0] = resolveUrl(strArr[0], quotedValue(matcher2));
                            }
                            line = pattern.matcher(line).replaceAll("");
                        }
                        bufferedWriter.write(rewriteLine(line, map, strArr[0]));
                        bufferedWriter.newLine();
                    } catch (Throwable th) {
                        try {
                            bufferedWriter.close();
                        } catch (Throwable th2) {
                            th.addSuppressed(th2);
                        }
                        throw th;
                    }
                }
            } catch (Throwable th3) {
                try {
                    bufferedReader.close();
                } catch (Throwable th4) {
                    th3.addSuppressed(th4);
                }
                throw th3;
            }
        } catch (Throwable th5) {
            try {
                fileInputStream.close();
            } catch (Throwable th6) {
                th5.addSuppressed(th6);
            }
            throw th5;
        }
    }

    private static String rewriteLine(String str, Map<String, String> map, String str2) {
        Matcher matcher = Pattern.compile("(?i)(http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*?content\\s*=\\s*)([\"'])(.*?)\\2", 32).matcher(replaceCss(replaceCss(replaceAttr(replaceAttr(str, Pattern.compile("(?i)\\b(" + String.join("|", ATTRS) + ")\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"), map, str2, false), Pattern.compile("(?i)\\b(srcset|imagesrcset|data-srcset)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"), map, str2, true), CSS_URL, map, str2, false), CSS_IMPORT, map, str2, true));
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            String strGroup = matcher.group(3);
            Matcher matcher2 = Pattern.compile("(?i)url=(.+)$").matcher(strGroup);
            if (matcher2.find()) {
                String strReplace = matcher2.group(1).trim().replace("'", "").replace("\"", "");
                String strRewriteValue = rewriteValue(strReplace, map, str2);
                if (!strRewriteValue.equals(strReplace)) {
                    strGroup = strGroup.substring(0, matcher2.start(1)) + strRewriteValue;
                }
            }
            matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher.group(1) + matcher.group(2) + strGroup + matcher.group(2)));
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private static String rewriteSrcset(String str, Map<String, String> map, String str2) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        StringBuilder sb = new StringBuilder();
        for (String str3 : str.split(",")) {
            String strTrim = str3.trim();
            if (!strTrim.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                String[] strArrSplit = strTrim.split("\\s+");
                if (strArrSplit.length == 0) {
                    sb.append(strTrim);
                } else {
                    String str4 = strArrSplit[0];
                    if (!str4.toLowerCase(Locale.ROOT).startsWith("data:")) {
                        String strRewriteValue = rewriteValue(str4, map, str2);
                        if (!strRewriteValue.equals(str4)) {
                            strArrSplit[0] = strRewriteValue;
                        }
                    }
                    sb.append(String.join(" ", strArrSplit));
                }
            }
        }
        return sb.toString();
    }

    private static String rewriteValue(String str, Map<String, String> map, String str2) {
        if (str == null) {
            return str;
        }
        String strTrim = str.trim();
        if (strTrim.isEmpty() || strTrim.startsWith("#") || strTrim.toLowerCase(Locale.ROOT).startsWith("data:") || strTrim.toLowerCase(Locale.ROOT).startsWith("javascript:") || strTrim.toLowerCase(Locale.ROOT).startsWith("mailto:") || strTrim.toLowerCase(Locale.ROOT).startsWith("tel:")) {
            return str;
        }
        String strLookup = lookup(resolveUrl(str2, strTrim), map);
        if (strLookup == null) {
            strLookup = lookup(strTrim, map);
        }
        return strLookup != null ? strLookup : str;
    }

    /* JADX WARN: Code duplicated, block: B:11:0x0033  */
    private static String safeResourcePath(String str, String str2, String str3, String str4, Set<String> set) {
        String strBasename;
        if (str.isEmpty()) {
            strBasename = "";
        } else {
            Matcher matcher = Pattern.compile("(?i)^[a-z][a-z0-9+.-]*://[^/]+(/.*)?$").matcher(str);
            String str5 = matcher.find() ? str(matcher.group(1)) : stripQueryFragment(str);
            if (str5.isEmpty()) {
                strBasename = "";
            } else {
                strBasename = basename(percentDecode(str5));
            }
        }
        if (strBasename.isEmpty() && !str2.isEmpty()) {
            strBasename = basename(percentDecode(stripAngles(str2).split("@", 2)[0]));
        }
        if (strBasename.isEmpty() && !str3.isEmpty()) {
            strBasename = basename(percentDecode(str3));
        }
        String strGuessExt = guessExt(str4);
        if (strBasename.isEmpty()) {
            strBasename = "resource_" + (set.size() + 1) + strGuessExt;
        }
        ArrayList arrayList = new ArrayList();
        for (String str6 : strBasename.replace("\\", "/").split("/")) {
            String strSanitizeSegment = sanitizeSegment(str6);
            if (!strSanitizeSegment.isEmpty() && !strSanitizeSegment.equals(".") && !strSanitizeSegment.equals("..")) {
                arrayList.add(strSanitizeSegment);
            }
        }
        if (arrayList.isEmpty()) {
            arrayList.add("resource_" + (set.size() + 1));
        }
        String strM = String.join("/", arrayList);
        if (!strM.contains(".")) {
            strM = strM + strGuessExt;
        }
        int i = 1;
        String str7 = strM;
        while (set.contains(str7)) {
            i++;
            str7 = strM + "_" + i + strGuessExt;
        }
        set.add(str7);
        return str7;
    }

    private static String sanitizeSegment(String str) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < str.length(); i++) {
            char cCharAt = str.charAt(i);
            if (!Character.isLetterOrDigit(cCharAt) && cCharAt != '_' && cCharAt != '.' && cCharAt != '-' && cCharAt != '~' && cCharAt != '%' && (cCharAt < 19968 || cCharAt > 40959)) {
                cCharAt = '_';
            }
            sb.append(cCharAt);
        }
        return sb.toString().trim();
    }

    private static int selectRootIndex(Mime mime) {
        Matcher matcher = START_PARAM.matcher(str(mime.topHeaders.get("content-type")));
        if (matcher.find()) {
            String strStripAngles = stripAngles(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
            for (int i = 0; i < mime.parts.size(); i++) {
                String strStripAngles2 = stripAngles(str(mime.parts.get(i).headers.get("content-id")));
                if (!strStripAngles.isEmpty() && strStripAngles.equals(strStripAngles2)) {
                    return i;
                }
            }
        }
        for (int i2 = 0; i2 < mime.parts.size(); i2++) {
            String lowerCase = str(mime.parts.get(i2).headers.get("content-type")).toLowerCase(Locale.ROOT);
            if (lowerCase.contains("text/html") || lowerCase.contains("application/xhtml+xml")) {
                return i2;
            }
        }
        for (int i3 = 0; i3 < mime.parts.size(); i3++) {
            if (str(mime.parts.get(i3).headers.get("content-type")).toLowerCase(Locale.ROOT).startsWith("text/")) {
                return i3;
            }
        }
        return 0;
    }

    private static String str(String str) {
        return str == null ? "" : str;
    }

    private static String stripAngles(String str) {
        String strTrim = str(str).trim();
        return (strTrim.startsWith("<") && strTrim.endsWith(">")) ? strTrim.substring(1, strTrim.length() - 1) : strTrim;
    }

    private static String stripFragment(String str) {
        if (str == null) {
            return "";
        }
        int iIndexOf = str.indexOf(35);
        return iIndexOf >= 0 ? str.substring(0, iIndexOf) : str;
    }

    private static String stripLineEnding(String str) {
        int length = str.length();
        while (length > 0) {
            int i = length - 1;
            if (str.charAt(i) != '\n' && str.charAt(i) != '\r') {
                break;
            }
            length--;
        }
        return str.substring(0, length);
    }

    private static byte[] stripLineEndingBytes(byte[] bArr) {
        int length = bArr.length;
        while (length > 0) {
            byte b = bArr[length - 1];
            if (b != 10 && b != 13) {
                break;
            }
            length--;
        }
        return Arrays.copyOf(bArr, length);
    }

    private static String stripQueryFragment(String str) {
        String strStripFragment = stripFragment(str);
        int iIndexOf = strStripFragment.indexOf(63);
        return iIndexOf >= 0 ? strStripFragment.substring(0, iIndexOf) : strStripFragment;
    }

    public static UnpackResult unpack(InputStream inputStream, File file, String str, String str2) throws Exception {
        if (inputStream == null) {
            throw new IllegalArgumentException("输入流为空");
        }
        if (!file.exists() && !file.mkdirs()) {
            throw new IllegalStateException("无法创建临时目录");
        }
        Mime mime = parseMime(inputStream, file);
        if (mime.parts.isEmpty()) {
            throw new IllegalArgumentException("未找到任何 MIME 部件");
        }
        int iSelectRootIndex = selectRootIndex(mime);
        PartInfo partInfo = mime.parts.get(iSelectRootIndex);
        ArrayList<PartInfo> arrayList = new ArrayList();
        for (int i = 0; i < mime.parts.size(); i++) {
            if (i != iSelectRootIndex) {
                arrayList.add(mime.parts.get(i));
            }
        }
        for (PartInfo partInfo2 : mime.parts) {
            partInfo2.url = str2 + "/" + partInfo2.rawPath;
        }
        Map<String, String> mapBuildMapping = buildMapping(arrayList);
        String str3 = str(partInfo.headers.get("content-location"));
        String strCharsetFrom = charsetFrom(str(partInfo.headers.get("content-type")));
        rewriteHtmlToFile(partInfo.file, new File(file, str2 + ".html"), mapBuildMapping, str3, strCharsetFrom);
        if (!partInfo.file.delete()) {
            partInfo.file.deleteOnExit();
        }
        File file2 = new File(file, str2);
        for (PartInfo partInfo3 : arrayList) {
            File file3 = new File(file2, partInfo3.rawPath);
            File parentFile = file3.getParentFile();
            if (parentFile != null && !parentFile.exists() && !parentFile.mkdirs()) {
                throw new IllegalStateException("无法创建资源目录");
            }
            if (!partInfo3.file.renameTo(file3)) {
                copyFile(partInfo3.file, file3);
                if (!partInfo3.file.delete()) {
                    partInfo3.file.deleteOnExit();
                }
            }
        }
        UnpackResult unpackResult = new UnpackResult();
        unpackResult.rootDir = file;
        unpackResult.info.original = str;
        unpackResult.info.folder = str2;
        unpackResult.info.resources = arrayList.size();
        unpackResult.info.ok = true;
        return unpackResult;
    }

    private static void writeDecodedLine(OutputStream outputStream, byte[] bArr, String str) throws IOException {
        if (bArr.length == 0) {
            return;
        }
        if (!"base64".equals(str)) {
            if ("quoted-printable".equals(str)) {
                outputStream.write(decodeQuotedPrintable(bArr));
                return;
            } else {
                outputStream.write(bArr);
                return;
            }
        }
        byte[] bArrStripLineEndingBytes = stripLineEndingBytes(bArr);
        if (bArrStripLineEndingBytes.length == 0) {
            return;
        }
        try {
            outputStream.write(Base64.getMimeDecoder().decode(bArrStripLineEndingBytes));
        } catch (Exception unused) {
        }
    }

    private static void writeFile(File file, byte[] bArr) throws IOException {
        File parentFile = file.getParentFile();
        if (parentFile != null && !parentFile.exists() && !parentFile.mkdirs()) {
            throw new IOException("无法创建目录");
        }
        BufferedOutputStream bufferedOutputStream = new BufferedOutputStream(new FileOutputStream(file));
        try {
            bufferedOutputStream.write(bArr);
            bufferedOutputStream.close();
        } catch (Throwable th) {
            try {
                bufferedOutputStream.close();
            } catch (Throwable th2) {
                th.addSuppressed(th2);
            }
            throw th;
        }
    }
}
