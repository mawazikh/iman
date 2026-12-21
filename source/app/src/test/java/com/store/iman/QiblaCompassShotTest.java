package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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

/** بوصلة القبلة: الكعبة في النص، وتنوّر لما الاتجاه يبقى مضبوط. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QiblaCompassShotTest {

    private static final String DIR = "/tmp/qibla/";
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

    private static boolean hasText(View root, String want) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(want)) return true;
            }
        }
        return false;
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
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
    public void wrongAndAlignedStates() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        QiblaActivity a = Robolectric.buildActivity(QiblaActivity.class,
                new Intent(c, QiblaActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        QiblaCompassView compass = a.compassForTest();
        float bearing = compass.getQiblaBearing();

        // حالة غلط: الجهاز ماشي في اتجاه تاني خالص
        compass.setAzimuth(bearing + 40f);
        idle(150);
        assertFalse("مش مضبوط", compass.isAligned());
        assertTrue("السطر بيقول يلفّ",
                hasText(root, "لفّ الجهاز لحد ما البوصلة تنوّر"));
        save(root, "1-qibla-wrong.png");

        // حالة مضبوط: الجهاز على القبلة
        compass.setAzimuth(bearing);
        idle(150);
        assertTrue("مضبوط", compass.isAligned());
        assertTrue("السطر بيقول مضبوط", hasText(root, "أنت في اتجاه القبلة"));
        save(root, "2-qibla-aligned.png");
    }
}
