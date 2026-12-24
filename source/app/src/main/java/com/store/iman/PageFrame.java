package com.store.iman;

import android.graphics.Bitmap;

/**
 * قياس منطقة النص في صفحة المصحف من الصورة نفسها — من غير أرقام ثابتة.
 *
 * الطريقة: بنقيس كثافة الحبر في كل عمود وكل صف (الحبر = أي بكسل مختلف عن خلفية الورقة،
 * وخلفية الورقة بتتاخد من حواف الصورة). شرايط الإطار المطبوع — الزخرفة الجانبية، شريط اسم
 * السورة فوق، وشريط رقم الصفحة تحت — كثافتها عالية جدًا (أعلى من ٥٥٪ من أعلى كثافة في
 * الصفحة)، والنص كثافته متوسطة. فالنص = اللي بين آخر شريط من الأول وأول شريط من الآخر.
 *
 * النتيجة نسب 0..1 من الصورة، أو null لو القياس مش مضمون.
 */
public final class PageFrame {

    private static final int SAMPLE_W = 480;
    private static final int DIFF = 45;
    /** نسبة الكثافة اللي فوقها بنعتبر العمود/الصف جزء من شريط الإطار. */
    private static final float BAND_RATIO = 0.55f;

    private PageFrame() {
    }

    /** حدود النص {left, top, right, bottom} كنسب، أو null. */
    public static float[] textBox(Bitmap b) {
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            if (W < 16 || H < 16) return null;
            int sw = SAMPLE_W;
            int sh = Math.max(32, Math.round(H * (sw / (float) W)));
            Bitmap small = Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();

            long sr = 0, sg = 0, sb = 0, sa = 0;
            for (int x = 0; x < sw; x++) {
                for (int y : new int[]{0, sh - 1}) {
                    int p = px[y * sw + x];
                    sr += (p >> 16) & 0xFF;
                    sg += (p >> 8) & 0xFF;
                    sb += p & 0xFF;
                    sa += (p >>> 24) & 0xFF;
                }
            }
            int bgR = (int) (sr / (2L * sw)), bgG = (int) (sg / (2L * sw));
            int bgB = (int) (sb / (2L * sw)), bgA = (int) (sa / (2L * sw));

            int[] colInk = new int[sw];
            int[] rowInk = new int[sh];
            for (int y = 0; y < sh; y++) {
                for (int x = 0; x < sw; x++) {
                    int p = px[y * sw + x];
                    int d = Math.abs(((p >> 16) & 0xFF) - bgR)
                            + Math.abs(((p >> 8) & 0xFF) - bgG)
                            + Math.abs((p & 0xFF) - bgB)
                            + Math.abs(((p >>> 24) & 0xFF) - bgA);
                    if (d > DIFF) {
                        colInk[x]++;
                        rowInk[y]++;
                    }
                }
            }
            int[] cx = textSpan(colInk);
            int[] ry = textSpan(rowInk);
            if (cx == null || ry == null) return null;
            int l = cx[0], r = cx[1], t = ry[0], bt = ry[1];
            if (l < 0 || r <= l || t < 0 || bt <= t) return null;
            // حماية: مساحة النص لازم تبقى الجزء الأكبر من الصفحة
            if ((r - l) < sw * 0.5f || (bt - t) < sh * 0.5f) return null;
            return new float[]{l / (float) sw, t / (float) sh, (r + 1) / (float) sw, (bt + 1) / (float) sh};
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** أول وآخر حد للنص: بين أول شريط إطار وآخر شريط إطار. */
    private static int[] textSpan(int[] ink) {
        int n = ink.length;
        int peak = 0;
        for (int v : ink) if (v > peak) peak = v;
        if (peak <= 0) return null;
        int high = Math.max(2, Math.round(peak * BAND_RATIO));
        int firstStart = -1, lastEnd = -1;
        for (int i = 0; i < n; i++) {
            if (ink[i] >= high) {
                if (firstStart < 0) firstStart = i;
                lastEnd = i;
            }
        }
        if (firstStart < 0 || lastEnd <= firstStart) return null;
        int i = firstStart;
        while (i < n && ink[i] >= high) i++;
        int firstEnd = i - 1;
        int j = lastEnd;
        while (j >= 0 && ink[j] >= high) j--;
        int lastStart = j + 1;
        if (firstEnd + 1 >= lastStart) return null;
        return new int[]{firstEnd + 1, lastStart - 1};
    }
}
