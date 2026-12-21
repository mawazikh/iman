package com.store.iman;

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
 * لقطات من التطبيق نفسه لأربع صفحات مختلفة، والمستطيلات مرسومة على الحبر —
 * عشان نتأكد إن قص الهامش ما زحزحش التظليل.
 * اسم المجلد بيتغيّر بالخاصية shot.dir (قبل/بعد).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafCropShotTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String dir, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File d = new File(dir);
        if (!d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(d, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private void capture(int page, int surah, int ayah, String dir, String name) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, surah);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, ayah);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        View pv = (View) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            boolean ready = false;
            if (pv != null) {
                try {
                    java.lang.reflect.Field pf = pv.getClass().getDeclaredField("page");
                    pf.setAccessible(true);
                    ready = pf.get(pv) != null;
                } catch (Throwable ignored) {
                }
            }
            if (ready) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 6; k++) idle();
        Field hr = MushafActivity.class.getDeclaredField("hlRects");
        hr.setAccessible(true);
        float[][] rects = (float[][]) hr.get(a);
        System.out.println("PAGE " + page + " ayah " + surah + ":" + ayah
                + " rects=" + (rects == null ? -1 : rects.length));
        shot(a, dir, name);
        a.finish();
    }

    @Test
    public void captureFourPages() throws Exception {
        String dir = System.getProperty("shot.dir", "/tmp/mushaf-crop-after/");
        capture(16, 2, 102, dir, "1-p016-multiline.png");
        capture(300, 18, 57, dir, "2-p300-multiline.png");
        capture(1, 1, 1, dir, "3-p001-fatiha.png");
        capture(604, 112, 1, dir, "4-p604-short.png");
    }
}
