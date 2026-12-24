package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** وضع «النص فقط»: القص على منطقة النص لازم يسيب كل مستطيلات تظليل الآيات جوه الصفحة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PageFrameTest {

    private static Bitmap page(Activity a, int p) throws Exception {
        InputStream in = a.getAssets().open(String.format(java.util.Locale.US, "mushaf_mumtaz/p%03d.webp", p));
        Bitmap b = BitmapFactory.decodeStream(in);
        in.close();
        return b;
    }

    private static String read(Activity a, String name) throws Exception {
        InputStream in = a.getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    @Test
    public void everyAyahStaysInsideTextCrop() throws Exception {
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        JSONObject rects = new JSONObject(read(a, "mushaf_ayah_rects.json"));
        int ok = 0;
        for (int p : new int[]{2, 3, 50, 200, 300, 604}) {
            Bitmap b = page(a, p);
            float[] box = PageFrame.textBox(b);
            if (box == null) {
                System.out.println("CROP|p" + p + "|nomatch");
                continue;
            }
            ok++;
            float l = box[0], t = box[1], r = box[2], bt = box[3];
            System.out.println(String.format(java.util.Locale.US,
                    "CROP|p%d|l=%.4f t=%.4f r=%.4f b=%.4f|w=%.3f h=%.3f", p, l, t, r, bt, r - l, bt - t));
            JSONObject pg = rects.optJSONObject(String.valueOf(p));
            if (pg == null) continue;
            java.util.Iterator<String> it = pg.keys();
            int checked = 0;
            while (it.hasNext()) {
                String key = it.next();
                org.json.JSONArray arr = pg.optJSONArray(key);
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONArray rc = arr.optJSONArray(i);
                    float x0 = (float) rc.optDouble(0), y0 = (float) rc.optDouble(1);
                    float x1 = (float) rc.optDouble(2), y1 = (float) rc.optDouble(3);
                    assertTrue("آية " + key + " خرجت يسار (ص " + p + ")", x0 >= l - 0.003f);
                    assertTrue("آية " + key + " خرجت يمين (ص " + p + ")", x1 <= r + 0.003f);
                    assertTrue("آية " + key + " خرجت فوق (ص " + p + ")", y0 >= t - 0.003f);
                    assertTrue("آية " + key + " خرجت تحت (ص " + p + ")", y1 <= bt + 0.003f);
                    checked++;
                }
            }
            System.out.println("CROP|p" + p + "|rects=" + checked);
        }
        assertTrue("صفحات مقاسة كفاية", ok >= 4);
    }
}
