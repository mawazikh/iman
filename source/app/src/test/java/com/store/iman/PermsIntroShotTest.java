package com.store.iman;

import android.app.Activity;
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

/** لقطات الشاشات التوضيحية التلاتة قبل كل صلاحية — من جوه التطبيق نفسه. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PermsIntroShotTest {

    private static final String DIR = "/tmp/perms-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void shot(String step, String name) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PermsIntroActivity.class)
                .putExtra(PermsIntroActivity.EXTRA_STEP, step);
        Activity a = Robolectric.buildActivity(PermsIntroActivity.class, i).setup().get();
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        for (int n = 0; n < 4; n++) {
            idle();
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, name + ".png");
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + f.getAbsolutePath() + " " + f.length());
    }

    @Test
    public void captureAllThree() throws Exception {
        shot(PermsFlow.STEP_NOTIF, "perm-1-notifications");
        shot(PermsFlow.STEP_EXACT, "perm-2-exact-alarms");
        shot(PermsFlow.STEP_BATTERY, "perm-3-battery");
    }
}
