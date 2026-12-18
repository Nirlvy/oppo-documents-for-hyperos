# OPPO Documents for HyperOS

OPPO 文档 16.8.24 的小米澎湃 OS 适配版。支持本地阅读和编辑 Office 文档、修改 PDF 原有文字，以及直接从 PDF 阅读页转换格式。此项目为非官方适配，原应用及商标归各自权利人所有。

**[下载最新版](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases/latest)** · [查看全部版本](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases)

每个版本的安装包和适配源码都放在 Releases。安装请选择文件名以 `.apk` 结尾的附件。需要自行构建时，请下载名称以 `-source.zip` 结尾的适配源码包，其中含构建脚本、依赖校验值和复现说明。GitHub 自动生成的 Source code 压缩包只包含仓库内的发布说明。

## 使用

| 功能 | 操作 |
| --- | --- |
| 修改 PDF 文字 | 打开 PDF，轻点页面显示底栏，进入「编辑文字」。按页查找并修改文字，点「应用」，最后点「保存副本」。 |
| 转换当前 PDF | 阅读页点「格式转换」，可选 Word、Excel、PPT 或图片。 |
| Office 与图片转换 | 首页「工具」支持 Office 转 PDF、图片转 PDF 及逐页导出 JPG。 |
| 扫描与识别 | 「工具」可调用小米扫一扫进行文档扫描、文字识别、拍照翻译及名片扫描。 |
| 保存文件 | 新建和本地转换默认保存到内部存储的 `Documents`。另存为可在内置面板选择位置。 |

## 兼容性

实测设备为小米 2605EPN8EC，澎湃 OS 4，Android 17，ARM64。其他机型尚未验证。应用包名为 `andes.oplus.documentsreader`，使用独立签名。已安装的同签名 v0.4 适配版可覆盖更新。若与原厂签名冲突，请先备份文档和草稿。

PDF 文字编辑支持能正确解码的横排文字。扫描件、轮廓字、部分特殊字体及加密或带数字签名的文件不支持直接修改。编辑结果生成独立副本，保留原文件。

Word 和 Excel 转换基于 Android 15 及以上的文字提取接口，复杂版式和表格可能无法还原。PPT 以每页一张图片的方式保留页面外观。部分 ColorOS 专有功能和云端 AI 服务不可用。

## 构建与许可

适配代码和构建说明见 Release 的源码附件。构建时需要自行准备对应版本的原始 APK。源码附件不含签名私钥。PDF 编辑使用 PdfBox-Android 和 Noto Sans SC，第三方许可随源码附件提供。
