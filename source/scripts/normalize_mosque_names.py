#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""تنظيم إملاء أسماء المساجد والشوارع الجاية من OSM.

بيقرا البيانات الخام زي ما نزلت من Overpass (data/mosques_dokki_raw.json)
وبيكتب الملف اللي التطبيق بيقراه (app/src/main/assets/mosques_dokki.json).

القواعد: همزات ناقصة بس، وتكرار الكلمة في الشارع. مفيش إعادة تسمية ولا
نقل حروف ولا حذف صفوف — أي حاجة مش واضحة بتتسجّل في التقرير وبتتساب زي ما هي.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, "data", "mosques_dokki_raw.json")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "mosques_dokki.json")

# الهمزات الناقصة: كل كلمة اتأكدنا إن الإملاء بيطلب فيها همزة، والكلمة اللي مش هنا بتفضل زي ما هي.
HAMZA = {
    "اسد": "أسد",
    "ابي": "أبي",
    "ابو": "أبو",
    "ابراهيم": "إبراهيم",
    "اسماعيل": "إسماعيل",
    "الايمان": "الإيمان",
    "الانصاري": "الأنصاري",
    "الاخشيد": "الأخشيد",
    "الاشرف": "الأشرف",
}

# أخطاء كتابة واضحة في OSM نفسها (مش همزات): الكلمة → الصح.
WORDS = {
    "مسجدظ": "مسجد",
    "الصيرفى": "الصيرفي",
    "والمروه": "والمروة",
    "قلعه": "قلعة",
    "الروضه": "الروضة",
    "الناحيه": "الناحية",
}

# حروف مخفية أو علامات اتجاه جوه الاسم — بتتشال من غير ما الاسم يتغيّر.
INVISIBLE = dict.fromkeys(map(ord, "\u200b\u200c\u200d\u200e\u200f\u202a\u202b\u202c\u2066\u2067\u2068\u2069\ufeff"), None)


def clean(s):
    return (s or "").translate(INVISIBLE).strip()


def fix_hamza(word):
    core = word.strip("()[]،,.؛:!؟\"'")
    if core in HAMZA:
        return word.replace(core, HAMZA[core])
    if core in WORDS:
        return word.replace(core, WORDS[core])
    return word


def collapse(words):
    out = []
    for w in words:
        if out and out[-1] == w:
            continue
        out.append(w)
    return out


def normalize_field(text, collapse_repeats):
    words = [fix_hamza(w) for w in clean(text).split()]
    if collapse_repeats:
        words = collapse(words)
    return " ".join(words)


def main():
    rows = json.load(open(RAW, encoding="utf-8"))
    out = []
    changed_names = []
    changed_streets = []
    flagged = []

    for m in rows:
        n = normalize_field(m.get("n", ""), False)
        s = normalize_field(m.get("s", ""), True)
        if n != clean(m.get("n", "")):
            changed_names.append((clean(m.get("n", "")), n))
        if s != clean(m.get("s", "")):
            changed_streets.append((clean(m.get("s", "")), s))
        # حاجات مش من قواعد التنظيم: بتتسجّل للمراجعة وبتتساب زي ما هي.
        for field, val in (("n", n), ("s", s)):
            if re.search(r"[A-Za-z]", val):
                flagged.append((field, val, "حروف لاتينية — مش من نطاق التنظيم"))
            elif val.endswith("ه") and re.search(r"[^\s]ه$", val) and len(val) > 3:
                flagged.append((field, val, "تاء مربوطة مكتوبة هاء — مش من القواعد المتفق عليها"))
            elif "ى" in val:
                flagged.append((field, val, "ألف مقصورة/ياء — مقصود ما نغيّرهاش"))
            elif re.search(r"(عبد|ابو|أبو)(?=[A-Za-zء-ي])", val):
                flagged.append((field, val, "كلمتين ملزوقين — محتاجة قرار"))
        out.append({"n": n, "s": s, "lat": m["lat"], "lon": m["lon"]})

    json.dump(out, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))

    print("صفوف: %d" % len(out))
    print("أسماء اتغيّرت: %d" % len(changed_names))
    for a, b in changed_names:
        print("   %s → %s" % (a, b))
    print("شوارع اتغيّرت: %d" % len(changed_streets))
    for a, b in changed_streets:
        print("   %s → %s" % (a, b))
    print("مش واضحة واتسابت زي ما هي: %d" % len(flagged))
    seen = set()
    for field, val, why in flagged:
        if (field, val) in seen:
            continue
        seen.add((field, val))
        print("   [%s] %s — %s" % (field, val, why))


if __name__ == "__main__":
    main()
