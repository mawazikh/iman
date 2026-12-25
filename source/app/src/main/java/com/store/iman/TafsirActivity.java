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
    /** تفسير السعدي الكامل (تيسير الكريم الرحمن) — النص منقول بالحرف من المورد العربي. */
    private static final String TAFSIR = "tafsir_saddi.json";
    /** سطر المصدر اللي بيتعرض تحت التفسير. */
    private static final String SOURCE_LINE =
            "تفسير السعدي — تيسير الكريم الرحمن في تفسير كلام المنان، عبد الرحمن بن ناصر السعدي";
    private int page = 1;

    private JSONObject tafsir;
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
        tafsir = readAsset(TAFSIR);

        // ==== فوق: الصفحة ====
        LinearLayout top = Ui.column(this);
        top.setBackgroundColor(0xFF0B241F);
        pageLayer = new PageLayer(this, page);
        pageLayer.setWords(readAsset(String.format(java.util.Locale.US, "mushaf_words/p%03d.json", page)));
        pageLayer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        top.addView(pageLayer);
        body.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 3f));
        pageLayer.tapSink = new PageLayer.OnAyahTap() {
            public void onTap(int s, int a) {
                surah = s;
                ayah = a;
                picked = true;
                openTafsir();
            }
        };

        // ==== تحت: التفسير ====
        panel = tafsirPanel();
        body.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0f));
    }

    private View tafsirPanel() {
        LinearLayout wrap = Ui.column(this);
        wrap.setBackgroundColor(Ui.CARD);
        wrap.setPadding(dp(16), dp(12), dp(16), dp(10));

        LinearLayout head = Ui.row(this);
        TextView title = Ui.text(this, "تفسير السعدي", 13f, Ui.PRIMARY, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ayahLabel = Ui.text(this, "", 12f, Ui.MUTED, false);
        head.addView(title);
        head.addView(ayahLabel);
        // زرار قفل اللوحة: من غيره كان المستخدم لازم يخرج من الشاشة عشان يرجع للصفحة كبيرة.
        TextView close = Ui.text(this, "\u00d7", 18f, Ui.PRIMARY, true);
        close.setPadding(dp(10), 0, dp(4), 0);
        close.setContentDescription("قفل التفسير");
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                closeTafsir();
            }
        });
        head.addView(close);
        wrap.addView(head);

        // نص الآية سطرين كحد أقصى: الصفحة فوق فيها الآية كاملة متظللة،
        // والمكان هنا للتفسير نفسه — قبل كده كان النص بياخد اللوحة كلها والتفسير يختفي.
        // نص الآية كامل من غير أي قطع: بيتسكرول هو والتفسير مع بعض.
        ayahText = Ui.text(this, "", 15f, 0xFFE5DFB6, true);
        ayahText.setPadding(0, dp(6), 0, dp(6));
        ayahText.setLineSpacing(dp(4), 1f);

        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout inner = Ui.column(this);
        inner.addView(ayahText);
        inner.addView(Ui.divider(this));
        tafsirText = Ui.text(this, "", 14.5f, Ui.TEXT, false);
        tafsirText.setLineSpacing(dp(7), 1f);
        tafsirText.setPadding(0, dp(8), 0, dp(2));
        inner.addView(tafsirText);
        TextView src = Ui.note(this, SOURCE_LINE);
        src.setPadding(0, 0, 0, dp(6));
        inner.addView(src);
        sc.addView(inner);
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

    /** الشاشة بتفتح من غير أي تظليل: التظليل بيظهر بس بعد ما المستخدم يدوس على آية. */
    private boolean picked;
    private boolean open;
    private android.animation.ValueAnimator shrink;

    /** دوسة على آية: الصفحة تصغر والتفسير يظهر تحتها. */
    private void openTafsir() {
        picked = true;
        show();
        if (open) return;
        open = true;
        final View topView = (View) pageLayer.getParent();
        final LinearLayout.LayoutParams a = (LinearLayout.LayoutParams) topView.getLayoutParams();
        final LinearLayout.LayoutParams b = (LinearLayout.LayoutParams) panel.getLayoutParams();
        if (shrink != null) shrink.cancel();
        shrink = android.animation.ValueAnimator.ofFloat(0f, 1f);
        shrink.setDuration(240);
        shrink.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                a.weight = 3f + (1.35f - 3f) * t;
                b.weight = 0f + 1f * t;
                topView.setLayoutParams(a);
                panel.setLayoutParams(b);
            }
        });
        shrink.start();
    }

    /** قفل لوحة التفسير والرجوع للصفحة كبيرة. */
    private void closeTafsir() {
        if (!open) return;
        open = false;
        final View topView = (View) pageLayer.getParent();
        final LinearLayout.LayoutParams a = (LinearLayout.LayoutParams) topView.getLayoutParams();
        final LinearLayout.LayoutParams b = (LinearLayout.LayoutParams) panel.getLayoutParams();
        if (shrink != null) shrink.cancel();
        shrink = android.animation.ValueAnimator.ofFloat(0f, 1f);
        shrink.setDuration(240);
        shrink.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator an) {
                float t = (Float) an.getAnimatedValue();
                a.weight = 1.35f + (3f - 1.35f) * t;
                b.weight = 1f - 1f * t;
                topView.setLayoutParams(a);
                panel.setLayoutParams(b);
            }
        });
        shrink.start();
    }

    private void move(int d) {
        QuranData qd = QuranData.get();
        QuranData.Surah sInfo = qd != null && qd.isLoaded() ? qd.surah(surah) : null;
        int n = sInfo != null ? sInfo.count : 0;
        if (n <= 0) return;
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
        // اسم السورة من الآية المفتوحة نفسها: لو بيانات القرآن لسه ما اتحمّلتش
        // بنقرا الاسم من ملف السور مباشرة — مش «الفاتحة» كاسم افتراضي.
        String sName = sInfo != null && sInfo.name != null ? sInfo.name : surahName(surah);
        ayahLabel.setText(Text.ar(sName + " " + ayah));
        if (o == null) {
            ayahText.setText("");
            tafsirText.setText("التفسير غير متوفر لهذه الآية في هذه النسخة.");
        } else {
            ayahText.setText(o.optString("text"));
            tafsirText.setText(o.optString("tafsir"));
        }
        if (pageLayer != null && picked) pageLayer.setAyah(surah, ayah);
        if (panel != null) panel.requestLayout();
    }

    /** اسم السورة من ملف السور (مش محتاج QuranData تكون اتحمّلت). */
    private static java.util.Map<Integer, String> sNames;

    private String surahName(int n) {
        try {
            if (sNames == null) {
                JSONObject root = readAsset("quran/surahs.json");
                java.util.Map<Integer, String> m = new java.util.HashMap<Integer, String>();
                if (root != null) {
                    org.json.JSONArray arr = root.getJSONArray("surahs");
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.getJSONObject(i);
                        m.put(o.getInt("n"), o.getString("name"));
                    }
                }
                sNames = m;
            }
            String v = sNames.get(n);
            return v != null ? v : "سورة " + n;
        } catch (Throwable t) {
            return "سورة " + n;
        }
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
        private final AyahHighlight hl;
        private final LinearLayout box;
        private JSONObject words;
        OnAyahTap tapSink;

        interface OnAyahTap {
            void onTap(int surah, int ayah);
        }

        void setWords(JSONObject w) {
            words = w;
        }

        /** دوسة على آية: بنحوّل مكان الدوسة لنسبة من الصفحة وندوّر على كلمتها. */
        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_UP && tapSink != null && words != null) {
                int w = getWidth(), h = getHeight();
                int pw = w, ph = Math.round(w * 2609f / 1816f);
                if (ph > h) {
                    ph = h;
                    pw = Math.round(h * 1816f / 2609f);
                }
                float fx = (e.getX() - (w - pw) / 2f) / pw;
                float fy = (e.getY() - (h - ph) / 2f) / ph;
                float best = 0.05f;
                String hit = null;
                java.util.Iterator<String> it = words.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    JSONArray arr = words.optJSONArray(k);
                    if (arr == null) continue;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONArray r = arr.optJSONArray(i);
                        if (r == null || r.length() < 4) continue;
                        float x0 = (float) r.optDouble(0), y0 = (float) r.optDouble(1);
                        float x1 = (float) r.optDouble(2), y1 = (float) r.optDouble(3);
                        float dx = Math.max(Math.max(x0 - fx, 0f), fx - x1);
                        float dy = Math.max(Math.max(y0 - fy, 0f), fy - y1);
                        float d = Math.max(dx, dy);
                        if (d < best) { best = d; hit = k; }
                    }
                }
                if (hit != null) {
                    String[] ab = hit.split(":");
                    try {
                        tapSink.onTap(Integer.parseInt(ab[0]), Integer.parseInt(ab[1]));
                    } catch (Exception ignored) {
                    }
                }
                return true;
            }
            return true;
        }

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
            hl = new AyahHighlight(c);
            hl.setPage(bmp, pageNo);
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

        void setAyah(int s, int a) {
            hl.setAyah(s, a);
            invalidate();
        }
    }

}
