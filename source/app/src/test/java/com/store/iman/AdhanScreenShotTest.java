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

/** لقطات شاشة الأذان الحقيقية: أول الشاشة، وآخرها بكارتَي الشروق والسحور. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhanScreenShotTest {

    private static final String DIR = "/downloads/screens/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static ScrollView scrollOf(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof ScrollView) return (ScrollView) v;
        return null;
    }

    private static void shot(android.app.Activity a, String name, int scrollY, int height) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, height);
        idle(300);
        ScrollView sv = scrollOf(root);
        if (sv != null) {
            sv.scrollTo(0, scrollY);
            idle(200);
        }
        Bitmap bmp = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(name.startsWith("/") ? name : DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + name);
    }

    @Test
    public void adhanScreenTopAndBottom() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(c);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        idle(800);

        // اللقطة الكاملة بنفس مقاس التصميم المعتمد عشان المقارنة تبقى ١:١
        shot(a, "/tmp/adhan-tall.png", 0, 2520);

        View root = a.getWindow().getDecorView();
        ScrollView sv = scrollOf(root);
        int content = sv != null && sv.getChildCount() > 0 ? sv.getChildAt(0).getHeight() : H;
        int bottom = Math.max(0, content - H);
        System.out.println("CONTENT " + content + " BOTTOM " + bottom);

        shot(a, "adhan-top.png", 0, H);
        shot(a, "adhan-bottom.png", bottom, H);
        a.finish();
    }
}
