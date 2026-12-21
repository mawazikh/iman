package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** تتبّع كارت الذكر من مسار شاشة البلاطات الحقيقي. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WakeCardProbeTest {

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

    private static void walk(View v, int depth) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence c = t.getText();
            System.out.println("WAKEPROBE d=" + depth + " " + v.getClass().getSimpleName()
                    + " len=" + (c == null ? -1 : c.length())
                    + " h=" + t.getMeasuredHeight() + " w=" + t.getMeasuredWidth()
                    + " vis=" + t.getVisibility()
                    + " head=" + (c == null ? "" : c.subSequence(0, Math.min(16, c.length()))));
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1);
        }
    }

    private static void lay(View root) {
        for (int pass = 0; pass < 3; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle(60);
        }
    }

    @Test
    public void walkWakeCard() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarActivity main = org.robolectric.Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        View tile = byDesc(main.getWindow().getDecorView(), "الاستيقاظ");
        if (tile == null) {
            List<View> all = new ArrayList<>();
            collect(main.getWindow().getDecorView(), all);
            for (View v : all) {
                CharSequence d = v.getContentDescription();
                if (d != null) System.out.println("WAKEPROBE desc=" + d);
            }
            throw new AssertionError("tile not found");
        }
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = org.robolectric.Robolectric.buildActivity(
                AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        View root = sec.getWindow().getDecorView();
        lay(root);
        System.out.println("WAKEPROBE ---- item 1");
        walk(root, 0);
        for (int k = 2; k <= 4; k++) {
            View next = byText(root, "\u203A");
            if (next == null) { System.out.println("WAKEPROBE no next arrow at " + k); break; }
            next.performClick();
            idle(300);
            lay(root);
            System.out.println("WAKEPROBE ---- item " + k);
            walk(root, 0);
        }
    }
}
