package com.store.iman;

import android.content.Context;
import android.content.Intent;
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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ArrowsNavTest {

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
        for (View v : all) {
            CharSequence c = v.getContentDescription();
            if (c != null && c.toString().equals(d)) return v;
        }
        return null;
    }

    private static void passes(View root) {
        for (int p = 0; p < 3; p++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle(50);
        }
    }

    private static String arrows(View root) {
        View n = byDesc(root, "التالي"), p = byDesc(root, "السابق");
        return "next(click=" + (n != null && n.hasOnClickListeners())
                + ",glyph=" + ((TextView) n).getText() + ")"
                + " prev(click=" + (p != null && p.hasOnClickListeners())
                + ",glyph=" + ((TextView) p).getText() + ")";
    }

    @Test
    public void nav() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        View tile = byDesc(main.getWindow().getDecorView(), "الاستيقاظ");
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = Robolectric.buildActivity(
                AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        View root = sec.getWindow().getDecorView();
        passes(root);
        System.out.println("NAV at start: " + arrows(root));
        for (int k = 0; k < 3; k++) {
            View n = byDesc(root, "التالي");
            if (n == null || !n.hasOnClickListeners()) break;
            n.performClick();
            idle(250);
            passes(root);
            System.out.println("NAV after next " + (k + 1) + ": " + arrows(root));
        }
        View p = byDesc(root, "السابق");
        System.out.println("NAV at last: " + arrows(root));
        if (p != null && p.hasOnClickListeners()) {
            p.performClick();
            idle(250);
            passes(root);
            System.out.println("NAV after prev: " + arrows(root));
        } else {
            System.out.println("NAV prev NOT clickable at last item");
        }
    }
}
