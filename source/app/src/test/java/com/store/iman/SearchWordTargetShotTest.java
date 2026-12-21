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
 * لقطة «شكل مستهدف»: مستطيل الكلمة محدَّد يدويًا من صورة الصفحة نفسها
 * (قياس أعمدة الحبر في سطر الآية)، والتطبيق بيرسمه. دي مش نتيجة الخوارزمية.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SearchWordTargetShotTest {

    private static final String DIR = "/tmp/search-word-target/";
    // مستطيل كلمة «ٱلْمُفْلِحُونَ» في ٢:٥ بصفحة ٢، مقيس يدويًا من الصورة
    private static final float[] BOX = {0.5107f, 0.5968f, 0.5532f, 0.6287f};

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void manualBoxOnWord() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 2);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            Object d = img == null ? null : img.getPage();
            if (d != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        Field hr = MushafActivity.class.getDeclaredField("hlRects");
        hr.setAccessible(true);
        hr.set(a, new float[][]{BOX});
        Field ov = MushafActivity.class.getDeclaredField("overlay");
        ov.setAccessible(true);
        ((View) ov.get(a)).invalidate();
        for (int k = 0; k < 6; k++) idle();

        View root = a.getWindow().getDecorView();
        int w = 1080, h = 2280;
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(d, "target-word.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("TARGETSHOT box=" + BOX[0] + "," + BOX[1] + "," + BOX[2] + "," + BOX[3]);
        a.finish();
    }
}
