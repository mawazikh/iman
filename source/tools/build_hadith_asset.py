#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يبني أصل الأحاديث اللي الأبلكيشن بيقراه: app/src/main/assets/hadith/hadith.jsonl.gzip

المصدر: ملف JSON من تسع مجموعات (collections[] → hadiths[]) + collections_meta.json
الناتج: سطر أول = فهرس (كتب + طبعات + إحصاء الدرجات)، وكل سطر بعده = حديث واحد.

التشغيل:
  python3 tools/build_hadith_asset.py /path/iman_hadith_nine.json.gz /path/collections_meta.json
"""
import gzip
import json
import re
import sys

# البخاري في المصدر بيحط أرقام صفحات كأنها أبواب («[ص: 7]»)، وهي مش أسماء أبواب.
PAGE_MARK = re.compile(r"^\[\s*ص\s*:?\s*\d+\s*\]$")
# رموز نسخ المخطوط في المصدر («ms0017») مش جزء من اسم الباب
# أي رمز لاتيني في اسم الباب/الكتاب: ms0017 (رمز نسخة)، PageV08P088 (صفحة)، أو حتة زي «xs»
SIGLUM = re.compile(r"[A-Za-z0-9]*[A-Za-z][A-Za-z0-9]*")


def clean(name):
    if not name:
        return ""
    return " ".join(SIGLUM.sub(" ", name).split())

OUT = "app/src/main/assets/hadith/hadith.jsonl.gzip"


def main(src_path, meta_path, out_path=OUT):
    with gzip.open(src_path, "rb") as f:
        data = json.load(f)
    with open(meta_path, encoding="utf-8") as f:
        meta = json.load(f)

    meta_by_id = {c["id"]: c for c in meta["collections"]}

    books = []
    lines = []
    total = 0

    for col in data["collections"]:
        cid = col["id"]
        m = meta_by_id.get(cid, {})
        chapter_index = -1
        last_key = None
        last_real = None
        last_real_index = -1
        count = 0
        for h in col["hadiths"]:
            book = clean((h.get("book") or "").strip())
            chap = clean((h.get("chapter") or "").strip())
            if chap and PAGE_MARK.match(chap) and last_real is not None:
                # رقم صفحة مش باب: بنخلي الحديث على آخر باب حقيقي
                chap = last_real
            key = (book, chap)
            if key != last_key:
                if chap:
                    chapter_index += 1
                last_key = key
            if chap:
                last_real = chap
                last_real_index = chapter_index
            rec = {
                "b": cid,
                "bn": book,
                "k": chapter_index,
                "kn": chap,
                "n": int(h["n"]) if str(h.get("n", "")).isdigit() else h.get("n"),
                "t": h["text"],
                "g": (h.get("grade") or "").strip(),
            }
            lines.append(json.dumps(rec, ensure_ascii=False, separators=(",", ":")))
            count += 1
        total += count
        books.append({
            "key": cid,
            "name_ar": col["title"],
            "count": count,
            "edition": col.get("edition") or m.get("edition", ""),
            "sahih": m.get("sahih", 0),
            "hasan": m.get("hasan", 0),
            "daif": m.get("daif", 0),
            "ungraded": max(0, count - m.get("graded", 0)),
            "books": m.get("books", col.get("books", 0)),
            "chapters": m.get("chapters", col.get("chapters", 0)),
        })

    index = {
        "total": total,
        "source": "iman_hadith_nine (تسع مجموعات، ترقيم مطابق للمطبوع)",
        "books": books,
        "encoding": "gzip; line 1 = index JSON, every following line = one hadith record",
        "fields": {
            "b": "book key (collection id)",
            "bn": "kitab name inside the collection",
            "k": "chapter index inside the collection (in source order)",
            "kn": "chapter name",
            "n": "hadith number in the printed edition",
            "t": "full text with tashkeel",
            "g": "grade as published: صحيح / حسن / ضعيف, or empty when the source has none",
        },
    }

    with gzip.open(out_path, "wb", compresslevel=9) as f:
        f.write((json.dumps(index, ensure_ascii=False, separators=(",", ":")) + "\n").encode("utf-8"))
        for line in lines:
            f.write(line.encode("utf-8") + b"\n")

    import os
    print("hadiths:", total)
    print("books:", [(b["key"], b["count"]) for b in books])
    print("out bytes:", os.path.getsize(out_path))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else OUT)
