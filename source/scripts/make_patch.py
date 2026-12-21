#!/usr/bin/env python3
"""توليد باتش التحديث الفرقي بين نسختين من الـAPK + بلوك version.json الجاهز.

بيستخدم archive-patcher (جوجل) من الـjar المضمّن في tools/، وبيضغط الباتش gzip
لأن الأداة بتطلّع الـdelta خام غير مضغوط.

أمثلة:
  python3 scripts/make_patch.py --old dist/iman-3.10.apk --new dist/iman-3.11.apk \
      --out-dir dist/patches --url https://example/iman-3.10-to-3.11.patch.gz

  # ولو عايز تحقن الحقول في version.json موجود:
  python3 scripts/make_patch.py --old ... --new ... --version-json /path/version.json
"""
import argparse
import gzip
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
TOOLS_JAR = os.path.join(ROOT, "tools", "archive-patcher-tools-1.0.jar")


def java_bin():
    home = os.environ.get("JAVA_HOME", "")
    if home:
        cand = os.path.join(home, "bin", "java")
        if os.path.exists(cand):
            return cand
    return shutil.which("java") or "java"


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--old", required=True, help="APK النسخة القديمة")
    ap.add_argument("--new", required=True, help="APK النسخة الجديدة")
    ap.add_argument("--out-dir", default=os.path.join(ROOT, "dist", "patches"))
    ap.add_argument("--url", default="", help="الرابط النهائي للباتش المضغوط")
    ap.add_argument("--from-version-code", type=int, required=True)
    ap.add_argument("--to-version-code", type=int, required=True)
    ap.add_argument("--version-json", default="", help="لو موجود، الحقول بتتحقن فيه")
    args = ap.parse_args()

    if not os.path.exists(TOOLS_JAR):
        sys.exit("مفيش %s — ابنِ archive-patcher الأول" % TOOLS_JAR)

    os.makedirs(args.out_dir, exist_ok=True)
    name = "iman-%d-to-%d.patch.gz" % (args.from_version_code, args.to_version_code)
    tmpdir = tempfile.mkdtemp(prefix="patchgen-")
    raw = os.path.join(tmpdir, "patch.raw")
    try:
        cmd = [java_bin(), "-cp", TOOLS_JAR,
               "com.google.archivepatcher.tools.FileByFileTool",
               "--generate", "--old", args.old, "--new", args.new, "--patch", raw]
        subprocess.check_call(cmd)

        out = os.path.join(args.out_dir, name)
        with open(raw, "rb") as src, gzip.GzipFile(out, "wb", compresslevel=9, mtime=0) as dst:
            shutil.copyfileobj(src, dst, 1 << 20)

        size = os.path.getsize(out)
        digest = sha256_file(out)
        block = {
            "from_versionCode": args.from_version_code,
            "url": args.url or out,
            "sha256": digest,
            "size": size,
            "result_sha256": sha256_file(args.new),
        }
        print(json.dumps(block, ensure_ascii=False, indent=2))

        if args.version_json:
            with open(args.version_json, encoding="utf-8") as f:
                vj = json.load(f)
            vj["patch"] = block
            with open(args.version_json, "w", encoding="utf-8") as f:
                json.dump(vj, f, ensure_ascii=False, indent=2)
            print("اتحقن في %s" % args.version_json, file=sys.stderr)
    finally:
        shutil.rmtree(tmpdir, ignore_errors=True)


if __name__ == "__main__":
    main()
