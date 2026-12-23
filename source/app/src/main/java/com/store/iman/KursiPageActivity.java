package com.store.iman;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;

/**
 * إثبات خط صفحة ٤٢ (QCF_P042) على فواصل أسطر الطبعة — آية الكرسي ستة أسطر.
 * شاشة إثبات فقط، مش محتوى نهائي.
 * وردة رقم الآية من الطبعة نفسها (مش من الخط).
 */
public class KursiPageActivity extends Activity {

    /** true = صفحة على قد الآية (مش بارتفاع صفحة الطبعة) */
    public static final String EXTRA_FIT = "fit";
    private boolean fitPage = false;

    @Override
    protected void onCreate(Bundle b) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (getIntent() != null) fitPage = getIntent().getBooleanExtra(EXTRA_FIT, false);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(14, 43, 38));
        root.addView(new KursiView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private class KursiView extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gold = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Typeface typeface;
        private Bitmap rosette;
        private JSONArray lines;
        private boolean ready;

        KursiView(android.content.Context ctx) {
            super(ctx);
            paper.setColor(Color.rgb(246, 244, 238));
            gold.setColor(Color.rgb(201, 164, 92));
            gold.setStyle(Paint.Style.STROKE);
            ink.setColor(Color.rgb(20, 20, 20));
            try {
                typeface = Typeface.createFromAsset(getAssets(), "qcf/QCF_P042.ttf");
                InputStream in = getAssets().open("qcf/p042.json");
                byte[] buf = new byte[in.available()];
                int n = in.read(buf);
                in.close();
                lines = new JSONObject(new String(buf, 0, n, "UTF-8")).optJSONArray("lines");
                InputStream ri = getAssets().open("qcf/rosette042_255.png");
                rosette = BitmapFactory.decodeStream(ri);
                ri.close();
                ready = typeface != null && lines != null && rosette != null;
            } catch (Exception e) {
                ready = false;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            System.out.println("KURSI " + w + "x" + h + " ready=" + ready);
            c.drawColor(Color.rgb(14, 43, 38));
            if (!ready) return;

            final float PAPER_W = 873f;
            final float PAD = 34f;
            final float GOLD = 3f;
            final float PAGE_RATIO = 2609f / 1816f;   // ورقة مرسومة في الشاشة دي، مش صورة مصحف مقصوصة
            float innerW = PAPER_W - 2 * PAD;
            float base = 58f;
            ink.setTypeface(typeface);
            ink.setTextSize(base);

            int n = lines.length();
            float pitch = innerW * 0.111f;
            float lineH = -ink.getFontMetrics().ascent + ink.getFontMetrics().descent;
            float blockH = (n - 1) * pitch + lineH;
            float paperH = fitPage ? (blockH + 2 * PAD) : (PAPER_W * PAGE_RATIO);
            float px0 = (w - PAPER_W) / 2f;
            float py0 = (h - paperH) / 2f;
            float px1 = px0 + PAPER_W, py1 = py0 + paperH;

            c.drawRect(px0, py0, px1, py1, paper);
            gold.setStrokeWidth(GOLD);
            c.drawRect(px0 + GOLD / 2f, py0 + GOLD / 2f, px1 - GOLD / 2f, py1 - GOLD / 2f, gold);


            // حجم واحد لكل الأسطر: فواصل الطبعة نفسها بتطلع متساوية، من غير شد
            float maxSum = 0;
            for (int i = 0; i < n; i++) {
                JSONArray words = lines.optJSONArray(i);
                if (words == null) continue;
                int wn = (i == n - 1) ? words.length() - 1 : words.length();
                float sum = 0;
                for (int k = 0; k < wn; k++) {
                    String wd = words.optString(k, "");
                    for (int ci = 0; ci < wd.length(); ci++) sum += ink.measureText(wd.substring(ci, ci + 1));
                }
                if (sum > maxSum) maxSum = sum;
            }
            float size = base * innerW / maxSum * 0.995f;
            ink.setTextSize(size);

            float rosetteW = innerW * 64f / 1119f;
            float rosetteH = rosetteW * rosette.getHeight() / rosette.getWidth();
            float right = px1 - PAD;
            float top0 = py0 + (paperH - blockH) / 2f;

            for (int i = 0; i < n; i++) {
                JSONArray words = lines.optJSONArray(i);
                if (words == null || words.length() == 0) continue;
                boolean last = (i == n - 1);
                int wn = last ? words.length() - 1 : words.length();
                float y = top0 - ink.getFontMetrics().ascent + i * pitch;
                // السطر الأول والأخير جزء من سطر الطبعة: محاذاة يمين من غير شد
                float sum = 0;
                for (int k = 0; k < wn; k++) {
                    String wd = words.optString(k, "");
                    for (int ci = 0; ci < wd.length(); ci++) sum += ink.measureText(wd.substring(ci, ci + 1));
                }
                float gap = (i == 0 || last) ? 0f : (wn > 1 ? (innerW - sum) / (wn - 1) : 0f);
                float x = right;
                for (int k = 0; k < wn; k++) {
                    String wd = words.optString(k, "");
                    float cx = x;
                    for (int ci = 0; ci < wd.length(); ci++) {
                        String ch = wd.substring(ci, ci + 1);
                        float a = ink.measureText(ch);
                        c.drawText(ch, cx - a, y, ink);
                        cx -= a;
                    }
                    x = cx - gap;
                }
                if (last) {
                    float rx = x - rosetteW;
                    float top = y - rosetteH * 0.70f;
                    c.drawBitmap(rosette, null, new RectF(rx, top, rx + rosetteW, top + rosetteH), null);
                    System.out.println("KURSI rosette at " + rx + "," + top + " " + rosetteW + "x" + rosetteH);
                }
                System.out.println("KURSI line" + i + " baseline=" + y + " leftEnd=" + x + " size=" + size);
            }
        }
    }
}
