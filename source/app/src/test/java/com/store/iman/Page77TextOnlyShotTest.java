package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;

import org.json.JSONArray;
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
import java.util.Locale;

/**
 * صفحة ٧٧ في وضع «النص فقط» بمقاس الموبايل، وتظليل آية واحدة بس (٤:١، ٤:٣، ٤:٥)
 * — بنفس هندسة القارئ: نفس مستطيل القالب (PageFrame)، نفس التحويل للمستطيلات،
 * ونفس لون التظليل اللي القارئ بيرسمه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Page77TextOnlyShotTest {

    private static final String DIR = "/tmp/p77-hl/";
    private static final int PAGE = 77;
    private static final int W = 1080, H = 2400;
    /** لون التظليل اللي القارئ بيستخدمه (MushafActivity.hlColor). */
    private static final int HL = 0x3364C8AA;

    @Test
    public void page77AyahsAlone() throws Exception {
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        InputStream in = a.getAssets().open(String.format(Locale.US, "mushaf_mumtaz/p%03d.webp", PAGE));
        Bitmap b = BitmapFactory.decodeStream(in);
        in.close();
        float[] box = PageFrame.frameBox(PAGE);
        assertTrue("قالب الصفحة", box != null);
        int x0 = Math.round(box[0] * b.getWidth()), y0 = Math.round(box[1] * b.getHeight());
        int x1 = Math.round(box[2] * b.getWidth()), y1 = Math.round(box[3] * b.getHeight());
        Bitmap crop = Bitmap.createBitmap(b, x0, y0, x1 - x0, y1 - y0);
        int paper = paperColor(crop);
        Bitmap flat = Bitmap.createBitmap(crop.getWidth(), crop.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas fc = new Canvas(flat);
        fc.drawColor(paper);
        fc.drawBitmap(crop, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        crop = flat;

        int margin = 3;
        int fitW = W - 2 * margin;
        int fitH = Math.round(crop.getHeight() * (fitW / (float) crop.getWidth()));
        int top = Math.max(0, (H - fitH) / 2);

        JSONObject page = pageRects(a);
        System.out.println("PAGE77|box=" + box[0] + "," + box[1] + "," + box[2] + "," + box[3]
                + "|fitH=" + fitH + "|top=" + top);
        // كل المستطيلات في الصفحة: ارتفاع كل واحد كنسبة من القص، عشان يتحدد ارتفاع السطر
        java.util.TreeMap<Double, Integer> heights = new java.util.TreeMap<>();
        java.util.Iterator<String> keys = page.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            JSONArray arr = page.getJSONArray(k);
            for (int i = 0; i < arr.length(); i++) {
                JSONArray rc = arr.getJSONArray(i);
                double h = rc.getDouble(3) - rc.getDouble(1);
                double key = Math.round(h * 10000) / 10000.0;
                Integer n = heights.get(key);
                heights.put(key, n == null ? 1 : n + 1);
            }
        }
        StringBuilder hs = new StringBuilder();
        for (java.util.Map.Entry<Double, Integer> e : heights.entrySet()) {
            hs.append(e.getKey()).append("x").append(e.getValue()).append(" ");
        }
        System.out.println("PAGE77|rectHeights=" + hs);

        for (int ayah : new int[]{1, 3, 5}) {
            Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(paper);
            c.drawBitmap(crop, null, new Rect(margin, top, margin + fitW, top + fitH),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            Paint hl = new Paint(Paint.ANTI_ALIAS_FLAG);
            hl.setColor(HL);
            JSONArray arr = page.optJSONArray("4:" + ayah);
            StringBuilder sb = new StringBuilder();
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray rc = arr.getJSONArray(i);
                    float hx0 = (float) ((rc.getDouble(0) - box[0]) / (box[2] - box[0]) * fitW) + margin;
                    float hy0 = (float) ((rc.getDouble(1) - box[1]) / (box[3] - box[1]) * fitH) + top;
                    float hx1 = (float) ((rc.getDouble(2) - box[0]) / (box[2] - box[0]) * fitW) + margin;
                    float hy1 = (float) ((rc.getDouble(3) - box[1]) / (box[3] - box[1]) * fitH) + top;
                    c.drawRect(hx0, hy0, hx1, hy1, hl);
                    sb.append(String.format(Locale.US, "[y %.0f→%.0f h=%.0f] ", hy0, hy1, hy1 - hy0));
                }
            }
            File f = new File(DIR + "p77-4-" + ayah + ".png");
            File d = f.getParentFile();
            if (d != null && !d.exists()) d.mkdirs();
            FileOutputStream os = new FileOutputStream(f);
            out.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            System.out.println("SHOT|4:" + ayah + "|" + f.getAbsolutePath() + "|" + sb);
        }
    }

    private static JSONObject pageRects(Activity a) throws Exception {
        InputStream ri = a.getAssets().open("mushaf_ayah_rects.json");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = ri.read(buf)) > 0) bo.write(buf, 0, n);
        ri.close();
        return new JSONObject(new String(bo.toByteArray(), "UTF-8")).getJSONObject(String.valueOf(PAGE));
    }

    private static int paperColor(Bitmap src) {
        Bitmap flat = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(flat);
        c.drawColor(Color.WHITE);
        c.drawBitmap(src, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        java.util.HashMap<Integer, Integer> count = new java.util.HashMap<>();
        int best = Color.WHITE, bestN = 0;
        for (int y = 0; y < flat.getHeight(); y += 4) {
            for (int x = 0; x < flat.getWidth(); x += 4) {
                int p = flat.getPixel(x, y) | 0xFF000000;
                Integer k = count.get(p);
                int v = k == null ? 1 : k + 1;
                count.put(p, v);
                if (v > bestN) {
                    bestN = v;
                    best = p;
                }
            }
        }
        return best;
    }
}
