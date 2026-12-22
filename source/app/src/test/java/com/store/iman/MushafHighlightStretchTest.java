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

/** لقطات التظليل بعد التحجيم الجديد (تحجيم على العرض + تمدد عمودي). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafHighlightStretchTest {

    @org.junit.Before
    public void noPrefetch() {
        MushafActivity.testNoPrefetch = true;
    }


    private static final String DIR = "/tmp/mushaf-hl/";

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

    private void render(int page, int surah, int ayah, boolean full, String name) throws Exception {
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
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        if (full) {
            a.toggleChrome();
            idle(600);
        }
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        idle(500);
        save(root, name);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
    }

    @Test
    public void ayahHighlightFullScreen() throws Exception {
        render(144, 6, 111, true, "1-ayah111-full.png");
    }

    @Test
    public void ayahHighlightNormal() throws Exception {
        render(144, 6, 111, false, "2-ayah111-normal.png");
    }

    /** تظليل كلمة واحدة (آخر كلمة في آية ١١٢) للتأكد إن المستطيل على الكلمة نفسها. */
    @Test
    public void wordHighlightFullScreen() throws Exception {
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
        String ayahText = null;
        try {
            java.lang.reflect.Method m = QuranData.class.getDeclaredMethod("ayahText", int.class, int.class);
            m.setAccessible(true);
            ayahText = (String) m.invoke(QuranData.get(), 6, 112);
        } catch (Throwable t) {
            System.out.println("WORD_DBG no ayahText: " + t);
        }
        System.out.println("WORD_DBG ayah112=" + ayahText);
        Intent i = new Intent(ctx, MushafActivity.class)
                .putExtra(MushafActivity.EXTRA_PAGE, 144)
                .putExtra(MushafActivity.EXTRA_SEARCH_TERM, "الجن")
                .putExtra(MushafActivity.EXTRA_SEARCH_TEXT, ayahText == null ? "" : ayahText);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        a.toggleChrome();
        idle(600);
        java.lang.reflect.Field fr = MushafActivity.class.getDeclaredField("searchWordRect");
        fr.setAccessible(true);
        System.out.println("WORD_DBG rect=" + java.util.Arrays.toString((float[]) fr.get(a)));
        save(root, "3-word-full.png");
    }
}
