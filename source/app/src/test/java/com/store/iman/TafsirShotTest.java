package com.store.iman;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** رندر شاشة «المصحف المفسر» — النص والتفسير في نفس الشاشة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TafsirShotTest {

    private static final String DIR = System.getProperty("shot.dir", "/tmp/taf-shots/");
    private static final int W = 1080, H = 1920;

    private void shot(String name, int page, int surah, int ayah) throws Exception {
        QuranData.preload(org.robolectric.RuntimeEnvironment.getApplication(), null);
        for (int k = 0; k < 200 && !QuranData.get().isLoaded(); k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
        android.content.Intent in = new android.content.Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), TafsirActivity.class)
                .putExtra(TafsirActivity.EXTRA_PAGE, page)
                .putExtra(TafsirActivity.EXTRA_SURAH, surah)
                .putExtra(TafsirActivity.EXTRA_AYAH, ayah);
        TafsirActivity a = Robolectric.buildActivity(TafsirActivity.class, in).setup().get();
        for (int k = 0; k < 10; k++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, name + ".png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|" + name + ".png|" + new File(d, name + ".png").length());
        a.finish();
    }

    @Test
    public void fatiha() throws Exception {
        shot("tafsir-fatiha", 1, 1, 5);
    }

    @Test
    public void ayahAlKursi() throws Exception {
        shot("tafsir-2-255", 42, 2, 255);
    }

    /** كل آية في الفاتحة لوحدها: نتأكد إن دايرة رقمها جوّه التظليل. */
    @Test
    public void fatihaAll() throws Exception {
        for (int a = 1; a <= 7; a++) shot("fatiha-" + a, 1, 1, a);
    }
}
