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
}
