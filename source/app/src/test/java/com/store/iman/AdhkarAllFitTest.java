package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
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

/** فحص كل أذكار الأقسام: بيدخل ولا بيسكرول، وبأي مقاس خط. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarAllFitTest {

    private static final String DIR = "/tmp/allfit/";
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
        for (View v : all) {
            CharSequence c = v.getContentDescription();
            if (c != null && c.toString().equals(d)) return v;
        }
        return null;
    }

    private static void passes(View root) {
        for (int p = 0; p < 4; p++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(50);
        }
    }

    private static void save(View root, String name) throws Exception {
        passes(root);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    /** سكرول الكارت الحالي: يرجع {boxH, childH, textSp*10}. */
    private static ScrollView cardSv(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        ScrollView best = null;
        for (View v : all) {
            if (v instanceof ScrollView) {
                ScrollView sv = (ScrollView) v;
                if (sv.getChildCount() > 0 && sv.getChildAt(0) instanceof TextView) best = sv;
            }
        }
        return best;
    }

    private static int[] scrollInfo(View root) {
        ScrollView sv0 = cardSv(root);
        {
            if (sv0 != null) {
                ScrollView sv = sv0;
                View ch = sv.getChildAt(0);
                int sp10 = -1;
                if (ch instanceof TextView) {
                    sp10 = Math.round(((TextView) ch).getTextSize()
                            / root.getResources().getDisplayMetrics().scaledDensity * 10f);
                }
                return new int[]{sv.getHeight(), ch.getHeight(), sp10};
            }
        }
        return null;
    }

    /** عدد أذكار القسم من شريط «الذكر ١ من ٤». */
    private static int itemCount(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence c = ((TextView) v).getText();
                if (c == null) continue;
                String t = c.toString();
                if (!t.contains(" من ")) continue;
                String after = t.substring(t.lastIndexOf(" من ") + 4).trim();
                int n = 0, got = 0;
                for (int i = 0; i < after.length(); i++) {
                    int dgt = Character.digit(after.charAt(i), 10);
                    if (dgt >= 0) { n = n * 10 + dgt; got++; }
                }
                if (got > 0) return n;
            }
        }
        return -1;
    }

    private static int textLen(View root) {
        ScrollView sv = cardSv(root);
        if (sv != null) {
            CharSequence c = ((TextView) sv.getChildAt(0)).getText();
            return c == null ? 0 : c.length();
        }
        return 0;
    }

    @Test
    public void everyCard() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Hisn.load(ctx);
        for (int i = 0; i < 100 && !Hisn.isLoaded(); i++) idle(50);

        AdhkarActivity main = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        idle(400);

        String[] labels = {"الاستيقاظ", "النوم", "الصباح", "المساء", "الصلاة"};
        int grand = 0, scrolls = 0;
        for (String label : labels) {
            View tile = byDesc(main.getWindow().getDecorView(), label);
            if (tile == null) { System.out.println("ALLFIT missing tile " + label); continue; }
            tile.performClick();
            idle(200);
            Intent in = Shadows.shadowOf(main).getNextStartedActivity();
            AdhkarSectionActivity sec = Robolectric.buildActivity(
                    AdhkarSectionActivity.class, in).setup().get();
            idle(400);
            View root = sec.getWindow().getDecorView();
            passes(root);
            int k = 0;
            int count = itemCount(root);
            System.out.println("ALLFIT section " + label + " items=" + count);
            while (k < 60 && (count <= 0 || k < count)) {
                int[] si = scrollInfo(root);
                if (si == null) { System.out.println("ALLFIT nosv " + label); break; }
                int boxH = si[0], childH = si[1], sp10 = si[2];
                boolean over = childH > boxH + 2;
                grand++;
                if (over) scrolls++;
                System.out.println("ALLFIT " + label + " #" + (k + 1)
                        + " len=" + textLen(root) + " sp=" + (sp10 / 10.0)
                        + " boxH=" + boxH + " tvH=" + childH
                        + (over ? " SCROLL" : " fit"));
                if (sp10 <= 125) {
                    save(root, label + "-" + (k + 1) + "-sp" + (sp10 / 10.0) + ".png");
                }
                if (over) {
                    ScrollView sv = cardSv(root);
                    if (sv != null) {
                        sv.fullScroll(View.FOCUS_DOWN);
                        idle(150);
                        int maxScroll = Math.max(0, childH - boxH);
                        System.out.println("ALLFIT   scrollY=" + sv.getScrollY()
                                + " max=" + maxScroll
                                + " reachedEnd=" + (sv.getScrollY() >= maxScroll - 2));
                        save(root, label + "-" + (k + 1) + "-end.png");
                    }
                }
                // تالي
                View next = byDesc(root, "التالي");
                if (next == null || !next.hasOnClickListeners()) break;
                next.performClick();
                idle(250);
                passes(root);
                k++;
            }
        }
        System.out.println("ALLFIT TOTAL cards=" + grand + " scrolling=" + scrolls);
    }
}
