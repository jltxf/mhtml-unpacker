# MHTML 解包工具

批量把 MHTML（`.mht` / `.mhtml` / `.mime`）文件解包成 HTML 文件 + 同名资源文件夹的工具，纯本地处理，不联网。

包含两个版本：

| 目录 | 说明 |
|---|---|
| `web/` | 本地 Web APP（Flask），浏览器里批量上传、解包、打包 ZIP 下载 |
| `android/` | Android 原生 APP，手机上多选文件、本地解包、保存/分享 ZIP |

## 解包输出结构

以 `报告.mht` 为例，解包后：

```text
报告.html
报告/
  style.css
  app.js
  image1.png
  ...
```

`报告.html` 和资源文件夹直接位于 ZIP 根目录，无多余父文件夹。HTML 内的图片、CSS、脚本、CID 引用等链接会自动改写为本地路径。

## 支持能力

- `base64` / `quoted-printable` 解码
- 相对路径、绝对路径、CID（`cid:`）引用
- CSS `url()`、内联 `style`、`srcset`、`<base>` 标签处理
- 大文件流式处理（Android 版已验证 100MB+ 文件在 128MB 堆下不 OOM）
- 未嵌入的外部链接保持不变

## Web 版运行

```bash
cd web
pip install -r requirements.txt
python app.py
```

浏览器打开 `http://127.0.0.1:5000`。

## Android 版

直接用 Android Studio 打开 `android/` 编译，或使用现成的 `android/MHTML解包.apk`（Debug 签名，最低 Android 5.0）。

APP 功能：多选 MHTML 文件、右上角设置默认 ZIP 保存目录、保存 ZIP 结果、清理 APP 内的 ZIP 结果。

## 重新编译 Android APK

```bash
ANDROID_HOME=/opt/android-sdk ./gradlew -p android assembleDebug
```
