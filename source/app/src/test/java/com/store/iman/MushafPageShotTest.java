package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;

/**
 * لقطة حقيقية من شاشة قراءة المصحف: نفس الأكتيفيتي، نفس التخطيط، ونفس كود الرسم.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafPageShotTest {

    private static final String DIR = "/tmp/mushaf-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void waitForPage(Activity a, int page) throws Exception {
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        assertNotNull("فيه ImageView للصفحة", img);
        for (int i = 0; i < 60; i++) {
            idle();
            Object d = img.getPage();
            if (d != null) return;
            Thread.sleep(200);
        }
        throw new AssertionError("صورة الصفحة " + page + " ماحملتش في الوقت");
    }

    private static void shot(Activity a, String name, int w, int h) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        for (int i = 0; i < 3; i++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
        assertTrue("اللقطة لازم يبقى فيها محتوى", out.length() > 20000);
    }

    private static Activity open(int page) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        return Robolectric.buildActivity(MushafActivity.class, i).setup().get();
    }

    private static void capture(int page, int surah, int ayah, String name) throws Exception {
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        Activity a = open(page);
        waitForPage(a, page);
        idle();
        shot(a, name, 1080, 1920);
        a.finish();
    }

    /** فتح المصحف من نتيجة البحث: صفحة الآية، والآية مظللة من غير تشغيل. */
    @Test public void openFromSearch() throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        int page = MushafActivity.pageForAyah(RuntimeEnvironment.getApplication(), 2, 163);
        assertTrue("صفحة الآية معروفة", page > 0);
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, 2);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, 163);
        Activity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        waitForPage(a, page);
        idle();
        shot(a, "s-search-2to163.png", 1080, 1920);
        a.finish();
    }

    @Test public void page1Ayah1() throws Exception { capture(1, 1, 1, "s-p001-1to1.png"); }
    @Test public void page1Ayah6() throws Exception { capture(1, 1, 6, "s-p001-1to6.png"); }
    @Test public void page2Ayah1() throws Exception { capture(2, 2, 1, "s-p002-2to1.png"); }
    @Test public void page77Ayah1() throws Exception { capture(77, 4, 1, "s-p077-4to1.png"); }
    @Test public void page154Ayah31() throws Exception { capture(154, 7, 31, "s-p154-7to31.png"); }
    @Test public void page269Ayah15() throws Exception { capture(269, 16, 15, "s-p269-16to15.png"); }
    @Test public void page328Ayah73() throws Exception { capture(328, 21, 73, "s-p328-21to73.png"); }
    @Test public void page2Ayah2() throws Exception { capture(2, 2, 2, "s-p002-2to2.png"); }
    @Test public void page3Ayah6() throws Exception { capture(3, 2, 6, "s-p003-2to6.png"); }
    @Test public void page50Ayah1() throws Exception { capture(50, 3, 1, "s-p050-3to1.png"); }
    @Test public void page200Ayah80() throws Exception { capture(200, 9, 80, "s-p200-9to80.png"); }
    @Test public void page400Ayah31() throws Exception { capture(400, 29, 31, "s-p400-29to31.png"); }
    @Test public void page480Ayah30() throws Exception { capture(480, 41, 30, "s-p480-41to30.png"); }
    @Test public void page560Ayah1() throws Exception { capture(560, 66, 1, "s-p560-66to1.png"); }
    @Test public void page560Ayah3() throws Exception { capture(560, 66, 3, "s-p560-66to3.png"); }
    @Test public void page120Ayah74() throws Exception { capture(120, 5, 74, "s-p120-5to74.png"); }
    @Test public void page250Ayah10() throws Exception { capture(250, 13, 10, "s-p250-13to10.png"); }
    @Test public void page355Ayah40() throws Exception { capture(355, 24, 40, "s-p355-24to40.png"); }
    @Test public void page604Ayah1() throws Exception { capture(604, 112, 1, "s-p604-112to1.png"); }
    @Test public void page104Ayah163() throws Exception { capture(104, 4, 163, "s-p104-4to163.png"); }

    /** أول صفحة في المصحف لكل سورة من الثلاثة، من غير أي تظليل أو تشغيل. */
    @Test public void surahFirstPages() throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        int[] surahs = {1, 2, 3};
        String[] names = {"s-first-001.png", "s-first-002.png", "s-first-003.png"};
        for (int k = 0; k < surahs.length; k++) {
            int page = MushafActivity.pageOfSurah(RuntimeEnvironment.getApplication(), surahs[k]);
            System.out.println("PAGE|" + surahs[k] + "|" + page);
            Activity a = open(page);
            waitForPage(a, page);
            idle();
            shot(a, names[k], 1080, 1920);
            a.finish();
        }
    }

    private void firstPage(int surah, String name) throws Exception {
        System.out.println("START|" + surah);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        int page = MushafActivity.pageOfSurah(RuntimeEnvironment.getApplication(), surah);
        System.out.println("PAGE|" + surah + "|" + page);
        Activity a = open(page);
        waitForPage(a, page);
        idle();
        shot(a, name, 1080, 1920);
        a.finish();
    }

    @Test public void surah1First() throws Exception { firstPage(1, "s-first-001.png"); }
    @Test public void surah2First() throws Exception { firstPage(2, "s-first-002.png"); }
    @Test public void surah3First() throws Exception { firstPage(3, "s-first-003.png"); }

    /** نفس صفحة ١ بس بعد ما الفهرس يتحمّل ويبقى فيه قارئ محفوظ — عشان نتأكد إن الاسم بيظهر. */
    @Test public void surah1FirstWithReciter() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 40; i++) {
            idle();
            QuranData d0 = QuranData.get();
            if (d0 != null && d0.isLoaded()) break;
            Thread.sleep(200);
        }
        QuranData d = QuranData.get();
        String id = null;
        if (d != null && d.reciters() != null && d.reciters().length > 0) {
            id = d.reciters()[0].id;
            System.out.println("RECITER|" + id + "|" + d.reciters()[0].name);
        }
        new Prefs(RuntimeEnvironment.getApplication()).setQuranReadReciter(id);
        firstPage(1, "s-first-001-reciter.png");
    }

    /** فتح صفحة بآية مظللة (تظليل البحث/العلامة) من غير تشغيل — عشان نقيس التظليل على الثيم. */
    private void openAyahH(int page, int s, int a, String name, int h) throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, s);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, a);
        Activity act = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        waitForPage(act, page);
        idle();
        shot(act, name, 1080, h);
        act.finish();
    }

    private void openAyah(int page, int s, int a, String name) throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, s);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, a);
        Activity act = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        waitForPage(act, page);
        idle();
        try {
            Field f = MushafActivity.class.getDeclaredField("hlRects");
            f.setAccessible(true);
            float[][] rs = (float[][]) f.get(act);
            StringBuilder sb = new StringBuilder("HLRECTS|" + page + "|" + s + ":" + a + "|" + rs.length);
            for (float[] r : rs) sb.append("|").append(r[0]).append(",").append(r[1]).append(",").append(r[2]).append(",").append(r[3]);
            System.out.println(sb);
        } catch (Throwable t) { System.out.println("HLRECTS|ERR|" + t); }
        shot(act, name, 1080, 1920);
        act.finish();
    }

    @Test public void highlightPage1() throws Exception { openAyah(1, 1, 4, "s-hl-p001.png"); }
    @Test public void highlightPage1b() throws Exception { openAyah(1, 1, 6, "s-hl-p001b.png"); }
    @Test public void highlightPage50() throws Exception { openAyah(50, 3, 7, "s-hl-p050.png"); }
    @Test public void highlightPage50short() throws Exception { openAyah(50, 3, 2, "s-hl-p050b.png"); }

    /** الترويسة الجديدة (نص من التطبيق) على ٣ صفحات: ٥٠، ١، ٣٩٤. */
    @Test public void headerPage1() throws Exception { openAyah(1, 1, 4, "t-hdr-p001.png"); }
    @Test public void normalPage300() throws Exception { openAyahH(300, 0, 0, "t-norm-p300.png", 2400); }
    @Test public void normalPage394() throws Exception { openAyahH(394, 0, 0, "t-norm-p394.png", 2400); }
    @Test public void headerPage50() throws Exception { openAyah(50, 3, 7, "t-hdr-p050.png"); }
    @Test public void headerPage394() throws Exception { openAyah(394, 0, 0, "t-hdr-p394.png"); }
    @Test public void headerPage300() throws Exception { openAyah(300, 0, 0, "t-hdr-p300.png"); }
    @Test public void highlightPage3() throws Exception { openAyah(3, 2, 11, "t-hl-p003.png"); }
    @Test public void highlightPage3Dark() throws Exception { hlVariant(0xFF07241F, 0xFFD9BA74, "t-hl-p003-dark.png"); }
    @Test public void highlightPage3Gold() throws Exception { hlVariant(0x33D9BA74, 0, "t-hl-p003-gold.png"); }

    private void hlVariant(int color, int stroke, String name) throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 3);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, 2);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, 11);
        Activity act = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        waitForPage(act, 3);
        idle();
        java.lang.reflect.Field f = MushafActivity.class.getDeclaredField("hlColor");
        f.setAccessible(true);
        f.setInt(act, color);
        java.lang.reflect.Field gs = MushafActivity.class.getDeclaredField("hlStroke");
        gs.setAccessible(true);
        gs.setInt(act, stroke);
        idle();
        shot(act, name, 1080, 1920);
        act.finish();
    }

    /** صفحة ٥٠ في وضع الشاشة الكاملة زي ما التطبيق بيرسمها على موبايل، بمقاس شاشة الجهاز. */
    @Test public void fullScreenPage50() throws Exception { fullScreenShot(50, 0, 20, "t-full-p050.png"); }
    /** وضع ١: الصفحة كاملة بأقصى عرض وهامش جانبي ٢٠ بكسل. */
    @Test public void fullScreenPage50Min() throws Exception { fullScreenShot(50, 1, 20, "t-full-p050-min.png"); }
    /** وضع ٢: ملء الشاشة — القص على الإطار الداخلي والشريط المزخرف الجانبي بيتقص. */
    @Test public void fullScreenPage50Fill() throws Exception { fullScreenShot(50, 2, 20, "t-full-p050-fill.png"); }
    /** نفس الوضع ١ على صفحة فيها علامة حزب (٣٩٤). */
    @Test public void fullScreenPage394Min() throws Exception { fullScreenShot(394, 1, 20, "t-full-p394-min.png"); }
    /** نفس الوضع الافتراضي (نسبة موحّدة) على صفحة فيها علامة حزب (٣٩٤). */
    @Test public void fullScreenPage394() throws Exception { fullScreenShot(394, 0, 20, "t-full-p394.png"); }
    /** صفحة ١ (الفاتحة) — زخرفة للحواف، بنسبتها الخاصة. */
    @Test public void fullScreenPage1() throws Exception { fullScreenShot(1, 0, 20, "t-full-p001.png"); }
    /** عينات من أول ووسط وآخر المصحف بعد التلوين. */
    @Test public void fullScreenPage300() throws Exception { fullScreenShot(300, 0, 20, "t-full-p300.png"); }
    @Test public void fullScreenPage604() throws Exception { fullScreenShot(604, 0, 20, "t-full-p604.png"); }
    @Test public void fullScreenSamples() throws Exception {
        for (int p : new int[]{2, 300, 604}) {
            fullScreenShot(p, 0, 20, String.format("t-full-p%03d.png", p));
        }
    }

    private void fullScreenShot(int pg, int mode, int margin, String name) throws Exception {
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        Activity a = open(pg);
        java.lang.reflect.Field fm = MushafActivity.class.getDeclaredField("fsMode");
        fm.setAccessible(true);
        fm.setInt(a, mode);
        java.lang.reflect.Field fmg = MushafActivity.class.getDeclaredField("fsMargin");
        fmg.setAccessible(true);
        fmg.setInt(a, margin);
        waitForPage(a, pg);
        idle();
        // بنستنى تجهيز الصفحة (قياس الحبر) لأن القص في الشاشة الكاملة بيعتمد عليه
        java.lang.reflect.Field fb0 = MushafActivity.class.getDeclaredField("inkBounds");
        fb0.setAccessible(true);
        for (int i = 0; i < 200; i++) {
            idle();
            float[] ib0 = (float[]) fb0.get(a);
            if (ib0 != null && !(ib0[0] == 0f && ib0[1] == 0f && ib0[2] == 1f && ib0[3] == 1f)) break;
            Thread.sleep(100);
        }
        // وضع الشاشة الكاملة: بنخفي الشرايط ونعلّم chromeHidden ونطبّق القص
        // بنفس مسار التطبيق (applyPageCrop) من غير show() اللي بيعيد التحميل.
        java.lang.reflect.Field fch = MushafActivity.class.getDeclaredField("chromeHidden");
        fch.setAccessible(true);
        fch.setBoolean(a, true);
        for (String n : new String[]{"topBarView", "playerBarView", "bottomBarView"}) {
            java.lang.reflect.Field fl = MushafActivity.class.getDeclaredField(n);
            fl.setAccessible(true);
            Object v = fl.get(a);
            if (v instanceof View) ((View) v).setVisibility(View.GONE);
        }
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2400);
        java.lang.reflect.Method crop = MushafActivity.class.getDeclaredMethod("applyPageCrop");
        crop.setAccessible(true);
        crop.invoke(a);
        java.lang.reflect.Method pn = MushafActivity.class.getDeclaredMethod("placePageNumber");
        pn.setAccessible(true);
        pn.invoke(a);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2400);
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
        a.finish();
    }

}
