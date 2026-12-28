#!/usr/bin/env python3
"""سحب فيديوهات قنوات يوتيوب الرسمية (ytInitialData + continuation)."""
import argparse, gzip, json, os, re, glob
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/124.0 Safari/537.36")
HEADERS = {"User-Agent": UA, "Accept-Language": "ar,en;q=0.8"}


def get(url, data=None):
    req = urllib.request.Request(url, data=data, headers=HEADERS)
    if data is not None:
        req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read().decode("utf-8", "replace")


def init_data(html):
    m = re.search(r"var ytInitialData = (\{.*?\});</script>", html, re.S)
    if not m:
        m = re.search(r'window\["ytInitialData"\] = (\{.*?\});', html, re.S)
    if not m:
        return None
    try:
        return json.loads(m.group(1))
    except Exception:
        return None


def api_key(html):
    m = re.search(r'"INNERTUBE_API_KEY":"([^"]+)"', html)
    return m.group(1) if m else None


def client_version(html):
    m = re.search(r'"INNERTUBE_CLIENT_VERSION":"([^"]+)"', html)
    return m.group(1) if m else "2.20240101.00.00"


def walk_videos(node, out):
    if isinstance(node, dict):
        vr = node.get("videoRenderer")
        if isinstance(vr, dict):
            vid = vr.get("videoId")
            t = vr.get("title") or {}
            title = ""
            if isinstance(t, dict):
                if t.get("runs"):
                    title = "".join(x.get("text", "") for x in t["runs"])
                elif t.get("simpleText"):
                    title = t["simpleText"]
            pub = ((vr.get("publishedTimeText") or {}).get("simpleText") or "")
            dur = ((vr.get("lengthText") or {}).get("simpleText") or "")
            if vid:
                out.append({"vid": vid, "title": title.strip(),
                            "published": pub.strip(), "duration": dur.strip()})
        lk = node.get("lockupViewModel")
        if isinstance(lk, dict):
            cid = lk.get("contentId")
            if cid and isinstance(cid, str) and len(cid) == 11:
                title = ""
                try:
                    title = lk["metadata"]["lockupMetadataViewModel"]["title"]["content"]
                except Exception:
                    pass
                out.append({"vid": cid, "title": (title or "").strip(),
                            "published": "", "duration": ""})
        for v in node.values():
            walk_videos(v, out)
    elif isinstance(node, list):
        for v in node:
            walk_videos(v, out)


def find_continuation(node):
    if isinstance(node, dict):
        c = node.get("continuationCommand")
        if isinstance(c, dict) and c.get("token"):
            return c["token"]
        for v in node.values():
            t = find_continuation(v)
            if t:
                return t
    elif isinstance(node, list):
        for v in node:
            t = find_continuation(v)
            if t:
                return t
    return None


def pull_channel(url, pages):
    videos = []
    try:
        html = get(url.rstrip("/") + "/videos")
    except Exception as e:
        return [], "fetch: %s" % e
    data = init_data(html)
    if data is None:
        return [], "no ytInitialData"
    key = api_key(html)
    ver = client_version(html)
    walk_videos(data, videos)
    token = find_continuation(data)
    for _ in range(max(0, pages - 1)):
        if not token or not key:
            break
        body = json.dumps({"context": {"client": {"clientName": "WEB", "clientVersion": ver,
                                                 "hl": "ar", "gl": "EG"}},
                           "continuation": token}).encode()
        try:
            resp = get("https://www.youtube.com/youtubei/v1/browse?key=" + key + "&prettyPrint=false", data=body)
        except Exception as e:
            return videos, "continuation: %s" % e
        try:
            d = json.loads(resp)
        except Exception:
            return videos, "continuation: not json"
        walk_videos(d, videos)
        token = find_continuation(d)
    seen, out = set(), []
    for v in videos:
        if v["vid"] in seen:
            continue
        seen.add(v["vid"])
        out.append(v)
    return out, None


def catalog_ids():
    ids = set()
    p = os.path.join(ROOT, "source/app/src/main/assets/lectures/catalog.json.gzip")
    if os.path.exists(p):
        d = json.load(gzip.open(p, "rt", encoding="utf-8"))
        for v in d.get("videos", []):
            ids.add(v.get("vid"))
    return ids


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--pages", type=int, default=2)
    ap.add_argument("--channels", type=int, default=0)
    ap.add_argument("--out", default="/tmp/pull.json")
    a = ap.parse_args()
    urls = []
    for f in sorted(glob.glob(os.path.join(ROOT, "content/lectures/section*.json"))):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except Exception:
            continue
        for rec in d:
            ch = rec.get("channel") or {}
            u = ch.get("url")
            if u and u not in [x[1] for x in urls]:
                urls.append((ch.get("name") or "", u))
    urls.append(("دولة التلاوة", "https://www.youtube.com/@DawletElTlawa"))
    if a.channels:
        urls = urls[:a.channels]
    known = catalog_ids()
    print("channels %d · catalog %d" % (len(urls), len(known)))
    ok = fail = new_total = 0
    result = []
    for name, u in urls:
        vids, err = pull_channel(u, a.pages)
        if err:
            fail += 1
            print("FAIL  %-40s %s" % (name[:40], err))
            result.append({"name": name, "url": u, "error": err})
            continue
        ok += 1
        fresh = [v for v in vids if v["vid"] not in known]
        new_total += len(fresh)
        print("OK    %-40s %4d · new %d" % (name[:40], len(vids), len(fresh)))
        result.append({"name": name, "url": u, "videos": vids, "new": len(fresh)})
    json.dump({"channels": result, "ok": ok, "fail": fail, "new": new_total},
              open(a.out, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("ok %d · fail %d · new %d" % (ok, fail, new_total))


if __name__ == "__main__":
    main()
