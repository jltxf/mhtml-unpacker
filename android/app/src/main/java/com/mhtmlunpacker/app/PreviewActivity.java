package com.mhtmlunpacker.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PreviewActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private File previewDir;
    private TextView statusText;
    private WebView webView;

    /* JADX INFO: Access modifiers changed from: private */
    class JsBridge {
        private JsBridge() {
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void lambda$onImageClick$0(String str) {
            PreviewActivity.this.prepareAndShowImage(str);
        }

        @JavascriptInterface
        public void onImageClick(String str) {
            PreviewActivity.this.mainHandler.post(new PreviewActivity$JsBridge$$ExternalSyntheticLambda0(this, str));
        }
    }

    /** 默认 false：由 WebView 直接打开原始文件，不做本地解码。 */
    private boolean previewLocalDecode() {
        return getSharedPreferences("html_tools", 0).getBoolean("preview_local_decode", false);
    }

    /** 直接打开模式：只把原始字节原样落到缓存，不解析 MIME、不抽取资源、不注入脚本，交给 WebView 自己渲染。 */
    private class DirectOpen implements Runnable {
        private final Uri uri;

        DirectOpen(Uri uri) {
            this.uri = uri;
        }

        @Override // java.lang.Runnable
        public void run() {
            try {
                String scheme = this.uri.getScheme();
                if (scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("data"))) {
                    final String url = this.uri.toString();
                    PreviewActivity.this.mainHandler.post(new Runnable() {
                        @Override // java.lang.Runnable
                        public void run() {
                            PreviewActivity.this.statusText.setText("WebView 直接打开：" + url + "（未本地解码）");
                            PreviewActivity.this.statusText.setTextColor(-1);
                            PreviewActivity.this.webView.loadUrl(url);
                            PreviewActivity.this.revealStatus(true);
                        }
                    });
                    return;
                }
                byte[] bytes = PreviewActivity.this.readUri(this.uri);
                String name = PreviewActivity.this.displayName(this.uri);
                if (name == null || name.isEmpty()) {
                    name = "preview.html";
                }
                String lower = name.toLowerCase(Locale.ROOT);
                String ext = (PreviewActivity.this.isMhtml(bytes) || lower.endsWith(".mht") || lower.endsWith(".mhtml") || lower.endsWith(".mime")) ? ".mhtml" : (lower.endsWith(".xhtml") ? ".xhtml" : ".html");
                File dir = new File(PreviewActivity.this.getCacheDir(), "webview_raw");
                if (!dir.exists() && !dir.mkdirs()) {
                    throw new IllegalStateException("无法创建缓存目录");
                }
                File[] olds = dir.listFiles();
                if (olds != null) {
                    for (File f : olds) {
                        f.delete();
                    }
                }
                final File out = new File(dir, "raw" + ext);
                FileOutputStream fos = new FileOutputStream(out);
                try {
                    fos.write(bytes);
                } finally {
                    fos.close();
                }
                final String display = name;
                PreviewActivity.this.mainHandler.post(new Runnable() {
                    @Override // java.lang.Runnable
                    public void run() {
                        PreviewActivity.this.statusText.setText("WebView 直接打开：" + display + "（未本地解码）");
                        PreviewActivity.this.statusText.setTextColor(-1);
                        PreviewActivity.this.webView.loadUrl(Uri.fromFile(out).toString());
                        PreviewActivity.this.revealStatus(true);
                    }
                });
            } catch (Throwable th) {
                final String msg = th.getMessage() == null ? th.getClass().getSimpleName() : th.getMessage();
                PreviewActivity.this.mainHandler.post(new Runnable() {
                    @Override // java.lang.Runnable
                    public void run() {
                        PreviewActivity.this.lambda$loadPreview$4(msg);
                    }
                });
            }
        }
    }

    /** 沉浸式预览：无标题栏 / 返回按钮，WebView 铺满，状态提示为可淡出的浮层。 */
    private FrameLayout buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(-1);
        WebView webView = new WebView(this);
        this.webView = webView;
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        try {
            settings.setAllowFileAccessFromFileURLs(true);
            settings.setAllowUniversalAccessFromFileURLs(true);
        } catch (Throwable unused) {
        }
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        this.webView.setBackgroundColor(-1);
        this.webView.addJavascriptInterface(new JsBridge(), "AndroidPreview");
        root.addView(this.webView, new FrameLayout.LayoutParams(-1, -1));
        TextView status = new TextView(this);
        this.statusText = status;
        status.setText("正在加载预览…");
        status.setTextSize(12.0f);
        status.setTextColor(-1);
        status.setBackgroundColor(Color.parseColor("#B31F2937"));
        status.setPadding(dp(12), dp(8), dp(12), dp(8));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = android.view.Gravity.TOP;
        lp.topMargin = dp(8);
        lp.leftMargin = dp(8);
        lp.rightMargin = dp(8);
        root.addView(status, lp);
        return root;
    }

    private void revealStatus(final boolean autoHide) {
        this.statusText.animate().cancel();
        this.statusText.setBackgroundColor(Color.parseColor("#B31F2937"));
        this.statusText.setAlpha(1.0f);
        this.statusText.setVisibility(0);
        if (autoHide) {
            this.statusText.animate().alpha(0.0f).setStartDelay(2200).setDuration(500).withEndAction(new Runnable() {
                @Override // java.lang.Runnable
                public void run() {
                    PreviewActivity.this.statusText.setVisibility(8);
                }
            }).start();
        }
    }

    private byte[] decodeDataUri(String str) throws IOException {
        int iIndexOf = str.indexOf(44);
        if (iIndexOf < 0) {
            throw new IOException("无效的 data URI");
        }
        String lowerCase = str.substring(0, iIndexOf).toLowerCase(Locale.ROOT);
        String strSubstring = str.substring(iIndexOf + 1);
        return lowerCase.contains(";base64") ? Base64.decode(strSubstring, 0) : URLDecoder.decode(strSubstring, "UTF-8").getBytes(StandardCharsets.UTF_8);
    }

    private Drawable decodeDrawable(byte[] bArr) {
        if (bArr == null || bArr.length == 0) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                return ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bArr)));
            } catch (Throwable unused) {
            }
        }
        try {
            Bitmap bitmapDecodeByteArray = BitmapFactory.decodeByteArray(bArr, 0, bArr.length);
            if (bitmapDecodeByteArray != null) {
                return new BitmapDrawable(getResources(), bitmapDecodeByteArray);
            }
            return null;
        } catch (Throwable unused2) {
            return null;
        }
    }

    private void deleteRecursive(File file) {
        if (file == null) {
            return;
        }
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles != null) {
            for (File file2 : fileArrListFiles) {
                deleteRecursive(file2);
            }
        }
        if (file.delete()) {
            return;
        }
        file.deleteOnExit();
    }

    private String displayName(Uri uri) {
        int columnIndex;
        Cursor cursorQuery = getContentResolver().query(uri, new String[]{"_display_name"}, null, null, null);
        if (cursorQuery == null) {
            return null;
        }
        try {
            if (!cursorQuery.moveToFirst() || (columnIndex = cursorQuery.getColumnIndex("_display_name")) < 0) {
                return null;
            }
            return cursorQuery.getString(columnIndex);
        } finally {
            cursorQuery.close();
        }
    }

    private byte[] downloadBytes(String str) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(str).openConnection();
        try {
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("HTTP " + responseCode);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[16384];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
            }
            return out.toByteArray();
        } finally {
            connection.disconnect();
        }
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        Uri data = intent.getData();
        if (data == null && "android.intent.action.SEND".equals(intent.getAction())) {
            data = (Uri) intent.getParcelableExtra("android.intent.extra.STREAM");
        }
        if (data == null) {
            this.statusText.setText("没有可预览的文件");
        } else {
            loadPreview(data);
        }
    }

    private boolean isMhtml(byte[] bArr) {
        String lowerCase = new String(bArr, 0, Math.min(bArr.length, 4096), StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        return lowerCase.contains("multipart/related") || lowerCase.contains("mime-version:") || lowerCase.contains("multipart/mixed");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$0(View view) {
        finish();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$loadPreview$3(String str, File file) {
        this.statusText.setText("预览：" + str + "（点击图片可放大）");
        this.statusText.setTextColor(-1);
        this.webView.loadUrl(Uri.fromFile(file).toString());
        revealStatus(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$loadPreview$4(String str) {
        this.statusText.setText("预览失败：" + str);
        this.statusText.setTextColor(-1);
        Toast.makeText(this, "预览失败：" + str, 0).show();
        revealStatus(false);
        this.statusText.setBackgroundColor(Color.parseColor("#CCDC2626"));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$loadPreview$5(Uri uri) {
        File file;
        try {
            byte[] uri2 = readUri(uri);
            String strDisplayName = displayName(uri);
            if (strDisplayName == null || strDisplayName.isEmpty()) {
                strDisplayName = "preview.html";
            }
            File file2 = this.previewDir;
            if (file2 != null) {
                deleteRecursive(file2);
            }
            File file3 = new File(getCacheDir(), "preview/" + System.currentTimeMillis());
            this.previewDir = file3;
            if (!file3.exists() && !this.previewDir.mkdirs()) {
                throw new IllegalStateException("无法创建预览目录");
            }
            if (isMhtml(uri2) || strDisplayName.toLowerCase(Locale.ROOT).endsWith(".mht") || strDisplayName.toLowerCase(Locale.ROOT).endsWith(".mhtml")) {
                String strSafeBase = safeBase(strDisplayName);
                MhtmlUnpacker.unpack(new ByteArrayInputStream(uri2), this.previewDir, strDisplayName, strSafeBase);
                file = new File(this.previewDir, strSafeBase + ".html");
            } else {
                file = new File(this.previewDir, "preview.html");
                FileOutputStream fileOutputStream = new FileOutputStream(file);
                try {
                    fileOutputStream.write(uri2);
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
            PreviewHtmlUtil.prepareForWebView(file, this.previewDir);
            this.mainHandler.post(new PreviewActivity$$ExternalSyntheticLambda10(this, strDisplayName, file));
        } catch (Throwable th3) {
            this.mainHandler.post(new PreviewActivity$$ExternalSyntheticLambda5(this, th3.getMessage() == null ? th3.getClass().getSimpleName() : th3.getMessage()));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$prepareAndShowImage$2(String str) {
        byte[] bArrDownloadBytes = null;
        if (str != null) {
            try {
                if (str.toLowerCase(Locale.ROOT).startsWith("data:")) {
                    bArrDownloadBytes = decodeDataUri(str);
                } else {
                    bArrDownloadBytes = str.toLowerCase(Locale.ROOT).startsWith("http") ? downloadBytes(str) : readImageBytes(str);
                }
            } catch (Throwable unused) {
            }
        }
        this.mainHandler.post(new PreviewActivity$$ExternalSyntheticLambda9(this, bArrDownloadBytes, str));
    }

    private void loadPreview(Uri uri) {
        this.statusText.setTextColor(-1);
        revealStatus(false);
        if (previewLocalDecode()) {
            this.statusText.setText("正在本地解码并加载预览…");
            this.executor.execute(new PreviewActivity$$ExternalSyntheticLambda6(this, uri));
        } else {
            this.statusText.setText("正在使用 WebView 直接打开…");
            this.executor.execute(new DirectOpen(uri));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void prepareAndShowImage(String str) {
        this.executor.execute(new PreviewActivity$$ExternalSyntheticLambda7(this, str));
    }

    private byte[] readImageBytes(String str) throws IOException {
        InputStream fileInputStream;
        InputStream inputStream = null;
        try {
            if (str.startsWith("content://")) {
                fileInputStream = getContentResolver().openInputStream(Uri.parse(str));
            } else {
                if (str.startsWith("file://")) {
                    str = Uri.parse(str).getPath();
                }
                if (str == null) {
                    throw new IOException("无效路径");
                }
                fileInputStream = new FileInputStream(str);
            }
            if (fileInputStream == null) {
                throw new IOException("无法打开图片");
            }
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[16384];
            while (true) {
                int i = fileInputStream.read(bArr);
                if (i == -1) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            if (fileInputStream != null) {
                try {
                    fileInputStream.close();
                } catch (Throwable unused) {
                }
            }
            return byteArray;
        } catch (Throwable th) {
            if (0 != 0) {
                try {
                    inputStream.close();
                } catch (Throwable unused2) {
                }
            }
            throw th;
        }
    }

    private byte[] readUri(Uri uri) throws IOException {
        InputStream inputStreamOpenInputStream = getContentResolver().openInputStream(uri);
        try {
            if (inputStreamOpenInputStream == null) {
                throw new IllegalStateException("无法读取文件");
            }
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            byte[] bArr = new byte[16384];
            while (true) {
                int i = inputStreamOpenInputStream.read(bArr);
                if (i == -1) {
                    break;
                }
                byteArrayOutputStream.write(bArr, 0, i);
            }
            byte[] byteArray = byteArrayOutputStream.toByteArray();
            if (inputStreamOpenInputStream != null) {
                inputStreamOpenInputStream.close();
            }
            return byteArray;
        } catch (Throwable th) {
            if (inputStreamOpenInputStream != null) {
                try {
                    inputStreamOpenInputStream.close();
                } catch (Throwable th2) {
                    th.addSuppressed(th2);
                }
            }
            throw th;
        }
    }

    private String safeBase(String str) {
        String strTrim = str.replaceAll("\\.[^.]+$", "").replaceAll("[\\\\/:*?\"<>|]+", "_").replaceAll("\\s+", "_").trim();
        return strTrim.isEmpty() ? "preview" : strTrim;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: showImageDialog, reason: merged with bridge method [inline-methods] */
    public void lambda$prepareAndShowImage$1(byte[] bArr, String str) {
        try {
            ImageView imageView = new ImageView(this);
            imageView.setAdjustViewBounds(true);
            imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            imageView.setBackgroundColor(Color.parseColor("#F3F4F6"));
            Drawable drawableDecodeDrawable = decodeDrawable(bArr);
            if (drawableDecodeDrawable != null) {
                imageView.setImageDrawable(drawableDecodeDrawable);
                if (MainActivity$$ExternalSyntheticApiModelOutline0.m20m((Object) drawableDecodeDrawable)) {
                    try {
                        MainActivity$$ExternalSyntheticApiModelOutline0.m((Object) drawableDecodeDrawable).start();
                    } catch (Throwable unused) {
                    }
                }
            }
            ScrollView scrollView = new ScrollView(this);
            scrollView.addView(imageView, new FrameLayout.LayoutParams(-1, -2));
            new AlertDialog.Builder(this).setTitle("查看图片").setView(scrollView).setPositiveButton("关闭", (DialogInterface.OnClickListener) null).show();
        } catch (Throwable unused2) {
            Toast.makeText(this, "无法打开图片", 0).show();
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(buildUi());
        handleIntent(getIntent());
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        this.executor.shutdownNow();
        File file = this.previewDir;
        if (file != null) {
            deleteRecursive(file);
        }
        deleteRecursive(new File(getCacheDir(), "webview_raw"));
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }
}
