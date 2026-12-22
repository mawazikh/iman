package com.store.iman;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** المسبحة: عدّاد بسيط بأهداف ٣٣ و٩٩ و١٠٠. */
public class TasbihActivity extends BaseActivity {

    private int count = 0;
    private int target = 33;
    private TextView counter;
    private TextView hint;

    /** مفتاح اليوم — العدّاد بيتحفظ ويتصفّر مع بداية يوم جديد. */
    private String dayKey() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.YEAR) * 400 + "_" + c.get(java.util.Calendar.DAY_OF_YEAR);
    }

    private void save() {
        if (prefs != null) prefs.setTasbihCount(dayKey(), count);
    }

    @Override
    protected String screenTitle() {
        return "المسبحة";
    }

    @Override
    protected void build(LinearLayout body) {
        if (prefs != null) count = prefs.getTasbihCount(dayKey());
        LinearLayout card = Ui.card(this);
        card.setGravity(Gravity.CENTER);

        counter = Ui.text(this, "٠ من ٣٣", 52f, Ui.PRIMARY, true);
        counter.setGravity(Gravity.CENTER);
        counter.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        hint = Ui.text(this, "", 14f, Ui.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        card.addView(counter);
        card.addView(hint);
        body.addView(card);

        Button add = Ui.button(this, "سبّح");
        add.setTextSize(18f);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                count++;
                save();
                update();
            }
        });
        body.addView(add);

        LinearLayout targets = Ui.row(this);
        targets.addView(targetButton("٣٣", 33));
        targets.addView(targetButton("٩٩", 99));
        targets.addView(targetButton("١٠٠", 100));
        body.addView(targets);

        Button reset = Ui.button(this, "تصفير");
        reset.setBackground(Ui.bgStroke(Ui.CARD, Ui.PRIMARY, 10f, this));
        reset.setTextColor(Ui.PRIMARY);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                count = 0;
                save();
                update();
            }
        });
        body.addView(reset);

        update();
    }

    private View targetButton(String label, final int value) {
        // TextView مش Button: زر أندرويد الافتراضي بيجيب حشو وحد أدنى للارتفاع من الثيم،
        // وده اللي كان بيخلي الحد العلوي والسفلي للمربع يتقصّوا جوه الصف.
        android.widget.TextView b = Ui.text(this, label, 15f, Ui.PRIMARY, false);
        b.setGravity(android.view.Gravity.CENTER);
        b.setBackground(Ui.bgStroke(Ui.CARD, Ui.PRIMARY, 10f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        lp.setMargins(dp(4), dp(6), dp(4), dp(6));
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                target = value;
                count = 0;
                save();
                update();
            }
        });
        return b;
    }

    private void update() {
        counter.setText(Text.num(count) + " من " + Text.num(target));
        int cycles = target == 0 ? 0 : count / target;
        hint.setText(cycles > 0 ? "خلّصت " + Text.num(cycles) + " دورة كاملة" : "اضغط «سبّح» لما تقول الذكر");
    }
}
