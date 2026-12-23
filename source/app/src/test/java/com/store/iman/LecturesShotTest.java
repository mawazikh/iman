package com.store.iman;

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

/** رندر شاشة «خطب ودروس» من الأكتيفيتي نفسه — أعلى الشاشة وآخرها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LecturesShotTest {

    private static final String DIR = System.getProperty("shot.dir", "/tmp/lect-shots/");
    private static final int W = 1080, H = 1920;

    private void shot(String name, int scrollY) throws Exception {
        LecturesActivity a = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        for (int k = 0; k < 8; k++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        if (scrollY > 0) {
            a.scroll.scrollTo(0, scrollY);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            root.draw(new Canvas(Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)));
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, name));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|" + name + "|rows=" + a.body.getChildCount()
                + "|bodyH=" + a.body.getHeight() + "|scrollH=" + a.scroll.getHeight());
        a.finish();
    }

    @Test
    public void top() throws Exception {
        shot("lectures-top.png", 0);
    }

    @Test
    public void bottom() throws Exception {
        shot("lectures-bottom.png", 100000);
    }
}
