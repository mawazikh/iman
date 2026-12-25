#!/usr/bin/env python3
"""تنضيف أسماء المساجد في باكدج مصر.

بيشيل الصفوف اللي من غير اسم، واللي اسمها كود آلي أو علامات استفهام،
وبيعرّب الأسماء اللاتينية من جدول الترجمة اللي في content/mosques/names_ar.json.
مفيش اسم بيتولّد من عندنا: اللي مش في الجدول بيتسيب زي ما هو ويتحسب في التقرير.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, "source/app/src/main/assets/mosques_eg.json")
NAMES = os.path.join(ROOT, "content/mosques/names_ar.json")
BARE = {"mosque", "mosques", "masjid", "masjed", "moschee", "mousqe", "masjid.", "the mosque"}


def latin_only(s):
    return all(ord(c) < 128 for c in s.replace(" ", ""))


def main():
    data = json.load(open(ASSET, encoding="utf-8"))
    table = json.load(open(NAMES, encoding="utf-8"))
    out, dropped, translated, kept = [], 0, 0, 0
    unknown = []
    for row in data:
        name = (row[0] or "").strip()
        name = re.sub(r"\s+", " ", name).strip(" ,;:()")
        if not name or set(name) <= {"?", "؟", " "} or re.match(r"^[A-Z0-9_]{6,}$", name):
            dropped += 1
            continue
        if name.lower() in BARE:
            dropped += 1
            continue
        if latin_only(name):
            ar = table.get((row[0] or "").strip()) or table.get(name)
            if ar:
                name = ar
                translated += 1
            else:
                unknown.append(name)
                kept += 1
        out.append([name, row[1], row[2], row[3]])
    json.dump(out, open(ASSET, "w", encoding="utf-8"), ensure_ascii=False)
    print("قبل:", len(data), "· بعد:", len(out), "· اتشال:", dropped, "· اتعرب:", translated,
          "· فضل لاتيني:", kept)
    if unknown:
        print("لاتيني من غير ترجمة:", unknown[:10])


if __name__ == "__main__":
    main()
