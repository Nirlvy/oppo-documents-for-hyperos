import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import release
import smoke
from sign import payload
from smoke import sample_pdf

PREV = dict(name="OPPO 文档 17.1.32 · HyperOS 适配版 v0.6", tag_name="v0.6",
            draft=False, prerelease=False)
COMMIT = "f"*40
ENV = dict(GITHUB_REPOSITORY=release.REPO, GITHUB_REF="refs/heads/main", GITHUB_SHA=COMMIT,
           GITHUB_RUN_ID="123", MODE="latest")


class ReleaseTests(unittest.TestCase):
    def test_order(self):
        self.assertEqual(release.next_tag("17.1.33", PREV), "v0.7")
        self.assertIsNone(release.next_tag("16.8.36", PREV))
        self.assertIsNone(release.next_tag("17.1.32", PREV))
        self.assertEqual(release.next_tag("17.1.100", dict(PREV, tag_name="v0.9")), "v0.10")
        for change in [dict(draft=True), dict(prerelease=True), dict(name="unknown"), dict(tag_name="test")]:
            with self.assertRaises(ValueError):
                release.next_tag("17.1.34", dict(PREV, **change))

    @patch("release.summary")
    @patch("release.api", return_value=PREV)
    def test_planning(self, api, summary):
        for v, mode, event, expected in [
            ("17.1.32", "latest", "schedule", ("false", "")),
            ("17.1.33", "latest", "schedule", ("true", "v0.7")),
            ("17.1.32", "latest", "workflow_dispatch", ("true", "")),
            ("17.1.33", "16.x", "workflow_dispatch", ("true", "")),
            ("16.8.24", "baseline", "workflow_dispatch", ("true", "")),
        ]:
            outputs = {}
            with patch("release.output", side_effect=outputs.__setitem__):
                release.plan(v, mode, event, release.REPO, "refs/heads/main")
            self.assertEqual(outputs, {"build": expected[0], "tag": expected[1]})

    @patch("release.summary")
    @patch("release.api")
    def test_development_never_plans_release(self, api, summary):
        for repo, ref in [(release.REPO, "refs/heads/dev/audit"),
                          ("fork/oppo-documents-for-hyperos", "refs/heads/main"),
                          (release.REPO, "refs/tags/v0.6")]:
            for event in ("workflow_dispatch", "schedule"):
                with self.subTest(repo=repo, ref=ref, event=event):
                    outputs = {}
                    with patch("release.output", side_effect=outputs.__setitem__):
                        release.plan("17.1.33", "latest", event, repo, ref)
                    self.assertEqual(outputs, {
                        "build": str(event == "workflow_dispatch").lower(), "tag": ""
                    })
        api.assert_not_called()
        self.assertTrue(all("将发布" not in str(call) for call in summary.call_args_list))

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.file = Path(tmp.name) / "OPPO-Documents-HyperOS-0.7.apk"
        self.file.write_bytes(b"Test fixture")
        self.sha = release.digest(self.file)
        self.asset = dict(name=self.file.name, digest="sha256:"+self.sha,
                          state="uploaded", size=self.file.stat().st_size)

    def test_only_valid_apk(self):
        for bad in [[], [self.asset, self.asset], [dict(self.asset, name="other.apk")],
                    [dict(self.asset, state="starter")], [dict(self.asset, size=1)],
                    [dict(self.asset, digest="sha256:"+("0"*64))]]:
            with self.assertRaises(ValueError):
                release.verify_asset(bad, self.file.name, self.file.stat().st_size, self.sha)

    @patch.dict(os.environ, ENV)
    def test_release_guard(self):
        for change in [dict(GITHUB_REF="refs/heads/dev"), dict(GITHUB_REPOSITORY="other/repo"),
                       dict(MODE="baseline")]:
            with patch.dict(os.environ, change), patch("release.api") as api, self.assertRaises(ValueError):
                release.publish("17.1.33", "v0.7", "0"*64, self.file, self.sha)
            api.assert_not_called()
        with self.assertRaises(ValueError):
            release.publish("17.1.33", "v0.7", "0"*64, self.file, "1"*64)

    @patch.dict(os.environ, ENV)
    @patch("release.summary")
    @patch("release.upload")
    def test_draft_gate(self, upload, summary):
        for scenario in ["success", "stale", "missing", "bad_hash", "duplicate", "tag_exists"]:
            calls = []
            def fake(path, method="GET", body=None, missing=False):
                calls.append((path, method))
                if path == "/git/ref/heads/main":
                    stale = scenario == "stale" and ("/releases", "POST") in calls
                    return {"object": {"sha": "0"*40 if stale else COMMIT}}
                if path == "/releases/latest":
                    return PREV
                if path == "/git/ref/tags/v0.7":
                    if scenario == "tag_exists" or not missing:
                        return {"object": {"sha": COMMIT}}
                    return None
                if path == "/releases?per_page=100":
                    return [dict(tag_name="v0.7", draft=False)] if scenario == "duplicate" else []
                if (path, method) == ("/releases", "POST"):
                    self.assertTrue(body["draft"])
                    self.assertEqual(body["target_commitish"], COMMIT)
                    return {"id": 41}
                if path == "/releases/41/assets":
                    if scenario == "missing":
                        return []
                    if scenario == "bad_hash":
                        return [dict(self.asset, digest="wrong")]
                    return [self.asset]
                if (path, method) == ("/releases/41", "PATCH"):
                    self.assertFalse(body["draft"])
                    return dict(draft=False, prerelease=False, assets=[self.asset], html_url="release")
                raise AssertionError(path)

            args = ("17.1.33", "v0.7", "0"*64, self.file, self.sha)
            with patch("release.api", side_effect=fake):
                if scenario == "success":
                    release.publish(*args)
                    self.assertIn(("/releases/41", "PATCH"), calls)
                else:
                    with self.assertRaises(ValueError):
                        release.publish(*args)
                    self.assertNotIn(("/releases/41", "PATCH"), calls)

    def test_payload_comparison(self):
        with zipfile.ZipFile(self.file, "w") as z:
            z.writestr("classes.dex", b"example")
        original = payload(self.file)
        with zipfile.ZipFile(self.file, "a") as z:
            z.writestr("META-INF/CERT.RSA", b"signing block")
        self.assertEqual(payload(self.file), original)
        with zipfile.ZipFile(self.file, "a") as z:
            z.writestr("assets/extra", b"unexpected")
        self.assertNotEqual(payload(self.file), original)

    def test_fixture(self):
        pdf = sample_pdf()
        self.assertIn(b"(12345678)", pdf)
        xref = int(pdf.split(b"startxref\n")[1].splitlines()[0])
        self.assertTrue(pdf[xref:].startswith(b"xref\n0 6\n"))
        for index, row in enumerate(pdf[xref:].splitlines()[3:8], 1):
            self.assertTrue(pdf[int(row[:10]):].startswith(b"%d 0 obj" % index))

    @patch("smoke.time.sleep")
    @patch("smoke.shell")
    @patch("smoke.tap")
    @patch("smoke.views")
    def test_partial_keyboard_input_never_saved(self, views, tap, shell, sleep):
        def editor(text):
            return [{"class": "android.widget.EditText", "text": text}]
        views.side_effect = [editor("8230914"), editor("82309164")]
        smoke.fill_digits("82309164", "buttonSave")
        tap.assert_called_once_with(editor("82309164"), "buttonSave")
        tap.reset_mock()
        views.side_effect = [editor("123")] * 3
        with self.assertRaises(RuntimeError):
            smoke.fill_digits("12345678", "应用")
        tap.assert_not_called()

    @patch("smoke.shell", return_value="0")
    def test_physical_phone_is_rejected_before_install(self, shell):
        with self.assertRaisesRegex(RuntimeError, "Emulator required"):
            smoke.install("candidate.apk")
        shell.assert_called_once_with("getprop", "ro.kernel.qemu")


if __name__ == "__main__":
    unittest.main()
