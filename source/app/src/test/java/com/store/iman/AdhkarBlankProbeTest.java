package com.store.iman;

import android.content.Context;
import android.os.Looper;
import android.view.View;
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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarBlankProbeTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Test
    public void probeLongDhikr() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        Hisn.Chapter ch = null;
        for (Hisn.Chapter c : Hisn.chapters()) {
            if (c.number == 1) ch = c;
        }
        if (ch == null) { System.out.println("PROBE: chapter 1 not found"); return; }
        System.out.println("PROBE: chapter=" + ch.number + " items=" + ch.adhkar.size());
        for (int i = 0; i < ch.adhkar.size(); i++) {
            Hisn.Dhikr d = ch.adhkar.get(i);
            String t = d.text == null ? "NULL" : d.text;
            TextView tv = Ui.text(ctx, Text.ar(t), 16f, 0xFFFFFFFF, false);
            tv.setLineSpacing(15, 1.22f);
            tv.setPadding(90, 42, 90, 60);
            tv.measure(View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            android.text.Layout lay = tv.getLayout();
            System.out.println("PROBE item " + (i + 1) + " len=" + t.length()
                    + " arLen=" + Text.ar(t).length()
                    + " measuredH=" + tv.getMeasuredHeight()
                    + " lines=" + (lay == null ? -1 : lay.getLineCount())
                    + " head=" + (t.length() > 30 ? t.substring(0, 30) : t));
        }
    }

    @Test
    public void probeScrollViewRender() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        Hisn.Chapter ch = null;
        for (Hisn.Chapter c : Hisn.chapters()) if (c.number == 1) ch = c;
        String txt = Text.ar(ch.adhkar.get(3).text);
        android.widget.ScrollView sv = new android.widget.ScrollView(ctx);
        sv.setFillViewport(true);
        TextView tv = Ui.text(ctx, txt, 16f, 0xFF000000, false);
        tv.setPadding(30, 14, 30, 20);
        sv.addView(tv, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.measure(View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY));
        sv.layout(0, 0, 700, 900);
        idle(50);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(700, 900,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        cv.drawColor(0xFFFFFFFF);
        sv.draw(cv);
        int dark = 0;
        for (int y = 0; y < 900; y += 3) {
            for (int x = 0; x < 700; x += 3) {
                int c = bmp.getPixel(x, y);
                if (((c >> 16) & 0xff) < 100) dark++;
            }
        }
        System.out.println("PROBE scroll: childH=" + tv.getMeasuredHeight()
                + " svH=" + sv.getHeight() + " darkSamples=" + dark
                + " scrollY=" + sv.getScrollY());
    }

    private static void walk(View v, int depth) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence c = t.getText();
            System.out.println("CARDPROBE depth=" + depth + " " + v.getClass().getSimpleName()
                    + " len=" + (c == null ? -1 : c.length())
                    + " h=" + t.getMeasuredHeight() + " w=" + t.getMeasuredWidth()
                    + " vis=" + t.getVisibility()
                    + " head=" + (c == null ? "" : c.subSequence(0, Math.min(18, c.length()))));
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1);
        }
    }

    @Test
    public void probeWakeCard() {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);
        android.content.Intent in = new android.content.Intent(ctx, AdhkarSectionActivity.class);
        in.putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_WAKE);
        AdhkarSectionActivity sec = org.robolectric.Robolectric.buildActivity(AdhkarSectionActivity.class, in).setup().get();
        idle(500);
        View root = sec.getWindow().getDecorView();
        for (int pass = 0; pass < 3; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle(60);
        }
        walk(root, 0);
    }
}
