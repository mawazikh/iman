#!/usr/bin/env python3
"""يضيف دروس/خطب القنوات الرسمية اللي اتسحبت (سحب «أحدث ٣٠٠» لكل قناة) للكتالوج.

القاعدة اللي المهندس حدّدها:
  - يتضاف بس اللي ليه قسم واضح من العنوان.
  - اللي ملهوش قسم مايتضافش خالص.
  - الشورتات/المقاطع/الإعلانات ما تتضافش.
  - مصدر كل فيديو (القناة) يفضل في البيانات.

التصنيف كلمات مفتاحية على العنوان بعد تطبيع (شيل التشكيل، توحيد الألف/الياء/التاء)،
ومطابقة على حدود الكلمة (مش جوه كلمة) عشان «علي» ما تتطابقش مع «على»،
وبنشيل اسم الشيخ والقاب من العنوان قبل المطابقة عشان اسم الشيخ ما يحددش القسم.

المدة بتتاخد من سحب yt-dlp المسطّح لو موجودة (/tmp/dur/*.txt)، وإلا صفر —
مافيش أي رقم بيتخترع.
"""
import glob
import gzip
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "source/app/src/main/assets/lectures/catalog.json.gzip")
PULL = "/tmp/pull_full.json"
DUR_DIR = "/tmp/dur"

CLIP = ["مقطع", "شورت", "shorts", "reels", "ريلز", "تيزر", "إعلان", "برومو", "كلوز", "مشهد", "لحظة"]

# قسم -> كلمات مفتاحية (بتتطابق ككلمات كاملة، أو عبارات متجاورة)
KW = {
    1: ["خطبة", "خطب", "الجمعة", "منبر"],
    2: ["عقيدة", "توحيد", "القدر", "الغيبيات", "أسماء الله", "اسم الله", "الإيمان", "الملائكة", "البعث"],
    3: ["فقه", "صلاة", "الصلوات", "زكاة", "صيام", "حج", "عمرة", "طهارة", "وضوء", "الوضوء",
        "الجنابة", "معاملات", "فتوى", "أحكام", "الطهارة", "الصيام", "الزكاة", "الحج"],
    4: ["تفسير", "قرآن", "القرآن", "سورة", "تدبر", "تلاوة", "مصحف", "الكرسي", "الفاتحة", "حفظ القرآن"],
    5: ["حديث", "أحاديث", "بخاري", "مسلم", "سند", "الصحيح", "رياض الصالحين", "السنن", "السنة النبوية"],
    6: ["سيرة", "السيرة", "الهجرة", "غزوة", "غزوات", "المدينة المنورة", "فتح مكة", "النبوية"],
    7: ["الأنبياء", "أنبياء", "يوسف", "موسى", "إبراهيم", "نوح", "عيسى", "آدم", "يونس", "أيوب"],
    8: ["صحابة", "الصحابة", "التابعين", "أبو بكر", "عمر بن الخطاب", "عثمان بن عفان",
        "علي بن أبي طالب", "خالد بن الوليد", "تاريخ", "الأندلس", "الخلافة"],
    9: ["تزكية", "القلب", "إخلاص", "تقوى", "خشوع", "الرقائق", "مدارج السالكين", "إصلاح القلوب"],
    10: ["توبة", "الآخرة", "الجنة", "النار", "الموت", "القبر", "الحساب", "القيامة", "يوم القيامة"],
    11: ["أسرة", "الأسرة", "زواج", "الزواج", "تربية", "الأبناء", "طلاق", "الأولاد", "البيت المسلم"],
    12: ["شباب", "الشباب", "دعوة", "الدعوة", "الداعية"],
    13: ["أذكار", "الأذكار", "دعاء", "الدعاء", "رقية", "الرقية", "استغفار", "ذكر الله"],
    14: ["المرأة", "المرأة المسلمة", "النساء", "الحجاب", "الأم"],
    15: ["رمضان", "العيد", "المولد", "الأضحى", "المواسم", "عشر ذي الحجة", "ليالي العشر", "عرفة"],
}

HONORIFICS = ["الشيخ", "الدكتور", "الداعية", "فضيلة", "الأستاذ", "أ.د", "د.", "رحمه الله",
              "حفظه الله", "القناة الرسمية", "الرسمية", "برنامج", "حلقة", "الحلقة", "لقاء",
              "مؤسسة", "العلامة", "الإمام"]

_TASHKEEL = re.compile(r"[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
_NORM = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ى": "ي", "ئ": "ي", "ؤ": "و",
                       "ة": "ه", "ﻻ": "لا"})


def norm(s):
    s = _TASHKEEL.sub("", s or "")
    s = s.translate(_NORM)
    return s


def tokens(s):
    return [t for t in re.split(r"[^0-9A-Za-z\u0621-\u064A]+", norm(s)) if t]


def bare(t):
    """شيل «ال» وحروف الجر/العطف الملزوقة، عشان «بالتوبة» تتطابق مع «توبة»."""
    for _ in range(3):
        if t.startswith("ال") and len(t) > 4:
            t = t[2:]
        elif t[:1] in ("و", "ب", "ل", "ف", "ك") and len(t) > 4:
            t = t[1:]
        else:
            break
    return t


def has_phrase(toks, phrase):
    p = [bare(x) for x in tokens(phrase)]
    if not p:
        return False
    n = len(p)
    for i in range(len(toks) - n + 1):
        if [bare(x) for x in toks[i:i + n]] == p:
            return True
    return False


def load_durations():
    dur = {}
    for f in glob.glob(os.path.join(DUR_DIR, "*.txt")):
        for line in open(f, encoding="utf-8", errors="replace"):
            parts = line.strip().split("|")
            if len(parts) == 2 and parts[1].isdigit() and int(parts[1]) > 0:
                dur[parts[0]] = int(parts[1])
    return dur


def classify(title, strip_words):
    toks = tokens(title)
    toks = [t for t in toks if t not in strip_words]
    best, best_score = None, 0
    for sid, kws in KW.items():
        score = 0
        for k in kws:
            if has_phrase(toks, k):
                score += len(tokens(k))
        if score > best_score:
            best, best_score = sid, score
    return best


def main():
    cat = json.load(gzip.open(SRC, "rt", encoding="utf-8"))
    known = set(v["vid"] for v in cat["videos"])
    pull = json.load(open(PULL, encoding="utf-8"))["channels"]
    dur = load_durations()
    by_url = {s["channel_url"].rstrip("/"): s for s in cat["sheikhs"]}

    added = []
    per = {}
    skipped_clip = skipped_none = skipped_tilawa = 0
    dur_hits = 0
    for ch in pull:
        sh = by_url.get((ch.get("url") or "").rstrip("/"))
        if sh is None:
            continue
        if "التلاوة" in (ch.get("name") or ""):
            skipped_tilawa += sum(1 for v in ch.get("videos", []) if v["vid"] not in known)
            continue
        strip = set(tokens(sh["name"])) | set(tokens(ch.get("name") or ""))
        for h in HONORIFICS:
            strip |= set(tokens(h))
        for v in ch.get("videos", []):
            if v["vid"] in known:
                continue
            title = v.get("title") or ""
            if any(c in title.lower() for c in CLIP):
                skipped_clip += 1
                continue
            sid = classify(title, strip)
            if not sid:
                skipped_none += 1
                continue
            d = dur.get(v["vid"], 0)
            if d:
                dur_hits += 1
            added.append({
                "vid": v["vid"],
                "title": title,
                "url": "https://www.youtube.com/watch?v=" + v["vid"],
                "sheikh_id": sh["id"],
                "section_id": sid,
                "sections": [sid],
                "channel": ch.get("name") or sh.get("channel_name") or "",
                "channel_url": ch.get("url") or sh.get("channel_url") or "",
                "series_id": 0, "episode": 0, "duration": d,
                "published": "", "date_src": "channel", "platform": "YouTube",
                "src_ok": 1, "link_ok": 0, "complete": 0, "embed": "unknown",
                "notes": "سحب قائمة القناة الرسمية (أحدث ٣٠٠ فيديو) — الرابط من يوتيوب نفسه، "
                         "مااتفتحش فرديًا، والمدة من قائمة القناة لو ظاهرة",
            })
            per[sid] = per.get(sid, 0) + 1

    cat["videos"].extend(added)
    out = json.dumps(cat, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    with open(SRC, "wb") as f:
        with gzip.GzipFile(fileobj=f, mode="wb", compresslevel=9, mtime=0) as g:
            g.write(out)

    names = {s["id"]: s["name"] for s in cat["sections"]}
    print("added", len(added), "| clips", skipped_clip, "| no_section", skipped_none,
          "| tilawa_new_skipped", skipped_tilawa, "| with_duration", dur_hits)
    for sid in sorted(per):
        print("  %2d %-45s %d" % (sid, names.get(sid, ""), per[sid]))


if __name__ == "__main__":
    main()
