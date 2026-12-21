package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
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
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

/**
 * عدّ بكسلات الحبر في صفحات المصحف.
 * - validate: بيفتح ٢٢١/٢٢٢/٢٢٣ ويعِد الحبر من اللقطة نفسها (نفس مسار Visual.draw المعتمد).
 * - sweep: بيفك كل صفحة من الأصل وبيعد الحبر، عشان أي صفحة فاضية تبان.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafInkProbeTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static Object field(Object o, String name) throws Exception {
        java.lang.reflect.Field f = MushafActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static void loadQuran() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override public void onReady(boolean ok) { }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
    }

    private static MushafActivity open(int page) throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        loadQuran();
        Intent i = new Intent(c, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(800);
        View img = (View) field(a, "img");
        java.lang.reflect.Method getPage = img.getClass().getDeclaredMethod("getPage");
        getPage.setAccessible(true);
        for (int n = 0; n < 60; n++) {
            idle(100);
            Object bp = field(a, "inkBoundsPage");
            Object pg = getPage.invoke(img);
            if (bp instanceof Integer && ((Integer) bp) == page && pg != null) break;
        }
        img.animate().cancel();
        img.setTranslationX(0f);
        idle(250);
        return a;
    }

    private static long inkOf(Bitmap bmp, int x0, int y0, int x1, int y1) {
        long ink = 0;
        for (int y = y0; y < y1; y += 4) {
            for (int x = x0; x < x1; x += 4) {
                int p = bmp.getPixel(x, y);
                int lum = (((p >> 16) & 0xFF) * 299 + ((p >> 8) & 0xFF) * 587 + (p & 0xFF) * 114) / 1000;
                if (lum < 120) ink++;
            }
        }
        return ink;
    }

    @Test
    public void validate221to223() throws Exception {
        for (int page : new int[]{221, 222, 223}) {
            MushafActivity a = open(page);
            Bitmap bmp = Visual.draw(a.getWindow().getDecorView());
            System.out.println("RENDER page=" + page + " inkAll=" + inkOf(bmp, 0, 0, 1080, 1920)
                    + " inkPage=" + inkOf(bmp, 40, 200, 1040, 1700));
        }
    }

    @Test
    public void sweepAllPages() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        int blank = 0;
        StringBuilder sb = new StringBuilder();
        for (int page = 1; page <= 604; page++) {
            String name = String.format(java.util.Locale.US, "mushaf_mumtaz/p%03d.webp", page);
            java.io.InputStream in = c.getAssets().open(name);
            Bitmap bmp = BitmapFactory.decodeStream(in);
            in.close();
            if (bmp == null) {
                System.out.println("BLANK page=" + page + " reason=decode-null");
                blank++;
                continue;
            }
            long ink = inkOf(bmp, 0, 0, bmp.getWidth(), bmp.getHeight());
            long px = (long) (bmp.getWidth() / 4) * (bmp.getHeight() / 4);
            bmp.recycle();
            if (page % 25 == 0) System.gc();
            if (ink < px / 100) {   // أقل من ١٪ حبر = صفحة فاضية
                System.out.println("BLANK page=" + page + " ink=" + ink + " of " + px
                        + " (" + bmp.getWidth() + "x" + bmp.getHeight() + ")");
                blank++;
            }
            if (page % 100 == 0) System.out.println("PROGRESS page=" + page + " blank=" + blank);
        }
        System.out.println("SWEEP done blank=" + blank);
    }
}
