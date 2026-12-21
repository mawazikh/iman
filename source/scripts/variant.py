#!/usr/bin/env python3
"""يجهّز نسخة البناء: --full (بالأحكام + أذان مضمَّن افتراضي) أو --slim (من غيرهم).

الاستخدام:
    python3 scripts/variant.py --slim   # اللي المستخدم طلبه: هايلايت + خلفيات بس
    python3 scripts/variant.py --full   # 3.10 كاملة زي ما اتبنت الساعة 12:06
    bash build.sh debug
"""
import argparse
import gzip
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG = os.path.join(HERE, "app/src/main/java/com/store/iman/AdhanCatalog.java")
ASSET = os.path.join(HERE, "app/src/main/assets/hadith/hadith.jsonl.gzip")
PRE_MERGE = os.path.join(HERE, "scripts/data/hadith.pre-merge.gz")
GRADES = os.path.join(HERE, "scripts/data/nawawi-qudsi-82-grades.json")


def set_flag(enabled):
    s = open(CATALOG, encoding="utf-8").read()
    want = "public static final boolean DEFAULT_IS_BUNDLED_RECORDING = %s;" % (
        "true" if enabled else "false")
    out = []
    for line in s.splitlines():
        if line.strip().startswith("public static final boolean DEFAULT_IS_BUNDLED_RECORDING"):
            out.append("    " + want)
        else:
            out.append(line)
    open(CATALOG, "w", encoding="utf-8").write("\n".join(out) + "\n")


def grade_rows():
    rows = [__import__("json").loads(l) for l in
            gzip.open(ASSET, "rt", encoding="utf-8") if l.strip()]
    return sum(1 for r in rows if r.get("ev"))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--grades", choices=["on", "off"], required=True)
    ap.add_argument("--adhan-default", choices=["bundled", "system"], required=True)
    a = ap.parse_args()

    set_flag(a.adhan_default == "bundled")
    if a.grades == "on":
        subprocess.check_call([sys.executable, os.path.join(HERE, "scripts/merge_grades.py"),
                               "--grades", GRADES, "--reset-books", "nawawi,qudsi"])
        subprocess.check_call([sys.executable, os.path.join(HERE, "scripts/strip_dorar.py")])
    else:
        shutil.copy(PRE_MERGE, ASSET)
    name = "grades-%s_adhan-%s" % (a.grades, a.adhan_default)

    print("variant=%s graded_rows=%d asset_bytes=%d" % (
        name, grade_rows(), os.path.getsize(ASSET)))


if __name__ == "__main__":
    main()
