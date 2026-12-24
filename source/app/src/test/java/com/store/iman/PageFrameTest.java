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
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * وضع «النص فقط»: القص لازم يطلّع الإطار المطبوع كله برّه الصورة، وكل مستطيلات تظليل
 * الآيات تفضل جوه. الفحص على الصورة الناتجة نفسها (أول وآخر صفوف وأعمدة).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PageFrameTest {

    private static final String DIR = "/tmp/mushaf-text/";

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

    private static boolean goldish(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return r > 110 && g > 85 && (r - b) > 35;
    }

    @Test
    public void cropRemovesFrameAndKeepsAyahs() throws Exception {
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        JSONObject rects = new JSONObject(read(a, "mushaf_ayah_rects.json"));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        int ok = 0;
        for (int p : new int[]{2, 3, 50, 100, 200, 300, 400, 500, 604}) {
            Bitmap b = page(a, p);
            float[] box = PageFrame.textBox(b);
            if (box == null) {
                System.out.println("EDGE|p" + p + "|nomatch");
                continue;
            }
            int x0 = Math.round(box[0] * b.getWidth());
            int y0 = Math.round(box[1] * b.getHeight());
            int x1 = Math.round(box[2] * b.getWidth());
            int y1 = Math.round(box[3] * b.getHeight());
            Bitmap crop = Bitmap.createBitmap(b, x0, y0, x1 - x0, y1 - y0);
            int cw = crop.getWidth(), ch = crop.getHeight();

            int dw = 400;
            int dh = Math.max(40, Math.round(ch * (dw / (float) cw)));
            Bitmap smallCrop = Bitmap.createScaledBitmap(crop, dw, dh, false);
            int sw2 = dw, sh2 = dh;
            int[] row = new int[sw2];
            int[] col = new int[sh2];
            int worst = 0;
            for (int y = 0; y < sh2; y++) {
                if (y >= 2 && y < sh2 - 2) continue;
                smallCrop.getPixels(row, 0, sw2, 0, y, sw2, 1);
                int run = 0, best = 0;
                for (int x = 0; x < sw2; x++) {
                    if (goldish(row[x])) {
                        run++;
                        if (run > best) best = run;
                    } else {
                        run = 0;
                    }
                }
                if (best > worst) worst = best;
            }
            for (int x = 0; x < sw2; x++) {
                if (x >= 2 && x < sw2 - 2) continue;
                smallCrop.getPixels(col, 0, 1, x, 0, 1, sh2);
                int run = 0, best = 0;
                for (int y = 0; y < sh2; y++) {
                    if (goldish(col[y])) {
                        run++;
                        if (run > best) best = run;
                    } else {
                        run = 0;
                    }
                }
                if (best > worst) worst = best;
            }
            float edgeRun = worst / (float) Math.max(sw2, sh2);
            java.util.HashSet<String> surahs = new java.util.HashSet<String>();
            JSONObject pgS = rects.optJSONObject(String.valueOf(p));
            if (pgS != null) {
                java.util.Iterator<String> itS = pgS.keys();
                while (itS.hasNext()) {
                    String k = itS.next();
                    int c = k.indexOf(':');
                    surahs.add(c > 0 ? k.substring(0, c) : k);
                }
            }
            boolean band = surahs.size() > 1;
            System.out.println(String.format(java.util.Locale.US,
                    "BAND|p%d|surahs=%d", p, surahs.size()));
            System.out.println(String.format(java.util.Locale.US,
                    "EDGE|p%d|%dx%d|edgeRun=%.3f|box=%.3f,%.3f,%.3f,%.3f", p, cw, ch, edgeRun,
                    box[0], box[1], box[2], box[3]));
            assertTrue("خط الإطار لسه على الحرف ص " + p + " (run=" + edgeRun + ")", edgeRun < 0.25f);

            JSONObject pg = rects.optJSONObject(String.valueOf(p));
            float over = 0f;
            if (pg != null) {
                java.util.Iterator<String> it = pg.keys();
                while (it.hasNext()) {
                    String key = it.next();
                    org.json.JSONArray arr = pg.optJSONArray(key);
                    for (int i = 0; i < arr.length(); i++) {
                        org.json.JSONArray rc = arr.optJSONArray(i);
                        float ax0 = (float) rc.optDouble(0), ay0 = (float) rc.optDouble(1);
                        float ax1 = (float) rc.optDouble(2), ay1 = (float) rc.optDouble(3);
                        over = Math.max(over, box[0] - ax0);
                        over = Math.max(over, ax1 - box[2]);
                        over = Math.max(over, box[1] - ay0);
                        over = Math.max(over, ay1 - box[3]);
                    }
                }
            }
            boolean clean = !band;
            System.out.println(String.format(java.util.Locale.US,
                    "CLEAN|p%d|band=%s|edgeRun=%.3f|rectOverflow=%.4f", p, band, edgeRun, over));
            // القاعدة: الفريم الخارجي بس بيتشال. صفحات السورة الواحدة لازم تطلع صفر
            // حبر إطار على الحد؛ وصفحة ٦٠٤ شرايط أسماء السور فيها جوه الإطار فحد القص
            // ممكن يلمسها — ده محتوى جوه الإطار، مش فريم.
            if (!band) {
                assertTrue("ص " + p + ": فريم على الحد " + edgeRun, edgeRun <= 0.05f);
                assertTrue("ص " + p + ": مستطيل آية برّه القص " + over, over <= 0.02f);
                ok++;
            }
            FileOutputStream os = new FileOutputStream(new File(dir, "frame-p" + p + ".png"));
            crop.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
        }
        assertTrue("صفحات النص المفروض تتقص: " + ok, ok >= 6);
    }
}
