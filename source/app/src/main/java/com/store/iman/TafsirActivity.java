package com.store.iman;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * المصحف المفسر — النص والتفسير في نفس الشاشة.
 * فوق: صفحة المصحف زي ما هي، والآية المختارة عليها إطار ذهبي.
 * تحت: الآية نفسها وتفسيرها (تفسير الميسر) في نفس الشاشة، من غير شاشة تانية ولا لوحة منفصلة.
 * البيانات هنا نسخة معاينة (أول سبع آيات من الفاتحة) لحد ما المستخدم يوافق على التفسير.
 */
public class TafsirActivity extends BaseActivity {

    /** الصفحة والآية المعروضتين — الشاشة تفتح على الفاتحة افتراضيًا، وأي شاشة تانية تبعت غيرها. */
    public static final String EXTRA_PAGE = "page";
    public static final String EXTRA_SURAH = "surah";
    public static final String EXTRA_AYAH = "ayah";
    private static final String PREVIEW = "tafsir_preview.json";
    private int page = 1;

    private JSONObject tafsir;
    private JSONObject rects;
    private JSONObject marks;
    private int surah = 1, ayah = 5;

    @Override
    protected void onCreate(android.os.Bundle b) {
        android.content.Intent in = getIntent();
        if (in != null) {
            page = Math.max(1, in.getIntExtra(EXTRA_PAGE, 1));
            surah = Math.max(1, in.getIntExtra(EXTRA_SURAH, 1));
            ayah = Math.max(1, in.getIntExtra(EXTRA_AYAH, 5));
        }
        super.onCreate(b);
    }

    private PageLayer pageLayer;
    private TextView ayahText, tafsirText, ayahLabel;
    private View panel;

    @Override
    protected String screenTitle() {
        return "المصحف المفسر";
    }

    @Override
    protected void build(LinearLayout body) {
        body.setPadding(0, 0, 0, 0);
        tafsir = readAsset(PREVIEW);
        rects = readAsset("mushaf_ayah_rects.json");
        marks = readAsset("mushaf_marks_pages.json");

        // ==== فوق: الصفحة ====
        LinearLayout top = Ui.column(this);
        top.setBackgroundColor(0xFF0B241F);
        pageLayer = new PageLayer(this, page);
        pageLayer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        top.addView(pageLayer);
        body.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.35f));

        // ==== تحت: التفسير ====
        panel = tafsirPanel();
        body.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private View tafsirPanel() {
        LinearLayout wrap = Ui.column(this);
        wrap.setBackgroundColor(Ui.CARD);
        wrap.setPadding(dp(16), dp(12), dp(16), dp(10));

        LinearLayout head = Ui.row(this);
        TextView title = Ui.text(this, "تفسير الميسر", 13f, Ui.PRIMARY, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ayahLabel = Ui.text(this, "", 12f, Ui.MUTED, false);
        head.addView(title);
        head.addView(ayahLabel);
        wrap.addView(head);

        // نص الآية سطرين كحد أقصى: الصفحة فوق فيها الآية كاملة متظللة،
        // والمكان هنا للتفسير نفسه — قبل كده كان النص بياخد اللوحة كلها والتفسير يختفي.
        ayahText = Ui.text(this, "", 15f, 0xFFE5DFB6, true);
        ayahText.setMaxLines(2);
        ayahText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ayahText.setPadding(0, dp(6), 0, dp(6));
        ayahText.setLineSpacing(dp(4), 1f);
        wrap.addView(ayahText);

        wrap.addView(Ui.divider(this));

        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        tafsirText = Ui.text(this, "", 14.5f, Ui.TEXT, false);
        tafsirText.setLineSpacing(dp(7), 1f);
        tafsirText.setPadding(0, dp(8), 0, dp(6));
        sc.addView(tafsirText);
        wrap.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout nav = Ui.row(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = navButton("الآية السابقة");
        TextView next = navButton("الآية التالية");
        prev.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                move(-1);
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                move(1);
            }
        });
        nav.addView(prev);
        nav.addView(next);
        wrap.addView(nav);

        return wrap;
    }

    private TextView navButton(String s) {
        TextView t = Ui.text(this, s, 13f, Ui.PRIMARY, true);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setBackground(Ui.bgStroke(Ui.CARD, 0x40D9BA74, 10f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        t.setLayoutParams(lp);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void move(int d) {
        int n = tafsir == null ? 0 : tafsir.length();
        if (n == 0) return;
        int v = ayah + d;
        if (v < 1 || v > n) return;
        ayah = v;
        show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
    }

    private void show() {
        String key = surah + ":" + ayah;
        JSONObject o = tafsir == null ? null : tafsir.optJSONObject(key);
        QuranData qd = QuranData.get();
        QuranData.Surah sInfo = qd != null && qd.isLoaded() ? qd.surah(surah) : null;
        ayahLabel.setText(Text.ar((sInfo != null ? sInfo.name : "الفاتحة") + " " + ayah));
        if (o == null) {
            ayahText.setText("");
            tafsirText.setText("مفيش تفسير محفوظ للآية دي في نسخة المعاينة.");
        } else {
            ayahText.setText(o.optString("text"));
            tafsirText.setText(o.optString("tafsir"));
        }
        if (pageLayer != null) pageLayer.setAyah(rects, marks, page, surah, ayah);
        if (panel != null) panel.requestLayout();
    }

    private JSONObject readAsset(String name) {
        try {
            InputStream in = getAssets().open(name);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            in.close();
            return new JSONObject(new String(bo.toByteArray(), "UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    /** صفحة المصحف + تظليل الآية المختارة، بنفس مقاس الصفحة المرسومة. */
    static class PageLayer extends View {
        int pageNo = 1;
        private final ImageView page;
        private final Highlight hl;
        private final LinearLayout box;

        PageLayer(android.content.Context c, int pageNo) {
            super(c);
            this.pageNo = pageNo;
            box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            page = new ImageView(c);
            page.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Bitmap bmp = null;
            try {
                InputStream in = c.getAssets().open(String.format(java.util.Locale.US,
                        "mushaf_mumtaz/p%03d.webp", pageNo));
                bmp = BitmapFactory.decodeStream(in);
                in.close();
                page.setImageBitmap(bmp);
            } catch (Exception ignored) {
            }
            // الصورة نفسها بتتادي للتظليل عشان يقص المستطيل على حدود حبر الآية.
            hl = new Highlight(c, bmp);
            // التظليل بيتحط تحت صورة الصفحة زي شاشة القراءة: الحبر بيتفضل فوقه
            // فمايبهتش. لما كان فوقها كان بيلوّن الحروف ويبهتها.
            box.addView(hl, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            box.addView(page, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            box.layout(0, 0, getWidth(), getHeight());
            int w = getWidth(), h = getHeight();
            int pw = w, ph = Math.round(w * 2609f / 1816f);
            if (ph > h) {
                ph = h;
                pw = Math.round(h * 1816f / 2609f);
            }
            int ox = (w - pw) / 2, oy = (h - ph) / 2;
            page.layout(ox, oy, ox + pw, oy + ph);
            hl.layout(ox, oy, ox + pw, oy + ph);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(0xFF0B241F);
            box.draw(c);
        }

        void setAyah(JSONObject rects, JSONObject marks, int p, int s, int a) {
            hl.setRects(rects, marks, p, s, a);
            invalidate();
        }
    }

    /**
     * تظليل الآية المختارة بنفس قواعد شاشة القراءة المعتمدة:
     * تعبئة بس من غير أي إطار، المستطيلات من ملف مربعات الكلمات زي ما هي
     * (من غير توسيع)، والآية اللي على أكتر من سطر بتتـرسم مسار واحد متصل
     * فتبقى بلوك واحد من غير خطوط فاصلة جواه.
     */
    static class Highlight extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix map = new Matrix();
        private final Path block = new Path();
        private final Path drawn = new Path();
        private final Bitmap page;
        private float[][] rects;

        Highlight(android.content.Context c, Bitmap pageBmp) {
            super(c);
            page = pageBmp;
            float dn = c.getResources().getDisplayMetrics().density;
            fill.setStyle(Paint.Style.FILL);
            // ذهبي شفاف: الصفحة في الشاشة دي غامقة، فتلوين شاشة القراءة (فيروزي)
            // مش بيبان عليها. نفس الشفافية ونفس القاعدة: تحت الحبر.
            fill.setColor(0x3DD9BA74);
            halo.setStyle(Paint.Style.STROKE);
            halo.setStrokeJoin(Paint.Join.ROUND);
            halo.setStrokeWidth(6f * dn);   // نصه بره الحد ونصه جوه = حافة ناعمة
            halo.setColor(0x14D9BA74);
        }

        void setRects(JSONObject pages, JSONObject marksObj, int page, int surah, int ayah) {
            float[][] out = new float[0][];
            JSONObject pg = pages == null ? null : pages.optJSONObject(String.valueOf(page));
            JSONArray arr = pg == null ? null : pg.optJSONArray(surah + ":" + ayah);
            if (arr != null) {
                int n = 0;
                float[][] tmp = new float[arr.length()][];
                for (int i = 0; i < arr.length(); i++) {
                    JSONArray r = arr.optJSONArray(i);
                    if (r == null || r.length() < 4) continue;
                    tmp[n++] = new float[]{(float) r.optDouble(0), (float) r.optDouble(1),
                            (float) r.optDouble(2), (float) r.optDouble(3)};
                }
                out = new float[n][];
                for (int i = 0; i < n; i++) out[i] = clipToInk(tmp[i]);
                out = mainGroup(out);
                out = addMedallion(marksObj, page, out);
            }
            rects = out;
            invalidate();
        }

        /**
         * ملف المربعات فيه أحيانًا مستطيل تابع لسطر تاني (بقايا دايرة رقم الآية
         * اللي قبلها) — بناخد المجموعة المتصلة اللي فيها أوسع مستطيل وبنرمي الباقي.
         */
        private float[][] mainGroup(float[][] rs) {
            if (rs.length < 2) return rs;
            int H = page == null ? 2609 : page.getHeight();
            float tol = 6f / H;
            int widest = 0;
            for (int i = 1; i < rs.length; i++) {
                if (rs[i][2] - rs[i][0] > rs[widest][2] - rs[widest][0]) widest = i;
            }
            boolean[] keep = new boolean[rs.length];
            keep[widest] = true;
            float top = rs[widest][1], bot = rs[widest][3];
            boolean grew = true;
            while (grew) {
                grew = false;
                for (int i = 0; i < rs.length; i++) {
                    if (keep[i]) continue;
                    if (rs[i][1] <= bot + tol && rs[i][3] >= top - tol) {
                        keep[i] = true;
                        top = Math.min(top, rs[i][1]);
                        bot = Math.max(bot, rs[i][3]);
                        grew = true;
                    }
                }
            }
            int n = 0;
            for (boolean k : keep) if (k) n++;
            float[][] out = new float[n][];
            for (int i = 0, j = 0; i < rs.length; i++) if (keep[i]) out[j++] = rs[i];
            return out;
        }

        /**
         * دايرة رقم الآية جزء من التظليل: القاعدة «من أول الكلام لآخر الدايرة».
         * مربعات الكلمات في الملف بتوقف عند آخر كلمة، فالدايرة بتفضل بره، هنا
         * بنلاقي أقرب دايرة للبلوك وبنضمها ليه بنفس الحبر المرسوم على الصفحة.
         */
        private float[][] addMedallion(JSONObject marksObj, int pageNo, float[][] rs) {
            if (page == null || marksObj == null || rs.length == 0) return rs;
            JSONObject pg = marksObj.optJSONObject(String.valueOf(pageNo));
            JSONArray marks = pg == null ? null : pg.optJSONArray("m");
            if (marks == null || marks.length() == 0) return rs;
            float bx0 = 2f, by0 = 2f, bx1 = -2f, by1 = -2f;
            for (float[] r : rs) {
                bx0 = Math.min(bx0, r[0]); by0 = Math.min(by0, r[1]);
                bx1 = Math.max(bx1, r[2]); by1 = Math.max(by1, r[3]);
            }
            // أقرب دايرة لحدود البلوك، بحد أقصى ٠.٠٦ من الصفحة (نحو ١٠٠ بكسل).
            float best = 9f, mx = -1f, my = -1f;
            for (int i = 0; i < marks.length(); i++) {
                JSONArray p = marks.optJSONArray(i);
                if (p == null || p.length() < 2) continue;
                float x = (float) p.optDouble(0), y = (float) p.optDouble(1);
                float dx = Math.max(Math.max(bx0 - x, 0f), x - bx1);
                float dy = Math.max(Math.max(by0 - y, 0f), y - by1);
                float d = Math.max(dx, dy);
                if (d < best) { best = d; mx = x; my = y; }
            }
            if (mx < 0 || best > 0.06f) return rs;
            float[] box = medalBox(mx, my);
            if (box == null) return rs;
            // لو الدايرة جوّه البلوك خلاص، مفيش حاجة نضيفها.
            for (float[] r : rs) {
                if (box[0] >= r[0] - 0.001f && box[2] <= r[2] + 0.001f
                        && box[1] >= r[1] - 0.001f && box[3] <= r[3] + 0.001f) return rs;
            }
            float[][] out = new float[rs.length + 1][];
            System.arraycopy(rs, 0, out, 0, rs.length);
            out[rs.length] = connect(rs, box);
            return out;
        }

        /** حدود الدايرة حوالين نقطة العلامة: الدايرة نحو ٦٠×٧٥ بكسل وبتتوسط نقطة
         *  العلامة أفقياً (يمين على صفحة وشمال على صفحة تانية) وبتنزل تحتها.
         *  لو الملطقة كلها حبر (زخرفة) يبقى مفيش دايرة هنا (صفحة ١ مفيهاش دايرة ٤)
         *  وبنرجّع null عشان ما نلوّنش على الزخرفة. */
        private float[] medalBox(float fx, float fy) {
            int W = page.getWidth(), H = page.getHeight();
            int cx = Math.round(fx * W), cy = Math.round(fy * H);
            int px0 = Math.max(0, cx - 46), py0 = Math.max(0, cy + 1);
            int px1 = Math.min(W - 1, cx + 66), py1 = Math.min(H - 1, cy + 80);
            int w = px1 - px0 + 1, h = py1 - py0 + 1;
            if (w <= 8 || h <= 8) return null;
            int[] px = new int[w * h];
            try {
                page.getPixels(px, 0, w, px0, py0, w, h);
            } catch (Throwable t) {
                return null;
            }
            int inked = 0;
            for (int v : px) if ((v >>> 24) > 40) inked++;
            if (inked > px.length * 65 / 100) return null;
            return new float[]{px0 / (float) W, py0 / (float) H,
                    (px1 + 1) / (float) W, (py1 + 1) / (float) H};
        }

        /** الدايرة لازم تلمس البلوك عشان يفضلوا شكل واحد متصل، مش مستطيل صغير لوحده. */
        private float[] connect(float[][] rs, float[] box) {
            for (float[] r : rs) {
                boolean ox = box[0] < r[2] && box[2] > r[0];
                boolean oy = box[1] < r[3] && box[3] > r[1];
                if (ox && oy) return box;
            }
            // مفيش تقاطع: نمدّ الدايرة ناحية أقرب مستطيل لحد ما تلمسه.
            float[] near = rs[0];
            float best = 9f;
            for (float[] r : rs) {
                float d = Math.max(Math.max(r[0] - box[2], box[0] - r[2]),
                        Math.max(r[1] - box[3], box[1] - r[3]));
                if (d < best) { best = d; near = r; }
            }
            float top = Math.min(box[1], near[1] + (near[3] - near[1]) * 0.5f);
            float bot = Math.max(box[3], near[1] + (near[3] - near[1]) * 0.5f);
            return new float[]{box[0], top, box[2], bot};
        }

        /**
         * المستطيل في الملف بعرض عمود النص، وآيات زي الفاتحة قصيرة وموضوعة في النص
         * فالشريط بيطلع بره الكلام على الزخرفة. هنا بنقص المستطيل على أول وآخر حبر
         * فعلي في سطره (بما فيهم دايرة رقم الآية)، بنفس قاعدة شاشة القراءة: حدود الحبر.
         */
        private float[] clipToInk(float[] r) {
            if (page == null || r[2] <= r[0] || r[3] <= r[1]) return r;
            int W = page.getWidth(), H = page.getHeight();
            // نص ارتفاع السطر بس: السطور في المصحف متراكبة، ولو خدنا الحدود كلها
            // حبر السطر اللي فوق أو تحت هو اللي هيحدد العرض.
            int y0 = Math.max(0, (int) ((r[1] + (r[3] - r[1]) * 0.18f) * H));
            int y1 = Math.min(H - 1, (int) ((r[3] - (r[3] - r[1]) * 0.18f) * H));
            int x0 = Math.max(0, (int) (r[0] * W));
            int x1 = Math.min(W - 1, (int) (r[2] * W));
            int w = x1 - x0 + 1, h = y1 - y0 + 1;
            if (w <= 0 || h <= 0) return r;
            int[] px = new int[w * h];
            try {
                page.getPixels(px, 0, w, x0, y0, w, h);
            } catch (Throwable t) {
                return r;
            }
            int first = -1, last = -1;
            for (int cx = 0; cx < w; cx++) {
                int n = 0;
                for (int cy = 0; cy < h; cy += 2) {
                    if (((px[cy * w + cx] >>> 24) > 60) && (++n) >= 2) break;
                }
                if (n >= 2) {
                    if (first < 0) first = cx;
                    last = cx;
                }
            }
            if (first < 0 || last <= first) return r;
            float pad = 3f;
            float nl = Math.max(r[0], (x0 + first - pad) / (float) W);
            float nr = Math.min(r[2], (x0 + last + 1 + pad) / (float) W);
            if (nr <= nl) return r;
            return new float[]{nl, r[1], nr, r[3]};
        }

        @Override
        protected void onDraw(Canvas c) {
            if (rects == null || rects.length == 0) return;
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            // المستطيلات نسبة من الصفحة، والـ View بنفس مقاس الصفحة المرسومة.
            block.reset();
            for (float[] r : rects) {
                Path one = new Path();
                one.addRect(r[0], r[1], r[2], r[3], Path.Direction.CW);
                if (block.isEmpty()) block.set(one);
                else block.op(one, Path.Op.UNION);
            }
            map.setScale(w, h);
            drawn.set(block);
            drawn.transform(map);
            c.drawPath(drawn, halo);
            c.drawPath(drawn, fill);
        }
    }
}
