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
    /** أقل شفافية تتحسب حبر — الورق أخف من كده بكتير في كل الصفحات. */
    private static final int ALPHA_DIFF = 60;
    /** تغطية العمود/الصف اللي فوقها بنعتبره جزء من شريط الإطار. */
    private static final float COVER_RATIO = 0.5f;
    /** طول الخط المتصل اللي فوقه بنعتبره خط إطار. */
    private static final float RUN_RATIO = 0.4f;

    private PageFrame() {
    }

    /**
     * القص الثابت لوضع «النص فقط»: الفريم المطبوع واحد على كل الصفحات، وفيه قالبين
     * بيتبادلوا مع رقم الصفحة (اتقاسوا من قناة الشفافية: أي عمود/صف مطبوع لأكتر من
     * ٥٠٪ من الصفحة = شريط إطار). اتأكدنا على ٨٧ صفحة (كل سابعة من ٣ لـ٦٠٤): كل
     * صفحة فردية على القالب الأول وكل زوجية على التاني، مفيش استثناء.
     * مفيش أي قياس حبر لكل صفحة، فمفيش ظل شريط ولا شريط فريم بيفضل على الحد.
     */
    private static final float[] BOX_ODD = {0.1520f, 0.1556f, 0.7665f, 0.8444f};
    private static final float[] BOX_EVEN = {0.2329f, 0.1556f, 0.8480f, 0.8444f};

    /**
     * مستطيل القص لصفحة: ثابت حسب نوع القالب. صفحتا الفاتحة والبقرة (١ و٢) بالثيم
     * الدهبي وحالتهم مختلفة — بيرجع null وبيتعاملوا زي ما هما.
     */
    public static float[] frameBox(int page) {
        if (page <= 2) return null;
        return (page % 2 == 1) ? BOX_ODD.clone() : BOX_EVEN.clone();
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

            boolean[] ink = new boolean[sw * sh];
            int[] colInk = new int[sw];
            int[] rowInk = new int[sh];
            for (int y = 0; y < sh; y++) {
                for (int x = 0; x < sw; x++) {
                    int p = px[y * sw + x];
                    // صفحات المصحف طبقة واحدة بلون واحد، الرسم فيها في قناة الشفافية:
                    // الورق شفاف خفيف والحبر والزخرفة معتمين. فالحبر = شفافية أعلى بكتير
                    // من شفافية الورق (مش أي اختلاف لون، وإلا الورق نفسه يتحسب حبر).
                    int a = (p >>> 24) & 0xFF;
                    int d = Math.abs(((p >> 16) & 0xFF) - bgR)
                            + Math.abs(((p >> 8) & 0xFF) - bgG)
                            + Math.abs((p & 0xFF) - bgB)
                            + Math.abs(a - bgA);
                    if (a > ALPHA_DIFF && d > DIFF) {
                        ink[y * sw + x] = true;
                        colInk[x]++;
                        rowInk[y]++;
                    }
                }
            }
            // أطول خط متصل في كل عمود وفي كل صف: شريط الإطار خط مستقيم متصل بطول الصفحة،
            // والنص مقطّع (حروف وكلمات) فخطه المتصل قصير.
            int[] colRun = new int[sw];
            for (int x = 0; x < sw; x++) {
                int run = 0, best = 0;
                for (int y = 0; y < sh; y++) {
                    run = ink[y * sw + x] ? run + 1 : 0;
                    if (run > best) best = run;
                }
                colRun[x] = best;
            }
            int[] rowRun = new int[sh];
            for (int y = 0; y < sh; y++) {
                int run = 0, best = 0;
                int base = y * sw;
                for (int x = 0; x < sw; x++) {
                    run = ink[base + x] ? run + 1 : 0;
                    if (run > best) best = run;
                }
                rowRun[y] = best;
            }
            int[] cx = textSpan(colInk, colRun, sh);
            int[] ry = textSpan(rowInk, rowRun, sw);
            if (System.getProperty("pf.debug") != null) {
                StringBuilder dbg = new StringBuilder("PFDBG sw=" + sw + " sh=" + sh + " coverT=" + Math.round(sh * COVER_RATIO) + " runT=" + Math.round(sh * RUN_RATIO) + " cols:");
                for (int x = 0; x < Math.min(sw, 90); x++) dbg.append(" ").append(x).append(":").append(colInk[x]).append("/").append(colRun[x]);
                System.out.println(dbg);
                dbg = new StringBuilder("PFDBG right cols:");
                for (int x = Math.max(0, sw - 130); x < sw; x++) dbg.append(" ").append(x).append(":").append(colInk[x]).append("/").append(colRun[x]);
                System.out.println(dbg);
                System.out.println("PFDBG cx=" + java.util.Arrays.toString(cx) + " ry=" + java.util.Arrays.toString(ry));
            }
            if (cx == null || ry == null) return null;
            // سحب بسيط لجوّه عشان حرف شريط الإطار ما يفضلش على حد الصورة:
            // حرف الشريط بيبان في القياس متأخر بكام بكسل عن مكانه الحقيقي.
            final int INSET = 3;
            int l = cx[0] + INSET, r = cx[1] - INSET, t = ry[0] + INSET, bt = ry[1] - INSET;

            if (l < 0 || r <= l || t < 0 || bt <= t) return null;
            // حماية: مساحة النص لازم تبقى الجزء الأكبر من الصفحة (صفحة الفاتحة مثلاً
            // زخرفتها بتوصل لحواف الورقة، فقياسها مش نص — بنرجع للوضع العادي).
            if ((r - l) < sw * 0.5f || (bt - t) < sh * 0.5f) return null;
            return new float[]{l / (float) sw, t / (float) sh, (r + 1) / (float) sw, (bt + 1) / (float) sh};
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * منطقة النص = اللي بين أول شريط إطار وآخر شريط إطار.
     *
     * شريط الإطار بيتعرف بحاجتين: تغطية عالية (أعلى من نص المسافة) أو خط متصل طويل
     * (خط الإطار مستقيم متصل، والنص مقطّع). الشرايط القريبة من بعض بتتلزّق في شريط واحد.
     * بعد كده النص هو اللي بين آخر أول شريط وأول آخر شريط.
     */
    private static int[] textSpan(int[] ink, int[] run, int span) {
        int n = ink.length;
        boolean[] band = new boolean[n];
        int coverT = Math.round(span * COVER_RATIO);
        int runT = Math.round(span * RUN_RATIO);
        boolean any = false;
        for (int i = 0; i < n; i++) {
            band[i] = ink[i] >= coverT || run[i] >= runT;
            if (band[i]) any = true;
        }
        if (!any) return null;
        int merge = Math.max(4, Math.round(n * 0.02f));
        int i = 0;
        while (i < n) {
            if (!band[i]) {
                i++;
                continue;
            }
            int j = i;
            while (j < n && band[j]) j++;
            int k = j;
            while (k < n && !band[k]) k++;
            if (k < n && (k - j) <= merge) {
                for (int m = j; m < k; m++) band[m] = true;
                i = j;
            } else {
                i = k;
            }
        }
        int firstStart = -1, lastEnd = -1;
        for (int x = 0; x < n; x++) {
            if (band[x]) {
                if (firstStart < 0) firstStart = x;
                lastEnd = x;
            }
        }
        if (firstStart < 0 || lastEnd <= firstStart) return null;
        int firstEnd = firstStart;
        while (firstEnd + 1 < n && band[firstEnd + 1]) firstEnd++;
        int lastStart = lastEnd;
        while (lastStart - 1 >= 0 && band[lastStart - 1]) lastStart--;
        if (firstEnd + 1 >= lastStart) return null;
        // أعلى المستطيل = بعد أول شريط: الشريط العلوي هو إطار الصفحة العلوي،
        // ولو دخل القص بيرجّع الفريم اللي المفروض يتشال.
        return new int[]{firstEnd + 1, lastStart - 1};
    }
}
