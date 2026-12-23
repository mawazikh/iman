package com.store.iman;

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
import java.lang.reflect.Field;

/**
 * معاينة الإطار الجديد لصفحتي الفاتحة والبقرة عبر مسار رسم الصفحة نفسه في التطبيق.
 * الصفحة اللي بتترسم هي اللي في assets/mushaf_test (نسخة المعاينة)، مش الـWebP المنشور.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafFullShotTest {

    private static final String DIR = System.getProperty("shot.dir", "/tmp/frame-shots/");
    private static final int W = 1080, H = 1920;

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void capture(int page, String name) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView pv = (MushafActivity.PageView) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            if (pv != null && pv.getPage() != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle();
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, name));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|" + name + "|page=" + page + "|loaded=" + (pv != null && pv.getPage() != null));
        a.finish();
    }

    @Test
    public void fullscreenPage1() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 1);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        java.lang.reflect.Method m = MushafActivity.class.getDeclaredMethod("toggleChrome");
        m.setAccessible(true);
        m.invoke(a);
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView pv = (MushafActivity.PageView) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            if (pv != null && pv.getPage() != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle();
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File out = new File(DIR + "frame-p1-full.png");
        File d = out.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(out);
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|frame-p1-full.png|page=1|fullscreen");
    }
}
