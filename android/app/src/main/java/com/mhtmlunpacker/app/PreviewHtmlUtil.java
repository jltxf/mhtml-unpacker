package com.mhtmlunpacker.app;

import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PreviewHtmlUtil {
    private static final Pattern URL_ATTRS = Pattern.compile("(?i)\\b(src|href|poster|background|data-src|data-original|data-url|data-href|data-background|data-poster|data-thumbnail|data-background-image|data-lazy-src|data-echo|data-image|data-bg)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))");
    private static final Pattern SRCSET_ATTR = Pattern.compile("(?i)\\b(srcset|imagesrcset|data-srcset)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))");
    private static final Pattern CSS_URL = Pattern.compile("(?i)url\\(\\s*(['\"]?)([^)]*?)\\1\\s*\\)");
    private static final Pattern CSS_IMPORT = Pattern.compile("(?i)@import\\s+(['\"])(.*?)\\1");
    private static final Pattern CHARSET_META = Pattern.compile("(?i)<meta[^>]+charset");

    private PreviewHtmlUtil() {
    }

    private static String ensureCharset(String str) {
        if (CHARSET_META.matcher(str).find()) {
            return str;
        }
        Matcher matcher = Pattern.compile("(?i)<head[^>]*>").matcher(str);
        if (!matcher.find()) {
            return "<meta charset=\"UTF-8\">" + str;
        }
        return str.substring(0, matcher.end()) + "<meta charset=\"UTF-8\">" + str.substring(matcher.end());
    }

    private static String fileUri(File file) {
        try {
            return Uri.fromFile(file).toString();
        } catch (Throwable unused) {
            String absolutePath = file.getAbsolutePath();
            StringBuilder sb = new StringBuilder("file://");
            for (int i = 0; i < absolutePath.length(); i++) {
                char cCharAt = absolutePath.charAt(i);
                if (cCharAt >= 128 || cCharAt == ' ' || cCharAt == '%') {
                    for (byte b : String.valueOf(cCharAt).getBytes(StandardCharsets.UTF_8)) {
                        sb.append('%');
                        sb.append(String.format(Locale.ROOT, "%02X", Integer.valueOf(b & 255)));
                    }
                } else {
                    sb.append(cCharAt);
                }
            }
            return sb.toString();
        }
    }

    private static File findResource(File file, String str) {
        File file2 = new File(file, str);
        if (file2.isFile()) {
            return file2;
        }
        String name = new File(str).getName();
        if (name.isEmpty()) {
            return null;
        }
        File file3 = new File(file, name);
        if (file3.isFile()) {
            return file3;
        }
        String strReplace = name.replace(' ', '_');
        File file4 = new File(file, strReplace);
        if (file4.isFile()) {
            return file4;
        }
        String strNormalizeName = normalizeName(strReplace);
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles != null) {
            for (File file5 : fileArrListFiles) {
                if (file5.isFile() && normalizeName(file5.getName()).equals(strNormalizeName)) {
                    return file5;
                }
            }
        }
        return null;
    }

    private static String groupValue(Matcher matcher) {
        for (int i = 3; i <= 5; i++) {
            if (matcher.group(i) != null) {
                return matcher.group(i);
            }
        }
        return "";
    }

    private static String injectImageClickScript(String str) {
        Matcher matcher = Pattern.compile("(?i)</body>").matcher(str);
        if (!matcher.find()) {
            return str + "<script type=\"text/javascript\">(function(){function abs(u){if(!u)return u;var l=u.toLowerCase();if(l.indexOf('data:')===0||l.indexOf('http:')===0||l.indexOf('https:')===0||l.indexOf('blob:')===0||l.indexOf('javascript:')===0||l.indexOf('#')===0)return u;try{return new URL(u,document.baseURI).href;}catch(e){return u;}}function resolveRefsByPath(){var attrs=['src','href','poster','background','data-src','data-original','data-url','data-lazy-src','data-echo','data-thumbnail','data-background-image','data-image','data-bg'];var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var el=all[i];for(var j=0;j<attrs.length;j++){var v=el.getAttribute(attrs[j]);if(v){var a=abs(v);if(a!==v)el.setAttribute(attrs[j],a);}}}}function realSrc(img){var s=img.getAttribute('src')||'';if(s && s.indexOf('data:')!==0) return img.src;var attrs=['data-src','data-original','data-url','data-echo','data-lazy-src','data-thumbnail','data-background-image','data-image','data-bg'];for(var i=0;i<attrs.length;i++){var v=img.getAttribute(attrs[i]);if(v && v.indexOf('data:')!==0){img.setAttribute('src',v);return img.src;}}return s?img.src:'';}function activateDecorative(){var attrs=['data-thumbnail','data-background-image','data-lazy-src','data-src','data-original','data-image','data-bg'];var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var el=all[i];if(el.tagName==='IMG')continue;var cur=el.style.backgroundImage||'';if(cur && cur.indexOf('url')>=0)continue;for(var j=0;j<attrs.length;j++){var v=el.getAttribute(attrs[j]);if(v && v.indexOf('data:')!==0 && v.indexOf('javascript:')!==0){var u=abs(v).replace(/\"/g,'%22').replace(/'/g,'%27');el.style.backgroundImage='url(\"'+u+'\")';el.style.backgroundSize='cover';el.style.backgroundPosition='center center';el.style.backgroundRepeat='no-repeat';el.style.cursor='pointer';break;}}}}function bgUrl(el){try{var b=window.getComputedStyle(el).backgroundImage;if(b && b!=='none'){var m=b.match(/url\\(['\"]?([^'\")]+)['\"]?\\)/i);if(m && m[1] && m[1].indexOf('data:')!==0) return m[1];}}catch(e){}return '';}function findImage(el){var guard=0;while(el && el.nodeType===1 && guard++<12){if(el.tagName==='IMG'){var s=realSrc(el);if(s) return s;}var b=bgUrl(el);if(b) return b;if(el.querySelector){var child=el.querySelector('img');if(child){var cs=realSrc(child);if(cs) return cs;}}el=el.parentElement;}return '';}function onClick(e){var url=findImage(e.target);if(url && window.AndroidPreview && window.AndroidPreview.onImageClick){e.preventDefault();e.stopPropagation();window.AndroidPreview.onImageClick(url);}}document.addEventListener('click',onClick,true);resolveRefsByPath();var imgs=document.getElementsByTagName('img');for(var i=0;i<imgs.length;i++){imgs[i].style.cursor='pointer';realSrc(imgs[i]);}activateDecorative();})();</script>";
        }
        return str.substring(0, matcher.start()) + "<script type=\"text/javascript\">(function(){function abs(u){if(!u)return u;var l=u.toLowerCase();if(l.indexOf('data:')===0||l.indexOf('http:')===0||l.indexOf('https:')===0||l.indexOf('blob:')===0||l.indexOf('javascript:')===0||l.indexOf('#')===0)return u;try{return new URL(u,document.baseURI).href;}catch(e){return u;}}function resolveRefsByPath(){var attrs=['src','href','poster','background','data-src','data-original','data-url','data-lazy-src','data-echo','data-thumbnail','data-background-image','data-image','data-bg'];var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var el=all[i];for(var j=0;j<attrs.length;j++){var v=el.getAttribute(attrs[j]);if(v){var a=abs(v);if(a!==v)el.setAttribute(attrs[j],a);}}}}function realSrc(img){var s=img.getAttribute('src')||'';if(s && s.indexOf('data:')!==0) return img.src;var attrs=['data-src','data-original','data-url','data-echo','data-lazy-src','data-thumbnail','data-background-image','data-image','data-bg'];for(var i=0;i<attrs.length;i++){var v=img.getAttribute(attrs[i]);if(v && v.indexOf('data:')!==0){img.setAttribute('src',v);return img.src;}}return s?img.src:'';}function activateDecorative(){var attrs=['data-thumbnail','data-background-image','data-lazy-src','data-src','data-original','data-image','data-bg'];var all=document.querySelectorAll('*');for(var i=0;i<all.length;i++){var el=all[i];if(el.tagName==='IMG')continue;var cur=el.style.backgroundImage||'';if(cur && cur.indexOf('url')>=0)continue;for(var j=0;j<attrs.length;j++){var v=el.getAttribute(attrs[j]);if(v && v.indexOf('data:')!==0 && v.indexOf('javascript:')!==0){var u=abs(v).replace(/\"/g,'%22').replace(/'/g,'%27');el.style.backgroundImage='url(\"'+u+'\")';el.style.backgroundSize='cover';el.style.backgroundPosition='center center';el.style.backgroundRepeat='no-repeat';el.style.cursor='pointer';break;}}}}function bgUrl(el){try{var b=window.getComputedStyle(el).backgroundImage;if(b && b!=='none'){var m=b.match(/url\\(['\"]?([^'\")]+)['\"]?\\)/i);if(m && m[1] && m[1].indexOf('data:')!==0) return m[1];}}catch(e){}return '';}function findImage(el){var guard=0;while(el && el.nodeType===1 && guard++<12){if(el.tagName==='IMG'){var s=realSrc(el);if(s) return s;}var b=bgUrl(el);if(b) return b;if(el.querySelector){var child=el.querySelector('img');if(child){var cs=realSrc(child);if(cs) return cs;}}el=el.parentElement;}return '';}function onClick(e){var url=findImage(e.target);if(url && window.AndroidPreview && window.AndroidPreview.onImageClick){e.preventDefault();e.stopPropagation();window.AndroidPreview.onImageClick(url);}}document.addEventListener('click',onClick,true);resolveRefsByPath();var imgs=document.getElementsByTagName('img');for(var i=0;i<imgs.length;i++){imgs[i].style.cursor='pointer';realSrc(imgs[i]);}activateDecorative();})();</script>" + str.substring(matcher.start());
    }

    private static String normalizeName(String str) {
        return str.replace(' ', '_').replaceAll("_+", "_").toLowerCase(Locale.ROOT);
    }

    private static String percentDecode(String str) {
        int i;
        if (str == null || str.indexOf(37) < 0) {
            return str;
        }
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream(str.length());
        int i2 = 0;
        while (i2 < str.length()) {
            char cCharAt = str.charAt(i2);
            if (cCharAt == '%' && (i = i2 + 2) < str.length()) {
                int iDigit = Character.digit(str.charAt(i2 + 1), 16);
                int iDigit2 = Character.digit(str.charAt(i), 16);
                if (iDigit >= 0 && iDigit2 >= 0) {
                    byteArrayOutputStream.write((iDigit << 4) | iDigit2);
                    i2 += 3;
                }
            }
            byte[] bytes = String.valueOf(cCharAt).getBytes(StandardCharsets.UTF_8);
            byteArrayOutputStream.write(bytes, 0, bytes.length);
            i2++;
        }
        return new String(byteArrayOutputStream.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void prepareCssFiles(File file) {
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return;
        }
        for (File file2 : fileArrListFiles) {
            if (file2.isDirectory()) {
                prepareCssFiles(file2);
            } else if (file2.getName().toLowerCase(Locale.ROOT).endsWith(".css")) {
                try {
                    String strReplaceCssUrls = replaceCssUrls(readAsString(file2), file2.getParentFile());
                    FileOutputStream fileOutputStream = new FileOutputStream(file2);
                    try {
                        fileOutputStream.write(strReplaceCssUrls.getBytes(StandardCharsets.UTF_8));
                        fileOutputStream.close();
                    } catch (Throwable th) {
                        try {
                            fileOutputStream.close();
                        } catch (Throwable th2) {
                            th.addSuppressed(th2);
                        }
                        throw th;
                    }
                } catch (Throwable unused) {
                    continue;
                }
            } else {
                continue;
            }
        }
    }

    public static void prepareForWebView(File file, File file2) throws IOException {
        prepareCssFiles(file2);
        String strInjectImageClickScript = injectImageClickScript(replaceCssUrls(replaceSrcset(replaceAttrs(ensureCharset(readAsString(file)), file2), file2), file2));
        FileOutputStream fileOutputStream = new FileOutputStream(file);
        try {
            fileOutputStream.write(strInjectImageClickScript.getBytes(StandardCharsets.UTF_8));
            fileOutputStream.close();
        } catch (Throwable th) {
            try {
                fileOutputStream.close();
            } catch (Throwable th2) {
                th.addSuppressed(th2);
            }
            throw th;
        }
    }

    private static String quoteOf(String str) {
        if (str == null || str.isEmpty()) {
            return "";
        }
        char cCharAt = str.charAt(0);
        return (cCharAt == '\"' || cCharAt == '\'') ? String.valueOf(cCharAt) : "";
    }

    private static byte[] readAllBytes(File file) throws IOException {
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

    private static String readAsString(File file) throws IOException {
        byte[] allBytes = readAllBytes(file);
        return (allBytes.length >= 3 && (allBytes[0] & 255) == 239 && (allBytes[1] & 255) == 187 && (allBytes[2] & 255) == 191) ? new String(allBytes, 3, allBytes.length - 3, StandardCharsets.UTF_8) : new String(allBytes, StandardCharsets.UTF_8);
    }

    private static String replaceAttrs(String str, File file) {
        Matcher matcher = URL_ATTRS.matcher(str);
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            String strGroup = matcher.group(1);
            String strGroupValue = groupValue(matcher);
            String strQuoteOf = quoteOf(matcher.group(2));
            String fileUrl = toFileUrl(file, strGroupValue);
            if (fileUrl.equals(strGroupValue)) {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher.group()));
            } else {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(strGroup + "=" + strQuoteOf + fileUrl + strQuoteOf));
            }
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private static String replaceCssUrls(String str, File file) {
        Matcher matcher = CSS_URL.matcher(str);
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            String strGroup = matcher.group(1);
            String strGroup2 = matcher.group(2);
            String fileUrl = toFileUrl(file, strGroup2);
            if (fileUrl.equals(strGroup2)) {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher.group()));
            } else {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement("url(" + strGroup + fileUrl + strGroup + ")"));
            }
        }
        matcher.appendTail(stringBuffer);
        Matcher matcher2 = CSS_IMPORT.matcher(stringBuffer.toString());
        StringBuffer stringBuffer2 = new StringBuffer();
        while (matcher2.find()) {
            String strGroup3 = matcher2.group(1);
            String strGroup4 = matcher2.group(2);
            String fileUrl2 = toFileUrl(file, strGroup4);
            if (fileUrl2.equals(strGroup4)) {
                matcher2.appendReplacement(stringBuffer2, Matcher.quoteReplacement(matcher2.group()));
            } else {
                matcher2.appendReplacement(stringBuffer2, Matcher.quoteReplacement("@import " + strGroup3 + fileUrl2 + strGroup3));
            }
        }
        matcher2.appendTail(stringBuffer2);
        return stringBuffer2.toString();
    }

    private static String replaceSrcset(String str, File file) {
        Matcher matcher = SRCSET_ATTR.matcher(str);
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            String strGroup = matcher.group(1);
            String strGroupValue = groupValue(matcher);
            String strQuoteOf = quoteOf(matcher.group(2));
            String strRewriteSrcsetValue = rewriteSrcsetValue(strGroupValue, file);
            if (strRewriteSrcsetValue.equals(strGroupValue)) {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(matcher.group()));
            } else {
                matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(strGroup + "=" + strQuoteOf + strRewriteSrcsetValue + strQuoteOf));
            }
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString();
    }

    private static String rewriteSrcsetValue(String str, File file) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        StringBuilder sb = new StringBuilder();
        for (String str2 : str.split(",")) {
            String strTrim = str2.trim();
            if (!strTrim.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                String[] strArrSplit = strTrim.split("\\s+");
                if (strArrSplit.length == 0) {
                    sb.append(strTrim);
                } else {
                    String str3 = strArrSplit[0];
                    String fileUrl = toFileUrl(file, str3);
                    if (!fileUrl.equals(str3)) {
                        strArrSplit[0] = fileUrl;
                    }
                    sb.append(String.join(" ", strArrSplit));
                }
            }
        }
        return sb.toString();
    }

    private static String toFileUrl(File file, String str) {
        String strTrim = str.trim();
        String lowerCase = strTrim.toLowerCase(Locale.ROOT);
        if (strTrim.isEmpty() || strTrim.startsWith("#") || lowerCase.startsWith("data:") || lowerCase.startsWith("javascript:") || lowerCase.startsWith("mailto:") || lowerCase.startsWith("tel:") || lowerCase.startsWith("http:") || lowerCase.startsWith("https:") || lowerCase.startsWith("ftp:") || lowerCase.startsWith("//") || (strTrim.contains(" ") && strTrim.contains(","))) {
            return str;
        }
        int length = strTrim.length();
        int iIndexOf = strTrim.indexOf(63);
        if (iIndexOf >= 0) {
            length = Math.min(length, iIndexOf);
        }
        int iIndexOf2 = strTrim.indexOf(35);
        if (iIndexOf2 >= 0) {
            length = Math.min(length, iIndexOf2);
        }
        File fileFindResource = findResource(file, percentDecode(strTrim.substring(0, length)));
        if (fileFindResource != null) {
            return fileUri(fileFindResource) + strTrim.substring(length);
        }
        return str;
    }
}
