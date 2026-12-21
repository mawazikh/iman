package com.store.iman;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** لقطات من الشاشات الحقيقية: قسم الصلاة الجديد وشاشة الأذان. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SalahScreenShotTest {

    private static final String DIR = "/downloads/screens/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void shot(android.app.Activity a, String name, int scrollY) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof ScrollView) { ((ScrollView) v).scrollTo(0, scrollY); break; }
        }
        idle(200);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + name);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void prayerSectionScreen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(c);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        // تلات حالات بساعة ثابتة: عادي (قبل المغرب)، إقامة (الظهر + ٥ د)، وحد (قبل الفجر)
        long[][] states = {
                {2026, 11, 21, 15, 40, 0},
                {2026, 11, 21, 11, 58, 0},
                {2026, 11, 21, 4, 30, 0},
        };
        String[] names = {"salah-state-normal.png", "salah-state-iqama.png", "salah-state-edge.png"};
        for (int i = 0; i < states.length; i++) {
            java.util.Calendar c2 = java.util.Calendar.getInstance();
            c2.set((int) states[i][0], (int) states[i][1], (int) states[i][2],
                    (int) states[i][3], (int) states[i][4], (int) states[i][5]);
            c2.set(java.util.Calendar.MILLISECOND, 0);
            SalahActivity.testNow = c2.getTimeInMillis();
            SalahActivity a = Robolectric.buildActivity(SalahActivity.class).setup().get();
            idle(600);
            shot(a, names[i], 0);
            a.finish();
        }
        SalahActivity.testNow = null;
    }

    @Test
    public void adhanScreen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(c);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        idle(800);
        shot(a, "adhan-screen.png", 0);
        shot(a, "adhan-screen-scrolled.png", 1400);
    }
}
