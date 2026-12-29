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

    /** لقطة طويلة: كل بنود الشاشة في صورة واحدة (مش أول شاشة بس). */
    private void shotTall(String name, boolean forceAll) throws Exception {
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
        android.widget.ScrollView sv = null;
        java.util.List<View> all = new java.util.ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof android.widget.ScrollView) sv = (android.widget.ScrollView) v;
        if (sv == null) { shot(name, forceAll); return; }
        View content = sv.getChildAt(0);
        content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int ch = content.getMeasuredHeight();
        content.layout(0, 0, w, ch);
        idle();
        int topH = Math.max(0, root.getHeight() - sv.getHeight());
        Bitmap bmp = Bitmap.createBitmap(w, ch + topH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Ui.BG);
        canvas.save();
        canvas.clipRect(0, 0, w, topH);
        root.draw(canvas);
        canvas.restore();
        canvas.translate(0, topH);
        content.draw(canvas);
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, name + ".png");
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT_TALL " + f.getAbsolutePath() + " " + f.length() + " h=" + ch);
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void captureAllRowsTall() throws Exception {
        shotTall("perm-screen-all", false);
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
