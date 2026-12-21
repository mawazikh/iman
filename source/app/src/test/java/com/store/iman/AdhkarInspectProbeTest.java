package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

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

/** فحص شاشة الأذكار: بكام كارت بترسم، وفيها إيه — بلقطات. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarInspectProbeTest {

    private static final String DIR = "/tmp/adhkar-inspect/";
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

    private static void loadHisn() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
    }

    private static AdhkarSectionActivity open(int tab) {
        Intent in = new Intent(RuntimeEnvironment.getApplication(), AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(600);
        return a;
    }

    private static void shot(View root, int y, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof ScrollView) { ((ScrollView) v).scrollTo(0, y); break; }
        idle(150);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static void report(View root, String tag) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        int cards = 0, counters = 0;
        String firstText = null;
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t == null) continue;
                String s = t.toString().trim();
                if (s.matches(".*[٠-٩]\\s*/\\s*[٠-٩].*")) counters++;
                if (s.length() > 60) { cards++; if (firstText == null) firstText = s.substring(0, 40); }
            }
        }
        System.out.println("INSPECT " + tag + " textViews=" + all.size() + " longTexts=" + cards
                + " counters=" + counters + " first=" + firstText);
    }

    @Test
    public void morningAndPrayer() throws Exception {
        loadHisn();
        for (int tab : new int[]{AdhkarSections.TAB_MORNING, AdhkarSections.TAB_PRAYER}) {
            AdhkarSectionActivity a = open(tab);
            View root = a.getWindow().getDecorView();
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(200);
            report(root, "tab" + tab + "-top");
            shot(root, 0, "tab" + tab + "-top.png");
            shot(root, 4000, "tab" + tab + "-mid.png");
            shot(root, 400000, "tab" + tab + "-bottom.png");
        }
    }
}
