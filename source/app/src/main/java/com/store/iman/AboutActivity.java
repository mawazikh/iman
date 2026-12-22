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

        // بيانات المساجد من OpenStreetMap — الترخيص بيطلب ذكر المصدر والإشارة للـODbL.
        LinearLayout osm = Ui.card(this);
        osm.addView(Ui.heading(this, "بيانات المساجد"));
        TextView credit = Ui.text(this,
                "أسماء المساجد ومواقعها من OpenStreetMap، متاحة تحت رخصة "
                        + "Open Database License (ODbL) — © مساهمو OpenStreetMap",
                12.5f, Ui.TEXT, false);
        credit.setLineSpacing(Ui.dp(this, 3), 1f);
        osm.addView(credit);
        TextView link = Ui.text(this, "openstreetmap.org/copyright", 12.5f, Ui.PRIMARY, false);
        link.setPadding(0, Ui.dp(this, 6), 0, 0);
        link.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://www.openstreetmap.org/copyright")));
                } catch (Throwable ignored) {
                }
            }
        });
        osm.addView(link);
        body.addView(osm);
    }
}
