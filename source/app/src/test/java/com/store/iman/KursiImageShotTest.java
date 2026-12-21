package com.store.iman;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class KursiImageShotTest {

    private static final String DIR = "/tmp/kursiimg/";
    private static final int W = 1080, H = 1920;

    @Test
    public void shot() throws Exception {
        KursiImageActivity a = Robolectric.buildActivity(KursiImageActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 5; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        new File(DIR).mkdirs();
        FileOutputStream o = new FileOutputStream(new File(DIR + "kursi-img.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SAVED " + DIR);
    }
}
