package com.store.iman;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * وجهة الاستماع: اختيار بالسورة بس (الجزء اتشال بقرار المالك)، وتغيير القارئ.
 * نفس شكل شاشة القراءة بالحرف: نفس الخلفية والمربعات والكارت، والفرق بس إن الكارت بيقول القارئ الحالي.
 */
public class QuranListenActivity extends BaseActivity {

    private static final int CREAM = 0xFFE5DFB6;
    private static final int CREAM_SOFT = 0xCCE5DFB6;

    private TextView reciterValue;
    private android.widget.EditText searchBox;
    /** أيقونة القارئ — المالك بيختار من ٣ بدائل، والافتراضي مايك. */
    static int reciterIconRes = R.drawable.ic_reciter_headset;
    private LinearLayout listBox;

    @Override
    protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0) {
            content.getChildAt(0).setBackgroundColor(0xFF0A2822);
        }
        getWindow().getDecorView().setBackgroundColor(0xFF0A2822);
    }

    @Override
    protected String screenTitle() {
        return "الاستماع";
    }

    /** نفس تدرّج شاشة الأذكار: #1B4B41 → #10302A، حرف 20dp، فريم #3A6B5F. */
    private GradientDrawable tileBg() {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        g.setCornerRadius(Ui.dp(this, 20));
        g.setStroke(Math.max(1, Ui.dp(this, 1)), 0xFF3A6B5F);
        return g;
    }

    private LinearLayout tile(int iconRes, String label, int iconDp, int hDp) {
        LinearLayout t = Ui.column(this);
        t.setGravity(Gravity.CENTER);
        t.setBackground(tileBg());
        t.setClickable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        t.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, iconDp), Ui.dp(this, iconDp)));

        TextView l = Ui.text(this, label, 17f, CREAM, true);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, Ui.dp(this, 10), 0, 0);
        t.addView(l);
        t.setContentDescription(label);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, hDp), 1f);
        lp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    /**
     * هيدر ثابت (قرار المالك 4.22): القارئ والبحث فوق القايمة مش جزء من السكرول،
     * وبشكل مختلف بوضوح عن صفوف السور — أيقونة دائرية + حد دهبي للقارئ، وشريط رفيع للبحث.
     * صفوف السور نفسها ما اتغيرتش.
     */
    private View reciterHeader() {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.RIGHT_LEFT,
                new int[]{0xFF204B40, 0xFF16382F});
        bg.setCornerRadius(Ui.dp(this, 14));
        bg.setStroke(Math.max(2, Ui.dp(this, 1)), 0xFFD9BA74);
        card.setBackground(bg);
        card.setClickable(true);
        int hp = Ui.dp(this, 14);
        card.setPadding(hp, Ui.dp(this, 10), hp, Ui.dp(this, 10));

        android.widget.ImageView ic = new android.widget.ImageView(this);
        ic.setImageResource(reciterIconRes);
        ic.setColorFilter(0xFFD9BA74);
        int ip = Ui.dp(this, 9);
        ic.setPadding(ip, ip, ip, ip);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(0xFF123029);
        ring.setStroke(Math.max(1, Ui.dp(this, 1)), 0x66D9BA74);
        ic.setBackground(ring);
        card.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));

        LinearLayout texts = Ui.column(this);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMargins(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(Ui.text(this, "القارئ الحالي", 12f, 0xB3E5DFB6, false));
        reciterValue = Ui.text(this, "", 17f, CREAM, true);
        reciterValue.setPadding(0, Ui.dp(this, 3), 0, 0);
        texts.addView(reciterValue);
        card.addView(texts, tlp);

        TextView go = Ui.text(this, "\u2039", 20f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        card.addView(go);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuranListenActivity.this, RecitersActivity.class));
            }
        });
        return card;
    }

    /** شريط بحث رفيع بأيقونة — مش مستطيل بحجم كارت السورة. */
    private View searchRow() {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF14332C);
        bg.setCornerRadius(Ui.dp(this, 24));
        bg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x4D8FB8A8);
        row.setBackground(bg);
        int hp = Ui.dp(this, 14);
        row.setPadding(hp, Ui.dp(this, 6), hp, Ui.dp(this, 6));

        android.widget.ImageView ic = new android.widget.ImageView(this);
        ic.setImageResource(R.drawable.ic_search);
        ic.setColorFilter(0xFFD9BA74);
        row.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));

        final android.widget.EditText search = new android.widget.EditText(this);
        search.setHint("ابحث باسم السورة");
        search.setTextColor(CREAM);
        search.setHintTextColor(0x99E5DFB6);
        search.setTextSize(14.5f);
        search.setSingleLine(true);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setBackground(null);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        row.addView(search, slp);
        searchBox = search;
        return row;
    }

    /** كارت القارئ القديم — مش مستخدم بعد الهيدر الثابت. */
    private View reciterCardOld() {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(tileBg());
        card.setClickable(true);
        int hp = Ui.dp(this, 22);
        card.setPadding(hp, 0, hp, 0);

        LinearLayout texts = Ui.column(this);
        TextView l = Ui.text(this, "القارئ", 19f, CREAM, true);
        texts.addView(l);
        reciterValue = Ui.text(this, "", 14f, CREAM_SOFT, false);
        reciterValue.setPadding(0, Ui.dp(this, 8), 0, 0);
        texts.addView(reciterValue);
        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = Ui.text(this, "\u2039", 20f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        card.addView(go);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuranListenActivity.this, RecitersActivity.class));
            }
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 78));
        lp.topMargin = Ui.dp(this, 16);
        card.setLayoutParams(lp);
        return card;
    }

    @Override
    protected void build(LinearLayout body) {
        // قرار المالك (4.22): القارئ والبحث هيدر ثابت فوق القايمة، والسكرول للسور بس.
        LinearLayout header = Ui.column(this);
        header.setBackgroundColor(Ui.BG);
        int hp = Ui.dp(this, 14);
        header.setPadding(hp, Ui.dp(this, 10), hp, Ui.dp(this, 8));
        header.addView(reciterHeader());
        LinearLayout.LayoutParams shp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shp.topMargin = Ui.dp(this, 10);
        header.addView(searchRow(), shp);
        header.addView(Ui.divider(this));
        try {
            ViewGroup root = (ViewGroup) scroll.getParent();
            root.addView(header, 1, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } catch (Throwable t) {
            body.addView(header);   // شبكة أمان: لو الشجرة اتغيرت، الهيدر يفضل موجود
        }

        listBox = Ui.column(this);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 12);
        body.addView(listBox, llp);

        final QuranData data = QuranData.get();
        if (data != null && data.isLoaded()) {
            fillSurahs(data, "");
        } else {
            listBox.addView(Ui.note(this, "بجهّز الفهرس…"));
            QuranData.preload(this, new QuranData.Ready() {
                @Override public void onReady(boolean ok) {
                    if (isFinishing() || listBox == null) return;
                    listBox.removeAllViews();
                    if (!ok || QuranData.get() == null) {
                        listBox.addView(Ui.note(QuranListenActivity.this, "تعذر تحميل الفهرس."));
                        return;
                    }
                    fillSurahs(QuranData.get(), searchBox == null ? "" : searchBox.getText().toString());
                }
            });
        }

        searchBox.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable e) {
                QuranData d = QuranData.get();
                if (d != null && d.isLoaded()) fillSurahs(d, e.toString());
            }
        });

        refreshReciter();
    }

    /** قايمة السور الـ١١٤ من الفاتحة، ومفلترة بالبحث لو فيه نص. */
    private void fillSurahs(QuranData data, String query) {
        if (listBox == null) return;
        listBox.removeAllViews();
        String q = ArabicNormalize.normalize(query == null ? "" : query).trim();
        int shown = 0;
        for (QuranData.Surah su : data.surahs()) {
            if (!q.isEmpty() && !ArabicNormalize.normalize(su.name).contains(q)
                    && !String.valueOf(su.n).equals(q)) {
                continue;
            }
            shown++;
            listBox.addView(surahRow(su));
        }
        if (shown == 0) listBox.addView(Ui.note(this, "مفيش سورة بالاسم ده."));
    }

    /** صف السورة: رقم في دايرة ذهبية، الاسم، وتحته النوع وعدد الآيات. */
    private View surahRow(final QuranData.Surah su) {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(tileBg());
        card.setClickable(true);
        int hp = Ui.dp(this, 16);
        card.setPadding(hp, Ui.dp(this, 12), hp, Ui.dp(this, 12));

        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, "سورة " + su.name, 16.5f, CREAM, true));
        TextView meta = Ui.text(this, su.type + " · " + Text.num(su.count) + " آية", 12.5f, CREAM_SOFT, false);
        meta.setPadding(0, Ui.dp(this, 4), 0, 0);
        texts.addView(meta);
        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        card.addView(Ui.text(this, Text.num(su.n), 16f, Ui.PRIMARY, true));

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(QuranListenActivity.this, QuranPlayerActivity.class);
                i.putExtra(QuranPlayerActivity.EXTRA_SURAH, su.n);
                startActivity(i);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        card.setLayoutParams(lp);
        return card;
    }

    private void refreshReciter() {
        if (reciterValue == null) return;
        QuranData data = QuranData.get();
        QuranData.Reciter r = data == null ? null : data.reciter(prefs.getQuranReciter());
        reciterValue.setText(r != null ? r.name : "—");
    }

    private void open(String mode, String browse) {
        Intent i = new Intent(this, QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, mode);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        startActivity(i);
    }
}
