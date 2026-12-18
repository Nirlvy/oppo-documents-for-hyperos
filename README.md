# OPPO Documents for HyperOS

OPPO 文档 16.8.24 的小米澎湃 OS 适配版。支持本地阅读和编辑 Office 文档、修改 PDF 原有文字，以及直接从 PDF 阅读页转换格式。此项目为非官方适配，原应用及商标归各自权利人所有。

**[下载最新版](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases/latest)** · [查看全部版本](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases)

安装请在 Releases 下载 `.apk` 附件。适配源码和构建脚本在本仓库中，复现步骤见 [BUILD.md](BUILD.md)。[v0.5 对应源码](https://github.com/Nirlvy/oppo-documents-for-hyperos/tree/9ac7503f175c3eae8cf60e3374d619eb0d2c3808) 保留了发布时的补丁。

## 自动适配

[GitHub Actions](https://github.com/Nirlvy/oppo-documents-for-hyperos/actions/workflows/upstream.yml) 每天北京时间 10:17 检查 APKMirror 收录的最新版。发现新版后下载原包，核验厂商签名、包名和版本，重新识别工具页、PDF 菜单及保存路径，再编译测试包。遇到未知结构会停下并报告错误。

成功后在对应运行的 **Artifacts** 下载测试 APK，保留 14 天。测试包使用一次性签名，无法直接覆盖正式版或其他测试包。未经过真机验证的版本不会自动发布到 Releases。手动运行及本地测试见 [构建说明](BUILD.md#自动适配与本地试编译)。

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

适配逻辑见 [ports/OppoPatch.java](ports/OppoPatch.java)，PDF 编辑与转换代码在 [ports/o/local/oppo](ports/o/local/oppo)。本仓库不包含原版应用源码、原版 APK 或正式版签名私钥。PDF 编辑使用 PdfBox-Android 和 Noto Sans SC，第三方许可见 [tools](tools)。
