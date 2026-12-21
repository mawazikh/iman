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

/** لقطة صفحة آية الكرسي بخط صفحة ٤٢ — من جوه التطبيق. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class KursiPageShotTest {

    private static final String DIR = "/tmp/kursi/";
    private static final int W = 1080, H = 1920;

    @Test
    public void shot() throws Exception {
        KursiPageActivity a = Robolectric.buildActivity(KursiPageActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 4; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        new File(DIR).mkdirs();
        FileOutputStream o = new FileOutputStream(new File(DIR + "kursi-full.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        // zoom: أعلى الصفحة وسطر واحد مكبر
        int zoomH = 300;
        Bitmap z = Bitmap.createBitmap(W * 2, zoomH * 2, Bitmap.Config.ARGB_8888);
        Canvas zc = new Canvas(z);
        zc.drawBitmap(bmp, new android.graphics.Rect(0, 0, W, zoomH),
                new android.graphics.Rect(0, 0, W * 2, zoomH * 2), null);
        FileOutputStream o2 = new FileOutputStream(new File(DIR + "kursi-zoom.png"));
        z.compress(Bitmap.CompressFormat.PNG, 100, o2);
        o2.close();
        System.out.println("SAVED " + DIR);
    }

    @Test
    public void fitShot() throws Exception {
        android.content.Intent it = new android.content.Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), KursiPageActivity.class);
        it.putExtra(KursiPageActivity.EXTRA_FIT, true);
        KursiPageActivity a = Robolectric.buildActivity(KursiPageActivity.class, it).setup().get();
        View root = a.getWindow().getDecorView();
        for (int i = 0; i < 4; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        new File(DIR).mkdirs();
        FileOutputStream o = new FileOutputStream(new File(DIR + "kursi-fit.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SAVED fit " + DIR);
    }
}
