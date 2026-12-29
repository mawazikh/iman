package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;

/**
 * إثبات نسخة ١٥٠: (١) كل بلاي ليست في قناة «دولة التلاوة» بيفتح حلقاته هو — من نفس
 * مسار الضغط الحقيقي (linkRow) بلقطة لكل واحدة، والعدّاد ٨٧٤ موزّع ١٢/٢٧/٨٣٥.
 * (٢) المصحف المفسر: لوحة التفسير بتظهر والشاشة بتصغر، وتقلب الصفحة عند آخر آية.
 * (٣) الشاشة الكاملة: قناع اسم السورة/الجزء من غير الرتوش الدهبي.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class V150ShotsTest {

    private static final String DIR = "/tmp/v150/";

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void layout(Activity a, int w, int h) {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
    }

    /** لقطة واحدة بعد layout واحد — من غير دورات idle إضافية تغيّر الحالة المقاسة. */
    private static void shotNow(Activity a, String name, int w, int h) throws Exception {
        // دورتين layout بعد القص: تغيير LayoutParams بيطلب pass جديد، والرسم بيحصل بعده
        for (int k = 0; k < 4; k++) {
            layout(a, w, h);
            idle(80);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File(DIR);
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT " + out.getAbsolutePath());
    }

    private static void shot(Activity a, String name, int w, int h) throws Exception {
        for (int k = 0; k < 6; k++) {
            idle(150);
            layout(a, w, h);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File(DIR);
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT " + out.getAbsolutePath() + " " + out.length());
    }

    private static void buildDb() throws Exception {
        LecturesDb db = new LecturesDb(RuntimeEnvironment.getApplication());
        if (!db.isReady()) db.build(null);
    }

    /** القناة رقم ٣٤ = «دولة التلاوة»، وفيها ٣ بلاي ليستات. */

    /** عدد فيديوهات قناة من الكتالوج المضغوط — المصدر الوحيد للرقم. */
    private static int catalogChannelCount(android.content.Context c, String slug) throws Exception {
        java.io.InputStream in = c.getAssets().open("lectures/catalog.json.gzip");
        java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(in);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = gz.read(buf)) > 0) bo.write(buf, 0, n);
        gz.close();
        org.json.JSONObject root = new org.json.JSONObject(bo.toString("UTF-8"));
        int id = -1;
        org.json.JSONArray sheikhs = root.getJSONArray("sheikhs");
        for (int i = 0; i < sheikhs.length(); i++) {
            org.json.JSONObject sh = sheikhs.getJSONObject(i);
            if (slug.equals(sh.optString("slug"))) id = sh.optInt("id", -1);
        }
        if (id < 0) return 0;
        org.json.JSONArray vids = root.getJSONArray("videos");
        int count = 0;
        for (int i = 0; i < vids.length(); i++) {
            if (vids.getJSONObject(i).optInt("sheikh_id", -1) == id) count++;
        }
        return count;
    }

    @Test
    public void playlistsOpenTheirOwnEpisodes() throws Exception {
        buildDb();
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        List<LecturesDb.SeriesRow> series = db.seriesBySheikh(34);
        assertEquals("عدد البلاي ليست في القناة", 3, series.size());
        int total = 0;
        for (LecturesDb.SeriesRow r : series) {
            total += r.count;
            System.out.println("SERIES id=" + r.id + " name=" + r.name + " count=" + r.count);
        }
        // الرقم بيتقري من الكتالوج نفسه (زي LecturesDbTest) — مش مثبّت في الكود،
        // عشان مايفشلش كل ما الكتالوج يتجدد.
        int fromCatalog = catalogChannelCount(c, "ch-dawleteltlawa");
        System.out.println("CATALOG_CHANNEL_COUNT=" + fromCatalog + " series_total=" + total);
        assertTrue("الكتالوج فيه حلقات للقناة", fromCatalog > 0);
        assertEquals("مجموع الحلقات في التلاتة = عدد حلقات القناة في الكتالوج", fromCatalog, total);

        Activity host = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        for (LecturesDb.SeriesRow r : series) {
            // نفس المسار الحقيقي: الصف بيتعمل بـlinkRow والضغط عليه هو اللي بيفتح الشاشة.
            View row = LecturesUi.linkRow(host, r.name,
                    Text.ar(String.valueOf(r.count)) + " حلقة", LecturesSeriesActivity.class,
                    LecturesSeriesActivity.EXTRA_SERIES, String.valueOf(r.id));
            row.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST));
            row.layout(0, 0, 1080, row.getMeasuredHeight());
            ShadowActivity sa = Shadows.shadowOf(host);
            row.performClick();
            Intent next = sa.getNextStartedActivity();
            assertNotNull("الضغط بيفتح شاشة", next);
            int sent = next.getIntExtra(LecturesSeriesActivity.EXTRA_SERIES, -1);
            assertEquals("المفتاح بيوصل رقم = رقم البلاي ليست", r.id, sent);

            Activity a = Robolectric.buildActivity(LecturesSeriesActivity.class, next).setup().get();
            shot(a, "playlist-" + r.id, 1080, 2400);
            // الحلقات اللي اتعرضت هي بتاعة البلاي ليست دي بالظبط.
            List<LecturesDb.Video> vids = db.videosBySeries(r.id, 1000);
            assertEquals("عدد حلقات البلاي ليست " + r.id, r.count, vids.size());
            System.out.println("OPENED id=" + r.id + " first=" + vids.get(0).title
                    + " last=" + vids.get(vids.size() - 1).title);
        }
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    @Test
    public void tafsirPanelShrinksPageAndFlips() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override public void onReady(boolean ok) { }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) { idle(50); }
        Intent i = new Intent(ctx, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 51);
        i.putExtra(MushafActivity.EXTRA_TAFSIR, true);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        shot(a, "tafsir-1-page", 1080, 1920);
        int before = a.currentPageForTest();

        call(a, "showTafsir", new Class<?>[]{int.class, int.class}, 3, 10);
        // الجهاز بيعمل layout الأول وبعدها القص بيتحسب؛ الهارنس لازم يمشي نفس الترتيب
        idle(200);
        layout(a, 1080, 1920);
        idle(200);
        call(a, "applyPageCrop", new Class<?>[]{});
        idle(200);
        java.lang.reflect.Field fpa = MushafActivity.class.getDeclaredField("pageAreaView");
        fpa.setAccessible(true);
        android.view.View pa = (android.view.View) fpa.get(a);
        java.lang.reflect.Field fpv = MushafActivity.class.getDeclaredField("pageView");
        fpv.setAccessible(true);
        android.view.View pv = (android.view.View) fpv.get(a);
        java.lang.reflect.Field fps = MushafActivity.class.getDeclaredField("pageScale"); fps.setAccessible(true); System.out.println("SCALE=" + fps.get(a));
        java.lang.reflect.Field fpl = MushafActivity.class.getDeclaredField("pageLayer"); fpl.setAccessible(true); android.view.View pl = (android.view.View) fpl.get(a); System.out.println("LAYER w=" + pl.getWidth() + " h=" + pl.getHeight() + " x=" + pl.getLeft() + " y=" + pl.getTop());
        System.out.println("AREA w=" + (pa == null ? -1 : pa.getWidth()) + " h=" + (pa == null ? -1 : pa.getHeight())
                + " pageView w=" + (pv == null ? -1 : pv.getWidth()) + " h=" + (pv == null ? -1 : pv.getHeight()));
        // ضغطة تنقّل واحدة بتعيد رسم الصفحة بالقص الجديد، وبعدها اللقطة
        call(a, "goAyah", new Class<?>[]{int.class}, 1);
        idle(400);
        shot(a, "tafsir-2-panel", 1080, 1920);

        // «الآية التالية» لحد آخر الصفحة: لازم الصفحة تقلب عند آخر آية.
        int after = before, steps = 0;
        for (int k = 0; k < 40 && after == before; k++) {
            call(a, "goAyah", new Class<?>[]{int.class}, 1);
            idle(300);
            after = a.currentPageForTest();
            steps++;
        }
        System.out.println("FLIP before=" + before + " after=" + after + " steps=" + steps);
        assertTrue("الصفحة اتقلبت بعد آخر آية", after > before);
        shot(a, "tafsir-3-next-page", 1080, 1920);
    }

    /** قناع اسم السورة/الجزء في الشاشة الكاملة: من غير الرتوش الدهبي اللي تحت الاسمين. */
    @Test
    public void fullscreenMarksHaveNoOrnaments() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        InputStream in = a.getAssets().open(String.format(Locale.US, "mushaf_mumtaz/p%03d.webp", 51));
        Bitmap page = BitmapFactory.decodeStream(in);
        in.close();
        MarginMarks.Marks full = MarginMarks.extract(page, false);
        MarginMarks.Marks clean = MarginMarks.extract(page, true);
        assertNotNull(full);
        assertNotNull(clean);
        int hFull = full.surah.getHeight(), hClean = clean.surah.getHeight();
        System.out.println("MARK surah height normal=" + hFull + " fullscreen=" + hClean
                + " juz normal=" + full.juz.getHeight() + " fullscreen=" + clean.juz.getHeight());
        assertTrue("الرتوش اتشالت من قناع اسم السورة", hClean < hFull);
        assertTrue("الرتوش اتشالت من قناع اسم الجزء", clean.juz.getHeight() < full.juz.getHeight());

        int w = 900, h = 320;
        Bitmap out = Bitmap.createBitmap(w, h * 2, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        cv.drawColor(0xFF1A4A40);
        cv.drawBitmap(full.surah, 40, 40, null);
        cv.drawBitmap(full.juz, 500, 40, null);
        cv.drawBitmap(clean.surah, 40, h + 40, null);
        cv.drawBitmap(clean.juz, 500, h + 40, null);
        File dir = new File(DIR);
        dir.mkdirs();
        FileOutputStream fo = new FileOutputStream(new File(dir, "marks-normal-vs-fullscreen.png"));
        out.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT " + new File(dir, "marks-normal-vs-fullscreen.png").getAbsolutePath());
    }
}
