package com.store.iman;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** شاشة قسم محتواه لسه بيتحضّر — من غير أي نص ديني ملفّق. */
public class PlaceholderActivity extends BaseActivity {

    public static final String EXTRA_TITLE = "section_title";
    public static final String EXTRA_NOTE = "section_note";

    private String title = "قسم";

    @Override
    protected String screenTitle() {
        String t = getIntent().getStringExtra(EXTRA_TITLE);
        if (t != null) title = t;
        return title;
    }

    @Override
    protected void build(LinearLayout body) {
        String note = getIntent().getStringExtra(EXTRA_NOTE);

        LinearLayout card = Ui.card(this);
        TextView badge = Ui.badge(this, "المحتوى بيتحضّر", Ui.ACCENT);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badge.setLayoutParams(bp);
        badge.setGravity(Gravity.CENTER);

        TextView msg = Ui.paragraph(this, note != null ? note : "المحتوى لسه مش جاهز.");
        msg.setPadding(0, dp(12), 0, 0);

        card.addView(badge);
        card.addView(msg);
        body.addView(card);

        LinearLayout why = Ui.card(this);
        why.addView(Ui.heading(this, "ليه مش موجود دلوقتي"));
        why.addView(Ui.paragraph(this,
                "الشاشة والتنقّل جاهزين، والنص الديني هو اللي ناقص. مفيش أي نص مكتوب من الذاكرة هنا — "
                + "أي محتوى ديني في التطبيق لازم يكون من مصدر موثّق ومرخّص، وإلا يبقى خطر على المستخدم مش خدمة له."));
        body.addView(why);
    }
}
