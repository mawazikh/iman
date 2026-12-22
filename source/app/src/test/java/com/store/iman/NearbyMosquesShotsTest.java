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

/** لقطتان لشاشة «المساجد القريبة»: القايمة العادية وحالة التغطية القليلة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NearbyMosquesShotsTest {

    private static final String DIR = "/tmp/nearby/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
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

    private Activity open(double lat, double lon) {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = new Intent(c, NearbyMosquesActivity.class);
        i.putExtra(NearbyMosquesActivity.EXTRA_LAT, lat);
        i.putExtra(NearbyMosquesActivity.EXTRA_LON, lon);
        Activity a = Robolectric.buildActivity(NearbyMosquesActivity.class, i).setup().get();
        idle();
        return a;
    }

    @Test
    public void list() throws Exception {
        Activity a = open(30.0380, 31.2100);
        shot(a, "nearby-list.png");
        a.finish();
    }

    @Test
    public void empty() throws Exception {
        Activity a = open(30.6000, 30.1000);
        for (int k = 0; k < 30; k++) {
            Thread.sleep(300);
            idle();
        }
        shot(a, "nearby-empty.png");
        a.finish();
    }

    @Test
    public void unnamed() throws Exception {
        Activity a = open(30.03390, 31.18820);
        shot(a, "nearby-unnamed.png");
        a.finish();
    }
}
