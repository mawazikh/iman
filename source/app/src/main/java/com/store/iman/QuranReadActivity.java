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
 * وجهة القراءة: اختيار بالسورة أو بالجزء، والمصحف من آخر صفحة.
 * البلاطات بنفس تدرّج شاشة الأذكار (مرجع الألوان) والأيقونات ذهبية ثلاثية الأبعاد.
 */
public class QuranReadActivity extends BaseActivity {

    /** شكل الشاشة: 0 = بلاطتين فوق وكارت المصحف تحت، 1 = المصحف فوق، 2 = المصحف بصف أفقي. */
    public static final String EXTRA_VARIANT = "variant";

    private static final int CREAM = 0xFFE5DFB6;
    private static final int CREAM_SOFT = 0xCCE5DFB6;
    /** «أكمل القراءة» + رقم آخر صفحة محفوظة في التطبيق. */
    private static final String MUSHAF_TITLE = "أكمل القراءة";

    private String mushafSub() {
        int page = prefs == null ? 1 : prefs.getMushafPage();
        if (page < 1) page = 1;
        return "صفحة " + Text.num(page);
    }

    private int variant;

    @Override
    protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        // نفس خلفية شاشة الأذكار/الرئيسية (#0A2822).
        ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0) {
            content.getChildAt(0).setBackgroundColor(0xFF0A2822);
        }
        getWindow().getDecorView().setBackgroundColor(0xFF0A2822);
    }

    @Override
    protected String screenTitle() {
        return "القراءة";
    }

    /** نفس تدرّج بلاطات شاشة الأذكار بالحرف: #1B4B41 → #10302A، حرف 20dp، فريم #3A6B5F. */
    private GradientDrawable tileBg() {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        g.setCornerRadius(Ui.dp(this, 20));
        g.setStroke(Math.max(1, Ui.dp(this, 1)), 0xFF3A6B5F);
        return g;
    }

    private LinearLayout tile(int iconRes, String label, String sub,
                              int iconDp, float labelSp, float subSp) {
        LinearLayout t = Ui.column(this);
        t.setGravity(Gravity.CENTER);
        t.setBackground(tileBg());
        t.setClickable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        t.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, iconDp), Ui.dp(this, iconDp)));

        TextView l = Ui.text(this, label, labelSp, CREAM, true);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, Ui.dp(this, 10), 0, 0);
        t.addView(l);

        if (sub != null) {
            TextView s = Ui.text(this, sub, subSp, CREAM_SOFT, false);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, Ui.dp(this, 6), 0, 0);
            t.addView(s);
            t.setContentDescription(label + " — " + sub);
        } else {
            t.setContentDescription(label);
        }
        return t;
    }

    private View surahTile(int hDp, int iconDp) {
        LinearLayout t = tile(R.drawable.iman_read_surah, "سورة", null, iconDp, 17f, 12f);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(QuranIndexActivity.MODE_READ, QuranIndexActivity.BROWSE_SURAH);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, hDp), 1f);
        lp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private View juzTile(int hDp, int iconDp) {
        LinearLayout t = tile(R.drawable.iman_read_juz2, "جزء", null, iconDp, 17f, 12f);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(QuranIndexActivity.MODE_READ, QuranIndexActivity.BROWSE_JUZ);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, hDp), 1f);
        lp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    /** كارت «أكمل القراءة»: مستطيل من غير أيقونة — العنوان ورقم الصفحة وسهم صغير. */
    private View mushafCard(int hDp, int iconDp, int topMarginDp) {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(tileBg());
        card.setClickable(true);
        int hp = Ui.dp(this, 22);
        card.setPadding(hp, 0, hp, 0);

        LinearLayout texts = Ui.column(this);
        TextView l = Ui.text(this, MUSHAF_TITLE, 19f, CREAM, true);
        texts.addView(l);
        TextView s = Ui.text(this, mushafSub(), 14f, CREAM_SOFT, false);
        s.setPadding(0, Ui.dp(this, 8), 0, 0);
        texts.addView(s);
        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = Ui.text(this, "\u2039", 20f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        card.addView(go);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // من غير EXTRA_PAGE: المصحف بيرجع لآخر صفحة محفوظة
                startActivity(new Intent(QuranReadActivity.this, MushafActivity.class));
            }
        });
        card.setContentDescription(MUSHAF_TITLE + " — " + mushafSub());

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, hDp));
        lp.topMargin = Ui.dp(this, topMarginDp);
        card.setLayoutParams(lp);
        return card;
    }

    @Override
    protected void build(LinearLayout body) {
        variant = getIntent().getIntExtra(EXTRA_VARIANT, 0);

        // الترتيب المعتمد: مربع «سورة» ومربع «جزء» فوق، وكارت «أكمل القراءة» تحتهم بمسافة واضحة.
        LinearLayout row = Ui.row(this);
        row.addView(surahTile(150, 50));
        row.addView(juzTile(150, 50));
        body.addView(row);
        body.addView(mushafCard(78, 0, 16));
    }

    private void open(String mode, String browse) {
        Intent i = new Intent(this, QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, mode);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        startActivity(i);
    }
}
