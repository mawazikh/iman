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
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * عينة عشوائية: صفحات وآيات وكلمات مختارة عشوائيًا من المولّد، والتطبيق بيحسب
 * مكان الكلمة من بيانات الإحداثيات ويرسم التظليل. اللقطات من شاشة المصحف نفسها.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WordSampleShotTest {

    private static final String DIR = "/tmp/word-samples/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static String read(android.content.Context c, String path) throws Exception {
        InputStream in = c.getAssets().open(path);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    private static String ayahText(JSONObject surahs, int s, int a) throws Exception {
        return surahs.getJSONArray("surahs").getJSONObject(s - 1).getJSONArray("ayat").getString(a - 1);
    }

    private void capture(int page, int surah, int ayah, String term, String name, JSONObject surahs)
            throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, surah);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, ayah);
        i.putExtra(MushafActivity.EXTRA_SEARCH_TERM, term);
        i.putExtra(MushafActivity.EXTRA_SEARCH_TEXT, ayahText(surahs, surah, ayah));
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
        System.out.println("SAMPLE " + name + " page=" + page + " " + surah + ":" + ayah
                + " word=" + term + " rects=" + (rects == null ? -1 : rects.length));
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
        a.finish();
    }

    @Test
    public void randomSamples() throws Exception {
        android.content.Context ctx = RuntimeEnvironment.getApplication();
        JSONObject surahs = new JSONObject(read(ctx, "quran/surahs.json"));
        // نختار صفحات عشوائية من اللي ليها بيانات، وآية وكلمة عشوائية جواها
        List<String> pages = new ArrayList<String>();
        String[] files = ctx.getAssets().list("mushaf_words");
        for (String f : files) pages.add(f);
        java.util.Collections.sort(pages);
        Random rnd = new Random(777001L);
        int made = 0;
        int tries = 0;
        while (made < 12 && tries < 400) {
            tries++;
            String file = pages.get(rnd.nextInt(pages.size()));
            int page = Integer.parseInt(file.replaceAll("[^0-9]", ""));
            JSONObject pageObj = new JSONObject(read(ctx, "mushaf_words/" + file));
            List<String> keys = new ArrayList<String>();
            java.util.Iterator<String> it = pageObj.keys();
            while (it.hasNext()) keys.add(it.next());
            java.util.Collections.sort(keys);
            String key = keys.get(rnd.nextInt(keys.size()));
            JSONArray boxes = pageObj.getJSONArray(key);
            if (boxes.length() < 2) continue;
            int s = Integer.parseInt(key.split(":")[0]);
            int a = Integer.parseInt(key.split(":")[1]);
            String[] words = ayahText(surahs, s, a).trim().split("\\s+");
            if (words.length != boxes.length()) continue;
            int wi = rnd.nextInt(words.length);
            String term = words[wi].replaceAll("[\\p{Mn}\\u0670\\u06E7]", "");
            if (term.length() < 3) continue;
            made++;
            capture(page, s, a, term, "sample" + made + "-p" + page + ".png", surahs);
        }
        System.out.println("SAMPLES made=" + made);
    }
}
