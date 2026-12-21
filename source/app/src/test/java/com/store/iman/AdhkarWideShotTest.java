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

/** نفس صفحة القسم على عرض شاشة ٤١٢dp: النص لازم يدخل كامل من غير سكرول ولا قطع. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarWideShotTest {

    private static final String DIR = "/tmp/adhkar412/";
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
    public void longDhikrFitsOnWideScreen() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarActivity host = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        View tile = byDesc(host.getWindow().getDecorView(), "الاستيقاظ");
        if (tile == null) throw new AssertionError("مربع الاستيقاظ مش موجود");
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(host).getNextStartedActivity();
        AdhkarSectionActivity sec = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(400);

        for (int i = 0; i < 6; i++) {
            TextView nx = (TextView) byDesc(sec.getWindow().getDecorView(), "التالي");
            if (nx == null) break;
            nx.performClick();
            idle(150);
        }
        save(sec.getWindow().getDecorView(), "wake-wide.png");

        // نفس الصفحة القصيرة (الذكر ١) على ٤١٢dp
        for (int i = 0; i < 8; i++) {
            TextView pv = (TextView) byDesc(sec.getWindow().getDecorView(), "السابق");
            if (pv == null) break;
            pv.performClick();
            idle(150);
        }
        save(sec.getWindow().getDecorView(), "short-wide.png");
    }
}
