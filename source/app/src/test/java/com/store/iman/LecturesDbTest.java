package com.store.iman;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;

/**
 * كتالوج خطب ودروس: بناء القاعدة من الملف المضغوط، عدد الصفوف في كل جدول،
 * والبحث العربي في العناوين (بالتطبيع: ة/ه، التشكيل، الهمزات).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LecturesDbTest {

    /** الكتالوج المضغوط زي ما هو — المصدر الوحيد للأرقام في الاختبار. */
    private static org.json.JSONObject catalogRoot() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        java.io.InputStream in = c.getAssets().open("lectures/catalog.json.gzip");
        java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(in);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = gz.read(buf)) > 0) bo.write(buf, 0, n);
        gz.close();
        return new org.json.JSONObject(bo.toString("UTF-8"));
    }

    /** رقم الشيخ في الكتالوج من الـslug. */
    private static int catalogSheikhId(String channelId) throws Exception {
        org.json.JSONArray sheikhs = catalogRoot().getJSONArray("sheikhs");
        for (int i = 0; i < sheikhs.length(); i++) {
            org.json.JSONObject sh = sheikhs.getJSONObject(i);
            if (channelId.equals(sh.optString("slug"))) return sh.optInt("id", -1);
        }
        return -1;
    }

    /** عدد فيديوهات قناة معينة من ملف الكتالوج المضغوط. */
    private static int catalogChannelCount(String channelId) throws Exception {
        int id = catalogSheikhId(channelId);
        if (id < 0) return 0;
        org.json.JSONArray vids = catalogRoot().getJSONArray("videos");
        int count = 0;
        for (int i = 0; i < vids.length(); i++) {
            if (vids.getJSONObject(i).optInt("sheikh_id", -1) == id) count++;
        }
        return count;
    }

    /** مدد حلقات القناة من الكتالوج: vid -> duration. */
    private static java.util.Map<String, Integer> catalogDurations(String channelId) throws Exception {
        int id = catalogSheikhId(channelId);
        java.util.Map<String, Integer> out = new java.util.HashMap<>();
        org.json.JSONArray vids = catalogRoot().getJSONArray("videos");
        for (int i = 0; i < vids.length(); i++) {
            org.json.JSONObject v = vids.getJSONObject(i);
            if (v.optInt("sheikh_id", -1) == id) out.put(v.optString("vid"), v.optInt("duration", 0));
        }
        return out;
    }

    private static LecturesDb built() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        if (!db.isReady()) db.build(null);
        return db;
    }

    @Test
    public void buildsAndCounts() throws Exception {
        LecturesDb db = built();
        System.out.println("COUNTS " + db.counts());
        // ١٦ مش ١٥: القسم ١٦ (دولة التلاوة) بقى قسم مستقل في الكتالوج، ومستمد من
        // نفس مصدر البيانات — التست كان مثبت على العدد القديم.
        assertEquals("أقسام", 16, db.count("sections"));
        assertEquals("شيوخ + قناة", 34, db.count("sheikhs"));
        int vids = db.count("videos");
        assertTrue("الكتالوج فيه فيديوهات", vids > 4000);
        int links = db.count("video_sections");
        assertTrue("الربط المتعدد موجود", links >= vids);
        assertEquals("بحث FTS لكل فيديو", vids, db.count("video_fts"));
        assertTrue("في سلاسل", db.count("series") > 0);

        int has = 0, none = 0;
        for (LecturesDb.Sheikh s : db.sheikhs()) {
            if ("has_content".equals(s.status)) has++; else none++;
        }
        System.out.println("SHEIKHS has_content=" + has + " no_content=" + none);
        assertTrue("في شيوخ عندهم محتوى", has > 20);
        assertEquals("مجموع الشيوخ والقناة", 34, has + none);

        // فيديو من غير تاريخ نشر لازم يعدي من غير مشاكل (بيتعرض بالمدة والشيخ بس).
        int noDate = 0;
        for (LecturesDb.Section sec : db.sections()) {
            for (LecturesDb.Video v : db.videosBySection(sec.id, 2000)) {
                if (v.published == null || v.published.isEmpty()) {
                    noDate++;
                    assertTrue("فيديو من غير تاريخ لازم يبقى له مدة أو عنوان", v.duration > 0 || v.title.length() > 0);
                    break;
                }
            }
        }
        System.out.println("SECTIONS_WITH_NO_DATE " + noDate);
        assertTrue("فيه أقسام فيها فيديوهات من غير تاريخ", noDate > 0);

        List<LecturesDb.Section> secs = db.sections();
        assertEquals("اسم أول قسم", "خطب الجمعة والخطب العامة", secs.get(0).name);
        System.out.println("SECTION1 count=" + secs.get(0).count);
        assertTrue("القسم الأول فيه فيديوهات", secs.get(0).count > 0);
    }

    @Test
    public void channelEntityIsThere() throws Exception {
        LecturesDb db = built();
        LecturesDb.Sheikh ch = db.sheikhBySlug("ch-dawleteltlawa");
        assertTrue("قناة دولة التلاوة موجودة في الكتالوج", ch != null);
        System.out.println("CHANNEL " + ch.name + " kind=" + ch.kind + " videos=" + ch.count);
        assertEquals("channel", ch.kind);
        // قرار ٢٩ ديسمبر: العدد بيتقري من الكتالوج نفسه مش رقم مثبّت في الكود،
        // عشان مايفشلش كل ما الكتالوج يتجدد.
        int expected = catalogChannelCount("ch-dawleteltlawa");
        System.out.println("CHANNEL_EXPECTED " + expected + " actual " + ch.count);
        assertTrue("الكتالوج فيه حلقات للقناة", expected > 0);
        assertEquals("حلقات القناة (من الكتالوج)", expected, ch.count);
        List<LecturesDb.SeriesRow> series = db.seriesBySheikh(ch.id);
        System.out.println("CHANNEL_SERIES " + series.size());
        assertEquals("البلاي ليستات كسلاسل", 3, series.size());
        int total = 0;
        for (LecturesDb.SeriesRow r : series) total += r.count;
        assertEquals("مجموع الحلقات في السلاسل", expected, total);
        // المدة بتتقارن بالكتالوج نفسه: فيه حلقات في المصدر من غير مدة (duration = 0)،
        // والمطلوب إن الداتابيز تنقل الرقم زي ما هو مش تخترع مدة.
        java.util.Map<String, Integer> durations = catalogDurations("ch-dawleteltlawa");
        int noDuration = 0;
        for (LecturesDb.SeriesRow r : series) {
            for (LecturesDb.Video v : db.videosBySeries(r.id, 2000)) {
                assertTrue("حلقة من غير عنوان", v.title != null && !v.title.isEmpty());
                Integer cat = durations.get(v.vid);
                assertNotNull("حلقة مش موجودة في الكتالوج: " + v.vid, cat);
                assertEquals("مدة مختلفة عن الكتالوج: " + v.title, cat.intValue(), v.duration);
                assertTrue("مدة سالبة: " + v.title + " = " + v.duration, v.duration >= 0);
                if (v.duration == 0) noDuration++;
            }
        }
        // معلومة مش فشل: حلقات المصدر نفسه من غير مدة (١٣٪ من المكتبة كلها كده).
        System.out.println("CHANNEL_NO_DURATION " + noDuration + " من " + expected);
    }

    @Test
    public void everySectionHasVideos() throws Exception {
        LecturesDb db = built();
        for (LecturesDb.Section sec : db.sections()) {
            System.out.println("SEC " + sec.name + " = " + sec.count);
            assertTrue("القسم " + sec.name + " لازم يكون فيه فيديوهات", sec.count > 0);
        }
    }

    @Test
    public void searchSpansSections() throws Exception {
        LecturesDb db = built();
        java.util.Set<String> sections = new java.util.HashSet<>();
        for (LecturesDb.Video v : db.search("الله", 300)) sections.add(v.section);
        System.out.println("SEARCH_SECTIONS " + sections.size() + " " + sections);
        assertTrue("البحث لازم يرجع من أكتر من قسم", sections.size() > 1);
    }

    @Test
    public void arabicSearchWorks() throws Exception {
        LecturesDb db = built();

        List<LecturesDb.Video> a = db.search("خطبة", 50);
        System.out.println("SEARCH «خطبة» = " + a.size());
        assertTrue("«خطبة» لازم تلاقي نتايج", a.size() > 0);
        for (int i = 0; i < Math.min(3, a.size()); i++) {
            LecturesDb.Video v = a.get(i);
            System.out.println("  · " + v.title + " — " + v.sheikh + " · " + v.duration + "ث · " + v.published);
        }

        // التطبيع: «خطبه» بالهاء لازم تلاقي «خطبة» بالتاء المربوطة.
        List<LecturesDb.Video> b = db.search("خطبه", 50);
        System.out.println("SEARCH «خطبه» = " + b.size());
        assertEquals("خطبه = خطبة بعد التطبيع", a.size(), b.size());

        // التشكيل بيتشال.
        List<LecturesDb.Video> c = db.search("الخطبة", 50);
        System.out.println("SEARCH «الخطبة» = " + c.size());
        assertTrue("«الخطبة» لازم تلاقي نتايج", c.size() > 0);

        // كلمتين: لازم يكونوا الاتنين في العنوان.
        List<LecturesDb.Video> d = db.search("خطبة الجمعة", 50);
        System.out.println("SEARCH «خطبة الجمعة» = " + d.size());
        assertTrue(d.size() > 0);
        assertTrue("البحث بكلمتين أدق من كلمة", d.size() <= a.size());

        // كلمة مش موجودة.
        List<LecturesDb.Video> e = db.search("زززززز", 10);
        System.out.println("SEARCH «زززززز» = " + e.size());
        assertEquals("مفيش نتايج لكلمة وهمية", 0, e.size());
    }

    /** قرار المالك: فيديوهات «دولة التلاوة» ممنوع تظهر في بحث خطب ودروس. */
    @Test
    public void tilawaVideosNeverShowInLessonsSearch() throws Exception {
        LecturesDb db = built();
        String[] words = {"رمضان", "التلاوة", "دولة", "التحكيم", "الشيخ"};
        for (String w : words) {
            List<LecturesDb.Video> res = db.search(w, 200);
            int tilawa = 0;
            for (LecturesDb.Video v : res) {
                String sh = v.sheikh == null ? "" : v.sheikh;
                String ch = v.channel == null ? "" : v.channel;
                if (sh.contains("دولة التلاوة") || ch.contains("دولة التلاوة")) tilawa++;
            }
            System.out.println("SEARCH " + w + " total=" + res.size() + " tilawa=" + tilawa);
            assertEquals("«" + w + "» رجّع نتايج من دولة التلاوة", 0, tilawa);
        }
    }
}
