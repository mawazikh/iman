package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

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

/** مربع البحث في فهرس القرآن: أربع وجهات (سور/جزء × قراءة/مفسر). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QuranIndexSearchShotsTest {

    private static final String DIR = "/tmp/quran-index/";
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

    private static EditText firstSearch(View root) {
        List<View> all = new ArrayList<View>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof EditText) return (EditText) v;
        }
        return null;
    }

    private static int rows(View root) {
        List<View> all = new ArrayList<View>();
        collect(root, all);
        int n = 0;
        for (View v : all) {
            if (v instanceof LinearLayout && v.isClickable() && v.getParent() != null) n++;
        }
        return n;
    }

    private static void save(View root, String name) throws Exception {
        for (int pass = 0; pass < 4; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(40);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream os = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى", f.length() > 20000);
    }

    private QuranIndexActivity open(String mode, String browse) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, mode);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        QuranIndexActivity a = Robolectric.buildActivity(QuranIndexActivity.class, i).setup().get();
        idle(1200);
        return a;
    }

    @Test
    public void fourSearchBoxes() throws Exception {
        QuranIndexActivity read = open(QuranIndexActivity.MODE_READ, QuranIndexActivity.BROWSE_SURAH);
        View root = read.getWindow().getDecorView();
        EditText search = firstSearch(root);
        assertNotNull("مربع البحث موجود في «قراءة × سور»", search);
        int all = rows(root);
        search.setText("الكهف");
        idle(80);
        int filtered = rows(root);
        assertTrue("البحث قلّل النتايج: " + all + " → " + filtered, filtered < all);
        save(root, "1-read-surah.png");

        QuranIndexActivity tafsir = open(QuranIndexActivity.MODE_TAFSIR, QuranIndexActivity.BROWSE_SURAH);
        View r2 = tafsir.getWindow().getDecorView();
        EditText s2 = firstSearch(r2);
        assertNotNull("مربع البحث موجود في «مفسر × سور»", s2);
        s2.setText("يس");
        idle(80);
        save(r2, "2-tafsir-surah.png");

        QuranIndexActivity readJuz = open(QuranIndexActivity.MODE_READ, QuranIndexActivity.BROWSE_JUZ);
        View r3 = readJuz.getWindow().getDecorView();
        EditText s3 = firstSearch(r3);
        assertNotNull("مربع البحث موجود في «قراءة × جزء»", s3);
        s3.setText("٣");
        idle(80);
        save(r3, "3-read-juz.png");

        QuranIndexActivity tafsirJuz = open(QuranIndexActivity.MODE_TAFSIR, QuranIndexActivity.BROWSE_JUZ);
        View r4 = tafsirJuz.getWindow().getDecorView();
        EditText s4 = firstSearch(r4);
        assertNotNull("مربع البحث موجود في «مفسر × جزء»", s4);
        s4.setText("عم");
        idle(80);
        save(r4, "4-tafsir-juz.png");
    }
}
