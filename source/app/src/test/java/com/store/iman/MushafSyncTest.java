package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Iterator;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * معيار القبول: المستخدم يفتح سورة، يدوس على آية، الصوت يبدأ منها هي، والتظليل يمشي عليها.
 *
 * الاختبارات هنا بتقيس الحاجات اللي بتتأكد من ده في الكود والبيانات:
 *  ١) كل آية مستطيلها على نفس الصفحة اللي السطور بيقولوها (مفيش قفز لصفحة تانية).
 *  ٢) الدوس على مستطيل آية بيرجّع الآية الصح.
 *  ٣) التشغيل بيبعت للسيرفس نفس السورة ونفس الآية (مش آية ١ ولا الفاتحة).
 *  ٤) القرّاء المتاحين كلهم آية بآية (السبعة «سورة كاملة» مش في الاختيار).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class MushafSyncTest {

    private static String read(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    private QuranData loadCatalog() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    /** السطور والإحداثيات لازم يتفقوا على صفحة واحدة لكل آية من الـ٦٢٣٦. */
    @Test
    public void layoutAndRectsAgreeOnEveryAyah() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        JSONObject layout = new JSONObject(read(ctx, "mushaf_layout_pages.json"));

        int pages = 604;
        int[] pgS = new int[pages + 1], pgA = new int[pages + 1];
        int[] pgE = new int[pages + 1], pgF = new int[pages + 1];
        for (int p = 1; p <= pages; p++) {
            JSONArray lines = layout.optJSONArray(String.valueOf(p));
            if (lines == null || lines.length() == 0) continue;
            JSONArray f = lines.getJSONArray(0);
            JSONArray l = lines.getJSONArray(lines.length() - 1);
            pgS[p] = f.getInt(0);
            pgA[p] = f.getInt(1);
            pgE[p] = l.getInt(2);
            pgF[p] = l.getInt(3);
        }

        int checked = 0, wrong = 0;
        String firstWrong = null;
        Iterator<String> pagesIt = rects.keys();
        while (pagesIt.hasNext()) {
            String pageKey = pagesIt.next();
            int page = Integer.parseInt(pageKey);
            JSONObject pg = rects.getJSONObject(pageKey);
            Iterator<String> it = pg.keys();
            while (it.hasNext()) {
                String k = it.next();
                String[] parts = k.split(":");
                int s = Integer.parseInt(parts[0]), a = Integer.parseInt(parts[1]);
                checked++;
                int got = 0;
                for (int p = 1; p <= pages; p++) {
                    if (pgS[p] == 0) continue;
                    boolean after = s > pgS[p] || (s == pgS[p] && a >= pgA[p]);
                    boolean before = s < pgE[p] || (s == pgE[p] && a <= pgF[p]);
                    if (after && before) {
                        got = p;
                        break;
                    }
                }
                if (got != page) {
                    wrong++;
                    if (firstWrong == null) firstWrong = k + " مستطيلها ص" + page + " والكود بيقول ص" + got;
                }
            }
        }
        assertEquals("لازم نفحص كل الآيات", 6236, checked);
        assertEquals("آيات بيقفز لها لصفحة تانية: " + firstWrong, 0, wrong);
    }

    /** الدوس على مستطيل آية بيرجّع الآية الصح، والتشغيل بيبعت نفس أرقامها للسيرفس. */
    @Test
    public void tapOnAyahPlaysFromThatAyah() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));

        // نختار صفحة ٣ وندوّر على أول آية فيها ليها مستطيل
        JSONObject pg = rects.getJSONObject("3");
        String key = pg.keys().next();
        JSONArray arr = pg.getJSONArray(key);
        JSONArray r = arr.getJSONArray(0);
        float cx = (float) ((r.getDouble(0) + r.getDouble(2)) / 2);
        float cy = (float) ((r.getDouble(1) + r.getDouble(3)) / 2);
        String[] parts = key.split(":");
        int surah = Integer.parseInt(parts[0]), ayah = Integer.parseInt(parts[1]);

        loadCatalog();
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 3);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        Method at = MushafActivity.class.getDeclaredMethod("ayahAt", float.class, float.class);
        at.setAccessible(true);
        int[] hit = (int[]) at.invoke(a, cx, cy);
        assertNotNull("الدوس على مستطيل لازم يلاقي آية", hit);
        assertEquals("السورة", surah, hit[0]);
        assertEquals("الآية", ayah, hit[1]);

        Method play = MushafActivity.class.getDeclaredMethod("playFrom", int.class, int.class);
        play.setAccessible(true);
        play.invoke(a, hit[0], hit[1]);

        Intent started = Shadows.shadowOf(a).getNextStartedService();
        assertNotNull("لازم يبدأ سيرفس التشغيل", started);
        assertEquals("السورة المرسلة للسيرفس", surah, started.getIntExtra("surah", -1));
        assertEquals("الآية المرسلة للسيرفس", ayah, started.getIntExtra("ayah", -1));
    }

    /** مفيش قارئ «سورة كاملة» في الاختيار، والافتراضي آية بآية. */
    @Test
    public void onlyAyahModeRecitersAreSelectable() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData d = loadCatalog();

        int all = d.allReciters().length;
        int selectable = d.reciters().length;
        // العدد بيتحسب من الكاتالوج نفسه: كل قارئ مش آية بآية لازم يكون مشاور من الاختيار.
        int surahOnly = 0;
        for (QuranData.Reciter r : d.allReciters()) if (!r.isAyahMode()) surahOnly++;
        assertEquals("كل قارئ سورة كاملة مشاور من الاختيار", surahOnly, all - selectable);
        System.out.println("RECITERS all=" + all + " selectable=" + selectable + " surahOnly=" + surahOnly);
        for (QuranData.Reciter r : d.reciters()) {
            assertTrue("قارئ مش آية بآية في القائمة: " + r.name, r.isAyahMode());
        }

        QuranData.Reciter def = d.reciter(new Prefs(ctx).getQuranPlayerReciter());
        assertNotNull(def);
        assertTrue("الافتراضي لازم يكون آية بآية", def.isAyahMode());
    }

    /** التكميل بعد آخر السورة: دالة نقية بترجّع أول آية في السورة اللي بعدها. */
    @Test
    public void nextStartContinuesAfterSurahEnd() {
        int[] n1 = QuranPlaybackService.nextStart(1);
        assertNotNull("بعد الفاتحة لازم يكمّل", n1);
        assertEquals(2, n1[0]);
        assertEquals(1, n1[1]);
        int[] n113 = QuranPlaybackService.nextStart(113);
        assertNotNull(n113);
        assertEquals(114, n113[0]);
        assertNull("مفيش سورة بعد الناس", QuranPlaybackService.nextStart(114));
        assertNull(QuranPlaybackService.nextStart(0));
        assertNull(QuranPlaybackService.nextStart(-5));
    }

    /**
     * الصفحات اللي بتنتهي بسورة: الصفحة اللي بعدها لازم تبدأ بأول آية في السورة اللي بعدها،
     * وده بالظبط اللي التكميل بيعمله بدل ما التشغيل يقف.
     */
    @Test
    public void pageEndingASurahContinuesOnNextPage() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        QuranData d = loadCatalog();

        int surahEndPages = 0;
        int bad = 0;
        String firstBad = null;
        for (int p = 1; p <= 603; p++) {
            int[] last = edgeAyah(rects.getJSONObject(String.valueOf(p)), true);
            int[] firstNext = edgeAyah(rects.getJSONObject(String.valueOf(p + 1)), false);
            QuranData.Surah s = d.surah(last[0]);
            assertNotNull("سورة مش موجودة: " + last[0], s);
            if (last[1] != s.count) continue;   // الصفحة مش بتنتهي بنهاية سورة
            surahEndPages++;
            int[] nx = QuranPlaybackService.nextStart(last[0]);
            assertNotNull("صفحة " + p + " بتنتهي بسورة " + last[0] + " ومفيش تكميل", nx);
            if (firstNext[0] != nx[0] || firstNext[1] != nx[1]) {
                bad++;
                if (firstBad == null) {
                    firstBad = "ص" + p + ": المتوقع " + nx[0] + ":" + nx[1]
                            + " والموجود " + firstNext[0] + ":" + firstNext[1];
                }
            }
        }
        // ٤٩ صفحة بس بتنتهي بنهاية سورة؛ باقي حدود السور (٦٤) بتبدأ في نص الصفحة
        // فاللي قبلها بينتهي بآية عادية جوه نفس السورة.
        assertEquals("عدد الصفحات اللي بتنتهي بنهاية سورة", 49, surahEndPages);
        assertEquals("صفحات التكميل فيها غلط: " + firstBad, 0, bad);
    }

    /**
     * التظليل لكل آية بيفضل على سطرها: مستطيلات الآية جوه كتلة النص، وترتيب الآيات
     * على الصفحة يمشي مع ترتيب المستطيلات من فوق لتحت، وكل آية ليها سطر في التخطيط.
     */
    @Test
    public void highlightOfEveryAyahStaysOnItsLine() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        JSONObject layout = new JSONObject(read(ctx, "mushaf_layout_pages.json"));
        // حدود كتلة النص المطبوعة الفعلية. TOP_FRAC/BOT_FRAC شبكة اسمية للسطور،
        // وأول سطر وآخر سطر في الصفحة بيطلعوا فوقها/تحتها شوية (مقاس على ٦٠٤ صفحة:
        // أعلى حبر ٠٫١١٦ وأوطى حبر ٠٫٨٩٤). الحدود دي بتمسك المستطيل البايظ بمساحة أمان.
        float top = 0.10f, bot = 0.91f;

        int checked = 0, outside = 0, unordered = 0, noLine = 0;
        String firstOutside = null, firstUnordered = null, firstNoLine = null;
        for (int p = 1; p <= 604; p++) {
            JSONObject pg = rects.getJSONObject(String.valueOf(p));
            JSONArray lines = layout.optJSONArray(String.valueOf(p));
            java.util.List<String> keys = new java.util.ArrayList<String>();
            Iterator<String> it = pg.keys();
            while (it.hasNext()) keys.add(it.next());
            java.util.Collections.sort(keys, new java.util.Comparator<String>() {
                public int compare(String x, String y) {
                    String[] a = x.split(":"), b = y.split(":");
                    int d = Integer.parseInt(a[0]) - Integer.parseInt(b[0]);
                    return d != 0 ? d : Integer.parseInt(a[1]) - Integer.parseInt(b[1]);
                }
            });
            double prevTop = -1;
            for (String k : keys) {
                checked++;
                JSONArray arr = pg.getJSONArray(k);
                double minTop = 2, maxBottom = -1;
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray r = arr.getJSONArray(i);
                    minTop = Math.min(minTop, r.getDouble(1));
                    maxBottom = Math.max(maxBottom, r.getDouble(3));
                }
                if (minTop < top - 0.01 || maxBottom > bot + 0.01) {
                    outside++;
                    if (firstOutside == null) firstOutside = "ص" + p + " " + k;
                }
                if (prevTop >= 0 && minTop < prevTop - 0.02) {
                    unordered++;
                    if (firstUnordered == null) firstUnordered = "ص" + p + " " + k;
                }
                prevTop = minTop;

                String[] parts = k.split(":");
                int s = Integer.parseInt(parts[0]), a = Integer.parseInt(parts[1]);
                boolean found = false;
                if (lines != null) {
                    for (int i = 0; i < lines.length(); i++) {
                        JSONArray l = lines.getJSONArray(i);
                        int s0 = l.getInt(0), a0 = l.getInt(1), s1 = l.getInt(2), a1 = l.getInt(3);
                        boolean after = s > s0 || (s == s0 && a >= a0);
                        boolean before = s < s1 || (s == s1 && a <= a1);
                        if (after && before) {
                            found = true;
                            break;
                        }
                    }
                }
                if (!found) {
                    noLine++;
                    if (firstNoLine == null) firstNoLine = "ص" + p + " " + k;
                }
            }
        }
        assertEquals("عدد الآيات المفحوصة", 6236, checked);
        assertEquals("آيات مستطيلاتها برّه كتلة النص: " + firstOutside, 0, outside);
        assertEquals("آيات ترتيبها على الصفحة مقلوب: " + firstUnordered, 0, unordered);
        assertEquals("آيات من غير سطر في التخطيط: " + firstNoLine, 0, noLine);
    }

    /** أول أو آخر آية في صفحة، من ملف المستطيلات. */
    private static int[] edgeAyah(JSONObject pg, boolean last) throws Exception {
        int bs = 0, ba = 0;
        Iterator<String> it = pg.keys();
        while (it.hasNext()) {
            String[] parts = it.next().split(":");
            int s = Integer.parseInt(parts[0]), a = Integer.parseInt(parts[1]);
            boolean better = bs == 0
                    || (last ? (s > bs || (s == bs && a > ba)) : (s < bs || (s == bs && a < ba)));
            if (better) {
                bs = s;
                ba = a;
            }
        }
        return new int[]{bs, ba};
    }

    /** الصفحات الجديدة 1816×2609 بتتحمّل من assets فعلاً، والتظليل بيروح للآية الشغالة. */
    @Test
    public void pageLoadsAtNewResolutionAndHighlightFollowsPlayback() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        loadCatalog();

        int checked = 0, badRects = 0, badPage = 0;
        String firstBad = null;
        for (int p : new int[]{2, 3, 4, 602, 603, 604}) {
            Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, p);
            MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

            java.lang.reflect.Method load = MushafActivity.class.getDeclaredMethod("load", int.class);
            load.setAccessible(true);
            android.graphics.Bitmap b = (android.graphics.Bitmap) load.invoke(a, p);
            assertNotNull("صفحة " + p + " مش بتحمّل", b);
            InputStream in = ctx.getAssets().open(MushafPages.assetPath(p));
            int len = in.available();
            in.close();
            assertTrue("صفحة " + p + " حجمها " + len + " — مش الصفحة الجديدة", len > 100000);

            java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
            upd.setAccessible(true);
            java.lang.reflect.Field fPage = MushafActivity.class.getDeclaredField("page");
            fPage.setAccessible(true);
            java.lang.reflect.Field fRects = MushafActivity.class.getDeclaredField("hlRects");
            fRects.setAccessible(true);

            JSONObject pg = rects.getJSONObject(String.valueOf(p));
            java.util.List<String> keys = new java.util.ArrayList<String>();
            java.util.Iterator<String> it = pg.keys();
            while (it.hasNext()) keys.add(it.next());
            java.util.Collections.sort(keys);
            for (String k : keys) {
                String[] parts = k.split(":");
                QuranPlaybackService.active = true;
                QuranPlaybackService.playing = true;
                QuranPlaybackService.surahNo = Integer.parseInt(parts[0]);
                QuranPlaybackService.ayahNo = Integer.parseInt(parts[1]);
                upd.invoke(a);
                checked++;
                float[][] hl = (float[][]) fRects.get(a);
                JSONArray arr = pg.getJSONArray(k);
                if (hl.length != arr.length()) {
                    badRects++;
                    if (firstBad == null) firstBad = "ص" + p + " " + k + " مستطيلات " + hl.length + " مش " + arr.length();
                }
                if (((Integer) fPage.get(a)) != p) badPage++;
            }
            QuranPlaybackService.active = false;
            QuranPlaybackService.playing = false;
        }
        assertEquals("آيات مفحوصة", 67, checked);
        assertEquals("تظليل مش مطابق: " + firstBad, 0, badRects);
        assertEquals("الصفحة اتقلبت غلط", 0, badPage);
    }
}
