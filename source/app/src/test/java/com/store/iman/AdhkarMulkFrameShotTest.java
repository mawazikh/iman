package com.store.iman;

import android.content.Context;
import android.content.Intent;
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
import java.util.ArrayList;
import java.util.List;

/** لقطات صفحات سورة الملك التلاتة بعد ما الإطار بقى كامل زي صفحة الكرسي. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarMulkFrameShotTest {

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

    private static View byDesc(View root, String d) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (d.equals(v.getContentDescription())) return v;
        return null;
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(150);
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(80);
        Bitmap shot = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(shot));
        File f = new File("/tmp/mulk/" + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        shot.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
    }

    @Test
    public void threeMulkPagesWithCompleteFrame() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_MULK);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i)
                .setup().get();
        idle(900);
        View root = a.getWindow().getDecorView();
        for (int p = 1; p <= 3; p++) {
            save(root, "mulk-p" + p + ".png");
            if (p < 3) {
                View nx = byDesc(root, "التالي");
                if (nx != null) {
                    nx.performClick();
                    idle(300);
                }
            }
        }
    }
}
