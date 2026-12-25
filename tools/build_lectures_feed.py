#!/usr/bin/env python3
"""يبني فيد «خطب ودروس» من YouTube Data API v3: قنوات ← قوايم تشغيل ← حلقات.

المفتاح بيتقرا من متغيّر البيئة YOUTUBE_API_KEY — ممنوع يتكتب في المستودع
أو في الـAPK. لو المتغيّر مش موجود السكربت بيقف ويقول كده.

    YOUTUBE_API_KEY=... python3 tools/build_lectures_feed.py

الناتج: app/src/main/assets/lectures_feed.json
"""
import json
import os
import sys
import urllib.parse
import urllib.request

API = "https://www.googleapis.com/youtube/v3/"

# القنوات المطلوبة: الاسم في التطبيق ← الهاندل على يوتيوب.
CHANNELS = [
    ("قناة الناس", "@AlnasTV"),
    ("قناة الرحمة", "@alrahma"),
    ("دولة التلاوة", "@dawleteltlawa"),
]


def call(key, path, **params):
    params["key"] = key
    url = API + path + "?" + urllib.parse.urlencode(params)
    with urllib.request.urlopen(url, timeout=30) as r:
        return json.load(r)


def channel_id(key, handle):
    d = call(key, "channels", part="id,snippet", forHandle=handle.lstrip("@"))
    items = d.get("items") or []
    if not items:
        return None, None
    it = items[0]
    thumbs = it["snippet"].get("thumbnails") or {}
    avatar = (thumbs.get("medium") or thumbs.get("default") or {}).get("url")
    return it["id"], avatar


def playlists(key, cid):
    out, token = [], None
    while True:
        d = call(key, "playlists", part="id,snippet", channelId=cid,
                 maxResults=50, **({"pageToken": token} if token else {}))
        for it in d.get("items", []):
            out.append({"id": it["id"], "title": it["snippet"]["title"], "items": []})
        token = d.get("nextPageToken")
        if not token:
            return out


def playlist_items(key, pid):
    out, token = [], None
    while True:
        d = call(key, "playlistItems", part="snippet,contentDetails", playlistId=pid,
                 maxResults=50, **({"pageToken": token} if token else {}))
        for it in d.get("items", []):
            sn = it["snippet"]
            vid = (it.get("contentDetails") or {}).get("videoId") or sn["resourceId"]["videoId"]
            out.append({"id": vid, "t": sn["title"],
                        "d": (sn.get("publishedAt") or "")[:10]})
        token = d.get("nextPageToken")
        if not token:
            return out


def main():
    key = os.environ.get("YOUTUBE_API_KEY", "").strip()
    if not key:
        sys.exit("YOUTUBE_API_KEY مش موجود في البيئة — الفيد مش هيتعمل من غير مفتاح.")
    feed = {"channels": {}}
    for name, handle in CHANNELS:
        cid, avatar = channel_id(key, handle)
        if not cid:
            print("تحذير: ملقيتش القناة", handle, file=sys.stderr)
            continue
        pls = playlists(key, cid)
        for p in pls:
            p["items"] = playlist_items(key, p["id"])
        feed["channels"][name] = {"channelId": cid, "avatar": avatar, "playlists": pls}
        print(name, "->", len(pls), "بلاي ليست،",
              sum(len(p["items"]) for p in pls), "حلقة")
    out = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                       "app", "src", "main", "assets", "lectures_feed.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(feed, f, ensure_ascii=False, indent=1)
    print("اتكتب", out)


if __name__ == "__main__":
    main()
