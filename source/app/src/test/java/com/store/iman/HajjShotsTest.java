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

/** صفة الحج والعمرة: كارتين، وكل واحد خطواته المرقّمة ومصدرها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HajjShotsTest {

    private static final String DIR = "/tmp/hajj/";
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

    private static int contentBottom(View root) {
        int end = 0;
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof android.widget.ScrollView) {
                View child = ((android.widget.ScrollView) v).getChildAt(0);
                if (child != null) end = Math.max(0, child.getHeight() - H);
            }
        }
        return end;
    }

    @Test
    public void twoNaskCardsAndSteps() throws Exception {
        Context c = RuntimeEnvironment.getApplication();

        HajjActivity a = Robolectric.buildActivity(HajjActivity.class,
                new Intent(c, HajjActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        assertTrue("كارت العمرة", contains(root, "العمرة"));
        assertTrue("كارت الحج", contains(root, "الحج"));
        assertTrue("وصف العمرة", contains(root, "من الإحرام للتحلل"));
        save(root, "1-hajj-section.png", 0);

        for (String key : new String[]{"umrah", "hajj"}) {
            Intent i = new Intent(c, HajjStepsActivity.class);
            i.putExtra(HajjStepsActivity.EXTRA_NASK, key);
            HajjStepsActivity s = Robolectric.buildActivity(HajjStepsActivity.class, i).setup().get();
            idle(300);
            View sr = s.getWindow().getDecorView();
            String[] steps = "umrah".equals(key) ? Content.UMRAH : Content.HAJJ_STEPS;
            assertEquals("عدد الخطوات", 6, steps.length);
            assertTrue("المصدر مكتوب", contains(sr, "فقه السنة"));
            assertTrue("الخطوة الأولى", contains(sr, steps[0]));
            assertTrue("الخطوة الأخيرة", contains(sr, steps[steps.length - 1]));
            assertTrue("نص الكتاب مع الصفحة", contains(sr, "فقه السنة — ص"));
            assertTrue("باب من الكتاب", contains(sr,
                    "umrah".equals(key) ? "السعي بين الصفا والمروة" : "الوقوف بعرفة"));
            save(sr, "2-" + key + "-top.png", 0);
            save(sr, "3-" + key + "-end.png", contentBottom(sr));
        }
    }
}
