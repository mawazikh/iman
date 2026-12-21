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

/** لقطات أذكار بعد الصلاة: كل كارت لوحده + قيم العدّاد اللي بيعرضها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AdhkarPrayerShotTest {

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

    private static List<TextView> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<TextView> out = new ArrayList<>();
        for (View v : all) {
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                if (t.getText() != null && t.getText().length() > 0) out.add(t);
            }
        }
        return out;
    }

    private static String str(TextView t) {
        return t.getText().toString().replace("\u200E", "").replace("\u200F", "").trim();
    }

    private static TextView byDesc(View root, String d) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (d.equals(v.getContentDescription())) return (TextView) v;
        }
        return null;
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(120);
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(60);
        Bitmap shot = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(shot));
        File f = new File("/tmp/prayer/" + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        shot.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
    }

    private static TextView byText(View root, String s) {
        for (TextView t : texts(root)) if (str(t).equals(s)) return t;
        return null;
    }

    /** الكروت الأربعة بتاعة ٣٣/٣٣/٣٣/١ — كل واحد بلقطة وبالعدّاد بتاعه. */
    @Test
    public void fourCardsWithCounters() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_PRAYER);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i)
                .setup().get();
        idle(900);
        View root = a.getWindow().getDecorView();
        for (int step = 0; step < 5; step++) {
            TextView nx = byDesc(root, "التالي");
            if (nx == null) break;
            nx.performClick();
            idle(250);
        }
        for (int k = 1; k <= 4; k++) {
            TextView add = byText(root, "عدّ");
            if (add != null) {
                add.performClick();
                idle(200);
            }
            save(root, "card" + k + ".png");
            for (TextView t : texts(root)) {
                String s = str(t);
                String head = s.length() > 24 ? s.substring(0, 24) + "…" : s;
                System.out.println(String.format("COLOR card%d #%06X | %s",
                        k, t.getCurrentTextColor() & 0xFFFFFF, head));
            }
            TextView nx = byDesc(root, "التالي");
            if (nx == null) break;
            nx.performClick();
            idle(250);
        }
    }

    @Test
    public void everyPrayerCardIsShotWithItsCounter() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_PRAYER);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i)
                .setup().get();
        idle(900);
        View root = a.getWindow().getDecorView();

        for (int step = 0; step < 30; step++) {
            save(root, String.format("p%02d.png", step + 1));
            StringBuilder sb = new StringBuilder();
            String page = "", of = "", dhikr = "", box = "";
            for (TextView t : texts(root)) {
                String s = str(t);
                if (s.matches("[٠-٩]+ من [٠-٩]+") && page.isEmpty()) page = s;
                else if (s.startsWith("من ") && of.isEmpty()) of = s;
                else if (s.length() > dhikr.length() && !s.startsWith("من ")) dhikr = s;
            }
            System.out.println("CARD " + (step + 1) + " | page=" + page + " | counter=" + of
                    + " | text=" + dhikr);
            TextView nx = byDesc(root, "التالي");
            if (nx == null) break;
            nx.performClick();
            idle(250);
            String after = "";
            for (TextView t : texts(root)) {
                String s = str(t);
                if (s.matches("[٠-٩]+ من [٠-٩]+")) { after = s; break; }
            }
            if (after.equals(page)) break;
        }
    }
}
