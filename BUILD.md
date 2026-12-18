# OPPO 文档适配与构建

## 适配版 v0.6

基于 17.1.32。准备原厂签名的 ARM64 APK，按下方「自动适配与本地试编译」步骤运行 `build --apk`。脚本会生成本地测试包。下方 `Rebuild.ps1` 使用的默认输入仍为 16.8.24。

在 HyperOS 4 真机验证了新建文字、表格、演示和 TXT，输入文字后保存到 Documents 并重新进入编辑，打开「我创建的文档」，以及在 PDF 上修改原有数字、保存副本和导出 Excel。未逐项验证扫描功能或大屏布局。

## 正式版 v0.5

原版为 16.8.24。要复现 v0.5 的补丁，请先切换到 [发布对应的源码提交](https://github.com/Nirlvy/oppo-documents-for-hyperos/tree/9ac7503f175c3eae8cf60e3374d619eb0d2c3808)。主分支还包含面向后续版本的适配。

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

## 自动适配与本地试编译

在 [Actions](https://github.com/Nirlvy/oppo-documents-for-hyperos/actions/workflows/upstream.yml) 点 **Run workflow**，选择下表中的模式。每天北京时间 10:17 的定时任务使用 `latest`。上游版本号没有高于当前正式版时跳过定时构建。手动运行会重新构建和测试，同版只核验签名，不新建 Release。

| 模式 | 原包 |
| --- | --- |
| `latest` | [APKMirror 订阅源](https://www.apkmirror.com/apk/oneplus-ltd/quick-preview/feed/) 中版本号最高的 Documents |
| `16.x` | 订阅源中版本号最高的 16 系列 |
| `baseline` | 固定 16.8.24，额外核对 `inputs.json` 中的原包摘要 |

用 Windows、PowerShell 7 和上述构建环境也可以在本机运行。设置好 `ANDROID_HOME`，并准备一份厂商签名的 ARM64 单 APK。

```powershell
python -m pip install -r requirements.txt
python -m unittest discover -s ci
python ci/upstream.py probe --mode latest
python ci/upstream.py build --apk .\input\o.apk
```

`probe` 只检查上游。`build --apk` 读取指定文件，也可用 `--sdk` 指定 SDK 路径。脚本在独立临时目录里构建，缺少的两个 JAR 会从 Maven Central 获取并按 `inputs.json` 核验。产物在 `dist/`。测试密钥会随临时目录删除，正式签名只在独立的发布任务中使用。

### 检查范围

- 下载后校验文件摘要，并用 Android SDK 检查原包签名、包名、版本号和架构。厂商证书 SHA-256 固定为 `b0a9bbfc05eee5e7d0a2c97c030586e15bb3301152078f54473bb82df6d8c818`。
- [Inspect.java](ci/Inspect.java) 从 DEX 的源文件名、类型、字段和方法签名识别混淆后的类名与资源编号，在临时目录内生成绑定。16 系列和 17 系列分别处理，遇到未知大版本、缺失字段或重复匹配会停止。
- [OppoPatch.java](ports/OppoPatch.java) 核对关键寄存器和修改次数。17 系列分别检查首页工具入口和全部工具页面，同时匹配普通及悬浮 PDF 工具栏。
- [manifest.py](ports/manifest.py) 精确移除 1 个 ColorOS 备份服务和 3 个厂商 AI 内容提供程序的注册。打包后对比 Android 解析出的组件列表，核对签名、ZIP 完整性、对齐、适配代码及 17 系列关键入口。仅上传测试 APK 到当次运行的 Artifacts，保留 14 天。
- 本地构建样本覆盖 16.8.24、16.8.36 和 17.1.32。镜像未收录的版本不会触发构建，镜像拒绝下载时可使用本地原包。

### 功能测试与发布条件

1. Windows 任务生成临时签名的候选 APK 和 SHA-256 摘要。每次运行单独保存候选包，失败的发布不会因为已有候选包而跳过下次检查。
2. [smoke.py](ci/smoke.py) 用三个独立的 Android 15 Google APIs 模拟器并行检查同一候选包。`tabs` 验证首页工具和管理页，`office` 打开文字、表格、演示、TXT 编辑器，向文稿输入数字，保存到 Documents 并解包读取 DOCX 正文。`pdf` 生成一页 PDF，修改已有数字，确认原件哈希不变，重新读取副本，并检查实际导出的 Excel 包含原文。任何一组遇到崩溃、无响应或超时都会阻止发布。脚本使用 `adb -e`，只用于一次性模拟器。
3. 只有原仓库 `main` 分支的 `latest` 运行可以进入发布任务。`16.x` 和 `baseline` 仅作回归测试。构建、测试和签名前核对同一个候选包的 SHA-256。正式密钥只交给 [sign.py](ci/sign.py)，签名后核对 v0.6 证书、包名、版本、对齐和所有非签名条目的内容。
4. [release.py](ci/release.py) 从最新正式版标题读取上游版本。只有上游版本号增加时才递增适配版号，例如 v0.6 之后为 v0.7。先创建草稿并上传一个正式 APK，校验文件名、字节数和 GitHub 返回的 SHA-256，再次确认主分支和版本未变化后才公开。已存在的标签和正式版不会被替换。

正式签名使用 GitHub 环境 `hyperos-release`，仅允许 `main` 部署。其中 `HYPEROS_KEYSTORE_B64` 和 `HYPEROS_KEYSTORE_PASSWORD` 仅存放在环境 Secrets 中。仓库自带的 `GITHUB_TOKEN` 仅在发布任务拥有 `contents: write`。模拟器不接触正式密钥，不能验证小米扫一扫、HyperOS 专属功能或真实设备的文件权限弹窗。
