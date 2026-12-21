#!/usr/bin/env python3
"""دمج ملف تخريج الأحاديث في بيانات التطبيق.

الاستخدام:
    python3 scripts/merge_grades.py --grades FILE [--reset-books nawawi,qudsi]

الملف يقبل JSON array أو JSONL، والحقول المتوقعة لكل صف:
    book, num, grade, grader_kind (sahihayn|muhaddith|edition), grader_name,
    grader_note, source_book, source_ref, source_url, also_in, dissent[], dissent_note

كل صف بياخد g=[[-1, gradeIndex]] و ev = الصف كامل زي ما جه (من غير أي تأليف).
"""
import argparse
import gzip
import json
import os
import sys

ASSET = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                     "app/src/main/assets/hadith/hadith.jsonl.gzip")

GRADE_INDEX = {"صحيح": 3, "حسن": 8, "ضعيف": 4}


def load_grades(path):
    raw = open(path, encoding="utf-8").read().strip()
    if not raw:
        return []
    if raw[0] == "[":
        return json.loads(raw)
    if raw[0] == "{":
        try:
            data = json.loads(raw)
        except ValueError:
            return [json.loads(line) for line in raw.splitlines() if line.strip()]
        if isinstance(data, dict):
            return data.get("rows") or data.get("grades") or []
        return data
    return [json.loads(line) for line in raw.splitlines() if line.strip()]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--grades", required=True)
    ap.add_argument("--asset", default=ASSET)
    ap.add_argument("--reset-books", default="")
    args = ap.parse_args()

    grades = load_grades(args.grades)
    with gzip.open(args.asset, "rt", encoding="utf-8") as f:
        rows = [json.loads(line) for line in f if line.strip()]

    reset = {b.strip() for b in args.reset_books.split(",") if b.strip()}
    cleared = 0
    if reset:
        for r in rows:
            if r.get("b") in reset:
                r.pop("ev", None)
                r.pop("g", None)
                cleared += 1

    index = {}
    for r in rows:
        index[(r.get("b"), r.get("n"))] = r

    applied = skipped = 0
    problems = []
    for g in grades:
        key = (g.get("book"), g.get("num"))
        row = index.get(key)
        if row is None:
            skipped += 1
            problems.append("مش لاقي الحديث: %s/%s" % key)
            continue
        grade = (g.get("grade") or "").strip()
        if grade not in GRADE_INDEX:
            skipped += 1
            problems.append("حكم غير معروف (%s) في %s/%s" % (grade, key[0], key[1]))
            continue
        row["g"] = [[-1, GRADE_INDEX[grade]]]
        row["ev"] = {k: g[k] for k in (
            "grade", "grader_kind", "grader_name", "grader_note",
            "source_book", "source_ref", "source_url", "also_in",
            "dissent", "dissent_note") if k in g and g[k] not in (None, "", [])}
        applied += 1

    tmp = args.asset + ".tmp"
    with gzip.GzipFile(tmp, "wb", mtime=0) as f:
        for r in rows:
            f.write((json.dumps(r, ensure_ascii=False, sort_keys=True) + "\n").encode("utf-8"))
    os.replace(tmp, args.asset)

    counts = {}
    with_dissent = 0
    unnamed = []
    for g in grades:
        counts[g.get("grade")] = counts.get(g.get("grade"), 0) + 1
        if g.get("dissent"):
            with_dissent += 1
        if not (g.get("grader_name") or "").strip() and g.get("grader_kind") != "sahihayn":
            unnamed.append("%s/%s" % (g.get("book"), g.get("num")))

    print(json.dumps({
        "applied": applied, "skipped": skipped, "cleared": cleared,
        "grade_counts": counts, "rows_with_dissent": with_dissent,
        "rows_without_named_grader": len(unnamed),
        "unnamed_sample": unnamed[:10], "problems": problems[:10],
        "asset": args.asset, "asset_bytes": os.path.getsize(args.asset),
    }, ensure_ascii=False, indent=1))
    return 0 if skipped == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
