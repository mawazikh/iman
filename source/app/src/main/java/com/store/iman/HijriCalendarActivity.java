package com.store.iman;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** التقويم الهجري: شبكة الشهر + تفاصيل اليوم. */
public class HijriCalendarActivity extends BaseActivity {

    private int hYear;
    private int hMonth;
    private LinearLayout gridBox;
    private TextView monthLabel;
    private LinearLayout detailBox;
    private long selected;

    @Override
    protected String screenTitle() {
        return "التقويم الهجري";
    }

    @Override
    protected void build(LinearLayout body) {
        int[] now = HijriDate.parts(System.currentTimeMillis());
        hYear = now[0];
        hMonth = now[1];
        selected = System.currentTimeMillis();

        // في الواجهة العربي (RTL) أول عنصر في الصف بيتحط على اليمين:
        // يمين = الشهر الجاي، شمال = الشهر اللي فات.
        LinearLayout nav = Ui.row(this);
        TextView leftBtn = chevron("‹", "الشهر اللي فات");
        TextView rightBtn = chevron("›", "الشهر الجاي");
        monthLabel = Ui.text(this, "", 18f, Ui.TEXT, true);
        monthLabel.setGravity(Gravity.CENTER);
        monthLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(rightBtn);
        nav.addView(monthLabel);
        nav.addView(leftBtn);
        body.addView(nav);

        gridBox = Ui.column(this);
        body.addView(gridBox);

        detailBox = Ui.column(this);
        body.addView(detailBox);

        rightBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shift(1);
            }
        });
        leftBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shift(-1);
            }
        });

        renderMonth();
        renderDetail(selected);
    }

    /**
     * سهم تنقّل باتجاه ثابت: الحرفين U+2039/U+203A من الحروف اللي بتتعكس في الواجهة العربي،
     * فبنثبّت اتجاه النص LTR عشان السهم يفضل شكله زي ما هو مكتوب.
     */
    private TextView chevron(String glyph, String label) {
        TextView t = Ui.text(this, glyph, 26f, Ui.PRIMARY, true);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setPadding(dp(14), 0, dp(14), 0);
        t.setContentDescription(label);
        return t;
    }

    private void shift(int delta) {
        hMonth += delta;
        if (hMonth < 1) {
            hMonth = 12;
            hYear--;
        } else if (hMonth > 12) {
            hMonth = 1;
            hYear++;
        }
        renderMonth();
    }

    private void renderMonth() {
        gridBox.removeAllViews();
        long start = HijriDate.startOfMonth(hYear, hMonth);
        int days = HijriDate.daysInMonth(hYear, hMonth);
        monthLabel.setText(HijriDate.monthLabel(hYear, hMonth));
        monthLabel.setContentDescription(HijriDate.gregorianMonthRange(start, days));

        LinearLayout header = Ui.row(this);
        for (int i = 0; i < 7; i++) {
            TextView d = Ui.text(this, HijriDate.WEEKDAYS_SHORT[i], 12f, Ui.MUTED, true);
            d.setGravity(Gravity.CENTER);
            d.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            header.addView(d);
        }
        gridBox.addView(header);

        int offset = HijriDate.weekStartOffset(start);
        LinearLayout row = null;
        int cell = 0;
        for (int i = 0; i < offset; i++) {
            if (cell % 7 == 0) {
                row = Ui.row(this);
                gridBox.addView(row);
            }
            row.addView(blank());
            cell++;
        }
        for (int d = 1; d <= days; d++) {
            if (cell % 7 == 0) {
                row = Ui.row(this);
                gridBox.addView(row);
            }
            final long millis = HijriDate.hijriToMillis(hYear, hMonth, d);
            row.addView(cell(d, millis));
            cell++;
        }
        while (cell % 7 != 0) {
            row.addView(blank());
            cell++;
        }
    }

    private View blank() {
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        v.setLayoutParams(lp);
        return v;
    }

    private View cell(final int day, final long millis) {
        boolean isToday = HijriDate.parts(System.currentTimeMillis())[2] == day
                && HijriDate.parts(System.currentTimeMillis())[1] == hMonth
                && HijriDate.parts(System.currentTimeMillis())[0] == hYear;

        LinearLayout c = Ui.column(this);
        c.setGravity(Gravity.CENTER);
        c.setBackground(isToday
                ? Ui.bg(Ui.PRIMARY, 10f, this)
                : Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 10f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        c.setLayoutParams(lp);

        TextView h = Ui.text(this, Text.num(day), 16f, isToday ? 0xFFE5DFB6 : Ui.TEXT, true);
        h.setGravity(Gravity.CENTER);
        TextView g = Ui.text(this, Text.num(gregorianDay(millis)), 10f,
                isToday ? 0xCCFFFFFF : Ui.MUTED, false);
        g.setGravity(Gravity.CENTER);
        c.addView(h);
        c.addView(g);

        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selected = millis;
                renderDetail(millis);
            }
        });
        return c;
    }

    private int gregorianDay(long millis) {
        Calendar g = Calendar.getInstance();
        g.setTimeInMillis(millis);
        return g.get(Calendar.DAY_OF_MONTH);
    }

    private void renderDetail(long millis) {
        detailBox.removeAllViews();
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, HijriDate.format(millis)));
        card.addView(Ui.valueRow(this, "بالميلادي", HijriDate.gregorianShort(millis)));

        PrayerTimes pt = PrayerTimes.compute(millisToCalendar(millis), prefs.getLat(), prefs.getLon());
        for (int i = 0; i < 6; i++) {
            card.addView(Ui.divider(this));
            card.addView(Ui.valueRow(this, PrayerTimes.NAMES[i], pt.formatted(i)));
        }
        detailBox.addView(card);
    }

    private Calendar millisToCalendar(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c;
    }
}
