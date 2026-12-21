#!/usr/bin/env python3
"""يشيل أي لينك dorar.net من بيانات الأحاديث (also_in[].url و dissent[].source_url
وأي مفتاح تاني)، ويسيب اسم الكتاب والرقم والملاحظة نص عادي.
الهدف: مفيش URL استعلام خام في البيانات خالص."""
import gzip, json, os
ASSET = "app/src/main/assets/hadith/hadith.jsonl.gzip"
rows = [json.loads(l) for l in gzip.open(ASSET, "rt", encoding="utf-8") if l.strip()]
removed = []


def clean(o, path=""):
    if isinstance(o, dict):
        for k in list(o.keys()):
            v = o[k]
            if isinstance(v, str) and "dorar" in v.lower():
                o.pop(k)
                removed.append(path + "." + k)
            else:
                clean(v, path + "." + k)
    elif isinstance(o, list):
        for i in range(len(o) - 1, -1, -1):
            v = o[i]
            if isinstance(v, str) and "dorar" in v.lower():
                o.pop(i)
                removed.append(path + "[]")
            else:
                clean(v, path + "[]")


for r in rows:
    clean(r.get("ev") or {}, "ev")

tmp = ASSET + ".tmp"
with gzip.GzipFile(tmp, "wb", mtime=0) as f:
    for r in rows:
        f.write((json.dumps(r, ensure_ascii=False, sort_keys=True) + "\n").encode("utf-8"))
os.replace(tmp, ASSET)
raw = gzip.open(ASSET, "rt", encoding="utf-8").read()
print(json.dumps({"links_removed": len(removed), "paths": sorted(set(removed)),
                  "dorar_left_in_asset": raw.count("dorar"),
                  "asset_bytes": os.path.getsize(ASSET)}, ensure_ascii=False, indent=1))
