package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** صفة الحج والعمرة: كارت لكل نسك، وكل واحد يفتح خطواته المرقّمة بمصدرها. */
public class HajjActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "صفة الحج و العمرة";
    }

    @Override
    protected void build(LinearLayout body) {
        body.addView(naskCard("العمرة", "ست خطوات: من الإحرام للتحلل", "umrah",
                Content.UMRAH.length));
        body.addView(naskCard("الحج", "ست خطوات: من التروية لطواف الوداع", "hajj",
                Content.HAJJ_STEPS.length));

        LinearLayout note = Ui.card(this);
        note.addView(Ui.note(this, "الخطوات مختصرة للترتيب، والتفصيل الكامل من كتاب "
                + FiqhData.BOOK + " — " + FiqhData.AUTHOR + " جوه الشاشة."));
        body.addView(note);
    }

    private LinearLayout naskCard(String title, String sub, final String key, int steps) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView label = Ui.text(this, title, 17f, Ui.TEXT, true);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView go = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        go.setTextDirection(View.TEXT_DIRECTION_LTR);
        row.addView(label);
        row.addView(go);
        card.addView(row);
        card.addView(Ui.note(this, sub + " — " + Text.num(steps) + " خطوات"));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(HajjActivity.this, HajjStepsActivity.class);
                i.putExtra(HajjStepsActivity.EXTRA_NASK, key);
                startActivity(i);
            }
        });
        return card;
    }
}
