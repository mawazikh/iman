package com.store.iman;

import android.app.Activity;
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

/** لقطة من شاشة التفسير جوّه التطبيق: صفحة المصحف + تفسير السعدي تحتها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TafsirShotTest {

    private static final int PAGE = Integer.parseInt(System.getenv().getOrDefault("TAF_PAGE", "77"));
    private static final int SURAH = Integer.parseInt(System.getenv().getOrDefault("TAF_SURAH", "4"));
    private static final int AYAH = Integer.parseInt(System.getenv().getOrDefault("TAF_AYAH", "1"));

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void shot() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), TafsirActivity.class);
        i.putExtra(TafsirActivity.EXTRA_PAGE, PAGE);
        i.putExtra(TafsirActivity.EXTRA_SURAH, SURAH);
        i.putExtra(TafsirActivity.EXTRA_AYAH, AYAH);
        Activity a = Robolectric.buildActivity(TafsirActivity.class, i).setup().get();
        idle();
        // اللوحة تحت بتفتح بعد ما المستخدم يدوس على آية — بنفتحها هنا بالريفلكشن.
        try {
            java.lang.reflect.Method m = TafsirActivity.class.getDeclaredMethod("openTafsir");
            m.setAccessible(true);
            m.invoke(a);
        } catch (Throwable t) {
            System.out.println("TAFSHOT openTafsir failed: " + t);
        }
        idle();
        for (int k = 0; k < 6; k++) {
            idle();
            Thread.sleep(150);
            a.getWindow().getDecorView().measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            a.getWindow().getDecorView().layout(0, 0, 1080, 2400);
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        a.getWindow().getDecorView().draw(c);
        File dir = new File("/tmp/tafsir-shot/");
        dir.mkdirs();
        File out = new File(dir, "taf-" + PAGE + "-" + SURAH + "-" + AYAH + ".png");
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("TAFSHOT " + out.getAbsolutePath() + " " + bmp.getWidth() + "x" + bmp.getHeight());
    }
}
