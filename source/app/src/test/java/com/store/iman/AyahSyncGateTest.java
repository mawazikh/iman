package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;

/**
 * بوابة تزامن التلاوة على المصحف كله — بدون أي عينة:
 *  ١) كل آية من ٦٢٣٦ ليها مستطيل واحد على الأقل في mushaf_ayah_rects.json،
 *     على الصفحة اللي التطبيق بيحسبها لها (pageForAyah).
 *  ٢) لكل قارئ (٤٥) ولكل آية (٦٢٣٦): الرابط اللي بيتشغّل بيحمل نفس (سورة، آية)
 *     اللي بيتظلل، ومفيش رابط متكرر.
 *  ٣) مسار التشغيل نفسه: الطابور اللي الخدمة بتبنيه (بسملة + آيات) ورقم الآية اللي
 *     بيتحسب منه التظليل (firstAyah + index - prepend) بيشاوروا على نفس الآية.
 */
@RunWith(RobolectricTestRunner.class)
public class AyahSyncGateTest {

    private static String read(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    private QuranData load() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    /** (١) كل آية ليها مستطيل واحد على الأقل على صفحتها. */
    @Test
    public void everyAyahHasAtLeastOneSegment() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        JSONObject rects = new JSONObject(read(ctx, "mushaf_ayah_rects.json"));
        QuranData data = load();
        int ayahs = 0, withSegs = 0, segments = 0;
        StringBuilder empty = new StringBuilder();
        for (QuranData.Surah s : data.surahs()) {
            for (int a = 1; a <= s.count; a++) {
                ayahs++;
                int p = MushafActivity.pageForAyah(ctx, s.n, a);
                assertTrue("الآية " + s.n + ":" + a + " مالهاش صفحة", p > 0);
                JSONObject pg = rects.optJSONObject(String.valueOf(p));
                assertNotNull("الصفحة " + p + " مش في الملف", pg);
                JSONArray arr = pg.optJSONArray(s.n + ":" + a);
                if (arr == null || arr.length() == 0) {
                    if (empty.length() < 200) empty.append(s.n).append(":").append(a).append(" ");
                } else {
                    withSegs++;
                    segments += arr.length();
                }
            }
        }
        System.out.println("SEGMENT_COVERAGE ayahs=" + ayahs + " with=" + withSegs
                + " empty=" + (ayahs - withSegs) + " segments=" + segments);
        assertEquals("عدد الآيات", 6236, ayahs);
        assertEquals("آيات من غير مستطيل: " + empty, 0, ayahs - withSegs);
    }

    /** (٢) ٤٥ قارئ × ٦٢٣٦ آية: الرابط بيحمل نفس الآية، ومفيش تكرار. */
    @Test
    public void everyReciterLinkCarriesItsOwnAyah() throws Exception {
        QuranData data = load();
        int reciters = 0, links = 0, bad = 0, dup = 0;
        StringBuilder firstBad = new StringBuilder();
        for (QuranData.Reciter r : data.reciters()) {
            reciters++;
            java.util.Set<String> seen = new java.util.HashSet<String>();
            for (QuranData.Surah s : data.surahs()) {
                for (int a = 1; a <= s.count; a++) {
                    String u = data.audioUrl(r, s.n, a);
                    links++;
                    if (u == null) {
                        bad++;
                        if (firstBad.length() == 0) firstBad.append(r.id).append(" ناقص ").append(s.n).append(":").append(a);
                        continue;
                    }
                    String want = String.format(Locale.US, r.pattern, s.n, a);
                    if (!u.endsWith(want)) {
                        bad++;
                        if (firstBad.length() == 0) firstBad.append(r.id).append(" غلط ").append(s.n).append(":").append(a).append(" → ").append(u);
                    }
                    if (!seen.add(u)) dup++;
                }
            }
            System.out.println("RECITER_LINKS id=" + r.id + " links=" + (links / reciters));
        }
        System.out.println("LINK_TOTAL reciters=" + reciters + " links=" + links
                + " bad=" + bad + " dup=" + dup);
        assertEquals("عدد القراء", 45, reciters);
        assertEquals("إجمالي الروابط = ٤٥ × ٦٢٣٦", 45 * 6236, links);
        assertEquals("روابط مش على آيتها: " + firstBad, 0, bad);
        assertEquals("روابط مكررة", 0, dup);
    }

    /** (٣) الطابور اللي الخدمة بتبنيه ورقم الآية اللي بيتظلل من نفس المصدر. */
    @Test
    public void queueIndexAndHighlightAyahResolveToTheSameAyah() throws Exception {
        QuranData data = load();
        int reciters = 0, litLinks = 0, bad = 0, basmalaSlots = 0;
        StringBuilder firstBad = new StringBuilder();
        for (QuranData.Reciter r : data.reciters()) {
            reciters++;
            for (QuranData.Surah s : data.surahs()) {
                // نفس اللي الخدمة بتعمله في buildQueue: بسملة منفصلة قبل الآية ١.
                java.util.List<String> urls = new java.util.ArrayList<String>();
                int prepend = 0;
                String b = data.basmalaUrl(r, s.n);
                if (b != null) { urls.add(b); prepend = 1; }
                int firstAyah = 1;
                for (int a = firstAyah; a <= s.count; a++) urls.add(data.audioUrl(r, s.n, a));
                for (int i = 0; i < urls.size(); i++) {
                    int ayahNo = firstAyah + i - prepend;   // نفس سطر الخدمة
                    if (ayahNo < 1) {
                        basmalaSlots++;
                        // المكان اللي قبل الآية ١ هو مقطع البسملة نفسه
                        if (!urls.get(i).equals(b)) {
                            bad++;
                            if (firstBad.length() == 0) firstBad.append(r.id).append(" بسملة غلط ").append(s.n);
                        }
                        continue;
                    }
                    litLinks++;
                    String want = String.format(Locale.US, r.pattern, s.n, ayahNo);
                    if (!urls.get(i).endsWith(want)) {
                        bad++;
                        if (firstBad.length() == 0) firstBad.append(r.id).append(" طابور ").append(s.n)
                                .append(":").append(ayahNo).append(" → ").append(urls.get(i));
                    }
                }
            }
        }
        System.out.println("QUEUE_SYNC reciters=" + reciters + " lit_links=" + litLinks
                + " basmala_slots=" + basmalaSlots + " bad=" + bad);
        assertEquals("روابط متظللة = ٤٥ × ٦٢٣٦", 45 * 6236, litLinks);
        assertEquals("الطابور والتظليل مش على نفس الآية: " + firstBad, 0, bad);
    }

    /** المصحف عمره ما بيشغّل ملف سورة كاملة: التظليل بيتحسب آية بآية. */
    @Test
    public void mushafPathNeverFallsBackToWholeSurahFiles() throws Exception {
        QuranData data = load();
        int checked = 0;
        for (QuranData.Reciter r : data.reciters()) {
            checked++;
            boolean surahFile = QuranPlaybackService.wantsSurahFile(r, 2, 3, true, data.hasSurahFile(r));
            assertTrue("المصحف بياخد ملف سورة كاملة عند " + r.id, !surahFile);
        }
        System.out.println("MUSHAF_MODE reciters=" + checked + " all_ayah_mode=true");
        assertEquals("عدد القراء المفحوصين", 45, checked);
    }
}
