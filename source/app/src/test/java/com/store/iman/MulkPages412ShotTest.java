package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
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

/** صفحات الملك التلاتة (٥٦٢/٥٦٣/٥٦٤) على ٣٦٠dp — للتحقق من البادج على كل صفحة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MulkPages412ShotTest {

    private static final String DIR = "/tmp/mulk-412/";
    private static final int W = 1236, H = 2745;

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

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static View byText(View root, String s) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        View last = null;
        for (View v : all) {
            if (v instanceof TextView && s.contentEquals(((TextView) v).getText())) last = v;
        }
        return last;
    }

    private static void save(View root, String name) throws Exception {
        for (int pass = 0; pass < 4; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(40);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    @Test
    public void threeMulkPages() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        View tile = byDesc(main.getWindow().getDecorView(), "سورة الملك");
        if (tile == null) throw new AssertionError("مربع سورة الملك مش موجود");
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(400);

        save(sec.getWindow().getDecorView(), "mulk-p1.png");
        for (int p = 2; p <= 3; p++) {
            View next = byText(sec.getWindow().getDecorView(), "\u203A");
            if (next == null) throw new AssertionError("سهم التالي مش موجود في الصفحة " + p);
            next.performClick();
            idle(300);
            save(sec.getWindow().getDecorView(), "mulk-p" + p + ".png");
        }
    }
}
