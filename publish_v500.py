# -*- coding: utf-8 -*-
"""v5.0.0：统一三仓库、推源码、发 Release。"""
import base64
import os
import sys
import time
import zipfile

import requests

ROOT = os.path.dirname(os.path.abspath(__file__))
TOK = open("/data/workspace/.gh_tok").read().strip()
H = {"Authorization": "Bearer " + TOK,
     "Accept": "application/vnd.github+json",
     "User-Agent": "launcher-v500"}
API = "https://api.github.com"
MAIN = "lyu323/unified-launcher"
TAG = "v5.0.0"
APK = os.path.join(ROOT, "out", "UnifiedLauncher-v5.0.0.apk")
SRCZIP = os.path.join(ROOT, "out", "UnifiedLauncher-v5.0.0-source.zip")

SKIP_DIRS = {"out", "classes", "dexout", "gen", "__pycache__", ".git"}
SKIP_EXT = {".apk", ".idsig", ".jks", ".keystore", ".log", ".pyc", ".zip"}
SKIP_FILES = {"res.zip", "base.apk", "work.apk", "aligned.apk",
              "publish_v500.py", ".gh_tok"}


def req(method, path, **kw):
    url = path if path.startswith("http") else API + path
    r = requests.request(method, url, headers=H, timeout=180, **kw)
    if r.status_code not in (200, 201, 202, 204):
        print("HTTP FAIL", method, url, r.status_code, r.text[:400])
        sys.exit(1)
    return r.json() if r.content else {}


def collect():
    files = {}
    for dp, dn, fs in os.walk(ROOT):
        dn[:] = [d for d in dn if d not in SKIP_DIRS]
        for f in fs:
            if f in SKIP_FILES or any(f.endswith(e) for e in SKIP_EXT):
                continue
            p = os.path.join(dp, f)
            rel = os.path.relpath(p, ROOT).replace(os.sep, "/")
            files[rel] = open(p, "rb").read()
    return files


def main():
    if not os.path.isfile(APK):
        print("缺少 APK")
        sys.exit(1)
    files = collect()
    print("推送文件数:", len(files))
    bad = [p for p in files if p.endswith((".jks", ".apk", ".idsig"))
           or "token" in p.lower() or "keystore" in p.lower()]
    print("敏感/二进制:", bad if bad else "0 项")

    with zipfile.ZipFile(SRCZIP, "w", zipfile.ZIP_DEFLATED) as z:
        for rel, data in sorted(files.items()):
            z.writestr("unified-launcher/" + rel, data)
    print("源码包:", os.path.getsize(SRCZIP), "字节")

    # ---- 主仓库：全量源码 ----
    base = "/repos/" + MAIN
    tree = []
    for path, data in sorted(files.items()):
        blob = req("POST", base + "/git/blobs", json={
            "content": base64.b64encode(data).decode("ascii"),
            "encoding": "base64"})
        tree.append({"path": path, "mode": "100644",
                     "type": "blob", "sha": blob["sha"]})
    t = req("POST", base + "/git/trees", json={"tree": tree})
    ref = req("GET", base + "/git/ref/heads/main")
    uid = req("GET", "/user")["id"]
    now = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())
    who = {"name": "lyu323",
           "email": "%d+lyu323@users.noreply.github.com" % uid,
           "date": now}
    c = req("POST", base + "/git/commits", json={
        "message": "v5.0.0 统一系统风：三仓库合一、去深色渐变与玻璃装饰、功能零删除",
        "tree": t["sha"], "parents": [ref["object"]["sha"]],
        "author": who, "committer": who})
    req("PATCH", base + "/git/refs/heads/main", json={"sha": c["sha"]})
    print("main 已更新:", c["sha"][:10])

    # ---- 另两个仓库：README 追加统一说明 ----
    note = ("\n\n---\n\n## 已统一（v5.0.0）\n\n"
            "本单引擎仓库停止单独发版。ChmlFrp 与 Cpolar 两套控制台已合并到 "
            "**lyu323/unified-launcher**，包名 `net.lyu323.unified`，"
            "签名沿用原证书，可直接覆盖升级。\n\n"
            "v5.0.0 起界面统一为系统原生浅色样式。历史版本与源码保留在本仓库，不再更新。\n")
    for repo in ("chmlfrp-launcher", "cpolar-launcher"):
        b = "/repos/lyu323/" + repo
        r = requests.get(API + b + "/contents/README.md", headers=H, timeout=120)
        if r.status_code != 200:
            print("跳过", repo, r.status_code)
            continue
        old = r.json()
        cur = base64.b64decode(old["content"]).decode("utf-8")
        if "已统一（v5.0.0）" in cur:
            print(repo, "已标注")
            continue
        new = cur + note
        req("PUT", b + "/contents/README.md", json={
            "message": "标注：已统一到 unified-launcher v5.0.0",
            "content": base64.b64encode(new.encode("utf-8")).decode("ascii"),
            "sha": old["sha"], "branch": "main"})
        print(repo, "README 已同步")

    # ---- Release ----
    body = """## 统一隧道启动器 v5.0.0

三个启动器合成一个 App、一个仓库、一个包名。`chmlfrp-launcher` 与 `cpolar-launcher` 保留为历史仓库，不再单独发版。

### 界面
- 统一壳、ChmlFrp 控制台、Cpolar 控制台收敛到同一套浅色系统风：白底、细分割线、蓝色强调、纯文字按钮
- 去掉深色渐变底、玻璃底纹与流光、长按浮层、彩边与投影、装饰符号、口号式文案
- 底部导航与弹窗改成白卡细线，图标换成简洁蓝底隧道线
- 主题入口保留，渲染统一按浅色处理；老用户保存的主题 id 不会失效

### 功能
业务类、方法、Activity、Service、Receiver、Provider、权限一个没删，两套引擎全部能力保留。只改颜色常量、装饰绘制与文案，未动配置、网络、服务与内核调用逻辑。

### 升级
- 包名 `net.lyu323.unified`，签名沿用原证书，**v4.x 直接覆盖安装**，不用卸载，配置保留
- 与官方 Termux 等其它 App 无包名冲突

### 边界
未做真机验证；编译、v2/v3 验签与静态断言通过。arm64-v8a 主包，内含 `libfrpc.so` / `libcpolar.so`。第三方内核二进制与签名密钥不随源码分发。
"""
    rel = req("POST", base + "/releases", json={
        "tag_name": TAG, "name": "统一隧道启动器 v5.0.0 · 三合一 / 系统风",
        "body": body, "draft": False, "prerelease": False})
    print("Release:", rel["html_url"])
    up = rel["upload_url"].split("{")[0]
    for path, ct in [(APK, "application/vnd.android.package-archive"),
                     (SRCZIP, "application/zip")]:
        hh = dict(H); hh["Content-Type"] = ct
        with open(path, "rb") as f:
            rr = requests.post(up + "?name=" + os.path.basename(path),
                               headers=hh, data=f, timeout=900)
        if rr.status_code not in (200, 201):
            print("上传失败", path, rr.status_code, rr.text[:300]); sys.exit(1)
        print("已上传:", os.path.basename(path), rr.json()["size"], "字节")

    print("\nDONE")
    print("仓库   https://github.com/" + MAIN)
    print("Release " + rel["html_url"])
    print("APK直链 https://github.com/" + MAIN + "/releases/download/" + TAG
          + "/UnifiedLauncher-v5.0.0.apk")


if __name__ == "__main__":
    main()
