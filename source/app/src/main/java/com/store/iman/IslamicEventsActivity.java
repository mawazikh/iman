package com.store.iman;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** المناسبات الإسلامية: التواريخ الهجرية ومقابلها الميلادي للسنة الحالية. */
public class IslamicEventsActivity extends BaseActivity {

    private static final String[][] EVENTS = {
            {"١", "محرم", "رأس السنة الهجرية"},
            {"١٠", "محرم", "يوم عاشوراء"},
            {"١٢", "ربيع الأول", "المولد النبوي"},
            {"٢٧", "رجب", "الإسراء والمعراج"},
            {"١", "رمضان", "أول رمضان"},
            {"٢٧", "رمضان", "ليلة القدر (تُتحرّى في العشر الأواخر)"},
            {"١", "شوال", "عيد الفطر"},
            {"٩", "ذو الحجة", "يوم عرفة"},
            {"١٠", "ذو الحجة", "عيد الأضحى"}
    };

    private static final int[][] DATES = {
            {1, 1}, {1, 10}, {3, 12}, {7, 27}, {9, 1}, {9, 27}, {10, 1}, {12, 9}, {12, 10}
    };

    @Override
    protected String screenTitle() {
        return "المناسبات الإسلامية";
    }

    @Override
    protected void build(LinearLayout body) {
        int hYear = HijriDate.parts(System.currentTimeMillis())[0];
        long now = System.currentTimeMillis();

        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "سنة " + Text.num(hYear) + " هـ"));
        body.addView(card);

        long next = -1;
        int nextIndex = -1;
        for (int i = 0; i < DATES.length; i++) {
            long millis = HijriDate.eventMillis(hYear, DATES[i][0], DATES[i][1]);
            if (millis > now && (next < 0 || millis < next)) {
                next = millis;
                nextIndex = i;
            }
        }

        for (int i = 0; i < DATES.length; i++) {
            long millis = HijriDate.eventMillis(hYear, DATES[i][0], DATES[i][1]);
            boolean isNext = i == nextIndex;
            LinearLayout row = Ui.card(this);
            if (isNext) row.setBackground(Ui.bgStroke(Ui.CARD, Ui.PRIMARY, 14f, this));

            LinearLayout top = Ui.row(this);
            TextView name = Ui.text(this, EVENTS[i][2], 16f, isNext ? Ui.PRIMARY : Ui.TEXT, isNext);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(name);
            row.addView(top);

            TextView greg = Ui.note(this, EVENTS[i][0] + " " + EVENTS[i][1] + " " + Text.num(hYear)
                    + " هـ  —  " + HijriDate.gregorianShort(millis));
            row.addView(greg);

            if (isNext) {
                row.addView(Ui.badge(this, "بعد " + Text.span(next - now), Ui.PRIMARY));
            }
            body.addView(row);
        }
    }
}
