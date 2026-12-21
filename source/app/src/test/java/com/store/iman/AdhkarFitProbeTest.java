package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarFitProbeTest {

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

    private static int lines(String t, float sp, int wPx) {
        TextPaint tp = new TextPaint();
        tp.setAntiAlias(true);
        tp.setTextSize(sp * 3f);
        StaticLayout sl = new StaticLayout(t, tp, wPx, Layout.Alignment.ALIGN_CENTER, 1.22f, 5f, false);
        return sl.getLineCount();
    }

    @Test
    public void fitProbe() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        int[][] sections = {{27}, {28}, {23, 25, 43}, {1}, {29}};
        String[] names = {"morning", "evening", "prayer", "wake", "sleep"};
        int wPx = 640;
        int availH = 470;

        int total = 0, over16 = 0, over12 = 0, cantFit10 = 0, worstLen = 0;
        for (int s = 0; s < sections.length; s++) {
            int over = 0, over12s = 0, cant = 0, count = 0;
            for (int cn : sections[s]) {
                Hisn.Chapter ch = null;
                for (Hisn.Chapter c : Hisn.chapters()) if (c.number == cn) ch = c;
                if (ch == null) continue;
                for (Hisn.Dhikr d : ch.adhkar) {
                    String t = Text.ar(d.text == null ? "" : d.text);
                    if (t.trim().isEmpty()) continue;
                    count++;
                    total++;
                    if (lines(t, 16f, wPx) * 42 > availH) over++;
                    if (lines(t, 12f, wPx) * 32 > availH) over12s++;
                    float fit = 0;
                    for (float sp = 16f; sp >= 10f; sp -= 0.5f) {
                        if (lines(t, sp, wPx) * (sp * 2.6f) <= availH) { fit = sp; break; }
                    }
                    if (fit == 0) cant++;
                    if (t.length() > worstLen) worstLen = t.length();
                }
            }
            System.out.println("FITPROBE " + names[s] + " items=" + count
                    + " over16=" + over + " over12=" + over12s + " cantFit10=" + cant);
            over16 += over; over12 += over12s; cantFit10 += cant;
        }
        System.out.println("FITPROBE TOTAL items=" + total + " over16=" + over16
                + " over12=" + over12 + " cantFit10=" + cantFit10 + " longest=" + worstLen);

        AdhkarActivity main = org.robolectric.Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(300);
        View tile = byDesc(main.getWindow().getDecorView(), "الاستيقاظ");
        if (tile == null) { System.out.println("FITPROBE no tile"); return; }
        tile.performClick();
        idle(200);
        Intent in = Shadows.shadowOf(main).getNextStartedActivity();
        AdhkarSectionActivity sec = org.robolectric.Robolectric.buildActivity(
                AdhkarSectionActivity.class, in).setup().get();
        idle(400);
        View root = sec.getWindow().getDecorView();
        for (int pass = 0; pass < 3; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle(60);
        }
        for (int k = 2; k <= 4; k++) {
            List<View> all = new ArrayList<>();
            collect(root, all);
            View next = null;
            for (View v : all) {
                if (v instanceof android.widget.TextView
                        && "\u203A".contentEquals(((android.widget.TextView) v).getText())) next = v;
            }
            if (next == null) { System.out.println("FITPROBE no next at " + k); break; }
            next.performClick();
            idle(300);
            for (int pass = 0; pass < 3; pass++) {
                root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, 1080, 1920);
                idle(60);
            }
        }
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof ScrollView) {
                ScrollView sv = (ScrollView) v;
                int childH = sv.getChildCount() > 0 ? sv.getChildAt(0).getHeight() : -1;
                int before = sv.getScrollY();
                sv.fullScroll(View.FOCUS_DOWN);
                idle(120);
                int after = sv.getScrollY();
                int maxScroll = Math.max(0, childH - sv.getHeight());
                System.out.println("FITPROBE scroll boxH=" + sv.getHeight() + " childH=" + childH
                        + " maxScroll=" + maxScroll + " before=" + before + " after=" + after
                        + " reachedEnd=" + (after >= maxScroll - 2));
            }
        }
    }
}
