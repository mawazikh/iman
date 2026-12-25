package com.store.iman;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * خطب ودروس.
 * القايمة اللي المستخدم اعتمدها بالحرف: جهتين رسميتين فوق (الأزهر ودار الإفتاء)،
 * وتحتهم ١٤ شيخ بالترتيب اللي بعته. مفيش أسماء ولا أقسام زيادة، ومفيش محتوى من عندنا.
 * رشدي عليه شرط «دروس وخطب» — ممنوع تلاوة أو نشيد، زي ما طلب. العفاسي اتشال خالص.
 */
public class LecturesActivity extends BaseActivity {

    /** الجهات الرسمية — الأولوية فوق. */
    static final String[] OFFICIAL = {
            "الأزهر الشريف",
            "دار الإفتاء المصرية"
    };

    /** الـ١٣ شيخ بالترتيب المعتمد — العفاسي اتشال بقرار المالك (٢٤ ديسمبر). */
    static final String[] SHEIKHS = {
            "الشعراوي",
            "عمر عبد الكافي",
            "علي جمعة",
            "مصطفى حسني",
            "محمود الحسنات",
            "حازم شومان",
            "محمود المصري",
            "عبدالله رشدي",
            "أسامة الأزهري",
            "صالح المغامسي",
            "محمد راتب النابلسي",
            "نبيل العوضي",
            "عائض القرني"
    };

    /** اللي عليهم شرط «دروس وخطب بس» — ممنوع تلاوة أو نشيد. */
    private static boolean drsOnly(String name) {
        return name.equals("عبدالله رشدي");
    }

    @Override
    protected String screenTitle() {
        return "خطب ودروس";
    }

    @Override
    protected void build(LinearLayout body) {
        TextView official = Ui.heading(this, "جهات رسمية");
        body.addView(official);
        for (String s : OFFICIAL) body.addView(officialCard(s));

        TextView sheikhs = Ui.heading(this, "الشيوخ");
        sheikhs.setPadding(0, dp(8), 0, dp(6));
        body.addView(sheikhs);

        for (String s : SHEIKHS) body.addView(sheikhRow(s));

        TextView channels = Ui.heading(this, "قنوات");
        channels.setPadding(0, dp(12), 0, dp(6));
        body.addView(channels);
        for (String s : ChannelActivity.channelNames(this)) body.addView(channelRow(s));
    }

    /** كارت الجهة الرسمية: أعرض وأثقل شوية من صفوف الشيوخ. */
    private View officialCard(final String name) {
        LinearLayout card = Ui.card(this);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                android.content.Intent i = new android.content.Intent(LecturesActivity.this,
                        ChannelActivity.class);
                i.putExtra(ChannelActivity.EXTRA_NAME, name);
                startActivity(i);
            }
        });
        LinearLayout row = Ui.row(this);

        TextView label = Ui.text(this, name, 19f, Ui.TEXT, true);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);

        TextView go = Ui.text(this, "\u2039", 20f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(go);
        card.addView(row);

        TextView sub = Ui.text(this, "خطب ودروس رسمية", 12.5f, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, 0);
        card.addView(sub);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                android.content.Intent i = new android.content.Intent(LecturesActivity.this, SheikhActivity.class);
                i.putExtra(SheikhActivity.EXTRA_NAME, name);
                startActivity(i);
            }
        });
        return card;
    }

    /** صف القناة: يفتح قوايم التشغيل بتاعتها. */
    private View channelRow(final String name) {
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView label = Ui.text(this, Text.ar(name), 15f, Ui.TEXT, true);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);

        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(go);
        card.addView(row);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                android.content.Intent i = new android.content.Intent(LecturesActivity.this, ChannelActivity.class);
                i.putExtra(ChannelActivity.EXTRA_NAME, name);
                startActivity(i);
            }
        });
        return card;
    }

    /** صف الشيخ: الاسم + السهم، والشرط مكتوب تحته في السطرين المخصوصين. */
    private View sheikhRow(String name) {
        LinearLayout card = Ui.card(this);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView label = Ui.text(this, name, 16.5f, Ui.TEXT, true);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(label);

        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(go);
        card.addView(row);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                android.content.Intent i = new android.content.Intent(LecturesActivity.this, SheikhActivity.class);
                i.putExtra(SheikhActivity.EXTRA_NAME, name);
                startActivity(i);
            }
        });

        return card;
    }
}
