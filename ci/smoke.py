"""Functional checks for the disposable Android emulator. Never run against a personal device."""
from pathlib import Path
import hashlib
import re
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
import zipfile

APP = "andes.oplus.documentsreader"
MAIN = APP + "/.launcher.activity.MainActivity"
DOCS = "/sdcard/Documents/"
TOOLS = {"转换为 PDF", "转换为 Word", "转换为 Excel", "转换为 PPT", "图片转 PDF", "PDF 转图片",
         "扫描文档", "识别文字", "拍照翻译", "扫描名片"}


def adb(*args, timeout=50, check=True):
    return subprocess.run(["adb", "-e", *args], capture_output=True, text=True, timeout=timeout,
                          check=check, errors="replace").stdout.strip()


def shell(*args):
    return adb("shell", *args)


def require(ok, reason):
    if not ok:
        raise RuntimeError(reason)


def install(apk):
    require(shell("getprop", "ro.kernel.qemu") == "1", "Emulator required")
    require(not adb("shell", "pm", "path", APP, check=False), "Test requires a clean Android image")
    abi = shell("getprop", "ro.product.cpu.abilist")
    print("Emulator ABIs", abi, flush=True)
    require("arm64-v8a" in abi, "No ARM64 support on this image")
    require("Success" in adb("install", "-g", apk, timeout=180), "Installation failed")
    shell("cmd", "appops", "set", "--uid", APP, "MANAGE_EXTERNAL_STORAGE", "allow")
    shell("cmd", "locale", "set-app-locales", APP, "--user", "0", "--locales", "zh-CN")
    shell("logcat", "-c")
    # Wait for the launcher to finish its own first-run work before opening Documents.
    shell("wm", "size", "1080x2340")
    shell("wm", "density", "420")
    time.sleep(5)
    shell("am", "force-stop", APP)
    print(shell("am", "start", "-W", "-n", MAIN), flush=True)


def dump():
    data = shell("uiautomator", "dump", "/data/local/tmp/smoke.xml")
    if "dumped" not in data:
        return []
    xml = adb("exec-out", "cat", "/data/local/tmp/smoke.xml")
    return [n.attrib for n in ET.fromstring(xml).iter("node")]


def labels(nodes):
    return list(dict.fromkeys(v for n in nodes for v in (n.get("text"), n.get("content-desc")) if v))


def focus_window():
    # During transitions there can briefly be no focused window.
    return adb("shell", "dumpsys window | grep mCurrentFocus", check=False)


def views():
    focus = focus_window()
    if "Application Not Responding: com.google.android.apps.nexuslauncher" in focus:
        print("Restarting stalled emulator home screen", flush=True)
        shell("am", "force-stop", "com.google.android.apps.nexuslauncher")
        time.sleep(1)
    return [n for n in dump() if n["package"] == APP]


def matching(nodes, *names):
    return [n for n in nodes if n.get("enabled") == "true" and
            any(v in names for v in (n.get("text"), n.get("content-desc"),
                                     n.get("resource-id", "").split("/")[-1]))]


def healthy():
    crash = shell("logcat -b crash -d")
    require(APP not in crash and "FATAL EXCEPTION" not in crash, "Android process crashed")
    errors = shell("logcat -d -s LocalDocs:E ActivityManager:E")
    require("LocalDocs" not in errors and "ANR in " + APP not in errors, "Runtime error or ANR")


def wait_for(description, predicate, timeout=32):
    deadline = time.monotonic() + timeout
    nodes = []
    while time.monotonic() < deadline:
        healthy()
        nodes = views()
        if nodes and predicate(nodes):
            return nodes
        time.sleep(0.5)
    raise RuntimeError(f"Timeout waiting for {description}. Visible: {labels(nodes)[:32]}")


def tap(nodes, *names):
    found = matching(nodes, *names)
    require(found, f"Missing {names}. Visible: {labels(nodes)[:25]}")
    left, top, right, bottom = map(int, re.findall(r"\d+", found[0]["bounds"]))
    require(right > left and bottom > top, "Control is not visible")
    shell("input", "tap", str((left + right)//2), str((top + bottom)//2))
    time.sleep(.45)


def screen(*names, timeout=32):
    return wait_for(names, lambda nodes: all(matching(nodes, name) for name in names), timeout)


def passed(message):
    healthy()
    print("PASS", message, flush=True)


def home():
    shell("am", "start", "-W", "-n", MAIN)
    return screen("工具", "管理", "新建", timeout=55)


def verify_tabs():
    tap(home(), "tab_tool", "工具")
    tools = screen("转换为 Word", "转换为 PDF")
    visible = set(labels(tools))
    for _ in range(3):
        if TOOLS <= visible:
            break
        shell("input swipe 535 1730 535 620 450")
        visible.update(labels(views()))
    require(TOOLS <= visible, f"Missing tools: {sorted(TOOLS-visible)}")
    passed("首页 10 个工具入口")
    tap(tools, "tab_all", "管理")
    folder = screen("我创建的文档", "最近删除")
    require("私密保险箱" not in labels(folder), "Private vault is still present")
    tap(folder, "我创建的文档")
    wait_for("MyDocumentActivity", lambda _: "MyDocumentActivity" in focus_window())
    passed("管理页和我创建的文档")
    shell("input keyevent BACK")


def type_digits(value):
    # A fresh IME can lose key events from an entire string sent in one burst.
    require(value.isascii() and value.isdigit(), "Fixture must be numeric")
    for digit in value:
        shell("input", "keyevent", "KEYCODE_" + digit)
        time.sleep(.09)


def fill_digits(value, button):
    for _ in range(3):
        time.sleep(.7)
        shell("input keycombination 113 29")
        shell("input keyevent 67")
        type_digits(value)
        nodes = views()
        if any(n.get("text") == value and n.get("class", "").endswith("EditText") for n in nodes):
            tap(nodes, button)
            return
    raise RuntimeError("Editor did not receive the complete test input")


def save_word():
    # The sample must be written by the editor and read back as OOXML, not just appear on screen.
    type_digits("61528043")
    time.sleep(1)
    tap(screen("coui_toolbar_back_view"), "coui_toolbar_back_view")
    tap(screen("保存", "不保存"), "保存")
    dialog = screen("et_file_name", "buttonSave", "Documents")
    field = next(n for n in matching(dialog, "et_file_name") if n["class"].endswith("EditText"))
    tap([field], "et_file_name")
    fill_digits("82309164", "buttonSave")
    with tempfile.TemporaryDirectory() as tmp:
        doc = Path(tmp) / "created.docx"
        remote = DOCS + "82309164.docx"
        for _ in range(20):
            if shell("if test -s " + remote + "; then echo ready; fi") == "ready":
                break
            time.sleep(1)
        adb("pull", remote, str(doc))
        with zipfile.ZipFile(doc) as z:
            content = "".join(ET.fromstring(z.read("word/document.xml")).itertext())
            require("61528043" in content, "Saved document lacks entered text")
    passed("新建文稿写入 Documents，读取 DOCX 正文")


def test_new():
    for name, activity in [("文字", "AppFrameActivity_WP"), ("表格", "AppFrameActivity_SS"),
                           ("演示", "AppFrameActivity_PG"), ("TXT", "TxtPhoneActivity")]:
        tap(home(), "coui_floating_button_main_fab", "新建")
        tap(screen("文字", "表格", "演示", "TXT"), name)
        wait_for(name, lambda nodes: activity in focus_window() and
                 any("yozo_ui_" in n.get("resource-id", "") for n in nodes), timeout=75)
        time.sleep(1)
        require(activity in focus_window(), "Editor exited")
        passed("新建并打开 " + name)
        if name == "文字":
            save_word()
        shell("am", "force-stop", APP)


def sample_pdf():
    stream = b"BT /F1 22 Tf 40 720 Td (12345678) Tj ET\n"
    objects = [b"<< /Type /Catalog /Pages 2 0 R >>",
               b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
               b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
               b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
               b"<< /Length %d >>\nstream\n" % len(stream) + stream + b"endstream"]
    data = b"%PDF-1.4\n"
    offsets = []
    for pos, obj in enumerate(objects, 1):
        offsets.append(len(data))
        data += b"%d 0 obj\n" % pos + obj + b"\nendobj\n"
    xref = len(data)
    data += b"xref\n0 6\n0000000000 65535 f \n"
    data += b"".join(b"%010d 00000 n \n" % offset for offset in offsets)
    return data + b"trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % xref


def open_pdf(name):
    shell("am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "file://" + DOCS + name,
          "-t", "application/pdf", "-p", APP)
    return screen("格式转换", "编辑文字", timeout=60)


def pdf_roundtrip():
    with tempfile.TemporaryDirectory() as tmp:
        original = Path(tmp) / "HyperOSCheck.pdf"
        original.write_bytes(sample_pdf())
        shell("mkdir", "-p", DOCS)
        adb("push", str(original), DOCS + original.name)
        tap(open_pdf(original.name), "编辑文字")
        # Save is intentionally disabled until the first change.
        tap(screen("12345678", "编辑文字"), "12345678")
        screen("修改文字", "应用")
        fill_digits("02840655", "应用")
        tap(screen("保存副本"), "保存副本")
        tap(screen("已保存", "关闭", timeout=60), "关闭")
        require(shell("sha256sum", DOCS + original.name).split()[0] == hashlib.sha256(original.read_bytes()).hexdigest(),
                "The original document was modified")
        tap(screen("格式转换"), "格式转换")
        choices = screen("PDF 转 Word", "PDF 转 Excel", "PDF 转 PPT", "PDF 转图片")
        tap(choices, "PDF 转 Excel")
        tap(screen("已保存", "关闭", timeout=60), "关闭")
        sheet = Path(tmp) / "out.xlsx"
        adb("pull", DOCS + "HyperOSCheck.xlsx", str(sheet))
        with zipfile.ZipFile(sheet) as z:
            require(z.testzip() is None and any(b"12345678" in z.read(x) for x in z.namelist()
                    if x.startswith("xl/") and x.endswith(".xml")), "Excel lacks source content")
        passed("PDF 四种转换入口及 Excel 内容")
        shell("am", "force-stop", APP)
        tap(open_pdf("HyperOSCheck-已编辑.pdf"), "编辑文字")
        screen("02840655", "编辑文字")
        passed("保存并重新读取编辑过的 PDF，原件未改动")


def diagnose():
    for cmd in ("dumpsys window | grep mCurrentFocus", "logcat -b crash -d | tail -50",
                "logcat -d -s LocalDocs:E | tail -20"):
        print(adb("shell", cmd, check=False)[-4500:], flush=True)


if __name__ == "__main__":
    suites = {"tabs": verify_tabs, "office": test_new, "pdf": pdf_roundtrip}
    require(len(sys.argv) == 3 and sys.argv[2] in suites, "Expected an APK and a known test suite")
    install(sys.argv[1])
    time.sleep(3)
    try:
        suites[sys.argv[2]]()
        passed(sys.argv[2])
    except Exception:
        diagnose()
        raise
