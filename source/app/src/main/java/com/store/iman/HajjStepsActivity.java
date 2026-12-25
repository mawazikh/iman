package com.store.iman;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** خطوات نسك واحد مرقّمة، وتحتها المصدر وتفصيله من فقه السنة. */
public class HajjStepsActivity extends BaseActivity {

    public static final String EXTRA_NASK = "nask";

    private String key = "hajj";

    @Override
    protected String screenTitle() {
        String k = getIntent().getStringExtra(EXTRA_NASK);
        if (k != null) key = k;
        return "umrah".equals(key) ? "خطوات العمرة" : "خطوات الحج";
    }

    @Override
    protected void build(LinearLayout body) {
        boolean umrah = "umrah".equals(key);
        String[] steps = umrah ? Content.UMRAH : Content.HAJJ_STEPS;

        LinearLayout head = Ui.card(this);
        head.addView(Ui.heading(this, umrah ? "العمرة" : "الحج"));
        head.addView(Ui.note(this, "الخطوات بترتيبها، وكل خطوة في كارت لوحدها."));
        body.addView(head);

        for (int i = 0; i < steps.length; i++) {
            body.addView(stepCard(i + 1, steps[i]));
        }

        LinearLayout src = Ui.card(this);
        src.addView(Ui.heading(this, "المصدر"));
        src.addView(Ui.note(this, FiqhData.BOOK + " — " + FiqhData.AUTHOR
                + "، «كيفية أداء الحج» ص ٧٤٤، و«العمرة» ص ٧٣٩."));
        src.addView(Ui.note(this, "النص الكامل زي ما هو في الكتاب، من غير أي شرح مضاف."));
        Button open = Ui.button(this, "افتح التفصيل من " + FiqhData.BOOK);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(HajjStepsActivity.this, FiqhTopicActivity.class);
                i.putExtra(FiqhTopicActivity.EXTRA_CHAPTER, 7);
                i.putExtra(FiqhTopicActivity.EXTRA_TOPIC, 58);
                startActivity(i);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        src.addView(open, lp);
        body.addView(src);
    }

    private LinearLayout stepCard(int n, String text) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);

        TextView num = Ui.text(this, Text.ar(String.valueOf(n)), 14f, Ui.PRIMARY, true);
        num.setGravity(Gravity.CENTER);
        int d = dp(30);
        android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
        ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ring.setColor(0x00000000);
        ring.setStroke(Math.max(1, dp(1)), 0xFFD9BA74);
        num.setBackground(ring);
        num.setLayoutParams(new LinearLayout.LayoutParams(d, d));
        row.addView(num);

        TextView bodyText = Ui.text(this, text, 15f, Ui.TEXT, false);
        bodyText.setLineSpacing(dp(4), 1f);
        bodyText.setPaddingRelative(dp(10), 0, 0, 0);
        bodyText.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(bodyText);

        card.addView(row);
        return card;
    }
}
