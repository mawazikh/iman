package com.store.iman;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشة توضيحية قصيرة قبل كل صلاحية: سطرين بالكتير يقولوا ليه محتاجينها،
 * وزرار واحد بيفتح شاشة النظام، ولينك «مش دلوقتي».
 */
public class PermsIntroActivity extends BaseActivity {

    public static final String EXTRA_STEP = "step";

    private String step = PermsFlow.STEP_NOTIF;

    @Override
    protected String screenTitle() {
        return "قبل ما نبدأ";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        String s = getIntent() == null ? null : getIntent().getStringExtra(EXTRA_STEP);
        if (s != null && s.length() > 0) step = s;
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void build(LinearLayout body) {
        TextView title = Ui.heading(this, PermsFlow.title(step));
        body.addView(title);

        TextView why = Ui.paragraph(this, PermsFlow.reason(step));
        why.setPadding(0, dp(6), 0, dp(14));
        body.addView(why);

        Button go = Ui.button(this, PermsFlow.confirmLabel(step));
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PermsFlow.request(PermsIntroActivity.this, step);
                finish();
            }
        });
        body.addView(go);

        // «مش دلوقتي»: نص هادي في النص من غير سهم ولا إطار.
        TextView later = Ui.text(this, "مش دلوقتي", 14f, Ui.MUTED, false);
        later.setGravity(android.view.Gravity.CENTER);
        later.setPadding(0, dp(16), 0, dp(8));
        later.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PermsFlow.skip(PermsIntroActivity.this, step);
                finish();
            }
        });
        body.addView(later);
    }

    /** الرجوع = تأجيل، مش تعليق التطبيق. */
    @Override
    protected void goBack() {
        PermsFlow.skip(this, step);
        finish();
    }
}
