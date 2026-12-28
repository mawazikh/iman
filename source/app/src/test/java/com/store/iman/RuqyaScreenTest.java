package com.store.iman;

import static org.junit.Assert.assertEquals;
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

/** شاشة الرقية: ٣ مجموعات، وكل نص معاه تخريجه. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RuqyaScreenTest {

    private static final String DIR = "/tmp/ruqya/";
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

    private static boolean contains(View root, String part) {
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
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof android.widget.ScrollView) ((android.widget.ScrollView) v).scrollTo(0, scrollY);
        }
        idle(200);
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
    public void threeGroupsWithSources() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        RuqyaActivity a = Robolectric.buildActivity(RuqyaActivity.class,
                new Intent(c, RuqyaActivity.class)).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();

        assertEquals("٣ مجموعات", 3, Ruqya.groups().size());
        assertEquals("١٧ آية", 17, Ruqya.groups().get(0).items.size());
        assertEquals("٧ أذكار", 7, Ruqya.groups().get(1).items.size());
        // صفة الرقية بقت ٧ خطوات مرقّمة بنصوصها (قرار المالك)، وكانت ٣ قبل كده.
        assertEquals("٧ خطوات صفة الرقية", 7, Ruqya.groups().get(2).items.size());

        // كل قسم في كارت واحد، و«طريقة الرقية» جواه سطر المصدر بتاعه
        assertTrue("السياسة مش ظاهرة", !contains(root, "بلا تأليف"));
        // عنوان القسم بقى «صفة الرقية — خطوات مرقّمة» بدل «طريقة الرقية» (قرار المالك)،
        // والمصدر اللي على الكارت بقى فتوى ابن باز بدل Tanzil.
        assertTrue("قسم صفة الرقية ظاهر", contains(root, "صفة الرقية"));
        assertTrue("مصدر صفة الرقية ظاهر", contains(root, "ابن باز"));
        assertTrue("الفاتحة ظاهرة", contains(root, "الفاتحة"));
        assertTrue("تخريج حديث ظاهر", contains(root, "صحيح مسلم"));

        save(root, "1-ruqya-top.png", 0);
        save(root, "2-ruqya-mid.png", 1500);
        int end = 0;
        List<View> all2 = new ArrayList<>();
        collect(root, all2);
        for (View v : all2) {
            if (v instanceof android.widget.ScrollView) {
                View child = ((android.widget.ScrollView) v).getChildAt(0);
                if (child != null) end = Math.max(0, child.getHeight() - H);
            }
        }
        save(root, "3-ruqya-method.png", end);
    }
}
