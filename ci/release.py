"""Release policy and GitHub API calls. Only the final job has contents:write."""
import argparse
import http.client
import json
import os
from pathlib import Path
import re
import time
from urllib import request, error

from upstream import number, require, digest, output, summary, variant

REPO = "Nirlvy/oppo-documents-for-hyperos"
PREFIX = "/repos/" + REPO
APK = "OPPO-Documents-HyperOS-{}.apk"


def headers():
    return {"Authorization": "Bearer " + os.environ["GH_TOKEN"], "Accept": "application/vnd.github+json",
            "User-Agent": "HyperOS-Documents-release", "Content-Type": "application/json"}


def api(path, method="GET", body=None, missing=False):
    data = json.dumps(body, ensure_ascii=False).encode() if body is not None else None
    req = request.Request("https://api.github.com" + PREFIX + path, data, headers(), method=method)
    try:
        with request.urlopen(req, timeout=45) as response:
            return json.load(response) if response.status != 204 else None
    except error.HTTPError as exc:
        if missing and exc.code == 404:
            return None
        raise RuntimeError(f"GitHub HTTP {exc.code} on {method} {path}") from None


def next_tag(version, latest):
    """Each upstream version gets at most one automatic stable release."""
    previous = re.fullmatch(r"v(\d+)\.(\d+)", latest["tag_name"])
    upstream = re.match(r"OPPO 文档 (\d+\.\d+\.\d+) · ", latest["name"])
    require(previous and upstream and not latest["draft"] and not latest["prerelease"],
            "Unrecognized latest release. Review the version policy.")
    if number(version) <= number(upstream[1]):
        return None
    return f"v{int(previous[1])}.{int(previous[2])+1}"


def plan(version, mode, event, repository, ref):
    require(mode in ("latest", "baseline", "16.x"), "Unknown mode")
    require(event in ("workflow_dispatch", "schedule"), "Unexpected workflow event")
    production = repository == REPO and ref == "refs/heads/main"
    tag = next_tag(version, api("/releases/latest")) if production and mode == "latest" else None
    run = event == "workflow_dispatch" or tag is not None
    output("build", str(run).lower())
    output("tag", tag or "")
    if tag:
        summary(f"上游 {version} 比正式版更新。通过全部测试后将发布 **{tag}**。")
    elif run:
        summary("手动回归测试。当前版本无需发布，保留现有 Release。")
    else:
        summary("没有新版本，跳过构建、测试和发布。")


def notes(tag, version, checksum, signed, commit):
    link = f"https://github.com/{REPO}"
    run = os.environ["GITHUB_RUN_ID"]
    return f"""适配版 {tag} 基于 [OPPO 文档 {version}]({variant(version)})，适用于 ARM64。沿用 v0.6 正式签名。

## 功能检查

[Android 模拟器测试]({link}/actions/runs/{run}) 已通过。检查覆盖四类新建、文稿保存与正文校验、首页工具、管理页、PDF 原文修改和副本回读、PDF 转 Excel 内容校验。小米扫一扫和 HyperOS 专属行为仍需真机验证。

[适配源码]({link}/tree/{commit}) · [构建说明]({link}/blob/{commit}/BUILD.md)

## SHA-256

- 正式 APK `{signed}`
- 原版 APK `{checksum}`
"""


def verify_asset(assets, name, size, checksum):
    require(len(assets) == 1, "Release must contain one APK")
    item = assets[0]
    require(item["name"] == name and item["state"] == "uploaded" and item["size"] == size and
            item["digest"] == "sha256:" + checksum, "Uploaded APK differs from checked build")


def upload(rid, path, checksum):
    endpoint = f"/releases/{rid}/assets"
    for attempt in range(4):
        assets = api(endpoint)
        if assets:
            item = assets[0]
            if (len(assets) == 1 and item["name"] == path.name and item["state"] == "starter"
                    and item["size"] == 0):
                api(f"/releases/assets/{item['id']}", "DELETE")
            else:
                verify_asset(assets, path.name, path.stat().st_size, checksum)
                return
        conn = http.client.HTTPSConnection("uploads.github.com", timeout=180)
        try:
            with path.open("rb") as f:
                conn.request("POST", PREFIX + endpoint + "?name=" + path.name, body=f,
                             headers={**headers(), "Content-Type": "application/vnd.android.package-archive",
                                      "Content-Length": str(path.stat().st_size)})
                response = conn.getresponse()
                if response.status == 201:
                    verify_asset([json.load(response)], path.name, path.stat().st_size, checksum)
                    return
                require(response.status in (422, 500, 502, 503, 504), f"Upload failed: {response.status}")
        except (OSError, http.client.HTTPException):
            pass
        finally:
            conn.close()
        time.sleep(3 * (attempt + 1))
    verify_asset(api(endpoint), path.name, path.stat().st_size, checksum)


def publish(version, tag, checksum, path, signed):
    require(os.environ["GITHUB_REPOSITORY"] == REPO and os.environ["GITHUB_REF"] == "refs/heads/main",
            "Only main in the upstream repository may publish")
    require(os.environ["MODE"] == "latest", "Only latest mode may publish")
    commit = os.environ["GITHUB_SHA"]
    require(re.fullmatch(r"[a-f0-9]{40}", commit) and re.fullmatch(r"[a-f0-9]{64}", checksum),
            "Invalid release identifiers")
    require(re.fullmatch(r"v\d+\.\d+", tag) and path.name == APK.format(tag[1:]), "Unexpected file or tag")
    require(digest(path) == signed, "Signed package changed")

    def current():
        require(api("/git/ref/heads/main")["object"]["sha"] == commit, "main moved while testing")
        require(next_tag(version, api("/releases/latest")) == tag, "Release state changed")
        require(api("/git/ref/tags/" + tag, missing=True) is None, "Tag already exists")

    current()
    title = f"OPPO 文档 {version} · HyperOS 适配版 {tag}"
    payload = dict(name=title, tag_name=tag, target_commitish=commit, draft=True, prerelease=False,
                   body=notes(tag, version, checksum, signed, commit))
    existing = [r for r in api("/releases?per_page=100") if r["tag_name"] == tag]
    require(len(existing) <= 1, "Ambiguous release state")
    if existing:
        draft = existing[0]
        require(draft["draft"] and draft["target_commitish"] == commit and draft["name"] == title
                and checksum in draft["body"] and draft["author"]["login"] == "github-actions[bot]",
                "Refusing to overwrite an existing release")
        draft = api(f"/releases/{draft['id']}", "PATCH", payload)
    else:
        draft = api("/releases", "POST", payload)
    rid = draft["id"]
    upload(rid, path, signed)
    verify_asset(api(f"/releases/{rid}/assets"), path.name, path.stat().st_size, signed)
    current()
    release = api(f"/releases/{rid}", "PATCH", {"draft": False, "prerelease": False, "make_latest": "true"})
    require(not release["draft"] and not release["prerelease"], "Release stayed unpublished")
    verify_asset(release["assets"], path.name, path.stat().st_size, signed)
    require(api("/git/ref/tags/" + tag)["object"]["sha"] == commit, "Unexpected release target")
    summary(f"已发布 [{tag}]({release['html_url']})，APK SHA-256 为 `{signed}`。")


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("task", choices=["plan", "publish"])
    args = cli.parse_args()
    env = os.environ
    if args.task == "plan":
        plan(env["VERSION"], env["MODE"], env["GITHUB_EVENT_NAME"],
             env["GITHUB_REPOSITORY"], env["GITHUB_REF"])
    else:
        publish(env["VERSION"], env["TAG"], env["CHECKSUM"], Path(env["SIGNED_PATH"]), env["SIGNED_SHA"])
