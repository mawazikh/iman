#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يبني بيانات المساجد من OpenStreetMap: باكندل مصر جوه التطبيق + باك لكل بلد.

بيشتغل لوحده من غير أي سؤال (ينفع يتشغّل أسبوعيًا من جدولة):
  1. بيجيب حدود كل بلد (كود ISO + الاسم + الإطار) من Overpass مرة واحدة.
  2. بيجيب مساجد البلد (amenity=place_of_worship + religion=muslim) من Overpass.
  3. بيحفظ الخام في data/mosques_raw/<cc>.json.
  4. بيعدّي عليه نفس تنظيم الإملاء اللي في normalize_mosque_names.py.
  5. بيكتب mosques/<cc>.json و mosques/index.json.
  6. --push  : بيعمل كوميت وبيرفع.

إعادة تشغيله آمنة: لو البيانات ما اتغيّرتش، الباك مش بيتغيّرش ورقم النسخة ما بيزيدش.
"""
import argparse
import datetime
import json
import os
import subprocess
import sys
import time
import urllib.request
import urllib.error

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "scripts"))
import normalize_mosque_names as norm  # noqa: E402

UA = "ImanApp-MosqueData/1.0 (https://github.com/mawazikh/iman)"
MIRRORS = [
    "https://overpass-api.de/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter",
    "https://overpass.private.coffee/api/interpreter",
]
RAW_DIR = os.path.join(ROOT, "data", "mosques_raw")
OUT_DIR = os.path.join(ROOT, "mosques")


def overpass(query, tries=4):
    """استعلام واحد مع إعادة محاولة بالتباعد وتبديل السيرفرات (سياسة Overpass)."""
    wait = 5
    last = None
    for attempt in range(tries):
        for m in MIRRORS:
            req = urllib.request.Request(
                m, data=query.encode("utf-8"),
                headers={"User-Agent": UA, "Accept": "application/json"})
            try:
                with urllib.request.urlopen(req, timeout=280) as r:
                    body = r.read()
                data = json.loads(body.decode("utf-8"))
                if "elements" in data:
                    return data
                last = "no elements"
            except Exception as e:  # noqa: BLE001
                last = "%s: %s" % (m, e)
            time.sleep(2)
        time.sleep(wait)
        wait *= 2
    raise RuntimeError("Overpass failed: %s" % last)


def countries():
    cache = os.path.join(ROOT, "data", "countries.json")
    if os.path.exists(cache) and time.time() - os.path.getmtime(cache) < 7 * 86400:
        with open(cache, encoding="utf-8") as f:
            cached = json.load(f)
        if cached:
            return cached
    q = ('[out:json][timeout:200];'
         'rel["boundary"="administrative"]["admin_level"="2"]["ISO3166-1"];'
         'out tags bb;')
    data = overpass(q)
    out = []
    for e in data.get("elements", []):
        t = e.get("tags", {})
        cc = (t.get("ISO3166-1") or "").lower()
        b = e.get("bounds")
        if not cc or not b:
            continue
        out.append({
            "c": cc,
            "name": t.get("name:ar") or t.get("name") or cc.upper(),
            "bbox": [round(b["minlat"], 4), round(b["minlon"], 4),
                     round(b["maxlat"], 4), round(b["maxlon"], 4)],
        })
    return sorted(out, key=lambda x: x["c"])


def mosques_for(cc):
    q = ('[out:json][timeout:280];'
         'area["ISO3166-1"="%s"][admin_level=2]->.a;'
         '('
         'node(area.a)["amenity"="place_of_worship"]["religion"="muslim"];'
         'way(area.a)["amenity"="place_of_worship"]["religion"="muslim"];'
         ');'
         'out center tags;' % cc.upper())
    return overpass(q)


def to_rows(elements):
    rows = []
    for e in elements:
        t = e.get("tags", {})
        la = e.get("lat") or (e.get("center") or {}).get("lat")
        lo = e.get("lon") or (e.get("center") or {}).get("lon")
        if la is None or lo is None:
            continue
        n = norm.normalize_field(t.get("name:ar") or t.get("name") or "", False)
        s = norm.normalize_field(t.get("addr:street:ar") or t.get("addr:street") or "", True)
        rows.append([n, s, round(la, 6), round(lo, 6)])
    rows.sort(key=lambda r: (r[2], r[3]))
    return rows


def write_pack(cc, rows, bbox, name, version):
    os.makedirs(OUT_DIR, exist_ok=True)
    path = os.path.join(OUT_DIR, cc + ".json")
    body = json.dumps(rows, ensure_ascii=False, separators=(",", ":"))
    old = None
    if os.path.exists(path):
        with open(path, encoding="utf-8") as f:
            old = f.read()
    changed = old != body
    if changed:
        with open(path, "w", encoding="utf-8") as f:
            f.write(body)
    return changed, len(body.encode("utf-8"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--countries", default="eg",
                    help="أكواد ISO مفصولة بفاصلة، أو all للعالم كله")
    ap.add_argument("--push", action="store_true")
    ap.add_argument("--limit", type=int, default=0, help="أول N بلد بس (للاختبار)")
    args = ap.parse_args()

    os.makedirs(RAW_DIR, exist_ok=True)
    all_c = countries()
    with open(os.path.join(ROOT, "data", "countries.json"), "w", encoding="utf-8") as f:
        json.dump(all_c, f, ensure_ascii=False, indent=0)

    wanted = [c["c"] for c in all_c] if args.countries == "all" else \
        [c.strip().lower() for c in args.countries.split(",") if c.strip()]
    if args.limit:
        wanted = wanted[:args.limit]

    index_path = os.path.join(OUT_DIR, "index.json")
    index = {"version": 0, "updated": "", "countries": []}
    if os.path.exists(index_path):
        with open(index_path, encoding="utf-8") as f:
            index = json.load(f)
    by_code = {c["c"]: c for c in index.get("countries", [])}

    today = datetime.date.today()
    version = int(today.strftime("%Y%m%d"))
    any_change = False

    for cc in wanted:
        meta = next((c for c in all_c if c["c"] == cc), None)
        if meta is None:
            print("تخطّي %s: مش لاقيين حدود البلد" % cc)
            continue
        data = mosques_for(cc)
        with open(os.path.join(RAW_DIR, cc + ".json"), "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False)
        rows = to_rows(data["elements"])
        changed, size = write_pack(cc, rows, meta["bbox"], meta["name"], version)
        any_change = any_change or changed
        prev = by_code.get(cc, {})
        by_code[cc] = {
            "c": cc,
            "name": meta["name"],
            "count": len(rows),
            "bytes": size,
            "v": version if changed or not prev else prev.get("v", version),
            "bbox": meta["bbox"],
            "file": "mosques/%s.json" % cc,
        }
        print("%s: %d مسجد، %d بايت، %s" % (cc, len(rows), size,
                                            "اتغيّر" if changed else "زي ما هو"))

    if any_change:
        index["version"] = version
        index["updated"] = today.isoformat()
    index["countries"] = sorted(by_code.values(), key=lambda x: x["c"])
    with open(index_path, "w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, separators=(",", ":"))
    print("index: version %s، %d بلد، %d بايت" % (
        index["version"], len(index["countries"]),
        os.path.getsize(index_path)))

    if args.push:
        subprocess.check_call(["git", "-C", ROOT, "add", "-A"])
        subprocess.check_call(["git", "-C", ROOT, "commit", "-m",
                               "بيانات المساجد: نسخة %s" % index["version"]])
        subprocess.check_call(["git", "-C", ROOT, "push", "origin", "HEAD:main"])


if __name__ == "__main__":
    main()
