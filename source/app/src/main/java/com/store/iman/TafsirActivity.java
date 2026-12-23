package com.store.iman;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
        if (pageLayer != null) pageLayer.setAyah(rects, page, surah, ayah);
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

    /** صفحة المصحف + إطار على الآية المختارة، بنفس مقاس الصفحة المرسومة. */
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
            try {
                InputStream in = c.getAssets().open(String.format(java.util.Locale.US,
                        "mushaf_mumtaz/p%03d.webp", pageNo));
                Bitmap b = BitmapFactory.decodeStream(in);
                in.close();
                page.setImageBitmap(b);
            } catch (Exception ignored) {
            }
            hl = new Highlight(c);
            box.addView(page, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            box.addView(hl, new LinearLayout.LayoutParams(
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

        void setAyah(JSONObject rects, int p, int s, int a) {
            hl.setRects(rects, p, s, a);
            invalidate();
        }
    }

    /** إطار ذهبي شفاف حوالين الآية المختارة. */
    static class Highlight extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private RectF[] rects;

        Highlight(android.content.Context c) {
            super(c);
            fill.setColor(0x33D9BA74);
            stroke.setColor(0xFFD9BA74);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(2.5f * c.getResources().getDisplayMetrics().density);
        }

        void setRects(JSONObject pages, int page, int surah, int ayah) {
            if (pages == null) return;
            JSONObject pg = pages.optJSONObject(String.valueOf(page));
            if (pg == null) return;
            JSONArray arr = pg.optJSONArray(surah + ":" + ayah);
            if (arr == null) return;
            RectF[] out = new RectF[arr.length()];
            for (int i = 0; i < arr.length(); i++) {
                JSONArray r = arr.optJSONArray(i);
                if (r == null || r.length() < 4) continue;
                out[i] = new RectF((float) r.optDouble(0), (float) r.optDouble(1),
                        (float) r.optDouble(2), (float) r.optDouble(3));
            }
            rects = out;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (rects == null) return;
            float w = getWidth(), h = getHeight();
            for (RectF r : rects) {
                if (r == null) continue;
                RectF d = new RectF(r.left * w, r.top * h, r.right * w, r.bottom * h);
                d.inset(-4f, -6f);
                c.drawRoundRect(d, 8f, 8f, fill);
                c.drawRoundRect(d, 8f, 8f, stroke);
            }
        }
    }
}
