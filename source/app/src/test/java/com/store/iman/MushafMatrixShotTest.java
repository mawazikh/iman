package com.store.iman;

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

import java.io.File;
import java.io.FileOutputStream;

/** ٨ لقطات: وضع عادي/شاشة كاملة × بتظليل/بدونه × صفحة بعلامة حزب/بدونها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafMatrixShotTest {

    private static final String DIR = "/tmp/mushaf-matrix/";

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void save(View root, String name) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static void shot(int page, int surah, int ayah, boolean full, boolean hl, String name) throws Exception {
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
        idle(700);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        if (full) {
            a.toggleChrome();
            idle(700);
        }
        QuranPlaybackService.active = hl;
        QuranPlaybackService.playing = hl;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        idle(500);
        save(root, name);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        a.finish();
        idle(200);
    }

    @Test
    public void allEight() throws Exception {
        // صفحة ١٤٢ فيها كارتوش الجزء/الحزب، وصفحة ١ (الفاتحة) مفيهاش.
        shot(142, 6, 111, false, false, "1-normal-cartouche-nohl.png");
        shot(142, 6, 111, false, true, "2-normal-cartouche-hl.png");
        shot(142, 6, 111, true, false, "3-full-cartouche-nohl.png");
        shot(142, 6, 111, true, true, "4-full-cartouche-hl.png");
        shot(1, 1, 1, false, false, "5-normal-plain-nohl.png");
        shot(1, 1, 1, false, true, "6-normal-plain-hl.png");
        shot(1, 1, 1, true, false, "7-full-plain-nohl.png");
        shot(1, 1, 1, true, true, "8-full-plain-hl.png");
    }
}
