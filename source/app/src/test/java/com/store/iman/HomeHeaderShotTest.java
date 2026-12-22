package com.store.iman;

import android.app.Activity;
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

/** لقطة الشاشة الرئيسية بعد ترويسة المحراب الجديدة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeHeaderShotTest {

    private static void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }

    @Test
    public void home() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 40; i++) { idle(); Thread.sleep(100); }
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 5; i++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 2400);
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("/tmp/home-shot/");
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(dir, "home.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT home");
        a.finish();
    }
}
