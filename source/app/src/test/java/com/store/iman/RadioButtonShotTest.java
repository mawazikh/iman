package com.store.iman;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;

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

/** زر إذاعة القرآن في الرئيسية: واقف وشغّال، مقصوص ٤×، مع لقطة الشاشة كاملة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RadioButtonShotTest {

    private static void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle();
        }
        Bitmap full = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(full));
        new File("/tmp/radio/").mkdirs();
        FileOutputStream os = new FileOutputStream(new File("/tmp/radio/" + name + "-screen.png"));
        full.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();

        Field f = MainActivity.class.getDeclaredField("radioBarBox");
        f.setAccessible(true);
        LinearLayout bar = (LinearLayout) f.get(a);
        View btn = bar.getChildAt(bar.getChildCount() - 1);
        int[] xy = new int[2];
        btn.getLocationInWindow(xy);
        int pad = 8;
        int l = Math.max(0, xy[0] - pad), t = Math.max(0, xy[1] - pad);
        int r = Math.min(1080, xy[0] + btn.getWidth() + pad), b = Math.min(1920, xy[1] + btn.getHeight() + pad);
        Bitmap crop = Bitmap.createBitmap(full, l, t, r - l, b - t);
        Bitmap big = Bitmap.createScaledBitmap(crop, (r - l) * 4, (b - t) * 4, true);
        FileOutputStream o2 = new FileOutputStream(new File("/tmp/radio/" + name + "-btn.png"));
        big.compress(Bitmap.CompressFormat.PNG, 100, o2);
        o2.close();
        System.out.println("RADIO|" + name + "|btn " + btn.getWidth() + "x" + btn.getHeight());
    }

    private static Activity open() {
        Activity a = Robolectric.buildActivity(MainActivity.class,
                new Intent(RuntimeEnvironment.getApplication(), MainActivity.class)).setup().get();
        idle();
        return a;
    }

    @Test
    public void idleState() throws Exception {
        Radio.setDemo(Radio.IDLE);
        shot(open(), "idle");
    }

    @Test
    public void playingState() throws Exception {
        Radio.setDemo(Radio.PLAYING);
        shot(open(), "playing");
        Radio.setDemo(-1);
    }
}
