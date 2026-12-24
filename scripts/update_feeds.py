#!/usr/bin/env python3
"""يحدّث feeds/lectures.json من فيد يوتيوب الرسمي لكل قناة في feeds/channels.json.

بيشتغل من GitHub Actions كل يوم، وبيتكتب في الملف اللي التطبيق بيقراه من النت.
مفيش أي محتوى بيتكتب بإيدينا: العنوان والتاريخ والرقم من الفيد نفسه.
"""
import json
import pathlib
import time
import urllib.request
import xml.etree.ElementTree as ET

NS = {'a': 'http://www.w3.org/2005/Atom', 'yt': 'http://www.youtube.com/xml/schemas/2015'}
ROOT = pathlib.Path(__file__).resolve().parent.parent
FEED = 'https://www.youtube.com/feeds/videos.xml?channel_id='
# كلمات ممنوعة على القنوات اللي شرطها «دروس وخطب بس» (تلاوة/نشيد/أذان)
BLOCK = ('تلاوة', 'سورة', 'نشيد', 'أنشودة', 'اذان', 'أذان', 'ميدلي')


DEADLINE = 85.0  # ثانية — عشان التحديث ما يعلّقش لساعات لو يوتيوب واقع
T0 = time.monotonic()


def fetch(cid, tries=2):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(FEED + cid, headers={'User-Agent': 'iman-feeds/1.0'})
            with urllib.request.urlopen(req, timeout=12) as r:
                return r.read()
        except Exception as e:  # 503 مؤقتة من يوتيوب — نجرّب تاني
            last = e
            time.sleep(2)
    raise last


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
    feed_path = ROOT / 'feeds' / 'lectures.json'
    # القناة اللي فشل جلبها تفضل زي ما هي — الفيد ما بينزلش ولا بيتمسح بسبب عطل مؤقت
    try:
        prev = json.loads(feed_path.read_text(encoding='utf-8')).get('channels', {})
    except Exception:
        prev = {}
    out = {'channels': {}}
    failed = []
    for i, ch in enumerate(cfg['channels']):
        if time.monotonic() - T0 > DEADLINE:
            failed.append(ch['name'])
            if ch['name'] in prev:
                out['channels'][ch['name']] = prev[ch['name']]
            print('وقت خلص', ch['name'], '— الفيد القديم اتحفظ')
            continue
        try:
            title, items = parse(fetch(ch['id']), ch.get('kind') == 'lessons_only')
        except Exception as e:
            failed.append(ch['name'])
            if ch['name'] in prev:
                out['channels'][ch['name']] = prev[ch['name']]
                print('فشل', ch['name'], e, '— الفيد القديم اتحفظ')
            else:
                print('فشل', ch['name'], e, '— مفيش نسخة قديمة')
            continue
        out['channels'][ch['name']] = {
            'channelId': ch['id'],
            'channelTitle': title,
            'items': items,
        }
        print(ch['name'], len(items))
    print('نجح %d من %d' % (len(cfg['channels']) - len(failed), len(cfg['channels'])))
    if len(failed) == len(cfg['channels']):
        print('كل القنوات فشلت — الفيد ما اتغيّرش')
        raise SystemExit(1)
    feed_path.write_text(
        json.dumps(out, ensure_ascii=False, indent=1), encoding='utf-8')


if __name__ == '__main__':
    main()
