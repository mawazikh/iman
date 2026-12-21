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

/** كل زر في شريط المشغل: مكانه في الشريط + شكل أيقونته، صورة لكل زر. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlayerButtonsShotTest {

    private static final String DIR = "/tmp/playerbuttons/";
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

    @Test
    public void eachButtonIconAndPosition() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class,
                new Intent(c, QuranPlayerActivity.class)).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        new File(DIR).mkdirs();
        FileOutputStream full = new FileOutputStream(new File(DIR, "bar.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, full);
        full.close();

        List<View> all = new ArrayList<>();
        collect(root, all);
        List<View> buttons = new ArrayList<>();
        for (View v : all) {
            if (v.getContentDescription() != null && v.getWidth() > 0 && v.getHeight() > 0) {
                buttons.add(v);
            }
        }
        int n = 0;
        for (View b : buttons) {
            int[] xy = new int[2];
            b.getLocationInWindow(xy);
            String desc = b.getContentDescription().toString();
            System.out.println("BTN " + (++n) + " x=" + xy[0] + " y=" + xy[1]
                    + " w=" + b.getWidth() + " desc=" + desc);
            int pad = 6;
            int l = Math.max(0, xy[0] - pad), t = Math.max(0, xy[1] - pad);
            int r = Math.min(W, xy[0] + b.getWidth() + pad), bo = Math.min(H, xy[1] + b.getHeight() + pad);
            Bitmap crop = Bitmap.createBitmap(bmp, l, t, r - l, bo - t);
            Bitmap big = Bitmap.createScaledBitmap(crop, (r - l) * 2, (bo - t) * 2, true);
            FileOutputStream out = new FileOutputStream(new File(DIR, "btn" + n + ".png"));
            big.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
        }
        System.out.println("BTN-COUNT " + n);
    }
}
