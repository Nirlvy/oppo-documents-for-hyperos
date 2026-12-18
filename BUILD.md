# OPPO 文档 16.8.24 小米适配 0.5

包名 andes.oplus.documentsreader。适配设备为小米 2605EPN8EC，澎湃 OS 4，Android 17。安装包 SHA-256 为 9afea828b56d90a6d23684afbad256273c0230cf2c5b514eb480c4d37ad122e3。

## 使用

- 打开 PDF，轻点页面调出底栏。在「格式转换」里选择 Word、Excel、PPT 或图片。前三项直接在本机处理当前 PDF，图片仍走阅读器原有入口。
- 点「编辑文字」，按页选择文本，修改后点「应用」。点页码可跳页，查找框筛选当前页。可以改多段，点「保存副本」会在内部存储 Documents 生成文件名带「-已编辑」的 PDF。若同名则自动编号，保留原件。打开新副本查看结果。
- 可编辑项来自 PDF 页面内容流中能正确解码的横排文字，按绘制命令划分，有时一行会拆成多段。保留原位置，新增字形会使用随包字体，较长内容自动横向缩放，过长则提示缩短。删除文字可清空输入框。该功能不适用于机密资料永久脱敏。
- 不支持扫描图片、轮廓字、嵌套在表单对象中的文字、部分特殊字体、受限制或带数字签名的 PDF。编辑输入上限 256 MB。不会对扫描件做 OCR 后回填。
- PDF 转 Word、Excel 提取可读文字，需要 Android 15 或更新版本。Excel 按文本行整理，第一列是页码。PPT 逐页嵌入图片。工具页还提供 Office 转 PDF、图片转 PDF、PDF 转图片以及小米扫一扫的扫描文档、文字识别、翻译、名片入口。
- 新建文稿、另存为与本地转换默认使用 Documents。原图像导出保留应用原有选项。草稿放在应用专用目录，原来已经存在的目录不自动搬迁。

## 编译

需要 PowerShell 7、JDK 21、Android SDK 平台 35、build-tools 35.0.0 和 Python 3.12。使用 python -m pip install -r requirements.txt 安装用于生成演示文稿主题的依赖。把原始 OPPO 16.8.24 APK 放在 input/o.apk，Maven Central 的 org.smali:dexlib2:2.5.2 与 com.google.guava:guava:32.0.1-jre 放在 tools/dexlib.jar 和 tools/guava.jar。inputs.json 提供输入校验值。

用 ./Rebuild.ps1 -Python python.exe 生成 port-o.apk。首次构建会创建本地密钥，密码用 Windows DPAPI 保存。未附带原始 APK、签名私钥、口令或手机数据。自行重建时如果证书不同，则无法直接覆盖本次签名的版本。

工具目录含 Maven Central 的 com.tom-roush:pdfbox-android:2.0.27.0 原始 AAR。ports/box.py 在构建时将类和资源移到独立命名空间，避免与应用已有的裁剪版冲突。SC-Regular.ttf 由 Google Fonts 的 Noto Sans SC 可变字体以 FontTools 4.58.5 固定字重 400 得到。相关许可及说明在 tools 目录。
