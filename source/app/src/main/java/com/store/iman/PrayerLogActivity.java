package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** تتبع الصلوات: تسجيل يومي لآخر ٧ أيام. */
public class PrayerLogActivity extends BaseActivity {

    private SharedPreferences store;
    private LinearLayout daysBox;

    @Override
    protected String screenTitle() {
        return "تتبع الصلوات";
    }

    @Override
    protected void build(LinearLayout body) {
        store = getSharedPreferences("islami_log", Context.MODE_PRIVATE);

        LinearLayout todayCard = Ui.card(this);
        todayCard.addView(Ui.heading(this, "النهاردة"));
        final String key = key(0);
        int mask = store.getInt(key, 0);
        for (int i = 0; i < 6; i++) {
            if (i == PrayerTimes.SUNRISE) continue;
            final int index = i;
            CheckBox c = new CheckBox(this);
            c.setText(PrayerTimes.NAMES[i] + "  —  " + todayTime(i));
            c.setTextSize(15f);
            c.setTextColor(Ui.TEXT);
            c.setChecked((mask & (1 << i)) != 0);
            c.setPadding(0, dp(4), 0, dp(4));
            c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton b, boolean checked) {
                    int m = store.getInt(key, 0);
                    if (checked) {
                        m |= (1 << index);
                    } else {
                        m &= ~(1 << index);
                    }
                    store.edit().putInt(key, m).apply();
                    renderDays();
                }
            });
            todayCard.addView(c);
        }
        body.addView(todayCard);

        daysBox = Ui.column(this);
        body.addView(daysBox);

        renderDays();
    }

    private String todayTime(int index) {
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(), prefs.getLat(), prefs.getLon());
        return pt.formatted(index);
    }

    private String key(int daysAgo) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return "d_" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(c.getTimeInMillis()));
    }

    private void renderDays() {
        if (daysBox == null) return;
        daysBox.removeAllViews();

        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "آخر ٧ أيام"));

        for (int d = 0; d < 7; d++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, -d);
            int mask = store.getInt(key(d), 0);
            int done = 0;
            for (int i = 0; i < 6; i++) {
                if (i == PrayerTimes.SUNRISE) continue;
                if ((mask & (1 << i)) != 0) done++;
            }
            card.addView(Ui.divider(this));
            LinearLayout row = Ui.row(this);
            TextView name = Ui.text(this, d == 0 ? "النهاردة" : HijriDate.format(c.getTimeInMillis()),
                    13f, Ui.TEXT, false);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout dots = Ui.row(this);
            for (int i = 0; i < 5; i++) {
                View dot = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(14), dp(14));
                lp.setMargins(dp(2), 0, dp(2), 0);
                dot.setLayoutParams(lp);
                int bit = bitForSlot(i);
                dot.setBackground(Ui.bg((mask & (1 << bit)) != 0 ? Ui.PRIMARY : Ui.DIVIDER, 7f, this));
                dots.addView(dot);
            }
            TextView score = Ui.text(this, Text.num(done) + " من " + Text.num(5), 13f, Ui.PRIMARY, true);
            score.setPadding(dp(8), 0, 0, 0);

            row.addView(name);
            row.addView(dots);
            row.addView(score);
            card.addView(row);
        }
        daysBox.addView(card);
    }

    private int bitForSlot(int slot) {
        int[] order = {0, 2, 3, 4, 5};
        return order[slot];
    }
}
