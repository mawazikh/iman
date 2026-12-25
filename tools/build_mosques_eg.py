#!/usr/bin/env python3
"""بيبني باكدج مساجد مصر اللي جوه التطبيق من ملف OSM الخام.

الاسم بأول حقل موجود بالترتيب: name:ar · name · official_name · alt_name · name:en.
لو مفيش أي اسم خالص، الاسم بيبقى «مسجد» — مفيش مسجد بيتشال عشان اسمه ناقص،
ومفيش اسم بيتترجم أو بيتخترع: الإنجليزي بيفضل إنجليزي زي ما هو.
"""
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, "source/data/mosques_raw/eg.json")
OUT = os.path.join(ROOT, "source/app/src/main/assets/mosques_eg.json")

FIELDS = ("name:ar", "name", "official_name", "alt_name", "name:en")
NAMES = os.path.join(ROOT, "content/mosques/names_ar.json")
CODE = re.compile(r"^[A-Z0-9_]{6,}$")


def clean(s):
    s = (s or "").strip()
    s = re.sub(r"\s+", " ", s)
    s = s.strip(" ,;:()|")
    # تصحيحات إملائية بسيطة ومحدودة: حرف زايد بعد «مسجد»، و«مسجد» ملزوقة بالاسم.
    s = re.sub(r"^مسجدظ", "مسجد", s)
    s = re.sub(r"^مسجدال", "مسجد ال", s)
    s = re.sub(r"^مسجد([^\s])", r"مسجد \1", s) if s.startswith("مسجد") and not s.startswith("مسجد ") else s
    return s


def main():
    data = json.load(open(RAW, encoding="utf-8"))
    table = json.load(open(NAMES, encoding="utf-8"))
    rows, named, fallback, translit, kept_en = [], 0, 0, 0, 0
    for e in data.get("elements") or []:
        t = e.get("tags") or {}
        lat = e.get("lat")
        lon = e.get("lon")
        if lat is None or lon is None:
            c = e.get("center") or {}
            lat, lon = c.get("lat"), c.get("lon")
        if lat is None or lon is None:
            continue
        name = ""
        for f in FIELDS:
            name = clean(t.get(f))
            if name:
                break
        if name:
            named += 1
        else:
            name = "مسجد"
            fallback += 1
        latin = all(ord(ch) < 128 for ch in name.replace(" ", ""))
        if latin:
            ar = table.get(name)
            if ar:
                name = ar
                translit += 1
            elif CODE.match(name) or set(name) <= {"?", "؟", " "}:
                name = "مسجد"
                fallback += 1
            else:
                kept_en += 1  # اسم علم مش مفهوم نطقه — بيفضل إنجليزي
        street = clean(t.get("addr:street:ar") or t.get("addr:street") or "")
        rows.append([name, street, round(float(lat), 6), round(float(lon), 6)])
    json.dump(rows, open(OUT, "w", encoding="utf-8"), ensure_ascii=False)
    print("مساجد:", len(rows), "· باسم:", named, "· بقى «مسجد»:", fallback,
          "· اتعرب:", translit, "· فضل إنجليزي:", kept_en)


if __name__ == "__main__":
    main()
