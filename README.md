# OPPO Documents for HyperOS

面向小米澎湃 OS 的 OPPO 文档适配项目。支持本地阅读和编辑 Office 文档、修改 PDF 原有文字，以及直接从 PDF 阅读页转换格式。此项目为非官方适配，原应用及商标归各自权利人所有。

**[下载最新版](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases/latest)** · [查看全部版本](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases)

安装请在 Releases 下载 `.apk` 附件。适配源码和构建脚本在本仓库中，复现步骤见 [BUILD.md](BUILD.md)。[v0.5 对应源码](https://github.com/Nirlvy/oppo-documents-for-hyperos/tree/9ac7503f175c3eae8cf60e3374d619eb0d2c3808) 保留了发布时的补丁。

## 17.1.32 适配更新

- 在 HyperOS 使用普通页面转场，跳过 ColorOS 标题栏背景特效。修复新建和打开文档时闪退，以及「管理 → 我创建的文档」无法进入的问题。
- 修复首页工具列表和 PDF 悬浮工具栏。工具页显示 6 项转换工具和 4 项小米扫一扫入口，PDF 阅读页可直接编辑已有文字。
- 去掉手机和大屏布局中的私密保险箱入口，保留最近删除。移除 ColorOS 备份插件和 3 个厂商 AI 接口的组件注册。保留共享代码、文件加密和本地读写功能。
- 使用压缩的 DEX 文件。17.1.32 的适配包从约 179 MB 缩小至约 112 MB。

## 自动适配与发布

[GitHub Actions](https://github.com/Nirlvy/oppo-documents-for-hyperos/actions/workflows/upstream.yml) 每天北京时间 10:17 检查 APKMirror。发现比当前正式版更新的原包时，会核验厂商签名和版本，适配后在 Android 15 模拟器上运行功能检查。

检查覆盖四种新建、文稿保存和正文校验、工具页 10 项入口、管理页、PDF 原文修改和副本回读，以及 PDF 转 Excel 的实际内容。通过后自动使用 v0.6 同一证书签名并发布到 [Releases](https://github.com/Nirlvy/oppo-documents-for-hyperos/releases/latest)。检查失败时保留上一版。小米扫一扫、HyperOS 特有行为和大屏布局仍需真机验证。

日常安装请选择 Release 中的 APK。Actions 的 **Artifacts** 保留 14 天，内含临时签名的候选包，无法直接覆盖正式版。手动运行及本地测试见 [构建说明](BUILD.md#自动适配与本地试编译)。

## 使用

| 功能 | 操作 |
| --- | --- |
| 修改 PDF 文字 | 打开 PDF，轻点页面显示底栏，进入「编辑文字」。按页查找并修改文字，点「应用」，最后点「保存副本」。 |
| 转换当前 PDF | 阅读页点「格式转换」，可选 Word、Excel、PPT 或图片。 |
| Office 与图片转换 | 首页「工具」支持 Office 转 PDF、图片转 PDF 及逐页导出 JPG。 |
| 扫描与识别 | 「工具」可调用小米扫一扫进行文档扫描、文字识别、拍照翻译及名片扫描。 |
| 保存文件 | 新建和本地转换默认保存到内部存储的 `Documents`。另存为可在内置面板选择位置。 |

## 兼容性

实测设备为小米 2605EPN8EC，澎湃 OS 4，Android 17，ARM64。其他机型尚未验证。应用包名为 `andes.oplus.documentsreader`，使用独立签名。已安装同签名的适配版可覆盖更新。若与原厂签名或 Actions 临时签名冲突，请先备份文档和草稿。

PDF 文字编辑支持能正确解码的横排文字。扫描件、轮廓字、部分特殊字体及加密或带数字签名的文件不支持直接修改。编辑结果生成独立副本，保留原文件。

Word 和 Excel 转换基于 Android 15 及以上的文字提取接口，复杂版式和表格可能无法还原。PPT 以每页一张图片的方式保留页面外观。部分 ColorOS 专有功能和云端 AI 服务不可用。

## 构建与许可

适配逻辑见 [ports/OppoPatch.java](ports/OppoPatch.java)，PDF 编辑与转换代码在 [ports/o/local/oppo](ports/o/local/oppo)。本仓库不包含原版应用源码、原版 APK 或正式版签名私钥。PDF 编辑使用 PdfBox-Android 和 Noto Sans SC，第三方许可见 [tools](tools)。
