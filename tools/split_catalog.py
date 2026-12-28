#!/usr/bin/env python3
"""يقسّم كتالوج الخطب والدروس إلى ملفات JSON مضغوطة + manifest.

المصدر الوحيد: assets/lectures/catalog.json.gzip (مفيش أي محتوى بيتولّد هنا).

إصلاح البيانات الوحيد اللي بيتطبّق: دولة التلاوة بتاخد قسم مستقل (١٦ / tilawa)
بدل ما تكون متحطّة على «خطب الجمعة والخطب العامة» (١). مفيش أي نص بيتغيّر —
بس التصنيف الغلط بيتصلح.

الخرج:
  catalog/manifest.json                              (مش مضغوط، عشان الـETag)
  catalog/lectures/{sections,sheikhs,series,videos-N}.json.gz
  catalog/tilawa/{series,videos-N}.json.gz
  catalog/quran/reciters.json.gz

البصمة sha256 محسوبة على **الملف المضغوط** (اللي بينزل فعلًا).
"""
import gzip
import hashlib
import io
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "source/app/src/main/assets/lectures/catalog.json.gzip")
RECITERS = os.path.join(ROOT, "source/app/src/main/assets/quran/reciters.json")
OUT = os.path.join(ROOT, "catalog")
SHARD = 1000
SCHEMA = 2

TILAWA_CHANNEL_URL = "youtube.com/@DawletElTlawa"
TILAWA_SECTION = {"id": 16, "slug": "tilawa", "name": "دولة التلاوة", "ord": 16}


def gz_bytes(obj):
    raw = json.dumps(obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    buf = io.BytesIO()
    # mtime=0 عشان نفس المحتوى يطلّع نفس البايتات ونفس البصمة كل مرة.
    with gzip.GzipFile(fileobj=buf, mode="wb", compresslevel=9, mtime=0) as g:
        g.write(raw)
    return buf.getvalue()


def dump(path, obj):
    data = gz_bytes(obj)
    with open(path, "wb") as f:
        f.write(data)
    return {"path": os.path.relpath(path, OUT).replace(os.sep, "/"),
            "sha256": hashlib.sha256(data).hexdigest(),
            "bytes": len(data)}


def apply_tilawa_section(cat):
    """قسم ١٦ للتلاوة: بيتضاف مرة واحدة، والـ٨٧٤ حلقة بتتحوّل عليه."""
    tilawa_ids = set(s["id"] for s in cat["sheikhs"]
                     if TILAWA_CHANNEL_URL in (s.get("channel_url") or ""))
    if not tilawa_ids:
        return 0
    if not any(s["id"] == TILAWA_SECTION["id"] for s in cat["sections"]):
        cat["sections"].append(dict(TILAWA_SECTION))
    moved = 0
    for v in cat["videos"]:
        if v.get("sheikh_id") in tilawa_ids:
            v["section_id"] = TILAWA_SECTION["id"]
            v["sections"] = [TILAWA_SECTION["id"]]
            moved += 1
    return moved


def shards(folder, name, items, build):
    out = []
    for i in range(0, len(items), SHARD):
        n = i // SHARD + 1
        body = {"build": build, "schema": SCHEMA, "total": len(items),
                "offset": i, name: items[i:i + SHARD]}
        out.append(dump(os.path.join(OUT, folder, "%s-%d.json.gz" % (name, n)), body))
    return out


def main():
    with gzip.open(SRC, "rt", encoding="utf-8") as f:
        cat = json.load(f)
    moved = apply_tilawa_section(cat)
    # بصمة المحتوى بتتحسب من الملف نفسه، فأي تغيير في المحتوى بيغيّر الـbuild
    # (وده اللي بيخلّي قاعدة البيانات المحلية تتبني تاني والكاتالوج الريموت يتحدّث).
    body = json.dumps({k: v for k, v in cat.items() if k != "build"},
                      ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")
    cat["build"] = hashlib.sha256(body).hexdigest()[:16]
    # نفس الإصلاح بيتكتب في ملف المصدر كمان عشان النسخة المضمّنة في الـAPK تبقى زيها.
    src_json = json.dumps(cat, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    with open(SRC, "wb") as f:
        with gzip.GzipFile(fileobj=f, mode="wb", compresslevel=9, mtime=0) as g:
            g.write(src_json)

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
        files.append(dump(os.path.join(OUT, "lectures", name + ".json.gz"),
                          {"build": build, "schema": SCHEMA, name: items}))
    files += shards("lectures", "videos", lecture_videos, build)

    files.append(dump(os.path.join(OUT, "tilawa", "series.json.gz"),
                      {"build": build, "schema": SCHEMA, "series": tilawa_series}))
    files += shards("tilawa", "videos", tilawa_videos, build)

    with open(RECITERS, encoding="utf-8") as f:
        rec = json.load(f)
    files.append(dump(os.path.join(OUT, "quran", "reciters.json.gz"),
                      {"schema": SCHEMA, "reciters": rec["reciters"]}))

    manifest = {
        "schema": SCHEMA,
        "build": build,
        "generated": cat.get("generated", ""),
        "source": cat.get("source", ""),
        "compression": "gzip",
        "counts": {
            "sections": len(cat["sections"]), "sheikhs": len(cat["sheikhs"]),
            "series": len(lecture_series), "videos": len(lecture_videos),
            "tilawa_series": len(tilawa_series), "tilawa_videos": len(tilawa_videos),
            "reciters": len(rec["reciters"]),
        },
        "files": files,
    }
    raw = json.dumps(manifest, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    with open(os.path.join(OUT, "manifest.json"), "wb") as f:
        f.write(raw)

    print("build=%s  tilawa moved=%d" % (build, moved))
    print("lectures: series=%d videos=%d" % (len(lecture_series), len(lecture_videos)))
    print("tilawa:   series=%d videos=%d" % (len(tilawa_series), len(tilawa_videos)))
    print("manifest %d B, files=%d, total %d B" %
          (len(raw), len(files), sum(f["bytes"] for f in files)))
    for f in files:
        print("  %-34s %7d B" % (f["path"], f["bytes"]))


if __name__ == "__main__":
    main()
