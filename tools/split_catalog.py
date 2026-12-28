#!/usr/bin/env python3
"""يقسّم كتالوج الخطب والدروس إلى ملفات JSON منفصلة + manifest.

المصدر الوحيد: assets/lectures/catalog.json.gzip (مفيش أي محتوى بيتولّد هنا).
الخرج:
  catalog/manifest.json
  catalog/lectures/{sections,sheikhs,series,videos-N}.json   ← خطب ودروس
  catalog/tilawa/{series,videos-N}.json                      ← دولة التلاوة (قناة مستقلة)
  catalog/quran/reciters.json

دولة التلاوة بتتقسم على حدة عشان لما نضيف حلقة ما ننزّلش كتالوج الدروس كله.
"""
import gzip
import hashlib
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "source/app/src/main/assets/lectures/catalog.json.gzip")
RECITERS = os.path.join(ROOT, "source/app/src/main/assets/quran/reciters.json")
OUT = os.path.join(ROOT, "catalog")
SHARD = 1000
SCHEMA = 1

# القناة اللي كتالوجها بيتقسم لوحده (دولة التلاوة) — من بيانات المصدر نفسها.
TILAWA_CHANNEL_URL = "youtube.com/@DawletElTlawa"


def dump(path, obj):
    data = json.dumps(obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    with open(path, "wb") as f:
        f.write(data)
    return {"path": os.path.relpath(path, OUT).replace(os.sep, "/"),
            "sha256": hashlib.sha256(data).hexdigest(),
            "bytes": len(data)}


def shards(folder, name, items, extra):
    out = []
    for i in range(0, len(items), SHARD):
        n = i // SHARD + 1
        body = {"build": extra["build"], "schema": SCHEMA, "total": len(items),
                "offset": i, name: items[i:i + SHARD]}
        out.append(dump(os.path.join(OUT, folder, "%s-%d.json" % (name, n)), body))
    return out


def main():
    with gzip.open(SRC, "rt", encoding="utf-8") as f:
        cat = json.load(f)
    for d in ("lectures", "tilawa", "quran"):
        os.makedirs(os.path.join(OUT, d), exist_ok=True)
    files = []
    build = cat["build"]

    tilawa_ids = set(s["id"] for s in cat["sheikhs"]
                     if TILAWA_CHANNEL_URL in (s.get("channel_url") or ""))
    videos = cat["videos"]
    tilawa_videos = [v for v in videos if v.get("sheikh_id") in tilawa_ids]
    lecture_videos = [v for v in videos if v.get("sheikh_id") not in tilawa_ids]
    series = cat["series"]
    tilawa_series = [s for s in series if s.get("sheikh_id") in tilawa_ids]
    lecture_series = [s for s in series if s.get("sheikh_id") not in tilawa_ids]

    for name, items in (("sections", cat["sections"]), ("sheikhs", cat["sheikhs"]),
                        ("series", lecture_series)):
        files.append(dump(os.path.join(OUT, "lectures", name + ".json"),
                          {"build": build, "schema": SCHEMA, name: items}))
    files += shards("lectures", "videos", lecture_videos, {"build": build})

    files.append(dump(os.path.join(OUT, "tilawa", "series.json"),
                      {"build": build, "schema": SCHEMA, "series": tilawa_series}))
    files += shards("tilawa", "videos", tilawa_videos, {"build": build})

    with open(RECITERS, encoding="utf-8") as f:
        rec = json.load(f)
    files.append(dump(os.path.join(OUT, "quran", "reciters.json"),
                      {"schema": SCHEMA, "reciters": rec["reciters"]}))

    manifest = {
        "schema": SCHEMA,
        "build": build,
        "generated": cat.get("generated", ""),
        "source": cat.get("source", ""),
        "counts": {
            "sections": len(cat["sections"]), "sheikhs": len(cat["sheikhs"]),
            "series": len(lecture_series), "videos": len(lecture_videos),
            "tilawa_series": len(tilawa_series), "tilawa_videos": len(tilawa_videos),
            "reciters": len(rec["reciters"]),
        },
        "files": files,
    }
    dump(os.path.join(OUT, "manifest.json"), manifest)
    print("build=%s" % build)
    print("lectures: series=%d videos=%d" % (len(lecture_series), len(lecture_videos)))
    print("tilawa:   series=%d videos=%d" % (len(tilawa_series), len(tilawa_videos)))
    print("files=%d" % (len(files) + 1))
    for f in files:
        print("  %-34s %7d B" % (f["path"], f["bytes"]))


if __name__ == "__main__":
    main()
