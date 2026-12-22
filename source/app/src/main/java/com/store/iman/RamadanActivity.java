package com.store.iman;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** إمساكية رمضان: السحور والإفطار والعدّاد. */
public class RamadanActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "إمساكية رمضان";
    }

    @Override
    protected void build(LinearLayout body) {
        long now = System.currentTimeMillis();
        int[] today = HijriDate.parts(now);
        int hYear = today[0];
        int dayOfRamadan = today[1] == 9 ? today[2] : 0;

        LinearLayout head = Ui.card(this);
        head.setBackground(Ui.bg(Ui.PRIMARY, 16f, this));
        String title = dayOfRamadan > 0
                ? "اليوم " + Text.num(dayOfRamadan) + " من رمضان"
                : "لسه مش رمضان";
        head.addView(Ui.text(this, title, 20f, 0xFFE5DFB6, true));
        long ramadanStart = HijriDate.eventMillis(hYear, 9, 1);
        if (ramadanStart + 30L * 86400000L < now) {
            ramadanStart = HijriDate.eventMillis(hYear + 1, 9, 1);
        }
        if (dayOfRamadan == 0) {
            long diff = ramadanStart - now;
            head.addView(Ui.text(this, "فاضل " + Text.span(diff) + " على أول رمضان",
                    14f, 0xDDFFFFFF, false));
        }
        body.addView(head);

        Calendar cal = Calendar.getInstance();
        PrayerTimes pt = PrayerTimes.compute(cal, prefs.getLat(), prefs.getLon());

        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "النهاردة"));
        card.addView(Ui.valueRow(this, "السحور (قبل الفجر " + Text.num(prefs.getSuhoorMinutes()) + " دقيقة)",
                Text.time(pt.timeMillis[PrayerTimes.FAJR] - prefs.getSuhoorMinutes() * 60000L, pt.timeZone)));
        card.addView(Ui.divider(this));
        card.addView(Ui.valueRow(this, "الفجر", pt.formatted(PrayerTimes.FAJR)));
        card.addView(Ui.divider(this));
        card.addView(Ui.valueRow(this, "الشروق", pt.formatted(PrayerTimes.SUNRISE)));
        card.addView(Ui.divider(this));
        card.addView(Ui.valueRow(this, "الظهر", pt.formatted(PrayerTimes.DHUHR)));
        card.addView(Ui.divider(this));
        card.addView(Ui.valueRow(this, "العصر", pt.formatted(PrayerTimes.ASR)));
        card.addView(Ui.divider(this));
        card.addView(Ui.valueRow(this, "المغرب (الإفطار)", pt.formatted(PrayerTimes.MAGHRIB)));
        card.addView(Ui.divider(this));
        card.addView(Ui.valueRow(this, "العشاء", pt.formatted(PrayerTimes.ISHA)));
        body.addView(card);

        // الإمساكية: الشهر كله (٢٩ أو ٣٠ يوم) مش أول ٧ أيام بس.
        // parts بترجّع [السنة، الشهر، اليوم]
        int[] ramadan = HijriDate.parts(ramadanStart);
        int days = HijriDate.daysInMonth(ramadan[0], ramadan[1]);
        String todayKey = HijriDate.todayKey();

        LinearLayout table = Ui.card(this);
        table.addView(Ui.heading(this, "إمساكية رمضان " + Text.num(ramadan[0])));
        for (int i = 0; i < days; i++) {
            long day = ramadanStart + (long) i * 86400000L;
            Calendar d = Calendar.getInstance();
            d.setTimeInMillis(day);
            PrayerTimes p = PrayerTimes.compute(d, prefs.getLat(), prefs.getLon());
            boolean isToday = todayKey.equals(HijriDate.key(day));
            table.addView(Ui.divider(this));
            LinearLayout row = Ui.row(this);
            TextView left = Ui.text(this, Text.num(i + 1) + " رمضان", 13f,
                    isToday ? Ui.PRIMARY : Ui.TEXT, isToday);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView right = Ui.text(this, "فجر " + p.formatted(PrayerTimes.FAJR)
                    + " — مغرب " + p.formatted(PrayerTimes.MAGHRIB), 12f, Ui.PRIMARY, false);
            row.addView(left);
            row.addView(right);
            table.addView(row);
        }

        // المواعيد دي حساب، مش تأكيد رؤية.
        table.addView(Ui.divider(this));
        TextView note = Ui.note(this,
                "المواعيد محسوبة حسب إعدادات موقعك والتاريخ الهجري في التطبيق، "
                + "ومش تأكيد رؤية. بداية الشهر ممكن تختلف يوم واحد عن الحساب حسب رؤية الهلال في بلدك.");
        note.setPadding(0, dp(10), 0, dp(4));
        table.addView(note);
        body.addView(table);

    }

    private Calendar nextDay(Calendar base) {
        Calendar c = (Calendar) base.clone();
        c.add(Calendar.DAY_OF_YEAR, 1);
        return c;
    }
}
