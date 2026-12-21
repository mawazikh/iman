package com.store.iman;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * آية الكرسي كبلوك مستقل: من أول الآية، أسطر كاملة مضبوطة، رقم الآية أحمر في آخر سطر.
 * إطار أخضر (زي صورة المرجع)، من غير شريط اسم السورة.
 * خط صفحة ٤٢ نفسه (QCF_P042) بترتيب أسطر جديد.
 * شاشة إثبات فقط.
 */
public class KursiRefActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(14, 43, 38));
        root.addView(new RefView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private class RefView extends View {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paperP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint frameP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint basmalaP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Typeface qcf, amiri;
        private List<String> words = new ArrayList<>();
        private boolean ready;

        RefView(android.content.Context ctx) {
            super(ctx);
            paperP.setColor(Color.rgb(246, 244, 238));
            frameP.setColor(0xFF1B7F4B);
            frameP.setStyle(Paint.Style.STROKE);
            ink.setColor(Color.rgb(20, 20, 20));
            basmalaP.setColor(0xFF1B7F4B);
            try {
                qcf = Typeface.createFromAsset(getAssets(), "qcf/QCF_P042.ttf");
                amiri = Typeface.createFromAsset(getAssets(), "fonts/AmiriQuran.ttf");
                InputStream in = getAssets().open("qcf/p042.json");
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                JSONArray lines = new JSONObject(bo.toString("UTF-8")).optJSONArray("lines");
                for (int i = 0; i < lines.length(); i++) {
                    JSONArray ws = lines.optJSONArray(i);
                    for (int k = 0; k < ws.length(); k++) {
                        String w = ws.optString(k, "");
                        if (w.length() > 0) words.add(w);
                    }
                }
                // آخر عنصر = وردة رقم الآية من الخط؛ بنشيلها لأن رقمنا إحنا اللي بيتحط
                if (!words.isEmpty()) words.remove(words.size() - 1);
                ready = qcf != null && !words.isEmpty();
            } catch (Exception e) {
                ready = false;
            }
        }

        private float widthOf(String s) {
            float a = 0;
            for (int ci = 0; ci < s.length(); ci++) a += ink.measureText(s.substring(ci, ci + 1));
            return a;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawColor(Color.rgb(14, 43, 38));
            if (!ready) return;

            final float PAPER_W = 866f;
            final float PAD = 34f;
            final float GOLD = 3f;
            float innerW = PAPER_W - 2 * PAD;
            ink.setTypeface(qcf);

            // أكبر حجم يقدر يقسّم الآية على ٦ أسطر كلها مليانة (تقسيم متوازن)
            float size = 30f;
            List<List<String>> lines = null;
            for (float s2 = 60f; s2 > 18f; s2 -= 0.5f) {
                List<List<String>> cand = dpPack(s2, innerW, 6);
                if (cand != null) { size = s2; lines = cand; break; }
            }
            if (lines == null) {
                size = 30f;
                lines = dpPack(size, innerW, 6);
                if (lines == null) lines = pack(size, innerW);
            }
            ink.setTextSize(size);
            System.out.println("KURSIREF size=" + size + " lines=" + lines.size());

            StringBuilder sb = new StringBuilder();
            for (String wd : lines.get(1)) sb.append(wd);
            android.graphics.Rect r1 = new android.graphics.Rect();
            ink.getTextBounds(sb.toString(), 0, sb.length(), r1);
            float gh = r1.height();

            final float BAS_RATIO = 0.96f;
            final float PITCH_RATIO = 1.344f;
            final float GAP_RATIO = 0.40f;

            String bas = "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u064e\u0651\u0647\u0650 \u0671\u0644\u0631\u064e\u0651\u062d\u0652\u0645\u064e\u0670\u0646\u0650 \u0671\u0644\u0631\u064e\u0651\u062d\u0650\u064a\u0645\u0650";
            basmalaP.setTypeface(amiri);
            basmalaP.setTextAlign(Paint.Align.CENTER);
            basmalaP.setTextSize(100f);
            android.graphics.Rect rb = new android.graphics.Rect();
            basmalaP.getTextBounds(bas, 0, bas.length(), rb);
            float basSize = 100f * (BAS_RATIO * gh) / rb.height();
            basmalaP.setTextSize(basSize);
            basmalaP.getTextBounds(bas, 0, bas.length(), rb);
            float basInkH = rb.height();

            float pitch = PITCH_RATIO * gh;
            float blockH = basInkH + GAP_RATIO * gh + (lines.size() - 1) * pitch + gh;
            float paperH = blockH + 2 * PAD;
            float px0 = (w - PAPER_W) / 2f;
            float py0 = (h - paperH) / 2f;
            float px1 = px0 + PAPER_W, py1 = py0 + paperH;

            c.drawRect(px0, py0, px1, py1, paperP);
            frameP.setStrokeWidth(GOLD);
            c.drawRect(px0 + GOLD / 2f, py0 + GOLD / 2f, px1 - GOLD / 2f, py1 - GOLD / 2f, frameP);

            float cx = (px0 + px1) / 2f;
            float basTop = py0 + PAD;
            c.drawText(bas, cx, basTop - rb.top, basmalaP);
            System.out.println("KURSIREF gh=" + gh + " basInkH=" + basInkH + " basSize=" + basSize
                    + " pitch=" + pitch + " basRatio=" + (basInkH / gh) + " pitchRatio=" + (pitch / gh));

            float firstInkTop = basTop + basInkH + GAP_RATIO * gh;
            float right = px1 - PAD;
            float badgeS = gh * 1.35f;
            for (int i = 0; i < lines.size(); i++) {
                List<String> ws = lines.get(i);
                float sum = 0;
                for (String wd : ws) sum += widthOf(wd);
                boolean last = (i == lines.size() - 1);
                float extra = last ? badgeS : 0;
                int items = ws.size() + (last ? 1 : 0);
                float gap = items > 1 ? (innerW - sum - extra) / (items - 1) : 0;
                float inkTop = firstInkTop + i * pitch;
                float y = inkTop - r1.top;
                float x = right;
                for (int k = 0; k < ws.size(); k++) {
                    String wd = ws.get(k);
                    float cxx = x;
                    for (int ci = 0; ci < wd.length(); ci++) {
                        String ch = wd.substring(ci, ci + 1);
                        float a = ink.measureText(ch);
                        c.drawText(ch, cxx - a, y, ink);
                        cxx -= a;
                    }
                    x = cxx - gap;
                }
                if (last) {
                    float bx = x - badgeS;
                    float top = inkTop + (gh - badgeS) / 2f;
                    c.drawBitmap(badge(255, (int) badgeS), null,
                            new android.graphics.RectF(bx, top, bx + badgeS, top + badgeS), null);
                }
            }
        }

        private List<List<String>> dpPack(float size, float innerW, int wantLines) {
            ink.setTextSize(size);
            int n = words.size();
            float[] wd = new float[n];
            for (int i = 0; i < n; i++) wd[i] = widthOf(words.get(i));
            double INF = 1e18;
            double[][] cost = new double[wantLines + 1][n + 1];
            int[][] from = new int[wantLines + 1][n + 1];
            for (int k = 0; k <= wantLines; k++)
                for (int i = 0; i <= n; i++) { cost[k][i] = INF; from[k][i] = -1; }
            cost[0][0] = 0;
            for (int k = 1; k <= wantLines; k++) {
                for (int i = 1; i <= n; i++) {
                    float sum = 0;
                    for (int j = i - 1; j >= 0; j--) {
                        sum += wd[j];
                        if (sum > innerW) break;
                        if (cost[k - 1][j] >= INF) continue;
                        double slack = innerW - sum;
                        double c = cost[k - 1][j] + slack * slack;
                        if (c < cost[k][i]) { cost[k][i] = c; from[k][i] = j; }
                    }
                }
            }
            if (cost[wantLines][n] >= INF) return null;
            List<List<String>> out = new ArrayList<>();
            int i = n;
            for (int k = wantLines; k >= 1; k--) {
                int j = from[k][i];
                if (j < 0) return null;
                out.add(0, new ArrayList<>(words.subList(j, i)));
                i = j;
            }
            if (i != 0) return null;
            return out;
        }

        private List<List<String>> pack(float size, float innerW) {
            ink.setTextSize(size);
            List<List<String>> out = new ArrayList<>();
            List<String> cur = new ArrayList<>();
            float sum = 0;
            for (String wd : words) {
                float a = widthOf(wd);
                if (!cur.isEmpty() && sum + a > innerW) {
                    out.add(cur);
                    cur = new ArrayList<>();
                    sum = 0;
                }
                cur.add(wd);
                sum += a;
            }
            if (!cur.isEmpty()) out.add(cur);
            return out;
        }

        /** علامة الآية بتاعتنا (نجمة ثمانية ودايرة) — بالحمرة. */
        private Bitmap badge(int number, int s) {
            Bitmap bm = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            float cc = s / 2f, R = cc - 1f, r = R * 0.74f;
            Path star = new Path();
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16 - Math.PI / 2;
                float rad = (i % 2 == 0) ? R : r;
                float x = (float) (cc + rad * Math.cos(a));
                float y = (float) (cc + rad * Math.sin(a));
                if (i == 0) star.moveTo(x, y);
                else star.lineTo(x, y);
            }
            star.close();
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0xFFFFF3F0);
            cv.drawPath(star, fill);
            Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeWidth(s * 0.032f);
            st.setColor(0xFFB3261E);
            cv.drawPath(star, st);
            float ri = R * 0.62f;
            Paint inn = new Paint(Paint.ANTI_ALIAS_FLAG);
            inn.setStyle(Paint.Style.FILL);
            inn.setColor(0xFFFFFDF6);
            cv.drawCircle(cc, cc, ri, inn);
            inn.setStyle(Paint.Style.STROKE);
            inn.setStrokeWidth(s * 0.028f);
            inn.setColor(0xFFB3261E);
            cv.drawCircle(cc, cc, ri, inn);
            Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
            tx.setColor(0xFFB3261E);
            tx.setTextSize(s * 0.34f);
            tx.setTextAlign(Paint.Align.CENTER);
            tx.setTypeface(Typeface.DEFAULT_BOLD);
            Paint.FontMetrics fm = tx.getFontMetrics();
            cv.drawText(Text.num(number), cc, cc - (fm.ascent + fm.descent) / 2f, tx);
            return bm;
        }
    }
}
