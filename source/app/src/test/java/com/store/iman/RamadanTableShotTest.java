package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** لقطة إمساكية رمضان كجدول الشهر كله + فحص الأعمدة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RamadanTableShotTest {

    private static final String DIR = "/tmp/ramadan-table/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.runUiThreadTasksIncludingDelayedTasks();
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static void save(View v, int w, int h, String name) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT|" + f.getAbsolutePath() + "|" + f.length());
    }

    @Test
    public void tableShot() throws Exception {
        Activity a = Robolectric.buildActivity(RamadanActivity.class).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        int W = root.getWidth(), H = root.getHeight();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(60);
        }
        save(root, W, H, "ramadan-" + W + "x" + H + ".png");

        List<View> all = new ArrayList<View>();
        collect(root, all);
        LinearLayout grid = null;
        for (View v : all) {
            if (!(v instanceof LinearLayout)) continue;
            LinearLayout g = (LinearLayout) v;
            if (g.getChildCount() < 28) continue;
            View first = g.getChildAt(0);
            if (first instanceof LinearLayout && ((LinearLayout) first).getChildCount() == 9) {
                grid = g;
                break;
            }
        }
        assertTrue("مفيش جدول ٩ أعمدة", grid != null);
        assertEquals("عدد الأعمدة في صف اليوم", 9, ((LinearLayout) grid.getChildAt(1)).getChildCount());
        int rows = grid.getChildCount() - 1;
        assertTrue("عدد أيام الشهر ٢٩ أو ٣٠", rows == 29 || rows == 30);

        LinearLayout today = (LinearLayout) grid.getChildAt(1);
        String hijri = ((TextView) today.getChildAt(1)).getText().toString();
        String greg = ((TextView) today.getChildAt(2)).getText().toString();
        String fajr = ((TextView) today.getChildAt(3)).getText().toString();
        System.out.println("CHECK|rows=" + rows + "|hijri=" + hijri + "|greg=" + greg
                + "|fajr=" + fajr + "|offsetDays=" + HijriDate.offsetDays());

        new Prefs(a).setHijriOffset(new Prefs(a).getHijriOffset() + 1);
        Activity b = Robolectric.buildActivity(RamadanActivity.class).setup().get();
        idle(200);
        View root2 = b.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root2.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root2.layout(0, 0, W, H);
            idle(60);
        }
        List<View> all2 = new ArrayList<View>();
        collect(root2, all2);
        LinearLayout grid2 = null;
        for (View v : all2) {
            if (!(v instanceof LinearLayout)) continue;
            LinearLayout g = (LinearLayout) v;
            if (g.getChildCount() < 28) continue;
            View f = g.getChildAt(0);
            if (f instanceof LinearLayout && ((LinearLayout) f).getChildCount() == 9) { grid2 = g; break; }
        }
        assertTrue(grid2 != null);
        LinearLayout row2 = (LinearLayout) grid2.getChildAt(1);
        String greg2 = ((TextView) row2.getChildAt(2)).getText().toString();
        String hijri2 = ((TextView) row2.getChildAt(1)).getText().toString();
        System.out.println("SHIFT|offsetDays=" + HijriDate.offsetDays() + "|hijri=" + hijri2
                + "|greg=" + greg2);
        assertTrue("التاريخ الميلادي اتحرك مع فرق الرؤية", !greg.equals(greg2));
        new Prefs(b).clearManualHijriOffset();

        grid.measure(View.MeasureSpec.makeMeasureSpec(grid.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int gw = grid.getMeasuredWidth(), gh = grid.getMeasuredHeight();
        grid.layout(0, 0, gw, gh);
        save(grid, gw, gh, "ramadan-grid.png");
        System.out.println("GRID|" + gw + "x" + gh + "|rows=" + rows);
    }
}
