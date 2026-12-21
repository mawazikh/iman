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

/** لقطة حقيقية من التطبيق: تظليل آية ٢:١٠٢ على صفحة ١٦ لازم يطلع بلوك واحد. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafBlockShotTest {

    private static final String DIR = "/tmp/mushaf-block/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void captureBlockHighlight() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 16);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, 2);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, 102);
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
        for (int k = 0; k < 6; k++) {
            idle();
        }

        Field hr = MushafActivity.class.getDeclaredField("hlRects");
        hr.setAccessible(true);
        float[][] rects = (float[][]) hr.get(a);
        System.out.println("HL_RECTS=" + (rects == null ? -1 : rects.length));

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
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(dir, "1-page16-block.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT=" + new File(dir, "1-page16-block.png").length());
    }
}
