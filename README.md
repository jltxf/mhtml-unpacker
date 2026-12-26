# mhtml-unpacker · HTML 工具箱

批量把 MHTML（`.mht` / `.mhtml` / `.mime`）解包成 HTML + 同名资源文件夹，以及把 HTML / MHTML 转换为 Markdown 的纯本地工具。全部处理在本机完成，不上传文件。

| 目录 | 说明 |
|---|---|
| `android/` | Android 原生 APP（HTML工具箱），多选文件、解包、转 Markdown、预览、保存/分享 ZIP |
| `web/` | 本地 Web APP（Flask），浏览器里批量上传、解包并打包 ZIP 下载 |

## 主要能力

- **解包为 HTML**：`报告.mht` → `报告.html` + `报告/` 资源目录，ZIP 根目录无多余父文件夹；自动改写 `src`/`href`/`srcset`/CSS `url()`/`@import`/CID 引用
- **转为 Markdown**：支持 HTML / MHTML，图片可选「在线 URL」或「提取到本地同名文件夹」两种引用方式；图片声明按资源类型使用固定标签——GIF 动图为 `![gif image](...)`，其余（png / webp / jpg / svg 等）为 `![img](...)`，不会把图片文件名（去掉扩展名的那一段）或 alt/title 写进方括号
- **预览**：点击结果文件名可在 APP 内预览 HTML，点击图片可放大查看
- **导出方式**：ZIP 压缩或文件夹（不压缩）直接导出；可设置默认保存位置（Android SAF 目录授权）
- **文件管理器「打开方式」两个选项**：打开 `.mht` / `.mhtml` / `.mime` / `.html` / `.htm` / `.xhtml` 时出现两个独立入口（详见下节）
- **预览方式设置**：设置里一行开关切换「本地解码后预览」与「WebView 直接打开」，默认 WebView 直接打开（详见下节）
- **解码与流式处理**：`base64` / `quoted-printable`、相对/绝对路径与 `cid:` 引用；大文件流式落盘，低内存占用

## 从文件管理器打开：预览 / 导入

在文件管理器里长按或点击 MHT / HTML 类文件，选择「打开方式」时会出现两个 HTML工具箱 入口：

| 打开方式 | 图标 | 行为 |
|---|---|---|
| **预览 MHT / HTML 文件** | 蓝色眼睛 | 直接进 WebView 预览（自动解析 MHTML 并还原资源），点击图片可放大；只读，不生成输出文件 |
| **导入 MHT / HTML 文件** | 绿色导入箭头 | 把文件加入主界面待处理列表，可继续解包、转 Markdown、导出 ZIP 或文件夹 |

实现要点：

- 两个 `activity-alias`（`OpenPreview` → `PreviewActivity`，`OpenImport` → `MainActivity`）在 `AndroidManifest.xml` 中各自注册 `ACTION_VIEW` / `ACTION_SEND`，带独立 `android:label` 与矢量图标（`res/drawable/ic_open_*.xml`），因此系统解析器把它们显示为两个可区分的选项；桌面启动器仍只有「HTML工具箱」一个图标。
- 两组 intent-filter 完全一致，确保任一匹配场景两个选项都会同时出现；覆盖 `text/html`、`application/xhtml+xml`、`application/x-mimearchive`、`multipart/related`、`message/rfc822`、`application/x-mht` 等 MIME，以及 `content` / `file` scheme 下的 `.html` / `.htm` / `.xhtml` / `.mhtml` / `.mht` / `.mime` 扩展名；对把 `.mht` 报成 `application/octet-stream` 的文件管理器也有扩展名限定的兜底 filter。
- 两个目标 Activity 均为 `singleTask` 并已实现 `onNewIntent`，重复打开不会堆积页面。

### 预览方式（设置）

设置面板新增「预览方式」一行：`本地解码后预览（关闭则默认由 WebView 直接打开文件）`，默认关闭。

| 模式 | 行为 |
|---|---|
| **WebView 直接打开（默认）** | 只把原始字节原样落到 `cache/webview_raw/`，不解析 MIME、不抽取资源、不改写链接、不注入脚本，交给 WebView 自行渲染；状态栏标注「未本地解码」，退出预览时清理缓存。http/https/data URI 直接 `loadUrl` |
| **本地解码后预览（勾选）** | 走 `MhtmlUnpacker.unpack` + `PreviewHtmlUtil.prepareForWebView`，还原 MHTML 资源目录、改写链接、注入图片点击放大脚本 |

开关存于 SharedPreferences `html_tools` 的 `preview_local_decode`（默认 `false`），应用内结果预览与「预览 MHT / HTML 文件」打开方式共用。注意：直接模式下 MHTML 的渲染取决于设备 WebView 自身对 MHTML 的支持；若显示成 MIME 原文或空白，勾选「本地解码后预览」即可。

### 界面与交互

- 主界面右上角为**三横线菜单按钮**，打开卡片式设置面板（保存位置 / 预览方式 / 解包结果导出方式 / Markdown 图片引用方式 / 其他 / 关于），开关为带滑动动画的 Switch；Markdown 图片引用方式只在设置页保留一处。设置页底部「关于」卡片可查看版本、包名、系统要求与项目主页，并可跳转 GitHub。
- 预览页**无标题栏与返回按钮**，WebView 全屏沉浸式；状态提示是半透明浮层，加载成功后自动淡出、失败时保留，按系统返回键退出。
- 待选文件列表行用「取消」按钮移除；预览使用**点击文件名**（无独立预览按钮，整行不再响应），结果列表同样点击文件名查看 Markdown。
- 动画：列表行增删为 LayoutTransition 淡入淡出 + 位移；按钮按下缩放回弹；模式/导出切换按钮颜色渐变 + 弹性脉冲；Switch 自定义 thumb/track 滑动动画。
- 应用图标为自绘的蓝色文档 + 解包箭头，提供 5 档 dpi PNG 与 Android 8+ 自适应图标，非默认机器人图标。

## Android 版构建

```bash
cd android
./gradlew assembleDebug
# 产物：android/app/build/outputs/apk/debug/app-debug.apk
```

包名 `com.mhtmlunpacker.app`，应用名「HTML工具箱」，最低 Android 5.0（API 21），目标 SDK 34，Java 17。已编译好的 Debug APK 位于 `android/HTML工具箱.apk`。

核心源码（`android/app/src/main/java/com/mhtmlunpacker/app/`）：

| 文件 | 职责 |
|---|---|
| `MainActivity.java` | 双模式主界面（解包 / 转 Markdown）、文件选择、设置、导出与结果列表 |
| `MhtmlUnpacker.java` | 流式 MIME 解析、资源落盘与 HTML 链接改写 |
| `HtmlToMarkdown.java` | HTML DOM 解析与 Markdown 渲染（标题、列表、表格、代码块、图片等） |
| `PreviewActivity.java` | WebView 预览与图片点击放大（JsBridge） |
| `PreviewHtmlUtil.java` | 预览页注入脚本与资源准备 |
| `ZipFileProvider.java` | 分享 ZIP 的 FileProvider |

## Web 版运行

```bash
cd web
python -m venv .venv
# Windows: .venv\Scripts\activate && pip install -r requirements.txt
# macOS/Linux: source .venv/bin/activate && pip install -r requirements.txt
python app.py
```

浏览器打开 `http://127.0.0.1:5000`。
