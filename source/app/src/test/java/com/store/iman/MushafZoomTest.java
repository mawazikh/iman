package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.After;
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

/** رندرات شاشة المصحف الحقيقية بعد تكبير الصفحة، مع التظليل شغال. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafZoomTest {

    private static final String DIR = "/tmp/mushaf-zoom/";

    @After
    public void clearCaches() {
        try {
            java.lang.reflect.Field f = MushafActivity.class.getDeclaredField("cache");
            f.setAccessible(true);
            Object c = f.get(null);
            if (c instanceof java.util.Map) ((java.util.Map) c).clear();
        } catch (Throwable ignored) {
        }
        System.gc();
    }

    private void render(int page, int surah, int ayah, String name) throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);

        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        java.lang.reflect.Method place = MushafActivity.class.getDeclaredMethod("placePageNumber");
        place.setAccessible(true);
        place.invoke(a);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 20000);
    }

    @Test
    public void hizbPage() throws Exception {
        render(587, 82, 19, "mushaf-587.png");
    }

    @Test
    public void sajdaPage() throws Exception {
        render(416, 32, 15, "mushaf-416.png");
    }

    @Test
    public void page104() throws Exception {
        render(104, 4, 165, "mushaf-104.png");
    }

    @Test
    public void plainPage() throws Exception {
        render(100, 4, 137, "mushaf-100.png");
    }
}
