package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** لقطة لما بيبان فعلًا في «النص فقط»: الصفحة مقصوصة على منطقة النص ومكبّرة لعرض الشاشة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TextOnlyCropShotTest {

    private static final String DIR = "/tmp/mushaf-text/";

    @Test
    public void croppedPageFillsWidth() throws Exception {
        Activity a = Robolectric.buildActivity(AdhkarActivity.class).setup().get();
        for (int p : new int[]{3, 604}) {
            InputStream in = a.getAssets().open(String.format(java.util.Locale.US, "mushaf_mumtaz/p%03d.webp", p));
            Bitmap b = BitmapFactory.decodeStream(in);
            in.close();
            float[] box = PageFrame.frameBox(p);
            assertTrue("القياس نجح ص " + p, box != null);
            int x0 = Math.round(box[0] * b.getWidth());
            int y0 = Math.round(box[1] * b.getHeight());
            int x1 = Math.round(box[2] * b.getWidth());
            int y1 = Math.round(box[3] * b.getHeight());
            Bitmap crop = Bitmap.createBitmap(b, x0, y0, x1 - x0, y1 - y0);
            int outW = 1080;
            int outH = Math.round(crop.getHeight() * (outW / (float) crop.getWidth()));
            // مقاس شاشة الموبايل: العرض بعرض الشاشة، والفراغ فوق وتحت بلون الورق
            // (نفس اللي التطبيق بيعمله في وضع «النص فقط»).
            // لون الورق: بنركّب القص على أبيض وناخد أكتر لون موجود (الورق)، وبعدها
            // بنلوّن الكانفس كله باللون ده قبل ما نرسم — لون واحد، مفيش مستطيلات.
            int paper = paperColor(crop);
            Bitmap flat = Bitmap.createBitmap(crop.getWidth(), crop.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas fc = new Canvas(flat);
            fc.drawColor(paper);
            fc.drawBitmap(crop, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
            crop = flat;
            int phoneH = Math.round(outW * 2400f / 1080f);
            int margin = Math.round(outW * 3f / 1080f);
            int fitW = outW - 2 * margin;
            int fitH = Math.round(outH * (fitW / (float) outW));
            Bitmap out = Bitmap.createBitmap(outW, Math.max(phoneH, fitH), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.drawColor(paper);
            Paint pt = new Paint(Paint.FILTER_BITMAP_FLAG);
            int top = Math.max(0, (out.getHeight() - fitH) / 2);
            c.drawBitmap(crop, null, new android.graphics.Rect(margin, top, margin + fitW, top + fitH), pt);
            try {
                InputStream ri2 = a.getAssets().open("mushaf_ayah_rects.json");
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n2;
                while ((n2 = ri2.read(buf)) > 0) bo.write(buf, 0, n2);
                ri2.close();
                org.json.JSONObject all = new org.json.JSONObject(new String(bo.toByteArray(), "UTF-8"));
                org.json.JSONObject pg = all.optJSONObject(String.valueOf(p));
                if (pg != null) {
                    Paint hl = new Paint(Paint.ANTI_ALIAS_FLAG);
                    hl.setColor(0x55D9BA74);
                    // آية واحدة بس زي التلاوة: كل الآيات كانت بتتظلل مع بعض في الصورة،
                    // فالصورة ماكانتش بتوضّح حاجة عن تظليل آية واحدة.
                    String want = p == 3 ? "2:7" : (p == 50 ? "3:3" : (p == 604 ? "112:2" : null));
                    java.util.Iterator<String> it = pg.keys();
                    while (it.hasNext()) {
                        String key = it.next();
                        if (want != null && !want.equals(key)) continue;
                        if (want == null) break;
                        org.json.JSONArray arr = pg.optJSONArray(key);
                        for (int i = 0; i < arr.length(); i++) {
                            org.json.JSONArray rc = arr.optJSONArray(i);
                            float hx0 = (float) ((rc.optDouble(0) - box[0]) / (box[2] - box[0]) * outW);
                            float hy0 = (float) ((rc.optDouble(1) - box[1]) / (box[3] - box[1]) * outH);
                            float hx1 = (float) ((rc.optDouble(2) - box[0]) / (box[2] - box[0]) * outW);
                            float hy1 = (float) ((rc.optDouble(3) - box[1]) / (box[3] - box[1]) * outH);
                            c.drawRect(hx0, hy0, hx1, hy1, hl);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            File f = new File(DIR + "crop-p" + p + ".png");
            File d = f.getParentFile();
            if (d != null && !d.exists()) d.mkdirs();
            FileOutputStream os = new FileOutputStream(f);
            out.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            System.out.println("SHOT|" + f.getAbsolutePath() + "|" + out.getWidth() + "x" + out.getHeight() + "|fit=" + fitW + "x" + fitH);
        }
    }

    /** أكتر لون في الصورة بعد تركيبها على أبيض — ده لون ورق الصفحة زي ما بيظهر. */
    private static int paperColor(Bitmap src) {
        Bitmap flat = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(flat);
        c.drawColor(Color.WHITE);
        c.drawBitmap(src, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
        java.util.HashMap<Integer, Integer> count = new java.util.HashMap<Integer, Integer>();
        int best = Color.WHITE, bestN = 0;
        for (int y = 0; y < flat.getHeight(); y += 4) {
            for (int x = 0; x < flat.getWidth(); x += 4) {
                int p = flat.getPixel(x, y) | 0xFF000000;
                Integer n = count.get(p);
                int v = n == null ? 1 : n + 1;
                count.put(p, v);
                if (v > bestN) {
                    bestN = v;
                    best = p;
                }
            }
        }
        flat.recycle();
        return best;
    }
}
