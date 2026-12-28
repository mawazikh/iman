package com.store.iman;

import java.util.Locale;

/**
 * مصدر صفحات المصحف: مكان واحد بس بيتغيّر منه مجموعة الصور.
 *
 * المجموعة الحالية بديلة مؤقتة (٦٠٤ صفحة WebP مقاس ٨٠٠×١١٤٨ مضمّنة في assets).
 * لما تيجي المجموعة المعتمدة عالية الجودة: غيّر ASSET_DIR وPATTERN وCOUNT والمقاسات
 * هنا وبس — مش في أي مكان تاني في الكود.
 */
public class MushafPages {

    /** مجلد الصور داخل assets. */
    public static final String ASSET_DIR = "mushaf_mumtaz";
    /** نمط اسم الملف، بيتغذّى برقم الصفحة. */
    public static final String PATTERN = "p%03d.webp";
    /** عدد صفحات المصحف. */
    public static final int COUNT = 604;
    /** مقاس الصورة المضمّنة (للتوثيق وحساب النسب). */
    public static final int WIDTH = 1816;
    public static final int HEIGHT = 2609;
    /** مسار الصفحة داخل assets. */
    public static String assetPath(int page) {
        return ASSET_DIR + "/" + String.format(Locale.US, PATTERN, page);
    }

    /**
     * نسخة PNG من نفس الصفحة للاختبارات بس.
     * Robolectric مش بيفك WebP (بيفضل فاضي)، فالاختبارات كانت بترسم صفحة بيضا
     * وتفشل من غير أي عيب في التطبيق. النسخة دي مطابقة للصفحة بكسلبكسل.
     */
    public static String testPngPath(int page) {
        return "mushaf_test/" + String.format(Locale.US, "p%03d.png", page);
    }

    /**
     * حدود الإطار المطبوع داخل صورة الصفحة كنسب {يسار، فوق، يمين، تحت}.
     * بيتقاس من الصورة نفسها (نسخة مصغّرة ١/٨ وحدّ إضاءة ٢٠٥) عشان الهامش الأبيض
     * اللي حوالين الإطار يتشال على كل صفحة لوحدها، وبكده الإطار ياخد عرض الشاشة.
     * بيرجّع null لو الصورة فاضية.
     */
    /**
     * إطار النص الداخلي: بناخد الأعمدة/السطور اللي فيها حبر كتير (خطوط الإطار نفسها)،
     * ونسيب زخرفة الهامش (كارتوش الحزب مثلًا) برة القياس. النتيجة إن كل الصفحات
     * بتطلع بنفس نسبة العرض للارتفاع، فحجم الخط يبقى واحد على كل صفحة.
     */
    public static float[] frameBox(android.graphics.Bitmap src) {
        if (src == null || src.getWidth() < 32 || src.getHeight() < 32) return null;
        int sw = src.getWidth(), sh = src.getHeight();
        android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(src, sw, sh, false);
        int[] px = new int[sw * sh];
        small.getPixels(px, 0, sw, 0, 0, sw, sh);
        if (small != src) small.recycle();
        int[] colHit = new int[sw];
        int[] rowHit = new int[sh];
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int c = px[y * sw + x];
                int luma = (((c >> 16) & 0xff) * 299 + ((c >> 8) & 0xff) * 587 + (c & 0xff) * 114) / 1000;
                if (luma < 236) {
                    colHit[x]++;
                    rowHit[y]++;
                }
            }
        }
        float strongC = sh * 0.35f;   // عمود فيه حبر على طول الصفحة تقريبًا = خط الإطار
        float strongR = sw * 0.35f;
        int l = -1, r = -1, t = -1, b = -1;
        for (int x = 0; x < sw; x++) if (colHit[x] >= strongC) { if (l < 0) l = x; r = x; }
        for (int y = 0; y < sh; y++) if (rowHit[y] >= strongR) { if (t < 0) t = y; b = y; }
        if (l < 0 || t < 0) return inkBox(src);   // صفحة غريبة: نرجع للقياس القديم
        float pad = 0.004f;
        float L = Math.max(0f, l / (float) sw - pad);
        float R = Math.min(1f, (r + 1) / (float) sw + pad);
        float T = Math.max(0f, t / (float) sh - pad);
        float B = Math.min(1f, (b + 1) / (float) sh + pad);
        if (R - L < 0.4f || B - T < 0.4f) return inkBox(src);
        return new float[]{L, T, R, B};
    }

    public static float[] inkBox(android.graphics.Bitmap src) {
        if (src == null || src.getWidth() < 32 || src.getHeight() < 32) return null;
        int sw = src.getWidth(), sh = src.getHeight();
        android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(src, sw, sh, false);
        int[] px = new int[sw * sh];
        small.getPixels(px, 0, sw, 0, 0, sw, sh);
        if (small != src) small.recycle();
        int[] colHit = new int[sw];
        int[] rowHit = new int[sh];
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int c = px[y * sw + x];
                int luma = (((c >> 16) & 0xff) * 299 + ((c >> 8) & 0xff) * 587 + (c & 0xff) * 114) / 1000;
                if (luma < 236) {
                    colHit[x]++;
                    rowHit[y]++;
                }
            }
        }
        int needC = Math.max(2, sh / 100);   // عمود فيه حبر كفاية، مش نقطة شاذة
        int needR = Math.max(2, sw / 100);
        int l = -1, r = -1, t = -1, b = -1;
        for (int x = 0; x < sw; x++) if (colHit[x] >= needC) { if (l < 0) l = x; r = x; }
        for (int y = 0; y < sh; y++) if (rowHit[y] >= needR) { if (t < 0) t = y; b = y; }
        if (l < 0 || t < 0) return null;
        float pad = 0.009f;
        float L = Math.max(0f, l / (float) sw - pad);
        float R = Math.min(1f, (r + 1) / (float) sw + pad);
        float T = Math.max(0f, t / (float) sh - pad);
        float B = Math.min(1f, (b + 1) / (float) sh + pad);
        if (R - L < 0.4f || B - T < 0.4f) return null;   // قياس مش معقول: نرجع للافتراضي
        return new float[]{L, T, R, B};
    }

    /**
     * حدود النص الحقيقي جوه الإطار المطبوع {يسار، فوق، يمين، تحت}، بنسب من الصورة.
     * بنلاقي خط الإطار وزخرفته (أعمدة/سطور فيها حبر على طول الصفحة) ونسيبهم، وبعد كده
     * بنقيس حبر النص الداكن بس جواهم وبنزوّد هامش أمان. القصّ على حدود الكلام نفسه،
     * فمفيش سطر بيلامس الإطار ولا حرف بيتقص.
     */
    public static float[] textBox(android.graphics.Bitmap src) {
        if (src == null || src.getWidth() < 64 || src.getHeight() < 64) return null;
        float[] fb = frameBox(src);
        if (fb == null) return inkBox(src);
        int W = src.getWidth(), H = src.getHeight();
        int sw = Math.max(32, W / 2), sh = Math.max(32, H / 2);
        android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(src, sw, sh, false);
        int[] px = new int[sw * sh];
        small.getPixels(px, 0, sw, 0, 0, sw, sh);
        if (small != src) small.recycle();

        int fl = Math.round(fb[0] * sw), fr = Math.round(fb[2] * sw);
        int ft = Math.round(fb[1] * sh), fbz = Math.round(fb[3] * sh);
        int[] colHit = new int[sw];
        int[] rowHit = new int[sh];
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int c = px[y * sw + x];
                int luma = (((c >> 16) & 0xff) * 299 + ((c >> 8) & 0xff) * 587 + (c & 0xff) * 114) / 1000;
                if (luma < 236) { colHit[x]++; rowHit[y]++; }
            }
        }
        int limC = Math.round(sh * 0.75f), limR = Math.round(sw * 0.75f);
        int spanX = Math.max(8, Math.round(sw * 0.10f)), spanY = Math.max(8, Math.round(sh * 0.10f));
        int bandL = Math.max(0, fl), bandR = Math.min(sw - 1, fr);
        int bandT = Math.max(0, ft), bandB = Math.min(sh - 1, fbz);
        for (int x = bandL; x < Math.min(sw, fl + spanX); x++) if (colHit[x] >= limC) bandL = x;
        for (int x = bandR; x > Math.max(0, fr - spanX); x--) if (colHit[x] >= limC) bandR = x;
        for (int y = bandT; y < Math.min(sh, ft + spanY); y++) if (rowHit[y] >= limR) bandT = y;
        for (int y = bandB; y > Math.max(0, fbz - spanY); y--) if (rowHit[y] >= limR) bandB = y;

        int ix0 = Math.min(sw - 1, bandL + 2), ix1 = Math.max(1, bandR - 2);
        int iy0 = Math.min(sh - 1, bandT + 2), iy1 = Math.max(1, bandB - 2);
        int l = -1, r = -1, t = -1, b = -1;
        for (int y = iy0; y < iy1; y++) {
            for (int x = ix0; x < ix1; x++) {
                int c = px[y * sw + x];
                int luma = (((c >> 16) & 0xff) * 299 + ((c >> 8) & 0xff) * 587 + (c & 0xff) * 114) / 1000;
                if (luma < 200) {
                    if (l < 0 || x < l) l = x;
                    if (x > r) r = x;
                    if (t < 0 || y < t) t = y;
                    if (y > b) b = y;
                }
            }
        }
        if (l < 0 || r <= l || b <= t) return null;
        float padL = 0.011f, padY = 0.020f;
        // الهامش مايعدّيش حدود الإطار الداخلية — وإلا زخرفة الإطار تدخل في الصورة
        float L = Math.max(bandL / (float) sw, l / (float) sw - padL);
        float R = Math.min(bandR / (float) sw, (r + 1) / (float) sw + padL);
        float T = Math.max(bandT / (float) sh, t / (float) sh - padY);
        float B = Math.min(bandB / (float) sh, (b + 1) / (float) sh + padY);
        if (R - L < 0.3f || B - T < 0.3f) return null;
        return new float[]{L, T, R, B};
    }

    /**
     * حدود الإطار الدهبي في صفحة المصحف — كنسب من عرض الصورة (يسار، يمين).
     * نفس القياس اللي MushafActivity بيستخدمه عشان الإطار يلمس حرف الشاشة؛
     * اتحط هنا عشان شاشة الأذكار (الملك/الكرسي) تستخدم نفس المقاس بالظبط.
     * null = مفيش إطار واضح.
     */
    public static float[] measureGoldSides(android.graphics.Bitmap b) {
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            if (W < 50 || H < 50) return null;
            int sw = 300;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int[] goldIn = new int[sw];
            for (int x = 0; x < sw; x++) {
                int n = 0;
                for (int y = 0; y < sh; y++) {
                    int c = px[y * sw + x];
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, bb = c & 0xFF;
                    if (r > 140 && g > 120 && bb < 120) n++;
                }
                goldIn[x] = n;
            }
            int need = Math.max(2, Math.round(sh * 0.015f));
            int first = -1, last = -1;
            for (int x = 0; x < sw; x++) {
                if (goldIn[x] >= need) {
                    if (first < 0) first = x;
                    last = x;
                }
            }
            if (first < 0 || last <= first || (last - first) < sw * 0.5f) return null;
            return new float[]{first / (float) sw, (last + 1) / (float) sw};
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * حدود الإطار الدهبي في الاتجاهين (يسار، يمين، فوق، تحت) بنسبة من الصورة.
     * نفس منطق measureGoldSides لكن بمسح صفوف كمان — لأن الملك والكرسي إطارهم
     * مختلف النسبة، والنِسَب الثابتة كانت بتسيب أرابيسك أو تاكل من النص.
     */
    public static float[] measureGoldBox(android.graphics.Bitmap b) {
        if (b == null) return null;
        try {
            int W = b.getWidth(), H = b.getHeight();
            if (W < 50 || H < 50) return null;
            int sw = 300;
            int sh = Math.max(24, Math.round(H * (sw / (float) W)));
            android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(b, sw, sh, false);
            int[] px = new int[sw * sh];
            small.getPixels(px, 0, sw, 0, 0, sw, sh);
            if (small != b) small.recycle();
            int[] cols = new int[sw];
            int[] rows = new int[sh];
            for (int y = 0; y < sh; y++) {
                for (int x = 0; x < sw; x++) {
                    int c = px[y * sw + x];
                    int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, bb = c & 0xFF;
                    if (r > 140 && g > 120 && bb < 120) { cols[x]++; rows[y]++; }
                }
            }
            // «خط الإطار» = عمود/صف دهبي ممتد (مش زخرفة متقطعة). بناخد أول وآخر
            // خط ممتد جوه الصورة ونقص عنده — ده اللي بيشيل الأرابيسك ويسيب النص.
            int needC = Math.max(2, Math.round(sh * 0.015f));
            int needR = Math.max(2, Math.round(sw * 0.015f));
            int lineC = Math.max(3, Math.round(sh * 0.55f));
            int lineR = Math.max(3, Math.round(sw * 0.55f));
            int c0 = -1, c1 = -1, r0 = -1, r1 = -1;
            for (int x = 0; x < sw; x++) if (cols[x] >= lineC) { if (c0 < 0) c0 = x; c1 = x; }
            for (int y = 0; y < sh; y++) if (rows[y] >= lineR) { if (r0 < 0) r0 = y; r1 = y; }
            if (c0 < 0 || r0 < 0) {
                c0 = -1; c1 = -1; r0 = -1; r1 = -1;
                for (int x = 0; x < sw; x++) if (cols[x] >= needC) { if (c0 < 0) c0 = x; c1 = x; }
                for (int y = 0; y < sh; y++) if (rows[y] >= needR) { if (r0 < 0) r0 = y; r1 = y; }
            }
            if (c0 < 0 || c1 <= c0 || r0 < 0 || r1 <= r0) return null;
            if ((c1 - c0) < sw * 0.5f || (r1 - r0) < sh * 0.5f) return null;
            return new float[]{c0 / (float) sw, (c1 + 1) / (float) sw,
                    r0 / (float) sh, (r1 + 1) / (float) sh};
        } catch (Throwable ignored) {
        }
        return null;
    }
}
