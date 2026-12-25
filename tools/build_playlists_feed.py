#!/usr/bin/env python3
"""يبني فيد قوايم التشغيل من RSS يوتيوب — بدون أي مفتاح ولا حصة.

المدخل: tools/playlists_harvest.json بالشكل {اسم القناة: [playlistId, ...]}
(الحصاد بيتم من صفحة القناة /playlists في المتصفح، مرة واحدة، وبيتكرر لما تتغير).

لكل بلاي ليست بيقرا:
    https://www.youtube.com/feeds/videos.xml?playlist_id=<ID>
ويرجّع العنوان والحلقات (المعرّف، العنوان، التاريخ).

الناتج: app/src/main/assets/lectures_playlists.json
"""
import json
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
HARVEST = os.path.join(HERE, "playlists_harvest.json")
OUT = os.path.join(HERE, "..", "source", "app", "src", "main", "assets",
                   "lectures_playlists.json")
FEED = "https://www.youtube.com/feeds/videos.xml?playlist_id="


def fetch(pid):
    r = subprocess.run(["curl", "-sL", "--max-time", "25", FEED + pid],
                       capture_output=True)
    return r.stdout.decode("utf-8", "ignore")


def parse(xml):
    title = re.search(r"<title>(.*?)</title>", xml)
    entries = []
    for m in re.finditer(r"<entry>(.*?)</entry>", xml, re.S):
        e = m.group(1)
        vid = re.search(r"<yt:videoId>(.*?)</yt:videoId>", e)
        t = re.search(r"<title>(.*?)</title>", e)
        d = re.search(r"<published>(.*?)</published>", e)
        if vid and t:
            entries.append({"id": vid.group(1), "t": t.group(1),
                            "d": (d.group(1)[:10] if d else "")})
    return (title.group(1) if title else ""), entries


def main():
    if not os.path.exists(HARVEST):
        sys.exit("مفيش ملف حصاد: " + HARVEST)
    harvest = json.load(open(HARVEST, encoding="utf-8"))
    out = {"channels": {}}
    for channel, ids in harvest.items():
        pls = []
        for pid in ids:
            title, items = parse(fetch(pid))
            if not items:
                print("تخطّي بلاي ليست فاضية:", pid, file=sys.stderr)
                continue
            pls.append({"id": pid, "title": title, "items": items})
        out["channels"][channel] = pls
        print(channel, "->", len(pls), "بلاي ليست،",
              sum(len(p["items"]) for p in pls), "حلقة")
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
    print("اتكتب", OUT)


if __name__ == "__main__":
    main()
