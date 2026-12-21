package com.mhtmlunpacker.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {

    private static final int REQUEST_OPEN = 1001;
    private static final int REQUEST_TREE = 1002;
    private static final int REQUEST_PERM = 1003;
    private static final String PREF_NAME = "mhtml_unpacker";
    private static final String PREF_TREE_URI = "zip_tree_uri";

    private final List<Uri> selectedUris = new ArrayList<>();
    private final List<String> selectedNames = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private SharedPreferences prefs;
    private Uri treeUri;
    private TextView countText;
    private TextView statusText;
    private LinearLayout listLayout;
    private Button convertBtn;
    private Button saveBtn;
    private Button clearBtn;
    private ProgressBar progressBar;
    private File zipFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        restoreTreeUri();
        setContentView(buildUi());
        requestStoragePermission();
    }

    private ScrollView buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F5F7FB"));
        root.setPadding(dp(20), dp(28), dp(20), dp(28));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("MHTML 批量解包");
        title.setTextSize(22);
        title.setTextColor(Color.parseColor("#1F2937"));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleParams);
        Button settingsBtn = new Button(this);
        settingsBtn.setText("设置");
        settingsBtn.setOnClickListener(v -> openSettings());
        header.addView(settingsBtn);
        root.addView(header);

        TextView subtitle = new TextView(this);
        subtitle.setText("选择多个 .mht / .mhtml 文件，在手机本地解包为\n文件名.html + 同名资源文件夹，并打包成 ZIP 保存。");
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.parseColor("#6B7280"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(10), 0, dp(22));
        root.addView(subtitle);

        Button pickBtn = new Button(this);
        pickBtn.setText("选择 MHTML 文件");
        pickBtn.setOnClickListener(v -> openFiles());
        root.addView(pickBtn, matchWidth());

        countText = new TextView(this);
        countText.setText("尚未选择文件");
        countText.setTextSize(14);
        countText.setTextColor(Color.parseColor("#6B7280"));
        countText.setPadding(0, dp(16), 0, dp(8));
        root.addView(countText);

        listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        root.addView(listLayout);

        convertBtn = new Button(this);
        convertBtn.setText("开始解包");
        convertBtn.setEnabled(false);
        convertBtn.setOnClickListener(v -> startConvert());
        root.addView(convertBtn, matchWidth());

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(ProgressBar.GONE);
        root.addView(progressBar, matchWidth());

        statusText = new TextView(this);
        statusText.setText("");
        statusText.setTextSize(14);
        statusText.setPadding(0, dp(12), 0, dp(8));
        root.addView(statusText);

        saveBtn = new Button(this);
        saveBtn.setText("保存 ZIP 结果");
        saveBtn.setEnabled(false);
        saveBtn.setOnClickListener(v -> saveZip());
        root.addView(saveBtn, matchWidth());

        clearBtn = new Button(this);
        clearBtn.setText("清理 ZIP 结果");
        clearBtn.setOnClickListener(v -> clearZipResults());
        root.addView(clearBtn, matchWidth());

        TextView hint = new TextView(this);
        hint.setText("输出结构：\n文件名.html\n文件名/\n  …");
        hint.setTextSize(12);
        hint.setTextColor(Color.parseColor("#9CA3AF"));
        hint.setPadding(0, dp(20), 0, 0);
        root.addView(hint);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        return scroll;
    }

    private LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void openFiles() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_OPEN);
        } catch (Exception e) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_TREE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                Uri uri = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    treeUri = uri;
                    prefs.edit().putString(PREF_TREE_URI, uri.toString()).apply();
                    Toast.makeText(this, "已设置 ZIP 保存目录：" + treeDisplayName(uri),
                            Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(this, "无法获取该目录权限", Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }

        if (requestCode != REQUEST_OPEN || resultCode != RESULT_OK || data == null) {
            return;
        }

        if (data.getClipData() != null) {
            int count = data.getClipData().getItemCount();
            for (int i = 0; i < count; i++) {
                addUri(data.getClipData().getItemAt(i).getUri());
            }
        } else if (data.getData() != null) {
            addUri(data.getData());
        }
        renderList();
    }

    private void addUri(Uri uri) {
        String name = displayName(uri);
        if (name == null) {
            name = "mht-file-" + (selectedUris.size() + 1) + ".mhtml";
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".mht") && !lower.endsWith(".mhtml") && !lower.endsWith(".mime")) {
            Toast.makeText(this, "已忽略：" + name, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // 某些文件管理器不支持持久化授权，当前会话仍可读
        }
        selectedUris.add(uri);
        selectedNames.add(name);
    }

    private String displayName(Uri uri) {
        Cursor cursor = getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
        if (cursor == null) {
            return null;
        }
        try {
            if (cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    return cursor.getString(idx);
                }
            }
        } finally {
            cursor.close();
        }
        return null;
    }

    private void renderList() {
        listLayout.removeAllViews();
        for (int i = 0; i < selectedNames.size(); i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            row.setBackgroundColor(Color.parseColor("#FFFFFF"));

            TextView name = new TextView(this);
            name.setText(selectedNames.get(i));
            name.setTextSize(13);
            name.setTextColor(Color.parseColor("#374151"));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(name, p);

            Button remove = new Button(this);
            remove.setText("移除");
            remove.setTextSize(12);
            remove.setOnClickListener(v -> {
                selectedUris.remove(index);
                selectedNames.remove(index);
                renderList();
            });
            row.addView(remove);
            listLayout.addView(row);
        }

        if (selectedUris.isEmpty()) {
            countText.setText("尚未选择文件");
            convertBtn.setEnabled(false);
            return;
        }
        long total = 0;
        for (Uri uri : selectedUris) {
            total += fileSize(uri);
        }
        countText.setText("已选择 " + selectedUris.size() + " 个文件 · 共 " + formatSize(total));
        convertBtn.setEnabled(true);
    }

    private long fileSize(Uri uri) {
        Cursor cursor = getContentResolver().query(
                uri, new String[]{OpenableColumns.SIZE}, null, null, null);
        if (cursor == null) {
            return 0;
        }
        try {
            if (cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    return cursor.getLong(idx);
                }
            }
        } finally {
            cursor.close();
        }
        return 0;
    }

    private void startConvert() {
        if (selectedUris.isEmpty()) {
            return;
        }
        convertBtn.setEnabled(false);
        saveBtn.setEnabled(false);
        progressBar.setVisibility(ProgressBar.VISIBLE);
        progressBar.setProgress(0);
        statusText.setText("正在解包，请稍候…");
        statusText.setTextColor(Color.parseColor("#2563EB"));

        final int total = selectedUris.size();
        executor.execute(() -> {
            try {
                File outDir = new File(getCacheDir(), "mhtml-output");
                if (!outDir.exists() && !outDir.mkdirs()) {
                    throw new IllegalStateException("无法创建输出目录");
                }
                File target = new File(outDir, "mhtml-unpacked-" + System.currentTimeMillis() + ".zip");
                Set<String> usedBases = new HashSet<>();
                final int[] success = {0};

                try (OutputStream fos = new FileOutputStream(target);
                     ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(fos))) {

                    for (int i = 0; i < total; i++) {
                        String base = uniqueBase(selectedNames.get(i), usedBases);
                        File staging = new File(getCacheDir(),
                                "staging/" + base + "_" + System.currentTimeMillis());
                        if (!staging.exists() && !staging.mkdirs()) {
                            throw new IllegalStateException("无法创建临时目录");
                        }

                        InputStream in = null;
                        try {
                            in = getContentResolver().openInputStream(selectedUris.get(i));
                            if (in == null) {
                                throw new IllegalStateException("无法读取文件");
                            }
                            MhtmlUnpacker.unpack(in, staging, selectedNames.get(i), base);
                            zipTree(staging, "", zos);
                            success[0]++;
                        } finally {
                            if (in != null) {
                                try {
                                    in.close();
                                } catch (IOException ignored) {
                                    // 忽略关闭异常
                                }
                            }
                            deleteRecursive(staging);
                        }

                        final int done = i + 1;
                        mainHandler.post(() -> {
                            progressBar.setProgress((int) (done * 100L / total));
                            statusText.setText("已处理 " + done + " / " + total);
                        });
                    }
                }

                final File finalZip = target;
                final int successCount = success[0];
                mainHandler.post(() -> {
                    zipFile = finalZip;
                    progressBar.setVisibility(ProgressBar.GONE);
                    convertBtn.setEnabled(true);
                    saveBtn.setEnabled(true);
                    statusText.setTextColor(Color.parseColor("#059669"));
                    statusText.setText("完成：" + successCount + " 个文件 · " + formatSize(finalZip.length()));
                });
            } catch (Throwable t) {
                final String message = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                mainHandler.post(() -> {
                    progressBar.setVisibility(ProgressBar.GONE);
                    convertBtn.setEnabled(true);
                    statusText.setTextColor(Color.parseColor("#DC2626"));
                    statusText.setText("失败：" + message);
                });
            }
        });
    }

    private void zipTree(File dir, String prefix, ZipOutputStream zos) throws IOException {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        Arrays.sort(children, Comparator.comparing(File::getName));
        for (File child : children) {
            String entryName = prefix + child.getName();
            if (child.isDirectory()) {
                zos.putNextEntry(new ZipEntry(entryName + "/"));
                zos.closeEntry();
                zipTree(child, entryName + "/", zos);
            } else {
                zos.putNextEntry(new ZipEntry(entryName));
                try (FileInputStream in = new FileInputStream(child)) {
                    byte[] buffer = new byte[16384];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
            }
        }
    }

    private void deleteRecursive(File file) {
        if (file == null) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursive(child);
            }
        }
        if (!file.delete()) {
            file.deleteOnExit();
        }
    }

    private void saveZip() {
        if (zipFile == null || !zipFile.exists()) {
            Toast.makeText(this, "请先解包生成 ZIP", Toast.LENGTH_SHORT).show();
            return;
        }
        if (treeUri == null) {
            Toast.makeText(this, "请先在右上角设置中选择保存位置", Toast.LENGTH_LONG).show();
            openSettings();
            return;
        }

        saveBtn.setEnabled(false);
        executor.execute(() -> {
            try {
                ContentResolver cr = getContentResolver();
                String treeId = DocumentsContract.getTreeDocumentId(treeUri);
                Uri parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId);
                String name = "mhtml-unpacked-" + System.currentTimeMillis() + ".zip";
                Uri doc = DocumentsContract.createDocument(cr, parent, "application/zip", name);
                if (doc == null) {
                    throw new IllegalStateException("无法在目标目录创建文件");
                }
                try (InputStream in = new FileInputStream(zipFile);
                     OutputStream out = cr.openOutputStream(doc, "w")) {
                    if (out == null) {
                        throw new IllegalStateException("无法写入目标文件");
                    }
                    byte[] buffer = new byte[16384];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        out.write(buffer, 0, len);
                    }
                }
                mainHandler.post(() -> {
                    saveBtn.setEnabled(true);
                    Toast.makeText(this, "已保存：" + name, Toast.LENGTH_SHORT).show();
                });
            } catch (Throwable t) {
                final String message = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                mainHandler.post(() -> {
                    saveBtn.setEnabled(true);
                    Toast.makeText(this, "保存失败：" + message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void clearZipResults() {
        File outDir = new File(getCacheDir(), "mhtml-output");
        File stagingRoot = new File(getCacheDir(), "staging");
        int count = 0;
        File[] zips = outDir.listFiles((dir, name) ->
                name.toLowerCase(Locale.ROOT).endsWith(".zip"));
        if (zips != null) {
            for (File file : zips) {
                if (file.delete()) {
                    count++;
                }
            }
        }
        deleteRecursive(stagingRoot);
        zipFile = null;
        saveBtn.setEnabled(false);
        String message = "已清理 " + count + " 个 ZIP 结果";
        statusText.setTextColor(Color.parseColor("#6B7280"));
        statusText.setText(message);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void openSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, pad);

        TextView current = new TextView(this);
        current.setText("当前 ZIP 保存位置：\n"
                + (treeUri == null ? "未设置" : treeDisplayName(treeUri)));
        current.setTextSize(14);
        current.setTextColor(Color.parseColor("#374151"));
        box.addView(current);

        Button choose = new Button(this);
        choose.setText("设置默认压缩包存放位置");
        choose.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try {
                startActivityForResult(intent, REQUEST_TREE);
            } catch (Exception e) {
                Toast.makeText(this, "无法打开目录选择器", Toast.LENGTH_SHORT).show();
            }
        });
        box.addView(choose, matchWidth());

        Button clear = new Button(this);
        clear.setText("清除默认位置");
        clear.setOnClickListener(v -> {
            treeUri = null;
            prefs.edit().remove(PREF_TREE_URI).apply();
            Toast.makeText(this, "已清除默认保存位置", Toast.LENGTH_SHORT).show();
        });
        box.addView(clear, matchWidth());

        Button perm = new Button(this);
        perm.setText("重新申请文件权限");
        perm.setOnClickListener(v -> requestStoragePermission());
        box.addView(perm, matchWidth());

        new AlertDialog.Builder(this)
                .setTitle("设置")
                .setView(box)
                .setPositiveButton("关闭", null)
                .show();
    }

    private void restoreTreeUri() {
        String saved = prefs.getString(PREF_TREE_URI, null);
        if (saved == null) {
            return;
        }
        try {
            Uri uri = Uri.parse(saved);
            boolean ok = false;
            for (UriPermission permission : getContentResolver().getPersistedUriPermissions()) {
                if (permission.getUri().equals(uri) && permission.isWritePermission()) {
                    ok = true;
                    break;
                }
            }
            if (ok) {
                treeUri = uri;
            } else {
                prefs.edit().remove(PREF_TREE_URI).apply();
            }
        } catch (Exception e) {
            prefs.edit().remove(PREF_TREE_URI).apply();
        }
    }

    private String treeDisplayName(Uri uri) {
        try {
            String id = DocumentsContract.getTreeDocumentId(uri);
            if (id == null) {
                return uri.toString();
            }
            String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
            String[] parts = path.split("/");
            return parts.length == 0 ? path : parts[parts.length - 1];
        } catch (Exception e) {
            return uri.toString();
        }
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT < 23) {
            return;
        }
        String[] permissions;
        if (Build.VERSION.SDK_INT <= 28) {
            permissions = new String[]{
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            };
        } else if (Build.VERSION.SDK_INT <= 32) {
            permissions = new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
        } else {
            Toast.makeText(this, "当前系统无需额外存储权限，选择保存目录即可授权",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        boolean needRequest = false;
        for (String permission : permissions) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                needRequest = true;
                break;
            }
        }
        if (needRequest) {
            requestPermissions(permissions, REQUEST_PERM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERM) {
            boolean granted = grantResults.length > 0;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    granted = false;
                    break;
                }
            }
            Toast.makeText(this,
                    granted ? "文件权限已授予" : "未授予权限，仍可通过文件选择器使用",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private String uniqueBase(String filename, Set<String> used) {
        String base = safeBase(filename);
        String candidate = base;
        int i = 2;
        while (used.contains(candidate.toLowerCase(Locale.ROOT))) {
            candidate = base + "_" + i;
            i++;
        }
        used.add(candidate.toLowerCase(Locale.ROOT));
        return candidate;
    }

    private String safeBase(String filename) {
        String base = filename.replaceAll("\\.[^.]+$", "");
        base = base.replaceAll("[\\\\/:*?\"<>|]+", "_").replaceAll("\\s+", "_").trim();
        if (base.isEmpty()) {
            base = "page";
        }
        return base;
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
