#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يشيل شريط الطرة الزخرفي والخط الرأسي الرفيع من طرفَي كل صفحة مصحف."""
import glob
import json
import os

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DIR = os.path.join(ROOT, "app", "src", "main", "assets", "mushaf_mumtaz")
LOG = os.path.join(ROOT, "data", "strip_bands_log.json")
MAX_BAND = 200
MAX_RULE = 3
EDGE = 0.15


def groups(cols):
    out = []
    start = None
    for x, c in enumerate(cols):
        if c > 0 and start is None:
            start = x
        elif c == 0 and start is not None:
            out.append((start, x - 1))
            start = None
    if start is not None:
        out.append((start, len(cols) - 1))
    return out


def plan(a):
    alpha = a[:, :, 3]
    cols = (alpha > 24).sum(axis=0)
    w = len(cols)
    g = groups(cols)
    if not g:
        return []
    drop = []
    keep = list(g)
    if len(keep) >= 2:
        first = keep[0]
        if first[1] - first[0] + 1 <= MAX_BAND and first[0] <= EDGE * w:
            drop.append(first)
            keep = keep[1:]
        if len(keep) >= 2:
            last = keep[-1]
            if last[1] - last[0] + 1 <= MAX_BAND and last[1] >= (1 - EDGE) * w:
                drop.append(last)
                keep = keep[:-1]
    if not keep:
        return drop
    block = keep[0]
    tall = 0.85 * cols.max()
    x = block[0]
    run = []
    while x <= block[1] and cols[x] >= tall and len(run) < MAX_RULE:
        run.append(x)
        x += 1
    if run and x <= block[1] and cols[x] < tall:
        drop.append((run[0], run[-1]))
    x = block[1]
    run = []
    while x >= block[0] and cols[x] >= tall and len(run) < MAX_RULE:
        run.append(x)
        x -= 1
    if run and x >= block[0] and cols[x] < tall:
        drop.append((min(run), max(run)))
    return drop


def main():
    files = sorted(glob.glob(os.path.join(DIR, "p[0-9][0-9][0-9].webp")))
    log = {}
    if os.path.exists(LOG):
        log = json.load(open(LOG, encoding="utf-8"))
    changed = 0
    for f in files:
        name = os.path.basename(f)
        if name in log:
            continue
        a = np.array(Image.open(f).convert("RGBA"))
        drop = plan(a)
        if drop:
            before = a[:, :, 3].copy()
            for x0, x1 in drop:
                a[:, x0:x1 + 1, 3] = 0
            mask = np.zeros(a.shape[1], dtype=bool)
            for x0, x1 in drop:
                mask[x0:x1 + 1] = True
            diff = int((a[:, :, 3] != before).sum())
            outside = int((a[:, :, 3][:, ~mask] != before[:, ~mask]).sum())
            tmp = f + ".tmp"
            Image.fromarray(a, "RGBA").save(tmp, "WEBP", lossless=True, quality=100, method=3)
            os.replace(tmp, f)
            changed += 1
        else:
            diff = 0
            outside = 0
        log[name] = {"drop": drop, "changed_px": diff, "changed_outside": outside}
        if drop:
            print("%s: %s" % (name, drop), flush=True)
        if len(log) % 10 == 0:
            json.dump(log, open(LOG, "w", encoding="utf-8"), ensure_ascii=False)
    json.dump(log, open(LOG, "w", encoding="utf-8"), ensure_ascii=False)
    print("صفحات اتغيّرت: %d من %d" % (changed, len(files)))
    print("صفحات اتغيّر فيها حاجة بره الأعمدة المستهدفة: %d" %
          len([k for k, v in log.items() if v.get("changed_outside")]))


if __name__ == "__main__":
    main()
