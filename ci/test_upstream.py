import unittest
from unittest.mock import patch
import upstream as up


def feed(*versions):
    links = [f"<item><link>{up.BASE}documents-{v}-release/</link></item>" for v in versions]
    return "<rss><channel>" + "".join(links) + "</channel></rss>"


class UpstreamTests(unittest.TestCase):
    def test_numeric_order_and_branch(self):
        rss = feed("17-1-9", "16-8-36", "17-1-32", "16-8-24")
        self.assertEqual(up.latest(rss, "latest"), "17.1.32")
        self.assertEqual(up.latest(rss, "16.x"), "16.8.36")

    def test_rejects_invalid_feed(self):
        for rss in (feed(), feed("16-8-23"), feed("17-2-33").replace(up.BASE, "https://example.org/")):
            with self.assertRaises(ValueError):
                up.latest(rss, "latest")

    def test_redirect_policy(self):
        for url in ("http://www.apkmirror.com/", "https://www.apkmirror.com.example.org/",
                    "https://example.org@www.apkmirror.com/", "https://127.0.0.1/"):
            self.assertFalse(up.allowed(url))
        self.assertTrue(up.allowed("https://example.r2.cloudflarestorage.com/file"))

    def test_download_link(self):
        page = up.variant("17.1.32")
        body = '<a href="/other?key=x"></a><a href="download/?key=a&amp;x=b"></a>'
        self.assertEqual(up.link(page, body, page + "download/"), page + "download/?key=a&x=b")
        with self.assertRaises(ValueError):
            up.link(page, '<a href="//example.org/?key=x">', page + "download/")

    @patch("upstream.fetch")
    def test_pinned_hash_and_certificate(self, fetch):
        actual = up.HASHES["input/o.apk"]
        fetch.return_value = f"SHA-256: {up.CERT}\nSHA-256: {actual}"
        self.assertEqual(up.info(up.PINNED)[1], actual)
        for cert, sha in [(up.CERT, "0" * 64), ("0" * 64, actual)]:
            fetch.return_value = f"SHA-256: {cert}\nSHA-256: {sha}"
            with self.assertRaises(ValueError):
                up.info(up.PINNED)

    @patch("upstream.run_text")
    def test_package_certificate_and_version_must_match(self, command):
        good = f"Signer #1 certificate SHA-256 digest: {up.CERT}"
        badging = ("package: name='andes.oplus.documentsreader' versionCode='17001032' versionName='17.1.32'\n"
                   "native-code: 'arm64-v8a'")
        command.side_effect = [good, badging]
        self.assertEqual(up.verify(up.ROOT, "test"), "17.1.32")
        for cert, data in [(good.replace(up.CERT, "1"*64), badging), (good+"\n"+good, badging),
                           (good, badging.replace("andes", "other")), (good, badging.replace("17001032", "1")),
                           (good, badging.replace("arm64-v8a", "armeabi-v7a"))]:
            command.side_effect = [cert, data]
            with self.assertRaises(ValueError):
                up.verify(up.ROOT, "test")


if __name__ == "__main__":
    unittest.main()
