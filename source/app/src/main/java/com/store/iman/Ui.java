package com.store.iman;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** أدوات بناء الواجهة برمجيًا — بدون أي مكتبات خارجية. */
public class Ui {

    /**
     * الصدقة الجارية — أربع سطور، النص ثابت بالحرف زي ما المستخدم كتبه:
     * مش محل ترجمة ولا تصحيح ولا تعديل.
     */
    public static final String[] SADAQAH = {
            "صدقة جارية",
            "على روح",
            "المرحوم/ أحمد الشرنوبي",
            "المرحومة/ إيمان الأخرس"};

    /**
     * مقاس رمز التشغيل/الإيقاف المرسوم جوّه الزرار (dp) — مصدر واحد للمشغّلين:
     * مشغّل الاستماع QuranPlayerActivity ومشغّل المصحف MushafActivity.
     * إطار الزرار ٤٨dp زي ما هو، والحشو بيتحسب منه: (48 - PLAY_GLYPH_DP) / 2.
     */
    public static final int PLAY_GLYPH_DP = 40;

    /**
     * رمز التشغيل/الإيقاف جوّه دايرة الإذاعة في الرئيسية (الدايرة ٣٦dp): ٢٦dp.
     * نفس الرمزين بتوع المشغّلين — المقاس أصغر لأن الدايرة نفسها أصغر من إطار ٤٨dp.
     */
    public static final int RADIO_GLYPH_DP = 26;

    public static boolean dark;
    public static int BG, CARD, TEXT, MUTED, PRIMARY, ACCENT, DIVIDER;

    /**
     * بلاطات الرئيسية بدرجات التطبيق نفسها (أخضر غامق) — مفيش بنفسجي ولا أزرق ولا برتقالي،
     * عشان الشاشة تبقى من نفس عائلة ألوان شاشتي الصلاة والأذان.
     */
    public static final int[] TILE_COLORS = {
            0xFF12352E, 0xFF17544D, 0xFF1B4A3F, 0xFF14403A,
            0xFF1E5245, 0xFF0F3029, 0xFF20493C, 0xFF164A44
    };

    public static void init(boolean isDark) {
        dark = isDark;
        if (isDark) {
            // نفس قيم التصميم المعتمد لشاشتي الصلاة والأذان بالحرف.
            BG = 0xFF0E2B26;
            CARD = 0xFF12352E;
            TEXT = 0xFFE5DFB6;
            MUTED = 0x99E5DFB6;
            PRIMARY = 0xFFD9BA74;
            ACCENT = 0xFFD9BA74;
            DIVIDER = 0x33D9BA74;
        } else {
            BG = 0xFFF6F4EE;
            CARD = 0xFFFFFFFF;
            TEXT = 0xFF1E2321;
            MUTED = 0xFF6B7370;
            PRIMARY = 0xFF17544D;
            ACCENT = 0xFFC9A45C;
            DIVIDER = 0xFFE3E0D6;
        }
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable bg(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable bgStroke(int color, int strokeColor, float radiusDp, Context c) {
        GradientDrawable d = bg(color, radiusDp, c);
        d.setStroke(dp(c, 1f), strokeColor);
        return d;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    public static TextView heading(Context c, String s) {
        TextView t = text(c, s, 17f, PRIMARY, true);
        t.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return t;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = column(c);
        l.setBackground(bgStroke(CARD, DIVIDER, 14f, c));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 10);
        l.setLayoutParams(lp);
        return l;
    }

    /** مربع اختيار كبير: أيقونة + عنوان + وصف، بنفس شكل مربعات الرئيسية. */
    public static LinearLayout bigChoice(Context c, String title, String sub, int iconRes, int color,
                                         View.OnClickListener click) {
        LinearLayout tile = column(c);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(bg(color, 18f, c));
        int p = dp(c, 12);
        tile.setPadding(p, dp(c, 18), p, dp(c, 18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(c, 150), 1f);
        lp.setMargins(dp(c, 4), 0, dp(c, 4), 0);
        tile.setLayoutParams(lp);

        ImageView icon = new ImageView(c);
        icon.setImageResource(iconRes);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)));

        TextView label = text(c, title, 20f, 0xFFE5DFB6, true);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(c, 10), 0, 0);

        tile.addView(icon);
        tile.addView(label);
        if (sub != null && !sub.isEmpty()) {
            TextView desc = text(c, sub, 11f, 0xD9FFFFFF, false);
            desc.setGravity(Gravity.CENTER);
            desc.setPadding(0, dp(c, 6), 0, 0);
            tile.addView(desc);
            tile.setContentDescription(title + " — " + sub);
        } else {
            tile.setContentDescription(title);
        }
        tile.setOnClickListener(click);
        return tile;
    }

    /** سطر هادي تحت الاختيارات: عنوان + سهم + وصف صغير. */
    public static LinearLayout quietLink(Context c, String title, String desc, View.OnClickListener click) {
        LinearLayout card = card(c);
        LinearLayout row = row(c);
        TextView label = text(c, title, 15f, TEXT, true);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = text(c, "\u2039", 18f, PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(label);
        row.addView(go);
        card.addView(row);
        if (desc != null && !desc.isEmpty()) card.addView(note(c, desc));
        card.setOnClickListener(click);
        return card;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    public static Button button(Context c, String s) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextSize(15f);
        // زرار بسطح الكارت وحدود ونص ذهبي — من نفس لغة الكروت، مش بلوك ذهبي كبير.
        b.setTextColor(PRIMARY);
        b.setBackground(bgStroke(CARD, 0x40D9BA74, 10f, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 8);
        b.setLayoutParams(lp);
        return b;
    }

    /** صف: التسمية على اليمين والقيمة على الشمال. */
    public static LinearLayout valueRow(Context c, String label, String value) {
        LinearLayout r = row(c);
        r.setPadding(0, dp(c, 6), 0, dp(c, 6));
        TextView l = text(c, label, 15f, TEXT, false);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = text(c, value, 15f, PRIMARY, true);
        r.addView(l);
        r.addView(v);
        return r;
    }


    /** سطر مرقّم: الرقم في عمود على اليمين والنص بعده (عشان الرقم مايتقلبش في RTL). */
    public static LinearLayout numberedRow(Context c, String number, String text) {
        LinearLayout row = row(c);
        row.setGravity(Gravity.TOP);
        row.setPadding(0, dp(c, 5), 0, dp(c, 5));

        TextView n = text(c, number, 15f, PRIMARY, true);
        n.setGravity(Gravity.CENTER);
        n.setMinWidth(dp(c, 26));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.leftMargin = dp(c, 10);
        n.setLayoutParams(np);

        TextView t = text(c, text, 15f, TEXT, false);
        t.setLineSpacing(dp(c, 5), 1f);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(n);
        row.addView(t);
        return row;
    }

    public static TextView paragraph(Context c, String s) {
        TextView t = text(c, s, 15f, TEXT, false);
        t.setLineSpacing(dp(c, 5), 1f);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    public static TextView note(Context c, String s) {
        TextView t = text(c, s, 12.5f, MUTED, false);
        t.setLineSpacing(dp(c, 3), 1f);
        t.setPadding(0, dp(c, 6), 0, 0);
        return t;
    }

    public static TextView badge(Context c, String s, int color) {
        TextView t = text(c, s, 12f, 0xFFE5DFB6, true);
        t.setBackground(bg(color, 8f, c));
        t.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }
}
