"""Discover and test-build OPPO Documents. No GitHub write access or release key required."""
import argparse
import hashlib
import html
import http.cookiejar
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import time
from urllib import error, parse, request
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BASE = "https://www.apkmirror.com/apk/oneplus-ltd/quick-preview/"
CERT = "b0a9bbfc05eee5e7d0a2c97c030586e15bb3301152078f54473bb82df6d8c818"
PACKAGE = "andes.oplus.documentsreader"
PINNED = "16.8.24"
LOCK = json.loads((ROOT / "inputs.json").read_text(encoding="utf-8"))
HASHES = {entry["path"]: entry["sha256"] for entry in LOCK}
JARS = {
    "tools/dexlib.jar": "org/smali/dexlib2/2.5.2/dexlib2-2.5.2.jar",
    "tools/guava.jar": "com/google/guava/guava/32.0.1-jre/guava-32.0.1-jre.jar",
}
MAVEN = "https://repo.maven.apache.org/maven2/"
LIMIT = 300 * 1024 * 1024


def require(condition, message):
    if not condition:
        raise ValueError(message)


def summary(line):
    print(line, flush=True)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
            print(line + "\n", file=f)


def output(key, value):
    if os.environ.get("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as f:
            print(f"{key}={value}", file=f)


def digest(file):
    with file.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def allowed(url):
    u = parse.urlsplit(url)
    return (u.scheme == "https" and u.username is None and u.port in (443, None)
            and (u.hostname in {"www.apkmirror.com", "repo.maven.apache.org"}
                 or (u.hostname or "").endswith(".r2.cloudflarestorage.com")))


class Redirect(request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        require(allowed(newurl), "Unexpected redirect host")
        return super().redirect_request(req, fp, code, msg, headers, newurl)


http = request.build_opener(Redirect(), request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
http.addheaders = [("User-Agent", "oppo-documents-for-hyperos/updater (+https://github.com/Nirlvy/oppo-documents-for-hyperos)")]


def fetch(url, path=None):
    require(allowed(url), "Unexpected download host")
    for attempt in range(3):
        try:
            with http.open(url, timeout=75) as r:
                if path is None:
                    data = r.read(3_000_001)
                    require(len(data) <= 3_000_000, "Unexpected metadata size")
                    return data.decode("utf-8")
                with path.open("wb") as f:
                    while block := r.read(1024 * 1024):
                        require(f.tell() + len(block) <= LIMIT, "Download size exceeded")
                        f.write(block)
                require(zipfile.is_zipfile(path), "Expected an APK or JAR archive")
                return
        except (error.URLError, TimeoutError, ConnectionError) as exc:
            code = getattr(exc, "code", None)
            if attempt == 2 or (code and code < 500):
                raise ValueError(f"Download failed on {parse.urlsplit(url).hostname} (HTTP {code or 'connection error'})") from None
            time.sleep(3 * (attempt + 1))


def number(version):
    require(re.fullmatch(r"[1-9]\d{0,2}\.\d{1,3}\.\d{1,3}", version), "Invalid version")
    return tuple(map(int, version.split(".")))


def latest(xml, mode):
    candidates = []
    for item in ET.fromstring(xml).findall("./channel/item"):
        link = item.findtext("link", "")
        match = re.fullmatch(re.escape(BASE) + r"documents-(\d{1,3}-\d{1,3}-\d{1,3})-release/", link)
        if match:
            v = match.group(1).replace("-", ".")
            if mode != "16.x" or number(v)[0] == 16:
                candidates.append(v)
    require(candidates, "No matching Documents release in the feed")
    v = max(candidates, key=number)
    require(number(v) >= number(PINNED), "Refusing to downgrade")
    return v


def variant(version):
    number(version)
    slug = "documents-" + version.replace(".", "-")
    return BASE + slug + "-release/" + slug + "-android-apk-download/"


def info(version):
    page = variant(version)
    data = fetch(page)
    values = re.findall(r"SHA-256: .*?([a-f0-9]{64})", data)
    require(len(values) == 2 and values[0] == CERT, "Unrecognized publisher or download page")
    if version == PINNED:
        require(values[1] == HASHES["input/o.apk"], "Baseline APK changed")
    return data, values[1]


def link(page, body, target):
    for raw in re.findall(r'href="([^"]+)"', body):
        url = parse.urljoin(page, html.unescape(raw))
        parts = parse.urlsplit(url)
        if parts.query and url.split("?")[0] == target:
            return url
    raise ValueError("Download link missing. Review mirror page layout or use --apk locally.")


def download(version, expected, dest):
    page = variant(version)
    data, checksum = info(version)
    require(checksum == expected, "Upstream file changed during build")
    button = link(page, data, page + "download/")
    direct = link(button, fetch(button), "https://www.apkmirror.com/wp-content/themes/APKMirror/download.php")
    fetch(direct, dest)
    require(digest(dest) == expected, "APK SHA-256 mismatch")


def run_text(*cmd):
    return subprocess.check_output(cmd, text=True, encoding="utf-8", errors="replace")


def verify(bt, path, upstream=True):
    certs = run_text("java", "-jar", bt / "lib/apksigner.jar", "verify", "--print-certs", path)
    actual = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})", certs, re.M)
    require(len(actual) == 1 and (actual[0] == CERT) == upstream, "Unexpected APK signer")
    manifest = run_text(bt / ("aapt.exe" if os.name == "nt" else "aapt"), "dump", "badging", path)
    match = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", manifest, re.M)
    require(match and match[1] == PACKAGE, "Unexpected APK package")
    require("native-code: 'arm64-v8a'" in manifest, "Unsupported ABI")
    a, b, c = number(match[3])
    require(int(match[2]) == a*1000000 + b*1000 + c, "Unexpected version code")
    require((a, b, c) >= number(PINNED), "Unsupported old version")
    return match[3]


def check_port(bt, raw, port, version):
    """Check the packaged code and Android's parsed component list, not just patch counts."""
    from collections import Counter
    from importlib.util import module_from_spec, spec_from_file_location
    spec = spec_from_file_location("port_manifest", ROOT / "ports/manifest.py")
    manifest = module_from_spec(spec)
    spec.loader.exec_module(manifest)

    def components(path):
        xml = run_text(bt / "aapt.exe", "dump", "xmltree", path, "AndroidManifest.xml")
        # Providers in <queries> only name authorities. They do not declare app components.
        xml = xml.partition("    E: application ")[2]
        blocks = re.findall(r"^      E: (activity|activity-alias|service|provider|receiver) [^\n]*\n((?:        [^\n]*\n)*)", xml, re.M)
        result = Counter()
        for tag, body in blocks:
            name = re.search(r'^        A: android:name\([^)]*\)="([^"]+)"', body, re.M)
            require(name, "Missing Android component name")
            result[(tag, name[1])] += 1
        return result

    before, after = components(raw), components(port)
    require(before - after == Counter(manifest.OMIT) and not after - before and after,
            "Unexpected manifest component changes")
    with zipfile.ZipFile(port) as apk:
        require(apk.testzip() is None and "classes9.dex" in apk.namelist(), "Damaged APK or missing patch")
        code = apk.read("classes9.dex")
        for symbol in (b"Llocal/oppo/PdfEntry;", b"Llocal/oppo/Routes;", b"Llocal/oppo/PdfEdit;",
                       b"Lcom/oplus/animation/OplusViewSeamless$AnimationCallback;",
                       b"Lcom/oplus/view/OplusViewBackgroundRenderEffect;"):
            require(symbol in code, "Missing compatibility code")
        if number(version)[0] == 17:
            seen = set()
            for index in range(1, 9):
                dex = apk.read("classes.dex" if index == 1 else f"classes{index}.dex")
                if b"Lcom/yozo/widget/option/OptionView;\0" in dex and b"addFloatingEdit\0" in dex:
                    seen.add("pdf")
                if b"DocToolsManager.kt\0" in dex and b"extendInPlace\0" in dex:
                    seen.add("launcher")
            require(seen == {"pdf", "launcher"}, "Missing floating PDF editor or launcher tools")


def prepare(stage):
    shutil.copytree(ROOT / "ports", stage / "ports", ignore=shutil.ignore_patterns("__pycache__", "*.pyc"))
    shutil.copy2(ROOT / "Rebuild.ps1", stage)
    (stage / "tools").mkdir()
    for name, sha in HASHES.items():
        if name == "input/o.apk":
            continue
        if name in JARS and not (ROOT / name).exists():
            fetch(MAVEN + JARS[name], stage / name)
        else:
            shutil.copyfile(ROOT / name, stage / name)
        require(digest(stage / name) == sha, f"Incorrect dependency {name}")


def compile_port(stage, sdk, version, checksum):
    # Only the temporary input digest changes. The repository's stable lock stays untouched.
    entries = [dict(e, sha256=checksum) if e["path"] == "input/o.apk" else e for e in LOCK]
    (stage / "inputs.json").write_text(json.dumps(entries), encoding="utf-8")
    cp = os.pathsep.join(["tools/dexlib.jar", "tools/guava.jar", "."])
    subprocess.run(["javac", "-encoding", "UTF-8", "-cp", cp, "-d", ".", ROOT / "ci/Inspect.java"],
                   cwd=stage, check=True)
    subprocess.run(["java", "-Xmx3g", "-cp", cp, "Inspect", "input/o.apk", version.split(".")[0],
                    "input/ci.properties", "ports/o/local/oppo/Bindings.java"], cwd=stage, check=True)
    subprocess.run(["pwsh", "-NoProfile", "-NonInteractive", "-File", "Rebuild.ps1",
                    "-Sdk", sdk, "-Python", sys.executable], cwd=stage, check=True)


def build(args):
    sdk = Path(args.sdk).resolve()
    bt = sdk / "build-tools/35.0.0"
    parent = ROOT / "build"
    parent.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=parent) as folder:
        stage = Path(folder)
        raw = stage / "input/o.apk"
        raw.parent.mkdir()
        if args.apk:
            shutil.copyfile(args.apk, raw)
        else:
            require(args.version and args.sha256, "Pass --apk or both --version and --sha256")
            download(args.version, args.sha256, raw)
        checksum = digest(raw)
        version = verify(bt, raw)
        if version == PINNED:
            require(checksum == HASHES["input/o.apk"], "Wrong baseline build")
        require(not args.version or args.version == version, "APK version mismatch")
        require(not args.sha256 or args.sha256 == checksum, "SHA-256 mismatch")
        summary(f"已核验原厂签名、包名和版本 **{version}**，原包 SHA-256 为 `{checksum}`。")
        prepare(stage)
        compile_port(stage, sdk, version, checksum)
        port = stage / "port-o.apk"
        require(verify(bt, port, upstream=False) == version, "Output version mismatch")
        subprocess.run([bt / "zipalign.exe", "-c", "-P", "16", "4", port], check=True)
        check_port(bt, raw, port, version)
        dest = ROOT / "dist" / filename(version, checksum)
        dest.parent.mkdir(exist_ok=True)
        shutil.copyfile(port, dest)
        output("sha256", digest(dest))
        output("filename", dest.name)
        summary(f"测试包 **{dest.name}** 已通过构建、签名和对齐检查。未验证真机功能，使用一次性签名，不能覆盖正式版。")
        summary(f"测试包 SHA-256 为 `{digest(dest)}`。")


def filename(version, checksum):
    revision = os.environ.get("GITHUB_SHA", "local")[:10]
    require(re.fullmatch(r"local|[a-f0-9]{10}", revision), "Invalid revision")
    return f"OPPO-Documents-{version}-HyperOS-test-{checksum[:10]}-{revision}.apk"


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("task", choices=["probe", "build"])
    cli.add_argument("--mode", choices=["latest", "16.x", "baseline"], default="latest")
    cli.add_argument("--sdk", default=os.environ.get("ANDROID_HOME"))
    cli.add_argument("--version")
    cli.add_argument("--sha256")
    cli.add_argument("--apk", type=Path, help="Local, unmodified manufacturer APK")
    args = cli.parse_args()
    if args.task == "probe":
        version = PINNED if args.mode == "baseline" else latest(fetch(BASE + "feed/"), args.mode)
        summary(f"检测到 [Documents {version}]({variant(version)})。")
        _, checksum = info(version)
        output("version", version)
        output("sha256", checksum)
        output("filename", filename(version, checksum))
    else:
        require(args.sdk, "Set ANDROID_HOME or pass --sdk")
        build(args)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, ET.ParseError, subprocess.CalledProcessError, OSError) as exc:
        summary("构建已停止。请检查上游下载、签名或补丁匹配结果。未发布任何 Release。")
        sys.exit(str(exc))
