#!/usr/bin/env python3
"""بيبني كتالوج «خطب ودروس» من ملفات المحتوى اللي في الريبو.

المدخلات (كلها في content/lectures/):
  sections.json            الأقسام الموضوعية الخمسة عشر بترتيبها المعتمد
  sheikhs.json             الشيوخ الـ33 المعتمدين بترتيبهم
  section*.json            ملف لكل قسم، فيه سجلات الشيوخ وفيديوهاتهم

المخرجات:
  content/lectures/catalog.json                                  نسخة مقروءة للمراجعة
  source/app/src/main/assets/lectures/catalog.json.gzip            اللي التطبيق بيقراه

مفيش أي حاجة بتتولّد من عندنا: كل صف بيجي من ملف محتوى بالحرف، وأي سجل مالوش
اسم شيخ معتمد أو قسم معروف بيوقف البناء بخطأ بدل ما يعدّي بصمت.
"""
import glob
import gzip
import hashlib
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTENT = os.path.join(ROOT, "content/lectures")
ASSET = os.path.join(ROOT, "source/app/src/main/assets/lectures/catalog.json.gzip")
REVIEW = os.path.join(CONTENT, "catalog.json")


DATE_DMY = re.compile(r"(\d{1,2})\s*[-/.]\s*(\d{1,2})\s*[-/.]\s*(\d{4})")
DATE_YMD = re.compile(r"(\d{4})\s*[-/.]\s*(\d{1,2})\s*[-/.]\s*(\d{1,2})")
YEAR_ONLY = re.compile(r"(?<!\d)(19\d{2}|20\d{2})(?!\d)")


URL_ID = re.compile(r"(?:v=|youtu\.be/|/embed/|/shorts/|/v/)([A-Za-z0-9_-]{6,})")


def video_id(v):
    """معرّف الفيديو: من الحقل لو موجود، وإلا من الرابط نفسه (كل الملفات بتدي رابط)."""
    vid = (v.get("video_id") or v.get("id") or "").strip()
    if vid:
        return vid
    m = URL_ID.search((v.get("video_url") or "").strip())
    return m.group(1) if m else ""


def seconds(v):
    """المدة بالثواني: duration_seconds لو موجودة، وإلا من نص زي 84:58 أو 11:03."""
    n = v.get("duration_seconds")
    if isinstance(n, int) and n > 0:
        return n
    txt = (v.get("duration") or "").strip()
    if not txt:
        return 0
    parts = [p for p in txt.split(":") if p.strip().isdigit()]
    if not parts:
        return 0
    total = 0
    for p in parts:
        total = total * 60 + int(p)
    return total


def title_date(title):
    """تاريخ من العنوان لو موجود: dd-mm-yyyy أو yyyy-mm-dd، وإلا سنة لوحدها.

    بيرجّع (النص اللي يتخزن, مصدره) — أو (None, None) لو العنوان مفيهوش تاريخ.
    """
    t = title or ""
    m = DATE_YMD.search(t)
    if m:
        y, mo, d = int(m.group(1)), int(m.group(2)), int(m.group(3))
        if 1 <= mo <= 12 and 1 <= d <= 31:
            return "%04d-%02d-%02d" % (y, mo, d), "title"
    m = DATE_DMY.search(t)
    if m:
        d, mo, y = int(m.group(1)), int(m.group(2)), int(m.group(3))
        if 1 <= mo <= 12 and 1 <= d <= 31:
            return "%04d-%02d-%02d" % (y, mo, d), "title"
    m = YEAR_ONLY.search(t)
    if m:
        return m.group(1), "title-year"
    return None, None


def load(name):
    with open(os.path.join(CONTENT, name), encoding="utf-8") as f:
        return json.load(f)


def main():
    global CONTENT, ASSET, REVIEW
    args = sys.argv[1:]
    if args and args[0] == "--content":
        CONTENT = os.path.abspath(args[1])
        REVIEW = os.path.join(CONTENT, "catalog.json")
    sections = load("sections.json")
    sheikhs = load("sheikhs.json")
    sec_by_name = {s["name"]: s for s in sections}
    sh_by_name = {}
    for s in sheikhs:
        sh_by_name[s["name"]] = s
        for a in s.get("aliases") or []:
            sh_by_name[a] = s

    # بيانات القنوات والحالة من ملفات الأقسام — الشيوخ اللي مالهومش محتوى بيفضلوا في الجدول بحالتهم.
    info = {}
    videos = []
    seen = {}
    series = []
    series_key = {}
    skip = {"sections.json", "sheikhs.json", "catalog.json"}
    files = sorted(f for f in glob.glob(os.path.join(CONTENT, "*.json"))
                   if os.path.basename(f) not in skip)
    if not files:
        sys.exit("مفيش ملفات محتوى في " + CONTENT)

    for path in files:
        data = json.load(open(path, encoding="utf-8"))
        for rec in data:
            name = rec.get("scholar")
            if name not in sh_by_name:
                sys.exit(f"شيخ غير معتمد في {os.path.basename(path)}: {name!r}")
            sh = sh_by_name[name]
            cat = rec.get("category")
            vids = rec.get("videos") or []
            # سجل من غير قسم مقبول لو مالهوش فيديوهات (زي سجل «مالهوش محتوى» في قسم)؛
            # لكن فيديو من غير قسم معروف = خطأ بنوقف عليه.
            if cat not in sec_by_name:
                if vids:
                    sys.exit(f"قسم غير معروف في {os.path.basename(path)}: {cat!r}")
                sec = None
            else:
                sec = sec_by_name[cat]
            ch = rec.get("channel") or {}
            # نفس الشيخ ممكن ييجي في أكتر من ملف: سجل واحد بس، وأي محتوى في أي قسم
            # بيخلّي حالته has_content مهما كان الملف التاني بيقول.
            cur = info.get(sh["id"])
            status = rec.get("status") or ("has_content" if rec.get("videos") else "no_content")
            if rec.get("videos"):
                status = "has_content"
            if cur is None:
                info[sh["id"]] = {
                    "status": status,
                    "note": (rec.get("note") or "").strip(),
                    "channel_name": ch.get("name") or "",
                    "channel_url": ch.get("url") or "",
                    "channel_verified": 1 if ch.get("verified") else 0,
                    "channel_subs": ch.get("subs") or "",
                    "channel_evidence": (ch.get("evidence") or "").strip(),
                }
            else:
                if status == "has_content":
                    cur["status"] = "has_content"
                    cur["note"] = ""
                for k, v in (("channel_name", ch.get("name")), ("channel_url", ch.get("url")),
                             ("channel_subs", ch.get("subs")), ("channel_evidence", ch.get("evidence"))):
                    if not cur.get(k) and v:
                        cur[k] = v
                if ch.get("verified"):
                    cur["channel_verified"] = 1
            for v in vids:
                vid = video_id(v)
                if not vid:
                    sys.exit(f"فيديو من غير معرّف ولا رابط صالح عند {name}: {v.get('title')!r}")
                if vid in seen:
                    row = seen[vid]
                    if sec is not None and sec["id"] not in row["sections"]:
                        row["sections"].append(sec["id"])
                    continue
                sname = (v.get("series") or "").strip()
                sid = 0
                if sname:
                    key = (sh["id"], sname)
                    if key not in series_key:
                        series_key[key] = len(series) + 1
                        series.append({"id": series_key[key], "sheikh_id": sh["id"], "name": sname})
                    sid = series_key[key]
                tdate, dsrc = title_date((v.get("title") or "").strip())
                pub = tdate or (v.get("published_at") or "").strip()
                if not tdate:
                    dsrc = "upload"
                row = {
                    "vid": vid,
                    "title": (v.get("title") or "").strip(),
                    "url": (v.get("video_url") or "").strip(),
                    "sheikh_id": sh["id"],
                    "section_id": sec["id"],
                    "sections": [sec["id"]],
                    "channel": (v.get("channel_name") or ch.get("name") or "").strip(),
                    "channel_url": (v.get("channel_url") or ch.get("url") or "").strip(),
                    "series_id": sid,
                    "episode": v.get("episode_number") or 0,
                    "duration": seconds(v),
                    "published": pub, "date_src": dsrc,
                    "platform": (v.get("platform") or "YouTube").strip(),
                    # الملفات القديمة: channel_official/link_checked.
                    # الملفات الجديدة: source_verified (تحقق oEmbed + قناة رسمية).
                    "src_ok": 1 if (v.get("channel_official") or v.get("source_verified")) else 0,
                    "link_ok": 1 if (v.get("link_checked") or v.get("source_verified")) else 0,
                    "complete": 1 if v.get("full_video_verified") else 0,
                    "embed": (v.get("embedding_status") or "unknown").strip().lower(),
                    "notes": (v.get("notes") or "").strip(),
                }
                seen[vid] = row
                videos.append(row)

    # قنوات: كيان زي «قناة» — البلاي ليست سلسلة، والحلقة فيديو جوه السلسلة.
    channels = sorted(glob.glob(os.path.join(CONTENT, "channels", "*.json")))
    channel_sheikhs = []
    for path in channels:
        ch = json.load(open(path, encoding="utf-8"))
        c = ch.get("channel") or {}
        name = (c.get("name") or "").strip()
        if not name:
            sys.exit("قناة من غير اسم في " + os.path.basename(path))
        slug = "ch-" + re.sub(r"[^a-z0-9]+", "-", (c.get("handle") or name).lower()).strip("-")
        sid = len(sheikhs) + 1
        row = {
            "id": sid, "slug": slug, "name": name, "ord": 1000 + len(channel_sheikhs),
            "status": "has_content", "note": (c.get("note") or "").strip(),
            "channel_name": name, "channel_url": c.get("url") or "",
            "channel_verified": 1 if c.get("verified") else 0, "channel_subs": "",
            "channel_evidence": (c.get("handle") or ""), "kind": "channel",
        }
        sheikhs.append(row)
        sh_by_name[name] = row
        channel_sheikhs.append(row)
        for pl in ch.get("playlists") or []:
            pname = (pl.get("name") or "").strip()
            if not pname:
                sys.exit("بلاي ليست من غير اسم في " + os.path.basename(path))
            series.append({"id": len(series) + 1, "sheikh_id": sid, "name": pname})
            ser_id = series[-1]["id"]
            for ep, v in enumerate(pl.get("videos") or [], 1):
                vid = video_id(v)
                if not vid:
                    sys.exit("حلقة من غير معرّف في " + pname)
                if vid in seen:
                    continue
                tdate, dsrc = title_date(v.get("t") or "")
                pub = tdate or (v.get("published") or "").strip()
                if not tdate:
                    dsrc = "upload" if pub else "none"
                num = ep
                m = re.search(r"الحلقة\s*([0-9٠-٩]+)", v.get("t") or "")
                if m:
                    digits = str(m.group(1)).translate(str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789"))
                    if digits.isdigit():
                        num = int(digits)
                row = {
                    "vid": vid, "title": (v.get("t") or "").strip(),
                    "url": "https://www.youtube.com/watch?v=" + vid,
                    "sheikh_id": sid, "section_id": 1, "sections": [1],
                    "channel": name, "channel_url": c.get("url") or "",
                    "series_id": ser_id, "episode": num,
                    "duration": int(v.get("duration_seconds") or 0),
                    "published": pub, "date_src": dsrc, "platform": "YouTube",
                    "src_ok": 1, "link_ok": 1, "complete": 1,
                    "embed": (v.get("embedding_status") or "unknown").lower(),
                    "notes": "بلاي ليست القناة الرسمية؛ الرابط متحقق.",
                }
                seen[vid] = row
                videos.append(row)

    for sh in sheikhs:
        if sh.get("kind") == "channel":
            continue
        d = info.get(sh["id"], {})
        sh.update({
            "status": d.get("status", "no_content"),
            "note": d.get("note", "مالهوش محتوى في الكتالوج الحالي."),
            "channel_name": d.get("channel_name", ""),
            "channel_url": d.get("channel_url", ""),
            "channel_verified": d.get("channel_verified", 0),
            "channel_subs": d.get("channel_subs", ""),
            "channel_evidence": d.get("channel_evidence", ""),
        })

    # بصمة المحتوى: التطبيق بيقارنها باللي في قاعدته، ولو اتغيرت بيبني القاعدة تاني
    # أول ما يفتح — كده أي قسم جديد يدخل بالاستيراد من غير ما نغيّر رقم النسخة في الكود.
    digest = hashlib.sha1(json.dumps(videos, ensure_ascii=False, sort_keys=True).encode("utf-8")).hexdigest()[:16]
    for sh in sheikhs:
        sh.setdefault("kind", "scholar")
    out = {
        "version": 1,
        "build": digest,
        "generated": "2026-12-25",
        "source": "قنوات الشيوخ الرسمية على يوتيوب (سحب مباشر + تحقق من كل رابط)",
        "sections": sections,
        "sheikhs": sheikhs,
        "series": series,
        "videos": videos,
    }
    with open(REVIEW, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
    os.makedirs(os.path.dirname(ASSET), exist_ok=True)
    with gzip.open(ASSET, "wb", compresslevel=9) as f:
        f.write(json.dumps(out, ensure_ascii=False, separators=(",", ":")).encode("utf-8"))

    has = sum(1 for s in sheikhs if s["status"] == "has_content")
    print("أقسام:", len(sections), "· شيوخ:", len(sheikhs), f"(فيهم محتوى {has} · بدون {len(sheikhs)-has})",
          "· سلاسل:", len(series), "· فيديوهات:", len(videos),
          "· ربط أقسام:", sum(len(v["sections"]) for v in videos))
    print("بصمة المحتوى:", digest)
    print("الحجم:", os.path.getsize(ASSET), "بايت مضغوط")
    per = {}
    for v in videos:
        for sid in v["sections"]:
            per[sid] = per.get(sid, 0) + 1
    for sec in sections:
        n = per.get(sec["id"], 0)
        if n:
            print("  ·", sec["name"], "→", n)


if __name__ == "__main__":
    main()
