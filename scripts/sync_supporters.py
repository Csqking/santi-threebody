#!/usr/bin/env python3
"""把带「名单」标签的 GitHub Issue 同步进两份 supporters.json。

用法（本地也能跑）：
    GITHUB_TOKEN=xxx GITHUB_REPOSITORY=user/repo python3 scripts/sync_supporters.py

会写：
    docs/supporters.json          —— 仓库里的公开名单
    app/res/raw/supporters.json   —— 打进 APK 的内置名单（下次发版生效）
"""
import json
import os
import re
import sys
import urllib.parse
import urllib.request
from datetime import date

TOKEN = os.environ.get("GITHUB_TOKEN", "")
REPO = os.environ.get("GITHUB_REPOSITORY", "")
LABEL = os.environ.get("SUPPORTERS_LABEL", "名单")

DOCS = "docs/supporters.json"
RAW = "app/res/raw/supporters.json"


def api(path):
    req = urllib.request.Request(
        "https://api.github.com" + path,
        headers={
            "Authorization": "Bearer " + TOKEN,
            "Accept": "application/vnd.github+json",
            "User-Agent": "sync-supporters",
        },
    )
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))


def load(path):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return {"updated": "", "supporters": []}


def pick_name(body):
    """从 Issue 正文里找「名字：xxx」，找不到就用标题兜底。"""
    for line in (body or "").splitlines():
        m = re.match(r"\s*名字\s*[:：]\s*(.+)", line)
        if m:
            return m.group(1).strip()
    return ""


def main():
    if not TOKEN or "/" not in REPO:
        print("缺少 GITHUB_TOKEN / GITHUB_REPOSITORY，跳过")
        return 0

    data = load(DOCS)
    existing = {s.get("name", "") for s in data.get("supporters", [])}

    added = 0
    page = 1
    while page <= 5:
        issues = api(f"/repos/{REPO}/issues?labels={urllib.parse.quote(LABEL)}"
                     f"&state=all&per_page=100&page={page}")
        if not issues:
            break
        for it in issues:
            if "pull_request" in it:
                continue
            name = pick_name(it.get("body", "")) or (it.get("title", "").strip())
            name = name.replace("赞赏名单：申请加入", "").strip()
            if not name or name in existing:
                continue
            existing.add(name)
            data.setdefault("supporters", []).append({"name": name, "note": ""})
            added += 1
            print("新增：", name)
        page += 1

    if added == 0:
        print("名单没有变化")
        return 0

    data["updated"] = date.today().isoformat()
    txt = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
    for path in (DOCS, RAW):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            f.write(txt)
    print(f"写入 {DOCS} 与 {RAW}，共新增 {added} 人")
    return 0


if __name__ == "__main__":
    sys.exit(main())
