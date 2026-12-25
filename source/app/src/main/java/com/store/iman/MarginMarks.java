package com.store.iman;

import android.graphics.Bitmap;

/**
 * شرايط الهامش المطبوعة في صفحة المصحف: اسم السورة (شمال) والجزء (يمين) فوق،
 * ورقم الصفحة في نص الهامش اللي تحت.
 *
 * مش بنكتبهم — بنقصّهم من صورة الصفحة الأصلية زي ما هما مطبوعين بنفس الشكل
 * والمقاس والمكان، وبنغيّر لون الحبر بس للذهبي بتاع التطبيق: القصّة بتتحوّل
 * لقناع (شفافية = قوة الحبر) وبنلوّنه بالذهبي.
 */
final class MarginMarks {

    static final int GOLD = 0xFFD9BA74;
    /** فرق اللون عن لون الورق اللي بعده تبقى البكسلة حبر. */
    private static final int INK_DIST = 60;
    /** الفرق اللي عنده الحبر يبقى معتم بالكامل. */
    private static final int INK_FULL = 160;

    static final class Marks {
        final Bitmap surah;    // شمال فوق
        final Bitmap juz;      // يمين فوق
        final Bitmap number;   // نص تحت

        Marks(Bitmap surah, Bitmap juz, Bitmap number) {
            this.surah = surah;
            this.juz = juz;
            this.number = number;
        }

        boolean isEmpty() {
            return surah == null && juz == null && number == null;
        }
    }

    private MarginMarks() {
    }

    /** بيقصّ التلات شرايط من الصفحة نفسها. أي شرط مش موجود بيفضل null (فاضي). */
    static Marks extract(Bitmap page) {
        return extract(page, false);
    }

    /** stripDots=true: بتشيل النقط الدهبي الصغيرة اللي جنب اسم السورة/الجزء (وضع الشاشة الكاملة). */
    static Marks extract(Bitmap page, boolean stripDots) {
        if (page == null) return null;
        try {
            int W = page.getWidth(), H = page.getHeight();
            if (W < 200 || H < 300) return null;
            int topEnd = Math.min(H, (int) (0.156f * H));
            int paper = paperOf(page, W, topEnd);
            int botStart = Math.min(H - 1, (int) (0.844f * H));

            // ===== فوق: نافذة نص الهامش =====
            int[] top = new int[W * topEnd];
            page.getPixels(top, 0, W, 0, 0, W, topEnd);
            int[] topY = new int[W];
            int minTop = Integer.MAX_VALUE;
            for (int x = 0; x < W; x++) {
                int ty = Integer.MAX_VALUE;
                for (int y = 0; y < topEnd; y++) {
                    if (ink(top[y * W + x], paper)) { ty = y; break; }
                }
                topY[x] = ty;
                if (ty < minTop) minTop = ty;
            }
            if (minTop == Integer.MAX_VALUE) return null;
            int winT = minTop;
            int winB = Math.min(topEnd, minTop + Math.max(8, (int) (0.032f * H)));

            int[] colInk = new int[W];
            for (int x = 0; x < W; x++) {
                int c = 0;
                for (int y = winT; y < winB; y++) if (ink(top[y * W + x], paper)) { c = 1; break; }
                colInk[x] = c;
            }
            java.util.List<int[]> runs = runs(colInk, 25);
            java.util.List<int[]> blocks = new java.util.ArrayList<int[]>();
            for (int[] r : runs) {
                if (r[1] - r[0] + 1 < Math.max(8, (int) (0.03f * W))) continue;
                int t = -1, b = -1;
                for (int y = winT; y < winB; y++) {
                    boolean any = false;
                    for (int x = r[0]; x <= r[1]; x++) if (ink(top[y * W + x], paper)) { any = true; break; }
                    if (any) { if (t < 0) t = y; b = y; }
                }
                if (t >= 0) blocks.add(new int[]{r[0], t, r[1], b});
            }
            int[] sRect = blocks.isEmpty() ? null : blocks.get(0);
            int[] jRect = blocks.size() > 1 ? blocks.get(blocks.size() - 1) : null;

            // ===== تحت: رقم الصفحة =====
            int botH = H - botStart;
            int[] bot = new int[W * botH];
            page.getPixels(bot, 0, W, 0, botStart, W, botH);
            int[] rowInk = new int[botH];
            for (int y = 0; y < botH; y++) {
                int c = 0;
                for (int x = 0; x < W; x++) if (ink(bot[y * W + x], paper)) { c = 1; break; }
                rowInk[y] = c;
            }
            java.util.List<int[]> bands = runs(rowInk, 10);
            int[] nRect = null;
            if (!bands.isEmpty()) {
                int[] last = bands.get(bands.size() - 1);
                int bh = last[1] - last[0] + 1;
                if (bh <= Math.max(6, (int) (0.045f * H))) {
                    int[] cc = new int[W];
                    for (int x = 0; x < W; x++) {
                        int c = 0;
                        for (int y = last[0]; y <= last[1]; y++) if (ink(bot[y * W + x], paper)) { c = 1; break; }
                        cc[x] = c;
                    }
                    java.util.List<int[]> nr = runs(cc, 25);
                    int[] best = null;
                    for (int[] r : nr) {
                        int w = r[1] - r[0] + 1;
                        if (w < Math.max(6, (int) (0.005f * W)) || w > (int) (0.20f * W)) continue;
                        if (best == null || w > best[1] - best[0] + 1) best = r;
                    }
                    if (best != null) {
                        nRect = new int[]{best[0], botStart + last[0], best[1], botStart + last[1]};
                    }
                }
            }

            Bitmap sBmp = sRect == null ? null : gold(page, sRect, paper);
            Bitmap jBmp = jRect == null ? null : gold(page, jRect, paper);
            Bitmap nBmp = nRect == null ? null : gold(page, nRect, paper);
            if (stripDots) {
                sBmp = stripDots(sBmp);
                jBmp = stripDots(jBmp);
            }
            return new Marks(sBmp, jBmp, nBmp);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * بيشيل رتوش الشريط الدهبي اللي تحت الاسمين: القناع بيقصّ لحد أول فراغ أفقي
     * (٤ صفوف من غير حبر) بعد نص الاسم — اللي بعده هو رأس شريط الزخرفة، وده اللي
     * كان بيبان كأربع نقط دهبي تحت «اسم السورة» و«اسم الجزء».
     */
    static Bitmap stripDots(Bitmap m) {
        if (m == null) return null;
        try {
            int w = m.getWidth(), h = m.getHeight();
            int[] px = new int[w * h];
            m.getPixels(px, 0, w, 0, 0, w, h);
            int cut = h;
            int gap = 0;
            for (int y = Math.max(1, (int) (h * 0.35f)); y < h; y++) {
                boolean any = false;
                for (int x = 0; x < w; x++) {
                    if ((px[y * w + x] >>> 24) > 40) { any = true; break; }
                }
                if (!any) {
                    gap++;
                    if (gap >= 4) { cut = y - gap + 1; break; }
                } else {
                    gap = 0;
                }
            }
            if (cut >= h || cut < h * 0.5f) return m;
            return Bitmap.createBitmap(m, 0, 0, w, cut);
        } catch (Throwable t) {
            return m;
        }
    }

    /** يقصّ المستطيل من الصفحة ويحوّله لقناع حبر بلون الذهبي. */
    private static Bitmap gold(Bitmap page, int[] r, int paper) {
        int x0 = Math.max(0, r[0]), y0 = Math.max(0, r[1]);
        int w = Math.min(page.getWidth() - x0, r[2] - r[0] + 1);
        int h = Math.min(page.getHeight() - y0, r[3] - r[1] + 1);
        if (w <= 0 || h <= 0) return null;
        int[] px = new int[w * h];
        page.getPixels(px, 0, w, x0, y0, w, h);
        int rgb = GOLD & 0x00FFFFFF;
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int a = dist(p, paper) * 255 / INK_FULL;
            if (a > 255) a = 255;
            px[i] = (a << 24) | rgb;
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    /** فرق البكسلة عن لون الورق (أكبر فرق قناة). */
    private static int dist(int p, int paper) {
        int dr = Math.abs(((p >> 16) & 0xff) - ((paper >> 16) & 0xff));
        int dg = Math.abs(((p >> 8) & 0xff) - ((paper >> 8) & 0xff));
        int db = Math.abs((p & 0xff) - (paper & 0xff));
        return Math.max(dr, Math.max(dg, db));
    }

    private static boolean ink(int p, int paper) {
        return dist(p, paper) > INK_DIST;
    }

    /** لون الورق = أكتر لون متكرر في الشريط العلوي (الصفحة لون واحد). */
    private static int paperOf(Bitmap page, int W, int topEnd) {
        try {
            int[] px = new int[W * topEnd];
            page.getPixels(px, 0, W, 0, 0, W, topEnd);
            int[] hist = new int[4096];
            for (int i = 0; i < px.length; i += 5) {
                int p = px[i];
                int k = (((p >> 20) & 0xF) << 8) | (((p >> 12) & 0xF) << 4) | ((p >> 4) & 0xF);
                hist[k]++;
            }
            int best = 0, bi = 0;
            for (int i = 0; i < hist.length; i++) if (hist[i] > best) { best = hist[i]; bi = i; }
            int r = ((bi >> 8) & 0xF) * 17, g = ((bi >> 4) & 0xF) * 17, b = (bi & 0xF) * 17;
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        } catch (Throwable t) {
            return 0xFFFFFFFF;
        }
    }

    /** مجموعات القيم المتصلة اللي بينها فاصل أكبر من gap. */
    private static java.util.List<int[]> runs(int[] v, int gap) {
        java.util.List<int[]> out = new java.util.ArrayList<int[]>();
        int n = v.length, x = 0;
        while (x < n) {
            while (x < n && v[x] == 0) x++;
            if (x >= n) break;
            int s = x;
            while (x < n && v[x] != 0) x++;
            int e = x - 1;
            if (!out.isEmpty() && s - out.get(out.size() - 1)[1] <= gap) {
                out.get(out.size() - 1)[1] = e;
            } else {
                out.add(new int[]{s, e});
            }
        }
        return out;
    }
}
