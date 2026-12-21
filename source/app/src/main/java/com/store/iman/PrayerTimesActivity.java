package com.store.iman;

import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** شاشة مواقيت الصلاة: الصلاة القادمة، العدّاد، جدول اليوم. */
public class PrayerTimesActivity extends BaseActivity {

    private PrayerTimes today;
    private PrayerTimes tomorrow;
    private LinearLayout timesBox;
    private TextView nextName, nextTime, countdown;
    private int highlight = -1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateNext();
            handler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected String screenTitle() {
        return "مواقيت الصلاة";
    }

    @Override
    protected void build(LinearLayout body) {
        body.addView(headerCard());
        body.addView(nextCard());

        LinearLayout times = Ui.card(this);
        times.addView(Ui.heading(this, "مواقيت اليوم"));
        timesBox = Ui.column(this);
        times.addView(timesBox);
        body.addView(times);

        compute();
        fillTimes();
        updateNext();
        handler.postDelayed(ticker, 1000L);
    }

    private View headerCard() {
        LinearLayout card = Ui.card(this);
        card.setBackground(Ui.bg(Ui.PRIMARY, 16f, this));
        TextView hijri = Ui.text(this, HijriDate.format(System.currentTimeMillis()), 18f, 0xFFFFFFFF, true);
        TextView greg = Ui.text(this, HijriDate.gregorianShort(System.currentTimeMillis()), 13f, 0xDDFFFFFF, false);
        greg.setPadding(0, dp(3), 0, 0);
        TextView loc = Ui.text(this, "الموقع: " + prefs.getLocationLabel(), 13f, 0xDDFFFFFF, false);
        loc.setPadding(0, dp(3), 0, 0);
        card.addView(hijri);
        card.addView(greg);
        card.addView(loc);
        return card;
    }

    private View nextCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "الصلاة القادمة", 13f, Ui.MUTED, false));
        nextName = Ui.text(this, "", 22f, Ui.PRIMARY, true);
        nextName.setPadding(0, dp(2), 0, 0);
        nextTime = Ui.text(this, "", 26f, Ui.TEXT, true);
        countdown = Ui.text(this, "", 15f, Ui.MUTED, false);
        countdown.setPadding(0, dp(4), 0, 0);
        card.addView(nextName);
        card.addView(nextTime);
        card.addView(countdown);
        return card;
    }

    private void compute() {
        TimeZone tz = TimeZone.getDefault();
        Calendar day = Calendar.getInstance(tz);
        today = PrayerTimes.compute(day, prefs.getLat(), prefs.getLon(), PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
        Calendar nd = (Calendar) day.clone();
        nd.add(Calendar.DAY_OF_YEAR, 1);
        tomorrow = PrayerTimes.compute(nd, prefs.getLat(), prefs.getLon(), PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
    }

    private void fillTimes() {
        if (timesBox == null || today == null) return;
        timesBox.removeAllViews();
        for (int i = 0; i < 6; i++) {
            LinearLayout row = Ui.row(this);
            row.setPadding(dp(6), dp(8), dp(6), dp(8));
            if (i == highlight) {
                row.setBackground(Ui.bg(0x1417544D, 8f, this));
            }
            TextView name = Ui.text(this, PrayerTimes.NAMES[i], 16f,
                    i == highlight ? Ui.PRIMARY : Ui.TEXT, i == highlight);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView time = Ui.text(this, today.formatted(i), 16f,
                    i == highlight ? Ui.PRIMARY : Ui.TEXT, true);
            row.addView(name);
            row.addView(time);
            timesBox.addView(row);
            if (i < 5) timesBox.addView(Ui.divider(this));
        }
    }

    private void updateNext() {
        if (today == null) return;
        long now = System.currentTimeMillis();
        int index = -1;
        PrayerTimes source = null;
        for (int i = 0; i < 6; i++) {
            if (i == PrayerTimes.SUNRISE) continue;
            if (today.timeMillis[i] > now) {
                index = i;
                source = today;
                break;
            }
        }
        if (index < 0) {
            index = PrayerTimes.FAJR;
            source = tomorrow;
        }
        nextName.setText(PrayerTimes.NAMES[index]);
        nextTime.setText(source.formatted(index));
        countdown.setText("بعد " + Text.duration(source.timeMillis[index] - now));
        if (index != highlight) {
            highlight = index;
            fillTimes();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }
}
