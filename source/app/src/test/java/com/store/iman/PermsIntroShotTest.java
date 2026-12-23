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

/** رندر شاشة الصلاحيات في الحالتين: الثلاثة ناقصين، والثلاثة مفعّلين. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PermsIntroShotTest {

    private static final String DIR = "/tmp/perms-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void shot(String name, boolean forceAll) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PermsIntroActivity.class)
                .putExtra(PermsIntroActivity.EXTRA_FORCE, forceAll);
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
    public void captureMissing() throws Exception {
        // كل الصلاحيات ناقصة: إذن الإشعارات غير ممنوح، والمنبهات الدقيقة والبطارية غير مفعّلة.
        android.content.Context c = RuntimeEnvironment.getApplication();
        System.out.println("STATE missing notif=" + PermsFlow.hasNotif(c)
                + " exact=" + PermsFlow.hasExact(c) + " battery=" + PermsFlow.hasBattery(c));
        shot("perm-missing", false);
    }

    @Test
    public void captureGranted() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) c)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        System.out.println("STATE granted notif=" + PermsFlow.hasNotif(c)
                + " exact=" + PermsFlow.hasExact(c) + " battery=" + PermsFlow.hasBattery(c));
        shot("perm-granted", true);
    }
}
