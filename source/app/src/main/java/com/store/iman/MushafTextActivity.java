package com.store.iman;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;

/**
 * صفحة مصحف مرسومة بالنص: خط الصفحة نفسه (QCF v2) + الإطار المقتطع من الطبعة.
 * حاليًا صفحة 427 بس، كإثبات قبل التعميم على 604 صفحة.
 */
public class MushafTextActivity extends Activity {

    public static final String EXTRA_PAGE = "page";

    private int page = 427;

    @Override
    protected void onCreate(Bundle b) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (getIntent() != null) page = getIntent().getIntExtra(EXTRA_PAGE, 427);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        root.addView(new PageView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private class PageView extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap frame, head, num;
        private JSONObject data;
        private Typeface typeface;
        private boolean ready;

        PageView(android.content.Context ctx) {
            super(ctx);
            ink.setColor(Color.BLACK);
            ink.setTypeface(null);
            try {
                typeface = Typeface.createFromAsset(getAssets(), "qcf/QCF2427.ttf");
                frame = load("qcf/frame427.webp");
                head = load("qcf/head427.webp");
                num = load("qcf/num427.webp");
                data = new JSONObject(read("qcf/p427.json"));
                ready = typeface != null && frame != null && data != null;
            } catch (Exception e) {
                ready = false;
            }
        }

        private Bitmap load(String path) {
            try {
                InputStream in = getAssets().open(path);
                Bitmap b = BitmapFactory.decodeStream(in);
                in.close();
                return b;
            } catch (Exception e) {
                return null;
            }
        }

        private String read(String path) throws Exception {
            InputStream in = getAssets().open(path);
            byte[] buf = new byte[in.available()];
            int n = in.read(buf);
            in.close();
            return new String(buf, 0, n, "UTF-8");
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            System.out.println("PAGEVIEW " + w + "x" + h);
            c.drawColor(Color.WHITE);
            if (!ready) return;
            // حدود الإطار في صورة الطبعة (بدون هوامش الورق البيضاء)
            final float CX0 = 88f, CX1 = 1646f, CY0 = 136f, CY1 = 2551f;
            float cw = CX1 - CX0, chh = CY1 - CY0;
            float sc = Math.min(w / cw, h / chh);
            float dx = (w - cw * sc) / 2f - CX0 * sc, dy = (h - chh * sc) / 2f - CY0 * sc;
            c.save();
            c.translate(dx, dy);
            c.scale(sc, sc);
            if (frame != null) c.drawBitmap(frame, null, new android.graphics.RectF(0, 0, 1890, 2717), null);

            float scale = 59.3f;
            JSONArray lines = data.optJSONArray("lines");
            JSONArray geom = data.optJSONArray("geom");
            try {
                scale = (float) data.optDouble("scale", 59.3);
            } catch (Exception ignored) {
            }
            ink.setTextSize(scale);
            ink.setTypeface(typeface);
            for (int i = 0; i < lines.length(); i++) {
                JSONArray words = lines.optJSONArray(i);
                JSONArray g = geom == null ? null : geom.optJSONArray(i);
                if (words == null || g == null) continue;
                int n = words.length();
                float xa = (float) g.optDouble(0), xb = (float) g.optDouble(1), base = (float) g.optDouble(2) + 22f;
                float avail = xb - xa;
                float size = scale;
                float[] adv = new float[n];
                float sum = 0;
                for (int pass = 0; pass < 2; pass++) {
                    ink.setTextSize(size);
                    sum = 0;
                    for (int k = 0; k < n; k++) {
                        String s2 = words.optString(k, "");
                        float a = 0;
                        for (int ci = 0; ci < s2.length(); ci++) a += ink.measureText(s2.substring(ci, ci + 1));
                        adv[k] = a;
                        sum += a;
                    }
                    if (sum <= avail || pass == 1) break;
                    size = size * avail / sum * 0.995f;
                }
                float space = n > 1 ? (avail - sum) / (n - 1) : 0;
                float x = xb;
                for (int k = n - 1; k >= 0; k--) {
                    String s2 = words.optString(k, "");
                    float cx = x;
                    for (int ci = 0; ci < s2.length(); ci++) {
                        String ch = s2.substring(ci, ci + 1);
                        float a = ink.measureText(ch);
                        c.drawText(ch, cx - a, base, ink);
                        cx -= a;
                    }
                    x -= adv[k] + space;
                }
            }
            if (num != null) c.drawBitmap(num, null, new android.graphics.RectF(756, 2445, 1134, 2608), null);
            c.restore();
        }
    }
}
