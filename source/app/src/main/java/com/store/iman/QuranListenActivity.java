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

    /** كارت القارئ: مستطيل من غير أيقونة — العنوان واسم القارئ وسهم صغير. */
    private View reciterCard() {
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
        // الترتيب المعتمد من المالك: كارت القارئ فوق، وبعده مربع البحث، وبعده قايمة السور.
        body.addView(reciterCard());

        final android.widget.EditText search = new android.widget.EditText(this);
        search.setHint("ابحث باسم السورة");
        search.setTextColor(CREAM);
        search.setHintTextColor(CREAM_SOFT);
        search.setTextSize(15f);
        search.setSingleLine(true);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setBackground(tileBg());
        search.setPadding(Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 18), Ui.dp(this, 14));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 12);
        body.addView(search, slp);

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
                    fillSurahs(QuranData.get(), search.getText().toString());
                }
            });
        }

        search.addTextChangedListener(new android.text.TextWatcher() {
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
