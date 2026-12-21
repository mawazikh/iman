package com.store.iman;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;

/**
 * لقطات من التطبيق نفسه: صفحة مصحف معمول عليها بحث (التظليل على الكلمة بس)
 * ونفس الصفحة قبل التظليل. مفيش صور مركبة — دي شاشات التطبيق الحقيقية.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SearchWordShotTest {

    private static final String DIR = "/tmp/search-word-shot/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 2280;
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(d, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static String ayahText(int surah, int ayah) throws Exception {
        InputStream in = RuntimeEnvironment.getApplication().getAssets().open("quran/surahs.json");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        JSONObject root = new JSONObject(bo.toString("UTF-8"));
        JSONArray surahs = root.getJSONArray("surahs");
        return surahs.getJSONObject(surah - 1).getJSONArray("ayat").getString(ayah - 1);
    }

    private void capture(int page, int surah, int ayah, String term, String name) throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, surah);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, ayah);
        if (term != null) {
            i.putExtra(MushafActivity.EXTRA_SEARCH_TERM, term);
            i.putExtra(MushafActivity.EXTRA_SEARCH_TEXT, ayahText(surah, ayah));
        }
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        for (int k = 0; k < 80; k++) {
            idle();
            Object d = img == null ? null : img.getPage();
            if (d != null) break;
            Thread.sleep(200);
        }
        for (int k = 0; k < 8; k++) idle();
        Field hr = MushafActivity.class.getDeclaredField("hlRects");
        hr.setAccessible(true);
        float[][] rects = (float[][]) hr.get(a);
        System.out.println("SHOT " + name + " page=" + page + " ayah=" + surah + ":" + ayah
                + " rects=" + (rects == null ? -1 : rects.length)
                + (rects != null && rects.length == 1
                ? " box=[" + rects[0][0] + "," + rects[0][1] + "," + rects[0][2] + "," + rects[0][3] + "]"
                : ""));
        shot(a, name);
        a.finish();
    }

    @Test
    public void wordHighlightAndBefore() throws Exception {
        // ٢:٥ — آية قصيرة، والتقسيم طلع مطابق لعدد الكلمات (٨).
        capture(2, 2, 5, null, "1-before.png");
        capture(2, 2, 5, "المفلحون", "2-word.png");
    }
}
