package com.store.iman;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.content.Intent;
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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** قياس ارتفاع الصف والدايرة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarRingProbeTest {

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

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static void probe(View root, String tag) {
        for (int pass = 0; pass < 3; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(80);
        }
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            String n = v.getClass().getSimpleName();
            if (v instanceof ScrollView) {
                System.out.println("PROBE " + tag + " scroll h=" + v.getHeight() + " top=" + v.getTop() + " bottom=" + v.getBottom());
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    View c = g.getChildAt(i);
                    System.out.println("PROBE " + tag + "  content " + c.getClass().getSimpleName() + " h=" + c.getHeight());
                    if (c instanceof ViewGroup) {
                        ViewGroup gg = (ViewGroup) c;
                        for (int j = 0; j < gg.getChildCount(); j++) {
                            View k = gg.getChildAt(j);
                            System.out.println("PROBE " + tag + "    child " + k.getClass().getSimpleName()
                                    + " h=" + k.getHeight() + " top=" + k.getTop() + " bottom=" + k.getBottom());
                        }
                    }
                }
            }
            if (n.contains("CounterView")) {
                View par = (View) v.getParent();
                System.out.println("PROBE " + tag + " ring h=" + v.getHeight() + " top=" + v.getTop()
                        + " bottom=" + v.getBottom() + " parentH=" + par.getHeight()
                        + " parentTop=" + par.getTop() + " parentBottom=" + par.getBottom());
            }
        }
    }

    private static AdhkarSectionActivity open() {
        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(350);
        View tile = byDesc(main.getWindow().getDecorView(), "الصباح");
        assertNotNull(tile);
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(600);
        View root = sec.getWindow().getDecorView();
        for (int i = 0; i < 5; i++) {
            View nx = byDesc(root, "التالي");
            assertNotNull(nx);
            nx.performClick();
            idle(220);
        }
        return sec;
    }

    @Test
    public void probeHeights() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarSectionActivity.PREVIEW_KEY = "27:4";
        AdhkarSectionActivity.PREVIEW_BODY = "من قال ذلك دبر كل صلاة غفرت خطاياه وإن كانت مثل زبد البحر";
        AdhkarSectionActivity.PREVIEW_SRC = "صحيح مسلم (٢٧٢٣)";
        AdhkarSectionActivity.PREVIEW_REF_LINE = false;
        probe(open().getWindow().getDecorView(), "BOX");

        AdhkarSectionActivity.PREVIEW_BODY = "";
        AdhkarSectionActivity.PREVIEW_REF_LINE = true;
        probe(open().getWindow().getDecorView(), "NOBOX");
    }
}
