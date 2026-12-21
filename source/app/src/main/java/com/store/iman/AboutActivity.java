package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

/** عن التطبيق: الاسم والإصدار. */
public class AboutActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "عن التطبيق";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "إيمان"));
        card.addView(Ui.valueRow(this, "الإصدار", BuildConfig.VERSION_NAME));
        body.addView(card);

        // الصدقة الجارية: أربع سطور في الوسط، الأولى أبرز من التلاتة التانية.
        LinearLayout sadaqah = Ui.card(this);
        for (int i = 0; i < Ui.SADAQAH.length; i++) {
            TextView line = i == 0
                    ? Ui.text(this, Ui.SADAQAH[i], 17f, Ui.PRIMARY, true)
                    : Ui.text(this, Ui.SADAQAH[i], 15f, Ui.TEXT, false);
            line.setGravity(android.view.Gravity.CENTER);
            line.setPadding(0, Ui.dp(this, i == 0 ? 2 : 3), 0, Ui.dp(this, i == 0 ? 6 : 3));
            sadaqah.addView(line);
        }
        body.addView(sadaqah);
    }
}
