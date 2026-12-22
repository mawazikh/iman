package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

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

/** قياس الفراغ الفوق والتحت في شاشة المصحف: نسبة اللي الصفحة واخداه من المساحة المتاحة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafFillTest {

    @org.junit.Before
    public void noPrefetch() {
        MushafActivity.testNoPrefetch = true;
    }


    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void dump(String tag, View v, int depth) {
        if (v == null || depth > 3) return;
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        String cd = v.getContentDescription() == null ? "" : v.getContentDescription().toString();
        System.out.println("FILL " + tag + " " + v.getClass().getSimpleName() + " top=" + loc[1]
                + " h=" + v.getHeight() + " vis=" + v.getVisibility() + " cd=" + cd);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dump(tag, g.getChildAt(i), depth + 1);
        }
    }


    private static void collectAll(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectAll(g.getChildAt(i), out);
        }
    }

    /** أبعاد المساحة المتاحة والصفحة، عشان نحسب نسبة الفراغ بالأرقام. */
    private static void writeGeom(MushafActivity a, String tag) throws Exception {
        java.util.List<View> all = new java.util.ArrayList<View>();
        collectAll(a.getWindow().getDecorView(), all);
        int[] loc = new int[2];
        StringBuilder sb = new StringBuilder();
        for (View v : all) {
            v.getLocationInWindow(loc);
            sb.append(v.getClass().getSimpleName()).append(" top=").append(loc[1])
              .append(" h=").append(v.getHeight()).append(" w=").append(v.getWidth())
              .append(" scaleY=").append(v.getScaleY())
              .append(" transY=").append(v.getTranslationY())
              .append(" vis=").append(v.getVisibility()).append("\n");
        }
        File f = new File("/tmp/mushaf-fill/geom-" + tag + ".txt");
        f.getParentFile().mkdirs();
        java.io.FileOutputStream o = new java.io.FileOutputStream(f);
        o.write(sb.toString().getBytes("UTF-8"));
        o.close();
    }

    @Test
    public void measureFill() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
        }
        android.content.Intent it = new android.content.Intent(ctx, MushafActivity.class);
        it.putExtra(MushafActivity.EXTRA_PAGE, 142);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, it).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        idle(300);
        dump("normal", root, 0);
        writeGeom(a, "normal");
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File("/tmp/mushaf-fill/normal.png");
        f.getParentFile().mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue(f.length() > 20000);

        a.toggleChrome();
        idle(600);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920);
        idle(300);
        dump("full", root, 0);
        writeGeom(a, "full");
        Bitmap b2 = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b2));
        File f2 = new File("/tmp/mushaf-fill/full.png");
        FileOutputStream o2 = new FileOutputStream(f2);
        b2.compress(Bitmap.CompressFormat.PNG, 100, o2);
        o2.close();
        assertTrue(f2.length() > 20000);
    }
}
