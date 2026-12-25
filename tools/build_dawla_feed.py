#!/usr/bin/env python3
"""يبني قوايم دولة التلاوة في الفيد من الحصد الكامل (tools/harvest) مش من RSS.

المصدر: صفحات يوتيوب المرسومة (تمرير لحد ما القايمة تقف)، والعناوين بالعربي (hl=ar).
التواريخ: RSS بيدي تاريخ آخر ١٥ فيديو بس في كل قايمة، فبنحط التاريخ للموجود
والباقي من غير تاريخ خالص — مفيش تاريخ مخمّن ولا سطر فاضي.

    python3 tools/build_dawla_feed.py
"""
import json
import os
import re

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
HARVEST = os.path.join(HERE, "harvest")
ASSET = os.path.join(ROOT, "source/app/src/main/assets/lectures_playlists.json")

# قوايم دولة التلاوة: الملف المحصد ← البيانات الثابتة بتاعتها
PLAYLISTS = [
    ("PLP9CwTdnT-YA", "دولة التلاوة  الموسم الثانى | الحلقات الكاملة |  Dawlet El Telawa 2",
     "dawla-mousam2.json"),
    ("PLzE-b-Ue0X-zdpWtSExBzzOItQ6STlAIu", "برنامج دولة التلاوة | مقاطع",
     "dawla-clips.json"),
    ("PLzE-b-Ue0X-w6sHUVOM_Up16KRDDrfCkV", "برنامج دولة التلاوة | الحلقات الكاملة",
     "dawla-full.json"),
]

DUR = re.compile(r"^\d{1,2}:\d{2}(:\d{2})?$")


def duration(meta):
    """المدة من أول جزء في نص الصف (زي «1:30:52»). لو مش مدة، سيبها فاضية."""
    head = (meta or "").split("|")[0].strip()
    return head if DUR.match(head) else ""


def build():
    dates = json.load(open(os.path.join(HARVEST, "dawla-dates.json"), encoding="utf-8"))
    playlists = []
    for pid, title, fname in PLAYLISTS:
        rows = json.load(open(os.path.join(HARVEST, fname), encoding="utf-8"))
        by_id = dates.get(pid, {})
        items = []
        for r in rows:
            it = {"id": r["id"], "t": r["t"]}
            dur = duration(r.get("m"))
            if dur:
                it["dur"] = dur
            if r["id"] in by_id:
                it["d"] = by_id[r["id"]]
            items.append(it)
        playlists.append({"id": pid, "title": title, "items": items})
        withdate = sum(1 for i in items if i.get("d"))
        print("%s: %d حلقة، %d بتاريخ، %d بدون" % (title, len(items), withdate, len(items) - withdate))

    feed = json.load(open(ASSET, encoding="utf-8"))
    feed["channels"]["دولة التلاوة"] = playlists
    with open(ASSET, "w", encoding="utf-8") as f:
        json.dump(feed, f, ensure_ascii=False, separators=(",", ":"))
    print("كتبت", ASSET)


if __name__ == "__main__":
    build()
