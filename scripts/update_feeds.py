#!/usr/bin/env python3
"""يحدّث feeds/lectures.json من فيد يوتيوب الرسمي لكل قناة في feeds/channels.json.

بيشتغل من GitHub Actions كل يوم، وبيتكتب في الملف اللي التطبيق بيقراه من النت.
مفيش أي محتوى بيتكتب بإيدينا: العنوان والتاريخ والرقم من الفيد نفسه.
"""
import json
import pathlib
import urllib.request
import xml.etree.ElementTree as ET

NS = {'a': 'http://www.w3.org/2005/Atom', 'yt': 'http://www.youtube.com/xml/schemas/2015'}
ROOT = pathlib.Path(__file__).resolve().parent.parent
FEED = 'https://www.youtube.com/feeds/videos.xml?channel_id='
# كلمات ممنوعة على القنوات اللي شرطها «دروس وخطب بس» (تلاوة/نشيد/أذان)
BLOCK = ('تلاوة', 'سورة', 'نشيد', 'أنشودة', 'اذان', 'أذان', 'ميدلي')


def fetch(cid):
    req = urllib.request.Request(FEED + cid, headers={'User-Agent': 'iman-feeds/1.0'})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()


def parse(xml, lessons_only):
    root = ET.fromstring(xml)
    items = []
    for e in root.findall('a:entry', NS):
        title = (e.find('a:title', NS).text or '').strip()
        if lessons_only and any(b in title for b in BLOCK):
            continue
        items.append({
            'id': e.find('yt:videoId', NS).text,
            't': title,
            'd': e.find('a:published', NS).text[:10],
        })
    return root.find('a:title', NS).text, items[:15]


def main():
    cfg = json.loads((ROOT / 'feeds' / 'channels.json').read_text(encoding='utf-8'))
    out = {'channels': {}}
    for ch in cfg['channels']:
        try:
            title, items = parse(fetch(ch['id']), ch.get('kind') == 'lessons_only')
        except Exception as e:
            print('skip', ch['name'], e)
            continue
        out['channels'][ch['name']] = {
            'channelId': ch['id'],
            'channelTitle': title,
            'items': items,
        }
        print(ch['name'], len(items))
    (ROOT / 'feeds' / 'lectures.json').write_text(
        json.dumps(out, ensure_ascii=False, indent=1), encoding='utf-8')


if __name__ == '__main__':
    main()
