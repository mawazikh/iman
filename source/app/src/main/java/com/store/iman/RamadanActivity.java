package com.store.iman;

import android.view.View;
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

    /** صياغة فصحى لعدد الأيام بمطابقة العدد: يوم واحد / يومان / أيام / يومًا. */
    private static String daysFormal(long millis) {
        long days = (Math.max(0, millis) + 86399999L) / 86400000L;
        if (days <= 0) return Text.duration(millis);
        if (days == 1) return "يوم واحد";
        if (days == 2) return "يومان";
        if (days <= 10) return Text.num((int) days) + " أيام";
        return Text.num((int) days) + " يومًا";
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
                : "لم يبدأ شهر رمضان بعد";
        head.addView(Ui.text(this, title, 20f, 0xFFE5DFB6, true));
        long ramadanStart = HijriDate.eventMillis(hYear, 9, 1);
        if (ramadanStart + 30L * 86400000L < now) {
            ramadanStart = HijriDate.eventMillis(hYear + 1, 9, 1);
        }
        if (dayOfRamadan == 0) {
            long diff = ramadanStart - now;
            head.addView(Ui.text(this, "يتبقى " + daysFormal(diff) + " على أول أيام رمضان",
                    14f, 0xDDFFFFFF, false));
        }
        body.addView(head);

        Calendar cal = Calendar.getInstance();
        PrayerTimes pt = PrayerTimes.compute(cal, prefs.getLat(), prefs.getLon());

        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "اليوم"));
        card.addView(Ui.valueRow(this, "السحور (قبل الفجر بـ" + Text.num(prefs.getSuhoorMinutes()) + " دقيقة)",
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

        // الإمساكية: جدول الشهر كله — يوم في كل صف بنفس أعمدة الإمساكية المطبوعة:
        // اليوم، التاريخ الهجري، الفجر، الشروق، السحور، الظهر، العصر، المغرب، العشاء.
        int[] ramadan = HijriDate.parts(ramadanStart);
        int days = HijriDate.daysInMonth(ramadan[0], ramadan[1]);
        String todayKey = HijriDate.todayKey();

        LinearLayout table = Ui.card(this);
        table.setPadding(dp(6), dp(8), dp(6), dp(8));
        table.addView(Ui.heading(this, "إمساكية رمضان " + Text.num(ramadan[0]) + " هـ"));

        // الأعمدة بتتحسب من العرض المتاح بالبكسل فعلاً (بعد هامش الصفحة وهامش الكارت)،
        // عشان الجدول ما يخرجش عن الشاشة على أي جهاز.
        int avail = getResources().getDisplayMetrics().widthPixels - 2 * dp(14) - 2 * dp(6);
        COL_DAY = Math.round(avail * 0.125f);
        COL_DATE = Math.round(avail * 0.135f);
        COL_TIME = (avail - COL_DAY - COL_DATE) / 7;

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        grid.addView(headerRow());
        for (int i = 0; i < days; i++) {
            long day = ramadanStart + (long) i * 86400000L;
            Calendar d = Calendar.getInstance();
            d.setTimeInMillis(day);
            PrayerTimes p = PrayerTimes.compute(d, prefs.getLat(), prefs.getLon());
            grid.addView(dayRow(d, i + 1, p, todayKey.equals(HijriDate.key(day))));
        }
        table.addView(grid);

        table.addView(Ui.note(this, "عمود السحور = الفجر ناقص " + Text.num(prefs.getSuhoorMinutes())
                + " دقيقة (إعداد السحور في التطبيق)."));

        // المواعيد دي حساب، مش تأكيد رؤية.
        table.addView(Ui.divider(this));
        TextView note = Ui.note(this,
                "المواعيد محسوبة وفق إعدادات الموقع والتقويم الهجري في التطبيق، "
                + "وهي حساب تقديري وليست تأكيدًا لرؤية الهلال؛ "
                + "وقد تختلف بداية الشهر يومًا واحدًا عن هذا الحساب بحسب رؤية الهلال في بلدك.");
        note.setPadding(0, dp(10), 0, dp(4));
        table.addView(note);
        body.addView(table);

    }

    /** عرض الأعمدة بالمقاس التصميمي (٦٧٢ = عرض الشاشة). */
    private int COL_DAY = 74;
    private int COL_DATE = 80;
    private int COL_TIME = 63;
    private static final int GREEN = 0xFF17544D;
    private static final int CREAM = 0xFFE5DFB6;
    private static final int GOLD = 0xFFD9BA74;

    private static final String[] WEEKDAYS = {
            "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };

    private static final String[] TIME_COLUMNS = {
            "الفجر", "الشروق", "السحور", "الظهر", "العصر", "المغرب", "العشاء"
    };

    private TextView cell(String text, int widthPx, float sp, int color, boolean bold, int lines) {
        TextView tv = Ui.text(this, text, sp, color, bold);
        tv.setLayoutParams(new LinearLayout.LayoutParams(widthPx,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setMaxLines(lines);
        tv.setSingleLine(lines == 1);
        tv.setEllipsize(null);
        return tv;
    }

    /** صف العناوين: أخضر التطبيق ونص كريمي/ذهبي. */
    private View headerRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setBackgroundColor(GREEN);
        row.setPadding(0, dp(6), 0, dp(6));
        row.addView(cell("اليوم", COL_DAY, 10f, CREAM, true, 1));
        row.addView(cell("التاريخ الهجري", COL_DATE, 9f, CREAM, true, 2));
        for (String h : TIME_COLUMNS) {
            row.addView(cell(h, COL_TIME, 10f, GOLD, true, 1));
        }
        return row;
    }

    /** صف يوم: الفجر، الشروق، السحور، الظهر، العصر، المغرب، العشاء. */
    private View dayRow(Calendar d, int ramadanDay, PrayerTimes p, boolean isToday) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(0, dp(5), 0, dp(5));
        if (isToday) {
            row.setBackgroundColor(0x33D9BA74);
        }
        int textColor = isToday ? 0xFFFFFFFF : CREAM;
        int timeColor = isToday ? 0xFFFFFFFF : GOLD;

        String weekday = WEEKDAYS[Math.floorMod(d.get(Calendar.DAY_OF_WEEK) - 1, 7)];
        row.addView(cell(weekday, COL_DAY, 10f, textColor, isToday, 1));
        row.addView(cell(Text.num(ramadanDay) + " رمضان", COL_DATE, 10f, textColor, isToday, 1));

        long suhoor = p.timeMillis[PrayerTimes.FAJR] - prefs.getSuhoorMinutes() * 60000L;
        int[] order = {PrayerTimes.FAJR, PrayerTimes.SUNRISE, -1, PrayerTimes.DHUHR,
                PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        for (int idx : order) {
            String value = idx < 0 ? Text.time(suhoor, p.timeZone) : p.formatted(idx);
            row.addView(cell(value, COL_TIME, 9.5f, timeColor, false, 1));
        }
        return row;
    }

    private Calendar nextDay(Calendar base) {
        Calendar c = (Calendar) base.clone();
        c.add(Calendar.DAY_OF_YEAR, 1);
        return c;
    }
}
