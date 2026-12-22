package com.store.iman;

import android.app.Activity;
import android.content.Context;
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

/** لقطة شاشة خريطة المسجد: الدبوس وموقع المستخدم والمسافة وزرار الاتجاهات. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MosqueMapShotsTest {

    private static final String DIR = "/tmp/map/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        new File(DIR).mkdirs();
        File out = new File(DIR, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
    }

    @Test
    public void map() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = new Intent(c, MosqueMapActivity.class);
        i.putExtra(MosqueMapActivity.EXTRA_NAME, "مسجد الإيمان");
        i.putExtra(MosqueMapActivity.EXTRA_STREET, "");
        i.putExtra(MosqueMapActivity.EXTRA_LAT, 30.03618);
        i.putExtra(MosqueMapActivity.EXTRA_LON, 31.20948);
        i.putExtra(MosqueMapActivity.EXTRA_USER_LAT, 30.0380);
        i.putExtra(MosqueMapActivity.EXTRA_USER_LON, 31.2100);
        Activity a = Robolectric.buildActivity(MosqueMapActivity.class, i).setup().get();
        idle();
        Thread.sleep(1500);
        idle();
        shot(a, "mosque-map.png");
        a.finish();
    }
}
