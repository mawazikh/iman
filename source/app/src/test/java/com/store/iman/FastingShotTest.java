package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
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

/** لقطة شاشة إمساكية رمضان بعد تحويل الكلام للفصحى. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FastingShotTest {

    @Test
    public void fastingScreen() throws Exception {
        Activity a = Robolectric.buildActivity(FastingActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 2400);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("/tmp/mushaf-shot/");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, "fasting-formal.png");
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
        assertTrue("اللقطة فيها محتوى", out.length() > 20000);
    }
}
