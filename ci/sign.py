"""Sign only the byte-for-byte candidate exercised by the emulator."""
import base64
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile

from release import APK, REPO
from upstream import digest, output, require, run_text, summary, verify

SIGNER = "fabf0367c9a4fb059ec2f697c5091283865fc894e6d370db3b45713ee917d0a3"


def payload(path):
    result = {}
    with zipfile.ZipFile(path) as apk:
        for entry in apk.infolist():
            if re.fullmatch(r"META-INF/[^/]+\.(RSA|DSA|EC|MF|SF)", entry.filename, re.I):
                continue
            require(entry.filename not in result, "Duplicate APK entry")
            with apk.open(entry) as f:
                result[entry.filename] = (entry.compress_type, hashlib.file_digest(f, "sha256").digest())
    return result


def sign(candidate, dest, bt, expected, version):
    encoded = os.environ.pop("KEYSTORE_B64")
    password = os.environ.pop("KEYSTORE_PASSWORD")
    require(digest(candidate) == expected, "Candidate changed since functional testing")
    require(verify(bt, candidate, upstream=False) == version, "Unexpected package version")
    apksigner = bt / "lib/apksigner.jar"
    with tempfile.TemporaryDirectory() as folder:
        key = Path(folder) / "release.p12"
        key.write_bytes(base64.b64decode(encoded, validate=True))
        key.chmod(0o600)
        subprocess.run(["java", "-jar", apksigner, "sign", "--ks", key, "--ks-pass", "env:STORE_PASS",
                        "--v4-signing-enabled", "false", "--out", dest, candidate],
                       env={**os.environ, "STORE_PASS": password}, check=True)
    certs = run_text("java", "-jar", apksigner, "verify", "--print-certs", dest)
    require(re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})", certs, re.M) == [SIGNER],
            "APK signer differs from the v0.6 release")
    require(verify(bt, dest, upstream=False) == version, "Signed version mismatch")
    subprocess.run([bt / ("zipalign.exe" if os.name == "nt" else "zipalign"), "-c", "-P", "16", "4", dest],
                   check=True)
    require(payload(candidate) == payload(dest), "Package payload changed during signing")
    return digest(dest)


if __name__ == "__main__":
    env = os.environ
    require(env["GITHUB_REPOSITORY"] == REPO and env["GITHUB_REF"] == "refs/heads/main"
            and env["MODE"] == "latest", "Signing requires the main release job")
    tag = env["TAG"]
    require(not tag or re.fullmatch(r"v\d+\.\d+", tag), "Invalid tag")
    apk = Path(APK.format(tag[1:])) if tag else Path("signature-check.apk")
    bt = Path(env["ANDROID_HOME"]) / "build-tools/35.0.0"
    value = sign(Path("candidate.apk"), apk, bt, env["TESTED_SHA"], env["VERSION"])
    summary("正式签名与 v0.6 一致，已核对测试包和签名后的应用内容。")
    if tag:
        output("path", apk.name)
        output("sha", value)
    else:
        apk.unlink()
        summary("本次仅验证签名，未新建 Release。")
