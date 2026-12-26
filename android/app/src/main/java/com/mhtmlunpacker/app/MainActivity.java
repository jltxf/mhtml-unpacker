package com.mhtmlunpacker.app;

import android.animation.LayoutTransition;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int MODE_MARKDOWN = 1;
    private static final int MODE_UNPACK = 0;
    private static final String PREF_EXPORT_ZIP = "export_zip";
    private static final String PREF_MD_IMAGE_ONLINE = "md_image_online";
    private static final String PREF_NAME = "html_tools";
    private static final String PREF_TREE_URI = "output_tree_uri";
    private static final int REQUEST_OPEN = 1001;
    private static final int REQUEST_PERM = 1003;
    private static final int REQUEST_RES_FOLDER = 1004;
    private static final int REQUEST_TREE = 1002;
    private Button clearBtn;
    private Button convertBtn;
    private TextView countText;
    private Button exportFolderBtn;
    private LinearLayout exportToggleCard;
    private Button exportZipBtn;
    private Button folderBtn;
    private TextView hintText;
    private LinearLayout listLayout;
    private Button mdImageLocalBtn;
    private Button mdImageOnlineBtn;
    private LinearLayout mdImageToggleCard;
    private Button pickBtn;
    private SharedPreferences prefs;
    private ProgressBar progressBar;
    private Uri resourceFolderUri;
    private TextView resourceText;
    private LinearLayout resultLayout;
    private TextView resultTitle;
    private Button saveBtn;
    private TextView statusText;
    private TextView subtitleText;
    private Button tabMarkdown;
    private Button tabUnpack;
    private TextView titleText;
    private Uri treeUri;
    private File unpackDir;
    private int mode = 0;
    private final List<Uri> selectedUris = new ArrayList();
    private final List<String> selectedNames = new ArrayList();
    private final List<File> mdFiles = new ArrayList();
    private final List<String> mdNames = new ArrayList();
    private final List<File> mdResourceDirs = new ArrayList();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private boolean addUri(Uri uri) {
        String strDisplayName = displayName(uri);
        if (strDisplayName == null) {
            StringBuilder sb = new StringBuilder();
            sb.append(this.mode == 0 ? "mht-file-" : "html-file-");
            sb.append(this.selectedUris.size() + 1);
            sb.append(this.mode == 0 ? ".mhtml" : ".html");
            strDisplayName = sb.toString();
        }
        String lowerCase = strDisplayName.toLowerCase(Locale.ROOT);
        if (this.mode != 0 ? lowerCase.endsWith(".html") || lowerCase.endsWith(".htm") || lowerCase.endsWith(".mhtml") || lowerCase.endsWith(".mht") || lowerCase.endsWith(".xhtml") : lowerCase.endsWith(".mht") || lowerCase.endsWith(".mhtml") || lowerCase.endsWith(".mime")) {
            try {
                getContentResolver().takePersistableUriPermission(uri, 1);
            } catch (Exception unused) {
            }
            this.selectedUris.add(uri);
            this.selectedNames.add(strDisplayName);
            return true;
        }
        Toast.makeText(this, "已忽略：" + strDisplayName, 0).show();
        return false;
    }

    private ScrollView buildUi() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(Color.parseColor("#F3F4F6"));
        linearLayout.setPadding(dp(16), dp(16), dp(16), dp(24));
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setBackground(heroGradient());
        linearLayout2.setPadding(dp(18), dp(18), dp(18), dp(18));
        linearLayout2.setLayoutParams(matchWidthMargin(0, 14));
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setGravity(16);
        TextView textView = new TextView(this);
        this.titleText = textView;
        textView.setText("HTML 工具箱");
        this.titleText.setTextSize(20.0f);
        this.titleText.setTextColor(-1);
        this.titleText.setTypeface(null, 1);
        this.titleText.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout3.addView(this.titleText);
        ImageView menuBtn = new ImageView(this);
        menuBtn.setImageResource(R.drawable.ic_menu_lines);
        menuBtn.setBackground(roundedBg(Color.parseColor("#40FFFFFF"), 14));
        menuBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        menuBtn.setClickable(true);
        menuBtn.setContentDescription("设置");
        menuBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda17(this));
        attachPressAnim(menuBtn);
        linearLayout3.addView(menuBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));
        linearLayout2.addView(linearLayout3);
        TextView textView2 = new TextView(this);
        textView2.setText("本地解包 · 格式转换 · 无需联网");
        textView2.setTextSize(12.0f);
        textView2.setTextColor(Color.parseColor("#DBEAFE"));
        textView2.setPadding(0, dp(6), 0, 0);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(0);
        linearLayout4.setBackground(roundedBg(-1, 12));
        linearLayout4.setPadding(dp(4), dp(4), dp(4), dp(4));
        linearLayout4.setLayoutParams(matchWidthMargin(0, 10));
        Button button2 = new Button(this);
        this.tabUnpack = button2;
        button2.setText("解包为 HTML");
        this.tabUnpack.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        this.tabUnpack.setOnClickListener(new MainActivity$$ExternalSyntheticLambda20(this));
        linearLayout4.addView(this.tabUnpack);
        Button button3 = new Button(this);
        this.tabMarkdown = button3;
        button3.setText("转为 Markdown");
        this.tabMarkdown.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        this.tabMarkdown.setOnClickListener(new MainActivity$$ExternalSyntheticLambda21(this));
        linearLayout4.addView(this.tabMarkdown);
        linearLayout.addView(linearLayout4);
        TextView textView3 = new TextView(this);
        this.subtitleText = textView3;
        textView3.setTextSize(12.0f);
        this.subtitleText.setTextColor(Color.parseColor("#6B7280"));
        this.subtitleText.setPadding(dp(4), 0, dp(4), dp(12));
        linearLayout.addView(this.subtitleText, matchWidth());
        LinearLayout linearLayout5 = new LinearLayout(this);
        linearLayout5.setOrientation(1);
        linearLayout5.setBackground(roundedBg(-1, 14));
        linearLayout5.setPadding(dp(14), dp(14), dp(14), dp(12));
        linearLayout5.setLayoutParams(matchWidthMargin(0, 12));
        Button button4 = new Button(this);
        this.pickBtn = button4;
        button4.setAllCaps(false);
        this.pickBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda22(this));
        linearLayout5.addView(this.pickBtn, matchWidth());
        Button button5 = new Button(this);
        this.folderBtn = button5;
        button5.setText("选择资源文件夹（可选）");
        this.folderBtn.setAllCaps(false);
        this.folderBtn.setTextColor(Color.parseColor("#374151"));
        this.folderBtn.setBackground(strokedBg(Color.parseColor("#D1D5DB"), -1, 1, 10));
        this.folderBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda23(this));
        linearLayout5.addView(this.folderBtn, matchWidthMargin(8, 0));
        TextView textView4 = new TextView(this);
        this.resourceText = textView4;
        textView4.setText("资源文件夹：未选择");
        this.resourceText.setTextSize(12.0f);
        this.resourceText.setTextColor(Color.parseColor("#9CA3AF"));
        this.resourceText.setPadding(dp(2), dp(8), dp(2), dp(2));
        linearLayout5.addView(this.resourceText);
        View view = new View(this);
        view.setBackgroundColor(Color.parseColor("#E5E7EB"));
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, 1));
        view.setPadding(0, dp(6), 0, dp(6));
        linearLayout5.addView(view);
        TextView textView5 = new TextView(this);
        this.countText = textView5;
        textView5.setText("尚未选择文件");
        this.countText.setTextSize(13.0f);
        this.countText.setTextColor(Color.parseColor("#6B7280"));
        this.countText.setPadding(dp(2), dp(8), dp(2), dp(4));
        linearLayout5.addView(this.countText);
        LinearLayout linearLayout6 = new LinearLayout(this);
        this.listLayout = linearLayout6;
        linearLayout6.setOrientation(1);
        enableListAnimations(linearLayout6);
        linearLayout5.addView(this.listLayout);
        linearLayout.addView(linearLayout5);
        LinearLayout linearLayout7 = new LinearLayout(this);
        this.exportToggleCard = linearLayout7;
        linearLayout7.setOrientation(1);
        this.exportToggleCard.setBackground(roundedBg(-1, 14));
        this.exportToggleCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        this.exportToggleCard.setLayoutParams(matchWidthMargin(0, 10));
        TextView textView6 = new TextView(this);
        textView6.setText("解包结果导出方式");
        textView6.setTextSize(12.0f);
        textView6.setTextColor(Color.parseColor("#6B7280"));
        textView6.setPadding(0, 0, 0, dp(8));
        this.exportToggleCard.addView(textView6);
        LinearLayout linearLayout8 = new LinearLayout(this);
        linearLayout8.setOrientation(0);
        linearLayout8.setBackground(roundedBg(Color.parseColor("#E5E7EB"), 10));
        linearLayout8.setPadding(dp(3), dp(3), dp(3), dp(3));
        Button button6 = new Button(this);
        this.exportZipBtn = button6;
        button6.setText("压缩为 ZIP");
        this.exportZipBtn.setAllCaps(false);
        this.exportZipBtn.setTextSize(13.0f);
        this.exportZipBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda24(this));
        this.exportZipBtn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout8.addView(this.exportZipBtn);
        Button button7 = new Button(this);
        this.exportFolderBtn = button7;
        button7.setText("文件夹（不压缩）");
        this.exportFolderBtn.setAllCaps(false);
        this.exportFolderBtn.setTextSize(13.0f);
        this.exportFolderBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda25(this));
        this.exportFolderBtn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout8.addView(this.exportFolderBtn);
        this.exportToggleCard.addView(linearLayout8);
        linearLayout.addView(this.exportToggleCard);
        // Markdown 图片引用方式统一放在设置页面，主界面不再重复展示
        Button button10 = new Button(this);
        this.convertBtn = button10;
        button10.setAllCaps(false);
        this.convertBtn.setTextSize(15.0f);
        this.convertBtn.setTextColor(-1);
        this.convertBtn.setTypeface(null, 1);
        this.convertBtn.setEnabled(false);
        this.convertBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda28(this));
        linearLayout.addView(this.convertBtn, matchWidthMargin(0, 10));
        ProgressBar progressBar = new ProgressBar(this, null, 16842872);
        this.progressBar = progressBar;
        progressBar.setMax(100);
        this.progressBar.setVisibility(8);
        linearLayout.addView(this.progressBar, matchWidthMargin(0, 2));
        TextView textView8 = new TextView(this);
        this.statusText = textView8;
        textView8.setText("");
        this.statusText.setTextSize(13.0f);
        this.statusText.setPadding(dp(4), dp(8), dp(4), dp(4));
        linearLayout.addView(this.statusText, matchWidth());
        TextView textView9 = new TextView(this);
        this.resultTitle = textView9;
        textView9.setText("转换结果");
        this.resultTitle.setTextSize(14.0f);
        this.resultTitle.setTextColor(Color.parseColor("#374151"));
        this.resultTitle.setTypeface(null, 1);
        this.resultTitle.setPadding(dp(4), dp(8), dp(4), dp(6));
        linearLayout.addView(this.resultTitle, matchWidth());
        LinearLayout linearLayout11 = new LinearLayout(this);
        this.resultLayout = linearLayout11;
        linearLayout11.setOrientation(1);
        enableListAnimations(linearLayout11);
        this.resultLayout.setBackground(roundedBg(-1, 14));
        this.resultLayout.setPadding(dp(8), dp(8), dp(8), dp(8));
        linearLayout.addView(this.resultLayout, matchWidthMargin(0, 10));
        Button button11 = new Button(this);
        this.saveBtn = button11;
        button11.setAllCaps(false);
        this.saveBtn.setTextSize(14.0f);
        this.saveBtn.setTextColor(-1);
        this.saveBtn.setEnabled(false);
        this.saveBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda18(this));
        linearLayout.addView(this.saveBtn, matchWidthMargin(0, 0));
        Button button12 = new Button(this);
        this.clearBtn = button12;
        button12.setText("清理结果");
        this.clearBtn.setAllCaps(false);
        this.clearBtn.setTextSize(13.0f);
        this.clearBtn.setTextColor(Color.parseColor("#DC2626"));
        this.clearBtn.setBackground(strokedBg(Color.parseColor("#FECACA"), -1, 1, 10));
        this.clearBtn.setOnClickListener(new MainActivity$$ExternalSyntheticLambda19(this));
        linearLayout.addView(this.clearBtn, matchWidthMargin(8, 0));
        TextView textView10 = new TextView(this);
        this.hintText = textView10;
        textView10.setTextSize(11.0f);
        this.hintText.setTextColor(Color.parseColor("#9CA3AF"));
        this.hintText.setPadding(dp(4), dp(14), dp(4), 0);
        linearLayout.addView(this.hintText, matchWidth());
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout);
        applyPressAnimation(scrollView);
        return scrollView;
    }

    private void clearResults() {
        int length;
        if (this.mode == 0) {
            File[] fileArrListFiles = new File(getCacheDir(), "mhtml-output").listFiles(new MainActivity$$ExternalSyntheticLambda15());
            if (fileArrListFiles != null) {
                length = 0;
                for (File file : fileArrListFiles) {
                    if (file.delete()) {
                        length++;
                    }
                }
            } else {
                length = 0;
            }
            File file2 = new File(getCacheDir(), "unpacked-folder");
            File[] fileArrListFiles2 = file2.listFiles();
            if (fileArrListFiles2 != null) {
                length += fileArrListFiles2.length;
            }
            deleteRecursive(file2);
            this.unpackDir = null;
        } else {
            File file3 = new File(getCacheDir(), "md-output");
            File[] fileArrListFiles3 = file3.listFiles();
            length = fileArrListFiles3 != null ? fileArrListFiles3.length : 0;
            deleteRecursive(file3);
            this.mdFiles.clear();
            this.mdNames.clear();
            this.mdResourceDirs.clear();
            renderResults();
        }
        deleteRecursive(new File(getCacheDir(), "staging"));
        this.saveBtn.setEnabled(false);
        String str = "已清理 " + length + " 个 " + (this.mode == 0 ? "ZIP" : "Markdown") + " 结果";
        this.statusText.setTextColor(Color.parseColor("#6B7280"));
        this.statusText.setText(str);
        Toast.makeText(this, str, 0).show();
    }

    private void closeQuietly(InputStream inputStream) {
        if (inputStream != null) {
            try {
                inputStream.close();
            } catch (IOException unused) {
            }
        }
    }

    private void copyLocalDir(File file, File file2) throws IOException {
        if (!file2.exists() && !file2.mkdirs()) {
            throw new IOException("无法创建目录：" + file2.getName());
        }
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return;
        }
        for (File file3 : fileArrListFiles) {
            File file4 = new File(file2, file3.getName());
            if (file3.isDirectory()) {
                copyLocalDir(file3, file4);
            } else {
                FileInputStream fileInputStream = new FileInputStream(file3);
                try {
                    FileOutputStream fileOutputStream = new FileOutputStream(file4);
                    try {
                        copyStream(fileInputStream, fileOutputStream);
                        fileOutputStream.close();
                        fileInputStream.close();
                    } catch (Throwable th) {
                        try {
                            fileOutputStream.close();
                        } catch (Throwable th2) {
                            th.addSuppressed(th2);
                        }
                        throw th;
                    }
                } catch (Throwable th3) {
                    try {
                        fileInputStream.close();
                    } catch (Throwable th4) {
                        th3.addSuppressed(th4);
                    }
                    throw th3;
                }
            }
        }
    }

    private void copyStream(InputStream inputStream, OutputStream outputStream) throws IOException {
        byte[] bArr = new byte[16384];
        while (true) {
            int i = inputStream.read(bArr);
            if (i == -1) {
                return;
            } else {
                outputStream.write(bArr, 0, i);
            }
        }
    }

    private void copyToTree(ContentResolver contentResolver, Uri uri, File file) throws IOException {
        copyToTree(contentResolver, uri, file, null, 0);
    }

    private void copyToTree(ContentResolver contentResolver, Uri uri, File file, int[] iArr, int i) throws IOException {
        Uri uriCreateDocument = DocumentsContract.createDocument(contentResolver, uri, file.isDirectory() ? "vnd.android.document/directory" : "application/octet-stream", file.getName());
        if (uriCreateDocument == null) {
            throw new IOException("无法创建：" + file.getName());
        }
        if (file.isDirectory()) {
            File[] fileArrListFiles = file.listFiles();
            if (fileArrListFiles != null) {
                Arrays.sort(fileArrListFiles, Comparator.comparing(File::getName));
                for (File file2 : fileArrListFiles) {
                    copyToTree(contentResolver, uriCreateDocument, file2, iArr, i);
                }
                return;
            }
            return;
        }
        FileInputStream fileInputStream = new FileInputStream(file);
        try {
            OutputStream outputStreamOpenOutputStream = contentResolver.openOutputStream(uriCreateDocument, "w");
            try {
                if (outputStreamOpenOutputStream == null) {
                    throw new IOException("无法写入：" + file.getName());
                }
                copyStream(fileInputStream, outputStreamOpenOutputStream);
                if (outputStreamOpenOutputStream != null) {
                    outputStreamOpenOutputStream.close();
                }
                fileInputStream.close();
                if (iArr != null) {
                    iArr[0] = iArr[0] + 1;
                }
            } catch (Throwable th) {
                if (outputStreamOpenOutputStream != null) {
                    try {
                        outputStreamOpenOutputStream.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                }
                throw th;
            }
        } catch (Throwable th3) {
            try {
                fileInputStream.close();
            } catch (Throwable th4) {
                th3.addSuppressed(th4);
            }
            throw th3;
        }
    }

    private int countFiles(File file) {
        if (file.isFile()) {
            return 1;
        }
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return 0;
        }
        int iCountFiles = 0;
        for (File file2 : fileArrListFiles) {
            iCountFiles += countFiles(file2);
        }
        return iCountFiles;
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

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }

    private boolean exportAsZip() {
        return this.prefs.getBoolean("export_zip", true);
    }

    private void exportMarkdown() {
        if (this.mdFiles.isEmpty()) {
            Toast.makeText(this, "请先转换生成 Markdown", 0).show();
        } else if (this.treeUri == null) {
            Toast.makeText(this, "请先在右上角设置中选择保存位置", 1).show();
            openSettings();
        } else {
            this.saveBtn.setEnabled(false);
            this.executor.execute(new MainActivity$$ExternalSyntheticLambda34(this));
        }
    }

    private void exportUnpackedFolder() {
        File file = this.unpackDir;
        if (file == null || !file.exists()) {
            Toast.makeText(this, "请先解包生成文件夹", 0).show();
            return;
        }
        if (this.treeUri == null) {
            Toast.makeText(this, "请先在右上角设置中选择保存位置", 1).show();
            openSettings();
        } else {
            this.saveBtn.setEnabled(false);
            postProgress(0, "正在统计文件，请稍候…");
            this.executor.execute(new MainActivity$$ExternalSyntheticLambda29(this));
        }
    }

    private String fileBadge(String str) {
        return isMhtmlName(str) ? "MHT" : "HTML";
    }

    private long fileSize(Uri uri) {
        int columnIndex;
        Cursor cursorQuery = getContentResolver().query(uri, new String[]{"_size"}, null, null, null);
        if (cursorQuery == null) {
            return 0L;
        }
        try {
            if (!cursorQuery.moveToFirst() || (columnIndex = cursorQuery.getColumnIndex("_size")) < 0 || cursorQuery.isNull(columnIndex)) {
                return 0L;
            }
            return cursorQuery.getLong(columnIndex);
        } finally {
            cursorQuery.close();
        }
    }

    private String formatSize(long j) {
        if (j >= 1024) {
            return j < 1048576 ? String.format(Locale.ROOT, "%.1f KB", Double.valueOf(j / 1024.0d)) : String.format(Locale.ROOT, "%.1f MB", Double.valueOf((j / 1024.0d) / 1024.0d));
        }
        return j + " B";
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        Uri data = intent.getData();
        if ("android.intent.action.SEND".equals(action) && data == null) {
            data = (Uri) intent.getParcelableExtra("android.intent.extra.STREAM");
        }
        if (("android.intent.action.VIEW".equals(action) || "android.intent.action.SEND".equals(action)) && data != null) {
            String strDisplayName = displayName(data);
            if (strDisplayName == null) {
                strDisplayName = "file";
            }
            String lowerCase = strDisplayName.toLowerCase(Locale.ROOT);
            switchMode((lowerCase.endsWith(".mht") || lowerCase.endsWith(".mhtml") || lowerCase.endsWith(".mime")) ? 0 : 1);
            if (addUri(data)) {
                renderList();
                this.statusText.setTextColor(Color.parseColor("#2563EB"));
                this.statusText.setText("已导入文件：" + strDisplayName + "（点击开始处理）");
            }
        }
    }

    private GradientDrawable heroGradient() {
        GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Color.parseColor("#2563EB"), Color.parseColor("#4F46E5")});
        gradientDrawable.setCornerRadius(dp(16));
        return gradientDrawable;
    }

    private boolean isMhtml(byte[] bArr) {
        String lowerCase = new String(bArr, 0, Math.min(bArr.length, 4096), StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        return lowerCase.contains("multipart/related") || lowerCase.contains("mime-version:") || lowerCase.contains("multipart/mixed");
    }

    private boolean isMhtmlName(String str) {
        String lowerCase = str.toLowerCase(Locale.ROOT);
        return lowerCase.endsWith(".mht") || lowerCase.endsWith(".mhtml") || lowerCase.endsWith(".mime");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$0(View view) {
        openSettings();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$1(View view) {
        switchMode(0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$10(View view) {
        saveResult();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$11(View view) {
        clearResults();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$2(View view) {
        switchMode(1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$3(View view) {
        openFiles();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$4(View view) {
        openResourceFolder();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$5(View view) {
        setExportZip(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$6(View view) {
        setExportZip(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$7(View view) {
        setMdImageOnline(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$8(View view) {
        setMdImageOnline(false);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$buildUi$9(View view) {
        startConvert();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$exportMarkdown$29(int i) {
        this.saveBtn.setEnabled(true);
        Toast.makeText(this, "已导出 " + i + " 个 Markdown 文件", 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$exportMarkdown$30() {
        File file;
        try {
            ContentResolver contentResolver = getContentResolver();
            Uri uriBuildDocumentUriUsingTree = DocumentsContract.buildDocumentUriUsingTree(this.treeUri, DocumentsContract.getTreeDocumentId(this.treeUri));
            int i = 0;
            for (int i2 = 0; i2 < this.mdFiles.size(); i2++) {
                Uri uriCreateDocument = DocumentsContract.createDocument(contentResolver, uriBuildDocumentUriUsingTree, "text/markdown", this.mdNames.get(i2));
                if (uriCreateDocument != null) {
                    FileInputStream fileInputStream = new FileInputStream(this.mdFiles.get(i2));
                    try {
                        OutputStream outputStreamOpenOutputStream = contentResolver.openOutputStream(uriCreateDocument, "w");
                        if (outputStreamOpenOutputStream == null) {
                            if (outputStreamOpenOutputStream != null) {
                                outputStreamOpenOutputStream.close();
                            }
                            fileInputStream.close();
                        } else {
                            try {
                                copyStream(fileInputStream, outputStreamOpenOutputStream);
                                i++;
                                if (outputStreamOpenOutputStream != null) {
                                    outputStreamOpenOutputStream.close();
                                }
                                fileInputStream.close();
                                if (i2 < this.mdResourceDirs.size() && (file = this.mdResourceDirs.get(i2)) != null && file.isDirectory()) {
                                    copyToTree(contentResolver, uriBuildDocumentUriUsingTree, file);
                                }
                            } catch (Throwable th) {
                                if (outputStreamOpenOutputStream != null) {
                                    try {
                                        outputStreamOpenOutputStream.close();
                                    } catch (Throwable th2) {
                                        th.addSuppressed(th2);
                                    }
                                }
                                throw th;
                            }
                        }
                    } catch (Throwable th3) {
                        try {
                            fileInputStream.close();
                        } catch (Throwable th4) {
                            th3.addSuppressed(th4);
                        }
                        throw th3;
                    }
                }
            }
            this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda11(this, i));
        } catch (Throwable th5) {
            postSaveFailure(th5);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$exportUnpackedFolder$26(int i, int[] iArr) {
        if (i > 0) {
            this.progressBar.setProgress((int) ((((long) iArr[0]) * 100) / ((long) i)));
        }
        this.statusText.setText("正在导出文件 " + iArr[0] + " / " + i + "…");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$exportUnpackedFolder$27(int i) {
        this.saveBtn.setEnabled(true);
        this.progressBar.setVisibility(8);
        this.statusText.setTextColor(Color.parseColor("#059669"));
        this.statusText.setText("已导出 " + i + " 项到目标目录");
        Toast.makeText(this, "已导出 " + i + " 项到目标目录", 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$exportUnpackedFolder$28() {
        try {
            ContentResolver contentResolver = getContentResolver();
            Uri uriBuildDocumentUriUsingTree = DocumentsContract.buildDocumentUriUsingTree(this.treeUri, DocumentsContract.getTreeDocumentId(this.treeUri));
            File[] fileArrListFiles = this.unpackDir.listFiles();
            if (fileArrListFiles == null) {
                throw new IllegalStateException("解包结果为空");
            }
            Arrays.sort(fileArrListFiles, Comparator.comparing(File::getName));
            int iCountFiles = countFiles(this.unpackDir);
            int[] iArr = {0};
            int i = 0;
            for (File file : fileArrListFiles) {
                copyToTree(contentResolver, uriBuildDocumentUriUsingTree, file, iArr, iCountFiles);
                i++;
                this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda12(this, iCountFiles, iArr));
            }
            this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda13(this, i));
        } catch (Throwable th) {
            postSaveFailure(th);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$openSettings$33(View view) {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT_TREE");
        intent.addFlags(67);
        try {
            startActivityForResult(intent, 1002);
        } catch (Exception unused) {
            Toast.makeText(this, "无法打开目录选择器", 0).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$openSettings$34(View view) {
        this.treeUri = null;
        this.prefs.edit().remove("output_tree_uri").apply();
        Toast.makeText(this, "已清除默认保存位置", 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$openSettings$35(CompoundButton compoundButton, boolean z) {
        setExportZip(z);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$openSettings$36(CompoundButton compoundButton, boolean z) {
        setMdImageOnline(z);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$openSettings$37(View view) {
        requestStoragePermission();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$postFailure$22(String str) {
        this.progressBar.setVisibility(8);
        this.convertBtn.setEnabled(true);
        this.statusText.setTextColor(Color.parseColor("#DC2626"));
        this.statusText.setText("失败：" + str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$postProgress$18(String str) {
        this.progressBar.setVisibility(0);
        this.statusText.setTextColor(Color.parseColor("#2563EB"));
        this.statusText.setText(str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$postSaveFailure$31(String str) {
        this.saveBtn.setEnabled(true);
        this.progressBar.setVisibility(8);
        this.statusText.setTextColor(Color.parseColor("#DC2626"));
        this.statusText.setText("保存失败：" + str);
        Toast.makeText(this, "保存失败：" + str, 1).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$renderList$12(int i, View view) {
        openPreview(this.selectedUris.get(i));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$renderList$13(int i, View view) {
        this.selectedUris.remove(i);
        this.selectedNames.remove(i);
        renderList();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$renderResults$14(int i, View view) {
        previewResult(i);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$saveUnpackedAsZip$23() {
        this.statusText.setText("正在保存 ZIP，请稍候…");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$saveUnpackedAsZip$24(String str, long j) {
        this.saveBtn.setEnabled(true);
        this.progressBar.setVisibility(8);
        this.statusText.setTextColor(Color.parseColor("#059669"));
        this.statusText.setText("已保存 ZIP：" + str + " · " + formatSize(j));
        StringBuilder sb = new StringBuilder("已保存 ZIP：");
        sb.append(str);
        Toast.makeText(this, sb.toString(), 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$saveUnpackedAsZip$25() {
        try {
            ContentResolver contentResolver = getContentResolver();
            Uri uriBuildDocumentUriUsingTree = DocumentsContract.buildDocumentUriUsingTree(this.treeUri, DocumentsContract.getTreeDocumentId(this.treeUri));
            File file = new File(getCacheDir(), "mhtml-output");
            if (!file.exists() && !file.mkdirs()) {
                throw new IllegalStateException("无法创建临时目录");
            }
            File[] fileArrListFiles = file.listFiles();
            if (fileArrListFiles != null) {
                for (File file2 : fileArrListFiles) {
                    deleteRecursive(file2);
                }
            }
            File file3 = new File(file, "mhtml-unpacked-" + System.currentTimeMillis() + ".zip");
            FileOutputStream fileOutputStream = new FileOutputStream(file3);
            try {
                ZipOutputStream zipOutputStream = new ZipOutputStream(new BufferedOutputStream(fileOutputStream));
                try {
                    zipTree(this.unpackDir, "", zipOutputStream);
                    zipOutputStream.close();
                    fileOutputStream.close();
                    this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda30(this));
                    String str = "mhtml-unpacked-" + System.currentTimeMillis() + ".zip";
                    Uri uriCreateDocument = DocumentsContract.createDocument(contentResolver, uriBuildDocumentUriUsingTree, "application/zip", str);
                    if (uriCreateDocument == null) {
                        throw new IllegalStateException("无法在目标目录创建文件");
                    }
                    FileInputStream fileInputStream = new FileInputStream(file3);
                    try {
                        OutputStream outputStreamOpenOutputStream = contentResolver.openOutputStream(uriCreateDocument, "w");
                        try {
                            if (outputStreamOpenOutputStream == null) {
                                throw new IllegalStateException("无法写入目标文件");
                            }
                            copyStream(fileInputStream, outputStreamOpenOutputStream);
                            if (outputStreamOpenOutputStream != null) {
                                outputStreamOpenOutputStream.close();
                            }
                            fileInputStream.close();
                            this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda31(this, str, file3.length()));
                        } catch (Throwable th) {
                            if (outputStreamOpenOutputStream != null) {
                                try {
                                    outputStreamOpenOutputStream.close();
                                } catch (Throwable th2) {
                                    th.addSuppressed(th2);
                                }
                            }
                            throw th;
                        }
                    } catch (Throwable th3) {
                        try {
                            fileInputStream.close();
                        } catch (Throwable th4) {
                            th3.addSuppressed(th4);
                        }
                        throw th3;
                    }
                } catch (Throwable th5) {
                    try {
                        zipOutputStream.close();
                    } catch (Throwable th6) {
                        th5.addSuppressed(th6);
                    }
                    throw th5;
                }
            } catch (Throwable th7) {
                try {
                    fileOutputStream.close();
                } catch (Throwable th8) {
                    th7.addSuppressed(th8);
                }
                throw th7;
            }
        } catch (Throwable th9) {
            postSaveFailure(th9);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$startMarkdown$19(int i, int i2) {
        this.progressBar.setProgress((int) ((((long) i) * 100) / ((long) i2)));
        this.statusText.setText("已处理 " + i + " / " + i2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$startMarkdown$20(List list, List list2, List list3, int i, boolean z) {
        this.mdFiles.clear();
        this.mdNames.clear();
        this.mdResourceDirs.clear();
        this.mdFiles.addAll(list);
        this.mdNames.addAll(list2);
        this.mdResourceDirs.addAll(list3);
        renderResults();
        this.progressBar.setVisibility(8);
        this.convertBtn.setEnabled(true);
        this.statusText.setTextColor(Color.parseColor("#059669"));
        TextView textView = this.statusText;
        StringBuilder sb = new StringBuilder("完成：");
        sb.append(i);
        sb.append(" 个文件已转换");
        sb.append(z ? "（图片为在线链接）" : "（图片已提取到本地文件夹）");
        textView.setText(sb.toString());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$startMarkdown$21(int i) {
        File file = null;
        String strConvert;
        try {
            File file2 = new File(getCacheDir(), "md-output");
            if (!file2.exists() && !file2.mkdirs()) {
                throw new IllegalStateException("无法创建输出目录");
            }
            File[] fileArrListFiles = file2.listFiles();
            int i2 = 0;
            if (fileArrListFiles != null) {
                for (File file3 : fileArrListFiles) {
                    deleteRecursive(file3);
                }
            }
            ArrayList arrayList = new ArrayList();
            ArrayList arrayList2 = new ArrayList();
            ArrayList arrayList3 = new ArrayList();
            HashSet hashSet = new HashSet();
            boolean zMdImageOnline = mdImageOnline();
            int i3 = 0;
            while (i2 < i) {
                String strUniqueBase = uniqueBase(this.selectedNames.get(i2), hashSet);
                InputStream inputStreamOpenInputStream = getContentResolver().openInputStream(this.selectedUris.get(i2));
                if (inputStreamOpenInputStream == null) {
                    throw new IllegalStateException("无法读取文件");
                }
                try {
                    byte[] all = HtmlToMarkdown.readAll(inputStreamOpenInputStream);
                    if (inputStreamOpenInputStream != null) {
                        inputStreamOpenInputStream.close();
                    }
                    String strResourceBaseUrl = "";
                    if (isMhtml(all)) {
                        File file4 = new File(getCacheDir(), "staging/" + strUniqueBase + "_" + System.currentTimeMillis());
                        if (!file4.exists() && !file4.mkdirs()) {
                            throw new IllegalStateException("无法创建临时目录");
                        }
                        if (zMdImageOnline) {
                            try {
                                MhtmlUnpacker.HtmlExtract htmlExtractExtractMainHtml = MhtmlUnpacker.extractMainHtml(new ByteArrayInputStream(all), file4);
                                strConvert = HtmlToMarkdown.convert(htmlExtractExtractMainHtml.bytes, htmlExtractExtractMainHtml.charset, "");
                                file = null;
                            } catch (Throwable th) {
                                deleteRecursive(file4);
                                throw th;
                            }
                        } else {
                            MhtmlUnpacker.unpack(new ByteArrayInputStream(all), file4, this.selectedNames.get(i2), strUniqueBase);
                            strConvert = HtmlToMarkdown.convert(readFile(new File(file4, strUniqueBase + ".html")), "UTF-8", "");
                            File file5 = new File(file4, strUniqueBase);
                            if (file5.isDirectory()) {
                                File file6 = new File(file2, strUniqueBase);
                                if (file6.exists()) {
                                    deleteRecursive(file6);
                                }
                                copyLocalDir(file5, file6);
                                file = file6.isDirectory() ? file6 : null;
                            }
                            deleteRecursive(file4);
                        }
                        deleteRecursive(file4);
                    } else {
                        if (!zMdImageOnline) {
                            strResourceBaseUrl = resourceBaseUrl();
                        }
                        file = null;
                        strConvert = HtmlToMarkdown.convert(all, null, strResourceBaseUrl);
                    }
                    String str = strUniqueBase + ".md";
                    File file7 = new File(file2, str);
                    FileOutputStream fileOutputStream = new FileOutputStream(file7);
                    try {
                        fileOutputStream.write(strConvert.getBytes(StandardCharsets.UTF_8));
                        fileOutputStream.close();
                        arrayList.add(file7);
                        ArrayList arrayList4 = arrayList2;
                        arrayList4.add(str);
                        ArrayList arrayList5 = arrayList3;
                        arrayList5.add(file);
                        i3++;
                        i2++;
                        this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda8(this, i2, i));
                        hashSet = hashSet;
                        arrayList3 = arrayList5;
                        arrayList2 = arrayList4;
                    } catch (Throwable th2) {
                        try {
                            fileOutputStream.close();
                            throw th2;
                        } catch (Throwable th3) {
                            th2.addSuppressed(th3);
                            throw th2;
                        }
                    }
                } catch (Throwable th4) {
                    if (inputStreamOpenInputStream == null) {
                        throw th4;
                    }
                    try {
                        inputStreamOpenInputStream.close();
                        throw th4;
                    } catch (Throwable th5) {
                        th4.addSuppressed(th5);
                        throw th4;
                    }
                }
            }
            this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda9(this, arrayList, arrayList2, arrayList3, i3, zMdImageOnline));
        } catch (Throwable th6) {
            postFailure(th6);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$startUnpack$15(int i, int i2, String str) {
        this.progressBar.setProgress((int) ((((long) i) * 100) / ((long) i2)));
        this.statusText.setText("已解包 " + i + " / " + i2 + "：" + str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$startUnpack$16(File file, int i) {
        this.unpackDir = file;
        this.progressBar.setVisibility(8);
        this.convertBtn.setEnabled(true);
        this.saveBtn.setEnabled(true);
        this.statusText.setTextColor(Color.parseColor("#059669"));
        this.statusText.setText("完成：" + i + " 个文件已解包。可切换导出方式后保存");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void lambda$startUnpack$17(int i) {
        try {
            File file = new File(getCacheDir(), "unpacked-folder");
            File[] fileArrListFiles = file.listFiles();
            if (fileArrListFiles != null) {
                for (File file2 : fileArrListFiles) {
                    deleteRecursive(file2);
                }
            }
            if (!file.exists() && !file.mkdirs()) {
                throw new IllegalStateException("无法创建输出目录");
            }
            HashSet hashSet = new HashSet();
            int[] iArr = {0};
            int i2 = 0;
            while (i2 < i) {
                String str = this.selectedNames.get(i2);
                postProgress(0, "正在解包：" + str);
                String strUniqueBase = uniqueBase(str, hashSet);
                InputStream inputStreamOpenInputStream = null;
                try {
                    inputStreamOpenInputStream = getContentResolver().openInputStream(this.selectedUris.get(i2));
                    if (inputStreamOpenInputStream == null) {
                        throw new IllegalStateException("无法读取文件");
                    }
                    MhtmlUnpacker.unpack(inputStreamOpenInputStream, file, str, strUniqueBase);
                    iArr[0] = iArr[0] + 1;
                    closeQuietly(inputStreamOpenInputStream);
                    i2++;
                    this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda6(this, i2, i, str));
                } catch (Throwable th) {
                    closeQuietly(inputStreamOpenInputStream);
                    throw th;
                }
            }
            this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda7(this, file, iArr[0]));
        } catch (Throwable th2) {
            postFailure(th2);
        }
    }

    private LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private LinearLayout.LayoutParams matchWidthMargin(int i, int i2) {
        LinearLayout.LayoutParams layoutParamsMatchWidth = matchWidth();
        layoutParamsMatchWidth.topMargin = dp(i);
        layoutParamsMatchWidth.bottomMargin = dp(i2);
        return layoutParamsMatchWidth;
    }

    private boolean mdImageOnline() {
        return this.prefs.getBoolean("md_image_online", true);
    }

    /** 默认 false：预览时由 WebView 直接打开原始文件，不做本地解码。 */
    private boolean localDecodePreview() {
        return this.prefs.getBoolean("preview_local_decode", false);
    }

    private void setLocalDecodePreview(boolean z) {
        this.prefs.edit().putBoolean("preview_local_decode", z).apply();
    }

    private void openFiles() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT");
        intent.addCategory("android.intent.category.OPENABLE");
        intent.setType("*/*");
        intent.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
        intent.addFlags(65);
        try {
            startActivityForResult(intent, 1001);
        } catch (Exception unused) {
            Toast.makeText(this, "无法打开文件选择器", 0).show();
        }
    }

    private void openPreview(Uri uri) {
        Intent intent = new Intent(this, (Class<?>) PreviewActivity.class);
        intent.setData(uri);
        intent.addFlags(1);
        try {
            startActivity(intent);
        } catch (Exception unused) {
            Toast.makeText(this, "无法打开预览", 0).show();
        }
    }

    private void openResourceFolder() {
        Intent intent = new Intent("android.intent.action.OPEN_DOCUMENT_TREE");
        intent.addFlags(65);
        try {
            startActivityForResult(intent, 1004);
        } catch (Exception unused) {
            Toast.makeText(this, "无法打开目录选择器", 0).show();
        }
    }

    /* ---------- 动画与设置面板组件 ---------- */

    private void attachPressAnim(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view, MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    view.animate().cancel();
                    view.animate().scaleX(0.94f).scaleY(0.94f).alpha(0.85f).setDuration(90).setInterpolator(new DecelerateInterpolator()).start();
                } else if (ev.getActionMasked() == MotionEvent.ACTION_UP || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                    view.animate().cancel();
                    view.animate().scaleX(1.0f).scaleY(1.0f).alpha(1.0f).setDuration(240).setInterpolator(new OvershootInterpolator(1.4f)).start();
                }
                return false;
            }
        });
    }

    private void applyPressAnimation(View v) {
        if (v instanceof Button || (v instanceof ImageView && v.isClickable())) {
            attachPressAnim(v);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                applyPressAnimation(g.getChildAt(i));
            }
        }
    }

    private void enableListAnimations(LinearLayout ll) {
        LayoutTransition lt = new LayoutTransition();
        lt.setDuration(220);
        lt.enableTransitionType(LayoutTransition.CHANGING);
        ll.setLayoutTransition(lt);
    }

    private void pulse(View v) {
        v.animate().cancel();
        v.setScaleX(0.90f);
        v.setScaleY(0.90f);
        v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(280).setInterpolator(new OvershootInterpolator(1.6f)).start();
    }

    private void animateBg(final Button b, int from, int to) {
        ValueAnimator va = ValueAnimator.ofArgb(from, to);
        va.setDuration(230);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator a) {
                int c = ((Integer) a.getAnimatedValue()).intValue();
                android.graphics.drawable.Drawable d = b.getBackground();
                if (d instanceof GradientDrawable) {
                    ((GradientDrawable) d).setColor(c);
                } else {
                    b.setBackgroundColor(c);
                }
            }
        });
        va.start();
    }

    private LinearLayout settingsCard(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(1);
        c.setBackground(roundedBg(-1, 16));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setLayoutParams(matchWidthMargin(0, 12));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(13.0f);
        t.setTextColor(Color.parseColor("#2563EB"));
        t.setTypeface(null, 1);
        c.addView(t);
        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#EEF2F7"));
        line.setLayoutParams(new LinearLayout.LayoutParams(-1, 1));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) line.getLayoutParams();
        lp.topMargin = dp(8);
        line.setLayoutParams(lp);
        c.addView(line);
        return c;
    }

    private TextView settingsCaption(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(11.0f);
        t.setTextColor(Color.parseColor("#9CA3AF"));
        t.setPadding(0, dp(4), 0, 0);
        return t;
    }

    private Button settingsButton(String text, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13.0f);
        if (primary) {
            b.setTextColor(-1);
            b.setBackground(roundedBg(Color.parseColor("#2563EB"), 10));
        } else {
            b.setTextColor(Color.parseColor("#374151"));
            b.setBackground(strokedBg(Color.parseColor("#D1D5DB"), -1, 1, 10));
        }
        b.setOnClickListener(l);
        return b;
    }

    private void addSwitchRow(LinearLayout parent, String label, String desc, boolean checked, CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(0);
        row.setGravity(16);
        row.setPadding(0, dp(10), 0, dp(2));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(14.0f);
        tv.setTextColor(Color.parseColor("#1F2937"));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        row.addView(tv);
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setThumbDrawable(getDrawable(R.drawable.switch_thumb));
        sw.setTrackDrawable(getDrawable(R.drawable.switch_track));
        sw.setOnCheckedChangeListener(l);
        attachPressAnim(sw);
        row.addView(sw);
        parent.addView(row, matchWidth());
        parent.addView(settingsCaption(desc));
    }

    private void openSettings() {
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(1);
        root.setBackgroundColor(Color.parseColor("#F3F4F6"));
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView header = new TextView(this);
        header.setText("设置");
        header.setTextSize(19.0f);
        header.setTextColor(Color.parseColor("#1F2937"));
        header.setTypeface(null, 1);
        root.addView(header);
        root.addView(settingsCaption("所有选项仅保存在本机"));

        LinearLayout c1 = settingsCard("保存位置");
        Uri uri = this.treeUri;
        TextView path = settingsCaption("当前：" + (uri == null ? "未设置" : treeDisplayName(uri)));
        path.setTextSize(12.0f);
        path.setTextColor(Color.parseColor("#6B7280"));
        c1.addView(path);
        c1.addView(settingsButton("设置默认结果存放位置", true, new MainActivity$$ExternalSyntheticLambda37(this)), matchWidthMargin(8, 6));
        c1.addView(settingsButton("清除默认位置", false, new MainActivity$$ExternalSyntheticLambda38(this)), matchWidth());
        root.addView(c1);

        LinearLayout c2 = settingsCard("预览方式");
        addSwitchRow(c2, "本地解码后预览", "关闭则由 WebView 直接打开原始文件（默认）", localDecodePreview(), new CompoundButton.OnCheckedChangeListener() {
            @Override // android.widget.CompoundButton.OnCheckedChangeListener
            public void onCheckedChanged(CompoundButton b, boolean z) {
                MainActivity.this.setLocalDecodePreview(z);
            }
        });
        root.addView(c2);

        LinearLayout c3 = settingsCard("解包结果导出方式");
        addSwitchRow(c3, "压缩为 ZIP 后导出", "关闭则直接导出解包文件夹", exportAsZip(), new MainActivity$$ExternalSyntheticLambda39(this));
        root.addView(c3);

        LinearLayout c4 = settingsCard("Markdown 图片引用方式");
        addSwitchRow(c4, "图片使用在线 URL", "关闭则提取到本地同名文件夹", mdImageOnline(), new MainActivity$$ExternalSyntheticLambda40(this));
        root.addView(c4);

        LinearLayout c5 = settingsCard("其他");
        c5.addView(settingsButton("重新申请文件权限", false, new MainActivity$$ExternalSyntheticLambda41(this)), matchWidthMargin(8, 0));
        root.addView(c5);

        LinearLayout c6 = settingsCard("关于");
        TextView aboutLine = settingsCaption("HTML工具箱 v" + appVersion() + " · 纯本地处理，不上传文件");
        aboutLine.setTextSize(12.0f);
        aboutLine.setTextColor(Color.parseColor("#6B7280"));
        c6.addView(aboutLine);
        c6.addView(settingsButton("关于本应用", false, new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.openAbout();
            }
        }), matchWidthMargin(8, 0));
        root.addView(c6);

        sv.addView(root);
        applyPressAnimation(root);
        new AlertDialog.Builder(this).setTitle("设置").setView(sv).setPositiveButton("关闭", (DialogInterface.OnClickListener) null).show();
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    /** 读取当前安装包 SHA-256 前 8 位，便于确认手机上装的是哪一个构建。 */
    private String buildTag() {
        try {
            java.io.InputStream in = new java.io.FileInputStream(getPackageCodePath());
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            in.close();
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                sb.append(String.format("%02x", digest[i] & 255));
            }
            return sb.toString();
        } catch (Exception e) {
            return "unknown";
        }
    }

    private void openAbout() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(1);
        box.setPadding(dp(20), dp(18), dp(20), dp(8));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(64), dp(64));
        iconLp.gravity = 17;
        iconLp.bottomMargin = dp(8);
        icon.setLayoutParams(iconLp);
        box.addView(icon);
        TextView title = new TextView(this);
        title.setText("HTML工具箱  v" + appVersion());
        title.setTextSize(18.0f);
        title.setTextColor(Color.parseColor("#1F2937"));
        title.setTypeface(null, 1);
        title.setGravity(17);
        box.addView(title);
        TextView body = new TextView(this);
        body.setText("纯本地的 MHTML / HTML 工具箱：解包为 HTML + 同名资源文件夹、转 Markdown、沉浸式预览与图片放大、ZIP / 文件夹导出、文件管理器预览与导入两个打开方式。\n\n"
                + "所有处理均在本机完成，不上传任何文件。\n"
                + "版本：" + appVersion() + "（构建 " + buildTag() + "）\n"
                + "包名：" + getPackageName() + "\n"
                + "最低系统：Android 5.0（API 21）\n"
                + "项目主页：https://github.com/jltxf/mhtml-unpacker");
        body.setTextSize(13.0f);
        body.setTextColor(Color.parseColor("#4B5563"));
        body.setLineSpacing(dp(2), 1.0f);
        body.setPadding(0, dp(12), 0, dp(8));
        box.addView(body);
        box.addView(settingsButton("打开项目主页（GitHub）", true, new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                try {
                    MainActivity.this.startActivity(new Intent("android.intent.action.VIEW", Uri.parse("https://github.com/jltxf/mhtml-unpacker")));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "无法打开浏览器", 0).show();
                }
            }
        }), matchWidth());
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        applyPressAnimation(box);
        new AlertDialog.Builder(this).setTitle("关于").setView(sv).setPositiveButton("关闭", (DialogInterface.OnClickListener) null).show();
    }

    private void postFailure(Throwable th) {
        this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda36(this, th.getMessage() == null ? th.getClass().getSimpleName() : th.getMessage()));
    }

    private void postProgress(int i, String str) {
        this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda14(this, str));
    }

    private void postSaveFailure(Throwable th) {
        this.mainHandler.post(new MainActivity$$ExternalSyntheticLambda10(this, th.getMessage() == null ? th.getClass().getSimpleName() : th.getMessage()));
    }

    private void previewResult(int i) {
        if (i < 0 || i >= this.mdFiles.size()) {
            return;
        }
        try {
            String str = new String(readFile(this.mdFiles.get(i)), StandardCharsets.UTF_8);
            if (str.length() > 20000) {
                str = str.substring(0, 20000) + "\n\n…（仅预览前 20000 字符）";
            }
            new AlertDialog.Builder(this).setTitle(this.mdNames.get(i)).setMessage(str).setPositiveButton("关闭", (DialogInterface.OnClickListener) null).show();
        } catch (Exception e) {
            Toast.makeText(this, "预览失败：" + e.getMessage(), 0).show();
        }
    }

    private byte[] readFile(File file) throws IOException {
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

    private LinearLayout createFileRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(0);
        row.setGravity(16);
        row.setPadding(dp(8), dp(6), dp(6), dp(6));
        row.setBackground(roundedBg(Color.parseColor("#F8FAFC"), 10));
        LinearLayout.LayoutParams lp = matchWidth();
        lp.bottomMargin = dp(6);
        row.setLayoutParams(lp);
        TextView badge = new TextView(this);
        badge.setTextSize(10.0f);
        badge.setTextColor(-1);
        badge.setTypeface(null, 1);
        badge.setPadding(dp(5), dp(2), dp(5), dp(2));
        row.addView(badge);
        TextView name = new TextView(this);
        name.setTextSize(13.0f);
        name.setTextColor(Color.parseColor("#2563EB"));
        name.setPadding(dp(4), dp(4), dp(4), dp(4));
        name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        name.setClickable(true);
        name.setOnClickListener(new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                int idx = MainActivity.this.listLayout.indexOfChild((View) v.getParent());
                if (idx >= 0 && idx < MainActivity.this.selectedUris.size()) {
                    MainActivity.this.openPreview(MainActivity.this.selectedUris.get(idx));
                }
            }
        });
        attachPressAnim(name);
        row.addView(name);
        Button remove = new Button(this);
        remove.setText("取消");
        remove.setTextSize(11.0f);
        remove.setAllCaps(false);
        remove.setTextColor(Color.parseColor("#DC2626"));
        remove.setBackground(strokedBg(Color.parseColor("#FECACA"), -1, 1, 8));
        remove.setPadding(dp(10), dp(2), dp(10), dp(2));
        remove.setOnClickListener(new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                int idx = MainActivity.this.listLayout.indexOfChild((View) v.getParent());
                if (idx >= 0 && idx < MainActivity.this.selectedUris.size()) {
                    MainActivity.this.selectedUris.remove(idx);
                    MainActivity.this.selectedNames.remove(idx);
                    MainActivity.this.renderList();
                }
            }
        });
        row.addView(remove);
        applyPressAnimation(row);
        return row;
    }

    private void bindFileRow(LinearLayout row) {
        int idx = this.listLayout.indexOfChild(row);
        if (idx < 0 || idx >= this.selectedNames.size()) {
            return;
        }
        String name = this.selectedNames.get(idx);
        TextView badge = (TextView) row.getChildAt(0);
        badge.setText(fileBadge(name));
        badge.setBackground(roundedBg(Color.parseColor(isMhtmlName(name) ? "#7C3AED" : "#2563EB"), 5));
        TextView tv = (TextView) row.getChildAt(1);
        tv.setText(name);
    }

    private void renderList() {
        int n = this.selectedNames.size();
        while (this.listLayout.getChildCount() > n) {
            this.listLayout.removeViewAt(this.listLayout.getChildCount() - 1);
        }
        while (this.listLayout.getChildCount() < n) {
            this.listLayout.addView(createFileRow());
        }
        for (int i = 0; i < n; i++) {
            bindFileRow((LinearLayout) this.listLayout.getChildAt(i));
        }
        if (this.selectedUris.isEmpty()) {
            this.countText.setText("尚未选择文件");
            this.convertBtn.setEnabled(false);
            return;
        }
        Iterator<Uri> it = this.selectedUris.iterator();
        long jFileSize = 0;
        while (it.hasNext()) {
            jFileSize += fileSize(it.next());
        }
        this.countText.setText("已选择 " + this.selectedUris.size() + " 个文件 · 共 " + formatSize(jFileSize));
        this.convertBtn.setEnabled(true);
    }

    private LinearLayout createResultRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(0);
        row.setGravity(16);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setBackground(roundedBg(Color.parseColor("#F8FAFC"), 10));
        LinearLayout.LayoutParams lp = matchWidth();
        lp.bottomMargin = dp(6);
        row.setLayoutParams(lp);
        TextView badge = new TextView(this);
        badge.setText("MD");
        badge.setTextSize(10.0f);
        badge.setTextColor(-1);
        badge.setTypeface(null, 1);
        badge.setBackground(roundedBg(Color.parseColor("#059669"), 5));
        badge.setPadding(dp(5), dp(2), dp(5), dp(2));
        row.addView(badge);
        TextView name = new TextView(this);
        name.setTextSize(13.0f);
        name.setTextColor(Color.parseColor("#059669"));
        name.setClickable(true);
        name.setOnClickListener(new View.OnClickListener() {
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                int idx = MainActivity.this.resultLayout.indexOfChild((View) v.getParent());
                if (idx >= 0 && idx < MainActivity.this.mdNames.size()) {
                    MainActivity.this.previewResult(idx);
                }
            }
        });
        attachPressAnim(name);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0f));
        row.addView(name);
        return row;
    }

    private void renderResults() {
        int n = this.mdNames.size();
        while (this.resultLayout.getChildCount() > n) {
            this.resultLayout.removeViewAt(this.resultLayout.getChildCount() - 1);
        }
        while (this.resultLayout.getChildCount() < n) {
            this.resultLayout.addView(createResultRow());
        }
        for (int i = 0; i < n; i++) {
            ((TextView) ((LinearLayout) this.resultLayout.getChildAt(i)).getChildAt(1)).setText("  " + this.mdNames.get(i));
        }
        if (this.mode == 1) {
            this.saveBtn.setEnabled(!this.mdFiles.isEmpty());
        }
    }

    private void requestStoragePermission() {
        String[] strArr;
        if (Build.VERSION.SDK_INT < 23) {
            return;
        }
        if (Build.VERSION.SDK_INT <= 28) {
            strArr = new String[]{"android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE"};
        } else if (Build.VERSION.SDK_INT > 32) {
            return;
        } else {
            strArr = new String[]{"android.permission.READ_EXTERNAL_STORAGE"};
        }
        for (String str : strArr) {
            if (checkSelfPermission(str) != 0) {
                requestPermissions(strArr, 1003);
                return;
            }
        }
    }

    private String resourceBaseUrl() {
        String strTreeDisplayName;
        Uri uri = this.resourceFolderUri;
        if (uri == null || (strTreeDisplayName = treeDisplayName(uri)) == null) {
            return "";
        }
        return strTreeDisplayName + "/";
    }

    private void restoreTreeUri() {
        String string = this.prefs.getString("output_tree_uri", null);
        if (string == null) {
            return;
        }
        try {
            Uri uri = Uri.parse(string);
            for (UriPermission uriPermission : getContentResolver().getPersistedUriPermissions()) {
                if (uriPermission.getUri().equals(uri) && uriPermission.isWritePermission()) {
                    this.treeUri = uri;
                }
            }
            this.prefs.edit().remove("output_tree_uri").apply();
        } catch (Exception unused) {
            this.prefs.edit().remove("output_tree_uri").apply();
        }
    }

    private GradientDrawable roundedBg(int i, int i2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(i2));
        return gradientDrawable;
    }

    private String safeBase(String str) {
        String strTrim = str.replaceAll("\\.[^.]+$", "").replaceAll("[\\\\/:*?\"<>|]+", "_").replaceAll("\\s+", "_").trim();
        return strTrim.isEmpty() ? "page" : strTrim;
    }

    private void saveResult() {
        if (this.mode != 0) {
            exportMarkdown();
            return;
        }
        File file = this.unpackDir;
        if (file == null || !file.exists()) {
            Toast.makeText(this, "请先解包生成结果", 0).show();
        } else if (exportAsZip()) {
            saveUnpackedAsZip();
        } else {
            exportUnpackedFolder();
        }
    }

    private void saveUnpackedAsZip() {
        if (this.treeUri == null) {
            Toast.makeText(this, "请先在右上角设置中选择保存位置", 1).show();
            openSettings();
        } else {
            this.saveBtn.setEnabled(false);
            postProgress(0, "正在压缩为 ZIP，请稍候…");
            this.executor.execute(new MainActivity$$ExternalSyntheticLambda35(this));
        }
    }

    private void setExportZip(boolean z) {
        this.prefs.edit().putBoolean("export_zip", z).apply();
        updateExportToggle();
        updateSaveButtonLabel();
        updateHintText();
    }

    private void setMdImageOnline(boolean z) {
        this.prefs.edit().putBoolean("md_image_online", z).apply();
        updateMdImageToggle();
        updateHintText();
    }

    private void startConvert() {
        if (this.selectedUris.isEmpty()) {
            return;
        }
        if (this.mode == 0) {
            startUnpack();
        } else {
            startMarkdown();
        }
    }

    private void startMarkdown() {
        this.convertBtn.setEnabled(false);
        this.saveBtn.setEnabled(false);
        this.progressBar.setVisibility(0);
        this.progressBar.setProgress(0);
        this.statusText.setTextColor(Color.parseColor("#2563EB"));
        this.statusText.setText("正在转换，请稍候…");
        this.executor.execute(new MainActivity$$ExternalSyntheticLambda16(this, this.selectedUris.size()));
    }

    private void startUnpack() {
        this.convertBtn.setEnabled(false);
        this.saveBtn.setEnabled(false);
        this.progressBar.setVisibility(0);
        this.progressBar.setProgress(0);
        this.statusText.setText("正在解包，请稍候…");
        this.statusText.setTextColor(Color.parseColor("#2563EB"));
        this.executor.execute(new MainActivity$$ExternalSyntheticLambda32(this, this.selectedUris.size()));
    }

    private GradientDrawable strokedBg(int i, int i2, int i3, int i4) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i2);
        gradientDrawable.setCornerRadius(dp(i4));
        gradientDrawable.setStroke(i3, i);
        return gradientDrawable;
    }

    private void styleExportToggle(Button button, boolean z) {
        int bg = Color.parseColor(z ? "#2563EB" : "#FFFFFF");
        button.setBackgroundColor(bg);
        button.setTextColor(Color.parseColor(z ? "#FFFFFF" : "#4B5563"));
        button.setTypeface(null, z ? 1 : 0);
        animateBg(button, Color.parseColor("#E5E7EB"), bg);
        if (z) {
            pulse(button);
        }
    }

    private void stylePrimaryButton(Button button, int i) {
        button.setBackground(roundedBg(i, 12));
        button.setPadding(dp(12), dp(10), dp(12), dp(10));
    }

    private void styleTab(Button button, boolean z, int i) {
        button.setAllCaps(false);
        button.setTextSize(13.0f);
        if (z) {
            button.setBackground(roundedBg(i, 9));
            button.setTextColor(-1);
            button.setTypeface(null, 1);
            animateBg(button, Color.parseColor("#E5E7EB"), i);
            pulse(button);
        } else {
            button.setBackground(new ColorDrawable(0));
            button.setTextColor(Color.parseColor("#6B7280"));
            button.setTypeface(null, 0);
        }
    }

    private void switchMode(int i) {
        this.mode = i;
        boolean z = i == 0;
        this.titleText.setText(z ? "HTML 工具箱 · 解包" : "HTML 工具箱 · 转 Markdown");
        this.subtitleText.setText(z ? "把 .mht / .mhtml 解包为「文件名.html + 同名资源文件夹」，打包成 ZIP 保存。\n点击文件名可预览原始内容。" : "把 HTML / MHTML 转成 Markdown，可保留资源文件夹中的相对引用。\n点击文件名可预览原始内容。");
        this.pickBtn.setText(z ? "选择 MHTML 文件（可多选）" : "选择 HTML / MHTML 文件（可多选）");
        stylePrimaryButton(this.pickBtn, Color.parseColor("#2563EB"));
        this.folderBtn.setVisibility(z ? 8 : 0);
        this.resourceText.setVisibility(z ? 8 : 0);
        this.convertBtn.setText(z ? "开始解包" : "开始转换");
        stylePrimaryButton(this.convertBtn, Color.parseColor(z ? "#2563EB" : "#7C3AED"));
        updateExportToggle();
        updateMdImageToggle();
        updateSaveButtonLabel();
        stylePrimaryButton(this.saveBtn, Color.parseColor(z ? "#059669" : "#7C3AED"));
        this.clearBtn.setText(z ? "清理解包结果" : "清理转换结果");
        this.resultTitle.setVisibility(z ? 8 : 0);
        this.resultLayout.setVisibility(z ? 8 : 0);
        updateHintText();
        styleTab(this.tabUnpack, z, Color.parseColor("#2563EB"));
        styleTab(this.tabMarkdown, !z, Color.parseColor("#7C3AED"));
        this.unpackDir = null;
        this.mdFiles.clear();
        this.mdNames.clear();
        this.mdResourceDirs.clear();
        this.saveBtn.setEnabled(false);
        renderResults();
        renderList();
        this.statusText.setText("");
    }

    private String treeDisplayName(Uri uri) {
        try {
            String treeDocumentId = DocumentsContract.getTreeDocumentId(uri);
            if (treeDocumentId == null) {
                return uri.toString();
            }
            if (treeDocumentId.contains(":")) {
                treeDocumentId = treeDocumentId.substring(treeDocumentId.indexOf(58) + 1);
            }
            String[] strArrSplit = treeDocumentId.split("/");
            return strArrSplit.length == 0 ? treeDocumentId : strArrSplit[strArrSplit.length - 1];
        } catch (Exception unused) {
            return uri.toString();
        }
    }

    private String uniqueBase(String str, Set<String> set) {
        String strSafeBase = safeBase(str);
        int i = 2;
        String str2 = strSafeBase;
        while (set.contains(str2.toLowerCase(Locale.ROOT))) {
            str2 = strSafeBase + "_" + i;
            i++;
        }
        set.add(str2.toLowerCase(Locale.ROOT));
        return str2;
    }

    private void updateExportToggle() {
        LinearLayout linearLayout = this.exportToggleCard;
        if (linearLayout == null) {
            return;
        }
        linearLayout.setVisibility(this.mode == 0 ? 0 : 8);
        boolean zExportAsZip = exportAsZip();
        styleExportToggle(this.exportZipBtn, zExportAsZip);
        styleExportToggle(this.exportFolderBtn, !zExportAsZip);
    }

    private void updateHintText() {
        if (this.mode == 0) {
            this.hintText.setText(exportAsZip() ? "导出方式：压缩为 ZIP（文件名.html + 同名文件夹，无外层父目录）。" : "导出方式：文件夹（文件名.html + 同名资源文件夹），不压缩。");
        } else {
            this.hintText.setText(mdImageOnline() ? "图片：在线 URL（MHT 转换时保留原始网络链接）。" : "图片：本地资源（MHT 转换时提取到同名文件夹并在 md 中引用）。");
        }
    }

    private void updateMdImageToggle() {
        // 设置入口已统一到设置页面，这里只同步底部提示文案
        updateHintText();
    }

    private void updateSaveButtonLabel() {
        if (this.mode == 0) {
            this.saveBtn.setText(exportAsZip() ? "保存 ZIP 结果" : "导出解包文件夹");
        } else {
            this.saveBtn.setText("导出 Markdown 结果");
        }
    }

    private void zipTree(File file, String str, ZipOutputStream zipOutputStream) throws IOException {
        File[] fileArrListFiles = file.listFiles();
        if (fileArrListFiles == null) {
            return;
        }
        Arrays.sort(fileArrListFiles, Comparator.comparing(File::getName));
        for (File file2 : fileArrListFiles) {
            String str2 = str + file2.getName();
            if (file2.isDirectory()) {
                zipOutputStream.putNextEntry(new ZipEntry(str2 + "/"));
                zipOutputStream.closeEntry();
                zipTree(file2, str2 + "/", zipOutputStream);
            } else {
                zipOutputStream.putNextEntry(new ZipEntry(str2));
                FileInputStream fileInputStream = new FileInputStream(file2);
                try {
                    byte[] bArr = new byte[16384];
                    while (true) {
                        int i = fileInputStream.read(bArr);
                        if (i == -1) {
                            break;
                        } else {
                            zipOutputStream.write(bArr, 0, i);
                        }
                    }
                    fileInputStream.close();
                    zipOutputStream.closeEntry();
                } catch (Throwable th) {
                    try {
                        fileInputStream.close();
                    } catch (Throwable th2) {
                        th.addSuppressed(th2);
                    }
                    throw th;
                }
            }
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i == 1002) {
            if (i2 != -1 || intent == null || intent.getData() == null) {
                return;
            }
            Uri data = intent.getData();
            try {
                getContentResolver().takePersistableUriPermission(data, 3);
                this.treeUri = data;
                this.prefs.edit().putString("output_tree_uri", data.toString()).apply();
                Toast.makeText(this, "已设置保存位置：" + treeDisplayName(data), 0).show();
                return;
            } catch (Exception unused) {
                Toast.makeText(this, "无法获取该目录权限", 0).show();
                return;
            }
        }
        if (i != 1004) {
            if (i == 1001 && i2 == -1 && intent != null) {
                if (intent.getClipData() != null) {
                    int itemCount = intent.getClipData().getItemCount();
                    for (int i3 = 0; i3 < itemCount; i3++) {
                        addUri(intent.getClipData().getItemAt(i3).getUri());
                    }
                } else if (intent.getData() != null) {
                    addUri(intent.getData());
                }
                renderList();
                return;
            }
            return;
        }
        if (i2 != -1 || intent == null || intent.getData() == null) {
            return;
        }
        Uri data2 = intent.getData();
        try {
            getContentResolver().takePersistableUriPermission(data2, 1);
            this.resourceFolderUri = data2;
            this.resourceText.setText("资源文件夹：" + treeDisplayName(data2));
            this.resourceText.setTextColor(Color.parseColor("#059669"));
        } catch (Exception unused2) {
            Toast.makeText(this, "无法获取资源文件夹权限", 0).show();
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        this.prefs = getSharedPreferences("html_tools", 0);
        restoreTreeUri();
        setContentView(buildUi());
        switchMode(0);
        requestStoragePermission();
        handleIncomingIntent(getIntent());
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        this.executor.shutdownNow();
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (i == 1003) {
            boolean z = iArr.length > 0;
            for (int i2 : iArr) {
                if (i2 != 0) {
                    z = false;
                    break;
                }
            }
            Toast.makeText(this, z ? "文件权限已授予" : "未授予权限，仍可通过文件选择器使用", 0).show();
        }
    }
}
