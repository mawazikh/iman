package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** الشاشة الداخلية لقسم القرآن: لقطة كاملة + التأكد إن مفيهاش نسب ولا أرقام زيادة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QuranHomeScreenShotTest {

    private static final String DIR = "/downloads/screens/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = org.robolectric.Shadows.shadowOf(Looper.getMainLooper());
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

    private static List<String> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<String> out = new ArrayList<>();
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().trim().length() > 0) out.add(t.toString());
            }
            if (v instanceof android.widget.EditText) {
                CharSequence h = ((android.widget.EditText) v).getHint();
                if (h != null) out.add("(hint) " + h);
            }
        }
        return out;
    }

    @Test
    public void theInnerQuranScreenIsRenderedWhole() throws Exception {
        QuranHomeActivity a = Robolectric.buildActivity(QuranHomeActivity.class).setup().get();
        idle(800);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(500);

        List<String> all = texts(root);
        System.out.println("=== QURAN HOME TEXTS ===");
        for (String s : all) System.out.println("  " + s);

        assertTrue("عنوان الشاشة", all.contains("القرآن الكريم"));
        assertTrue("مربع قراءة", all.contains("قراءة"));
        assertTrue("مربع استماع", all.contains("استماع"));
        // مربع البحث بيظهر كنص إرشادي (hint) مش كنص عادي، فالمقارنة الحرفية
        // كانت بتفشل من غير أي عطل في الشاشة. المهم إن النص موجود.
        boolean hasSearch = false;
        for (String s : all) if (s.contains("ابحث في القرآن")) hasSearch = true;
        assertTrue("كارت البحث", hasSearch);
        for (String s : all) {
            assertFalse("مفيش نسبة مئوية على الشاشة: " + s, s.contains("٪") || s.contains("%"));
        }

        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "quran-home.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        a.finish();
    }
}
