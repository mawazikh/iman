package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.util.zip.GZIPOutputStream;

/**
 * الكاتالوج الريموت: ٣ طبقات قراءة، تحقق قبل الاستبدال، وفشل الشبكة ما بيكسرش حاجة.
 * كل الفحص محلي — مفيش شبكة في التيست.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class RemoteCatalogTest {

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        RemoteCatalog.resetForTest(ctx);
    }

    private static byte[] gz(String s) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        GZIPOutputStream g = new GZIPOutputStream(bo);
        g.write(s.getBytes("UTF-8"));
        g.close();
        return bo.toByteArray();
    }

    /** كتالوج صغير نازل: قسمين وشيخ وسلسلة وفيديو واحد. */
    private void putSmallCatalog(String build, String title) throws Exception {
        RemoteCatalog.putForTest(ctx, "lectures/sections.json.gz",
                gz(new JSONObject().put("build", build).put("sections",
                        new JSONArray().put(new JSONObject().put("id", 1).put("slug", "khutba")
                                .put("name", "خطب"))).toString()), build);
        RemoteCatalog.putForTest(ctx, "lectures/sheikhs.json.gz",
                gz(new JSONObject().put("build", build).put("sheikhs",
                        new JSONArray().put(new JSONObject().put("id", 1).put("name", "شيخ"))).toString()), build);
        RemoteCatalog.putForTest(ctx, "lectures/series.json.gz",
                gz(new JSONObject().put("build", build).put("series",
                        new JSONArray()).toString()), build);
        RemoteCatalog.putForTest(ctx, "lectures/videos-1.json.gz",
                gz(new JSONObject().put("build", build).put("total", 1).put("offset", 0)
                        .put("videos", new JSONArray().put(new JSONObject()
                                .put("vid", "abc").put("title", title))).toString()), build);
    }

    @Test
    public void withoutNetworkTheBundledCatalogIsUsed() throws Exception {
        // مفيش ملفات نازلة ولا شبكة: لازم يقرا من الـassets ويشتغل عادي.
        JSONObject root = RemoteCatalog.lecturesRoot(ctx);
        assertNotNull("الكاتالوج المضمّن اشتغل", root);
        assertTrue("فيه أقسام", root.optJSONArray("sections").length() > 0);
        assertTrue("فيه فيديوهات", root.optJSONArray("videos").length() > 0);
        assertEquals("مفيش ملفات نازلة", 0, RemoteCatalog.localCount(ctx));
        assertFalse("الـbuild جاي من الـassets", RemoteCatalog.build(ctx).isEmpty());
    }

    @Test
    public void downloadedFilesWinOverTheBundledOnes() throws Exception {
        String bundled = RemoteCatalog.build(ctx);
        putSmallCatalog("test-build-1", "درس منزّل من الكاتالوج الريموت");

        JSONObject root = RemoteCatalog.lecturesRoot(ctx);
        JSONArray vids = root.optJSONArray("videos");
        assertEquals("فيديو واحد من الملف النازل", 1, vids.length());
        assertEquals("الدرس المنزّل", "درس منزّل من الكاتالوج الريموت",
                vids.getJSONObject(0).optString("title"));
        assertEquals("الـbuild بقى بتاع الملف النازل", "test-build-1", RemoteCatalog.build(ctx));
        assertFalse("الـbuild اتغيّر عن المضمّن", bundled.equals(RemoteCatalog.build(ctx)));
    }

    @Test
    public void corruptedDownloadFallsBackToTheBundledCatalog() throws Exception {
        putSmallCatalog("test-build-2", "سليم");
        // بنخرّب الملف بعد ما اتسجّل: البصمة مش هتطابق فالمفروض يتجاهله.
        java.io.FileOutputStream os = new java.io.FileOutputStream(
                new java.io.File(ctx.getFilesDir(), "catalog/active/lectures/videos-1.json.gz"));
        os.write(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
        os.close();

        assertNull("الملف التالف مش بيتقرأ", RemoteCatalog.local(ctx, "lectures/videos-1.json.gz"));
        JSONObject root = RemoteCatalog.lecturesRoot(ctx);
        assertTrue("رجع للنسخة المضمّنة الكاملة",
                root.optJSONArray("videos").length() > 100);
    }

    @Test
    public void secondCheckWithinTwelveHoursDoesNothing() {
        RemoteCatalog.syncIfDue(ctx);          // أول فحص: بيحاول ويفشل (مفيش شبكة) ويسجّل الوقت
        RemoteCatalog.Result again = RemoteCatalog.syncIfDue(ctx);
        assertFalse("الفحص التاني في نفس الفترة مش بيحصل", again.checked);
    }

    @Test
    public void tilawaIsItsOwnSectionInTheData() throws Exception {
        JSONObject root = RemoteCatalog.lecturesRoot(ctx);
        JSONArray sections = root.optJSONArray("sections");
        JSONObject tilawa = null;
        for (int i = 0; i < sections.length(); i++) {
            if ("tilawa".equals(sections.getJSONObject(i).optString("slug"))) tilawa = sections.getJSONObject(i);
        }
        assertNotNull("قسم «دولة التلاوة» موجود", tilawa);
        assertEquals("مفيش حلقات تلاوة على قسم الخطب", 0, countSection(root, 1, "دولة التلاوة"));
        System.out.println("TILAWA section=" + tilawa.optInt("id")
                + " videos=" + countSection(root, tilawa.optInt("id"), null));
    }

    /** عدد الفيديوهات في قسم، ولو needle مش null بيعدّ اللي عنوانها فيه. */
    private static int countSection(JSONObject root, int sectionId, String needle) {
        JSONArray vids = root.optJSONArray("videos");
        int n = 0;
        for (int i = 0; i < vids.length(); i++) {
            JSONObject v = vids.optJSONObject(i);
            if (v == null || v.optInt("section_id") != sectionId) continue;
            if (needle == null || v.optString("title").contains(needle)) n++;
        }
        return n;
    }
}
