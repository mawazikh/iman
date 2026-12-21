package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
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

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/** صفحة ٢٢١ (يونس ١٠٧–١٠٩ + هود ١–٥): التظليل لازم يغطي الآية بالظبط. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Page221HighlightTest {

    private static final String DIR = "/tmp/p221/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void save(View root, String name) throws Exception {
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        assertTrue("لقطة فيها محتوى: " + name, f.length() > 20000);
    }

    private static Object field(Object o, String name) throws Exception {
        java.lang.reflect.Field f = MushafActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private void render(int surah, int ayah, String name) throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, 221);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);

        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        idle(500);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        idle(200);

        float[][] rects = (float[][]) field(a, "hlRects");
        int[] lines = (int[]) field(a, "hlLines");
        View overlay = (View) field(a, "overlay");
        View img = (View) field(a, "img");
        StringBuilder sb = new StringBuilder();
        for (float[] r : rects) sb.append(String.format(java.util.Locale.US,
                "[%.4f,%.4f,%.4f,%.4f] ", r[0], r[1], r[2], r[3]));
        System.out.println("P221 " + surah + ":" + ayah + " rects=" + rects.length + " " + sb);
        System.out.println("P221 lines=" + java.util.Arrays.toString(lines));
        System.out.println("P221 overlay=" + overlay.getWidth() + "x" + overlay.getHeight()
                + " overlayL=" + overlay.getLeft() + " overlayT=" + overlay.getTop()
                + " img=" + img.getWidth() + "x" + img.getHeight()
                + " imgTop=" + img.getTop() + " imgLeft=" + img.getLeft());
        try {
            java.lang.reflect.Field f1 = MushafActivity.class.getDeclaredField("cropW");
            java.lang.reflect.Field f2 = MushafActivity.class.getDeclaredField("cropH");
            java.lang.reflect.Field f3 = MushafActivity.class.getDeclaredField("cropOffX");
            java.lang.reflect.Field f4 = MushafActivity.class.getDeclaredField("cropOffY");
            f1.setAccessible(true); f2.setAccessible(true); f3.setAccessible(true); f4.setAccessible(true);
            System.out.println("P221 cropW=" + f1.get(a) + " cropH=" + f2.get(a)
                    + " offX=" + f3.get(a) + " offY=" + f4.get(a));
        } catch (Throwable t) { System.out.println("P221 crop fields: " + t); }
        save(root, name);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
    }

    @Test
    public void ayah107() throws Exception {
        render(10, 107, "p221-10-107.png");
    }

    @Test
    public void ayah108() throws Exception {
        render(10, 108, "p221-10-108.png");
    }

    @Test
    public void ayah1() throws Exception {
        render(11, 1, "p221-11-1.png");
    }
}
