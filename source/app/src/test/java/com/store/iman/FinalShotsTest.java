package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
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

/** لقطات التغييرات: صفحات المصحف ١ و٢، الملك ١ وبعد السحب ٢، الكرسي، وشريط المصحف شغّال. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FinalShotsTest {

    private static final String DIR = "/tmp/final/";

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

    @Test
    public void mushafPages() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        for (int p : new int[]{1, 2}) {
            Intent i = new Intent(c, MushafActivity.class);
            i.putExtra(MushafActivity.EXTRA_PAGE, p);
            Activity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
            idle();
            Thread.sleep(300);
            idle();
            shot(a, "mushaf-page" + p + ".png");
            a.finish();
        }
    }

    private static void swipe(Activity a, int dx, int dy) {
        int x = 540, y = 900;
        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent move = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_MOVE, x + dx, y + dy, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 90, MotionEvent.ACTION_UP, x + dx, y + dy, 0);
        a.dispatchTouchEvent(down);
        a.dispatchTouchEvent(move);
        a.dispatchTouchEvent(up);
        down.recycle(); move.recycle(); up.recycle();
    }

    @Test
    @org.junit.Ignore
    public void mulkSwipeAndKursi() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = new Intent(c, AdhkarSectionActivity.class);
        i.putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_MULK);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i).setup().get();
        idle();
        Thread.sleep(200);
        idle();
        shot(a, "mulk-1.png");
        swipe(a, 320, 0);   // سحب لليمين = الصفحة اللي بعدها
        idle();
        idle();
        shot(a, "mulk-2-after-swipe.png");
        java.lang.reflect.Field mf = AdhkarSectionActivity.class.getDeclaredField("mulkIndex");
        mf.setAccessible(true);
        System.out.println("MULK_INDEX=" + mf.get(a));
        a.finish();

        Intent k = new Intent(c, AdhkarSectionActivity.class);
        k.putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_KURSI);
        Activity b = Robolectric.buildActivity(AdhkarSectionActivity.class, k).setup().get();
        idle();
        Thread.sleep(200);
        idle();
        shot(b, "kursi.png");
        b.finish();
    }
}
