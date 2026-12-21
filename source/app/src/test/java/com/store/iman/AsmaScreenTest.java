package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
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

/** شاشة أسماء الله الحسنى: ٩٩ اسم بشرحهم، والمصدر والتنبيه فوق. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AsmaScreenTest {

    private static final String DIR = "/tmp/asma/";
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

    private static boolean containsText(View root, String part) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().contains(part)) return true;
            }
        }
        return false;
    }

    private static void save(View root, String name, int scrollY) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        android.widget.ScrollView sv = null;
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof android.widget.ScrollView) sv = (android.widget.ScrollView) v;
        if (sv != null) sv.scrollTo(0, scrollY);
        idle(150);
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
    public void showsAllNinetyNineNamesWithTheirMeanings() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        AsmaActivity a = Robolectric.buildActivity(AsmaActivity.class,
                new Intent(c, AsmaActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();

        assertEquals("٩٩ اسم", 99, Asma.names().size());
        assertNotNull("فيه مصدر", Asma.source());

        // المصدر والتنبيه فوق الشاشة
        assertTrue("عنوان الكتاب ظاهر", containsText(root, "المقصد الأسنى"));
        assertTrue("اسم المؤلف ظاهر", containsText(root, "الغزالي"));
        assertTrue("التنبيه ظاهر", containsText(root, "ليست حصرًا"));

        // أول اسم وشرحه
        assertTrue("الله ظاهر", hasText(root, "الله"));
        assertTrue("شرح أول اسم ظاهر", containsText(root, "الجامع لصفات الإلهية"));

        // النص مش مقصوص: الشرح كامل في الـTextView (من غير ellipsize)
        List<View> all = new ArrayList<>();
        collect(root, all);
        boolean longMeaningFull = false;
        for (View v : all) {
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                CharSequence s = t.getText();
                if (s != null && s.length() > 80
                        && t.getEllipsize() == null && t.getMaxLines() == Integer.MAX_VALUE) {
                    longMeaningFull = true;
                }
            }
        }
        assertTrue("في شرح طويل بيلف من غير قص", longMeaningFull);

        save(root, "1-asma-top.png", 0);
        save(root, "2-asma-mid.png", 1400);
    }
}
