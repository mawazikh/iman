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

        // الشاشة دي هي جدول الشهر بس — مفيش كارت «اليوم».

        // الإمساكية: جدول الشهر كله — يوم في كل صف بنفس أعمدة الإمساكية المطبوعة:
        // اليوم، التاريخ الهجري، التاريخ الميلادي، الفجر، الشروق، الظهر، العصر، المغرب، العشاء.
        int[] ramadan = HijriDate.parts(ramadanStart);
        int days = HijriDate.daysInMonth(ramadan[0], ramadan[1]);
        String todayKey = HijriDate.todayKey();

        LinearLayout table = Ui.card(this);
        table.setPadding(dp(6), dp(8), dp(6), dp(8));
        table.addView(Ui.heading(this, "إمساكية رمضان " + Text.num(ramadan[0]) + " هـ"));

        // الأعمدة بتتحسب من العرض المتاح بالبكسل فعلاً (بعد هامش الصفحة وهامش الكارت)،
        // عشان الجدول ما يخرجش عن الشاشة على أي جهاز.
        int avail = getResources().getDisplayMetrics().widthPixels - 2 * dp(14) - 2 * dp(6);
        COL_DAY = Math.round(avail * 0.12f);
        COL_DATE = Math.round(avail * 0.13f);
        COL_GREG = Math.round(avail * 0.20f);
        COL_TIME = (avail - COL_DAY - COL_DATE - COL_GREG) / 6;

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        grid.addView(headerRow());
        for (int i = 0; i < days; i++) {
            // التاريخ الميلادي لكل يوم من التقويم الهجري نفسه (بالرؤية الشرعية)،
            // عشان لو المستخدم غيّر فرق الرؤية الصف كله يتحرك معاه.
            long day = HijriDate.hijriToMillis(ramadan[0], 9, i + 1);
            Calendar d = Calendar.getInstance();
            d.setTimeInMillis(day);
            // نفس طريقة الحساب اللي كارت الصلاة بيستخدمها: طريقة المستخدم ومذهب العصر.
            PrayerTimes p = PrayerTimes.compute(d, prefs.getLat(), prefs.getLon(),
                    PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
            grid.addView(dayRow(d, i + 1, p, todayKey.equals(HijriDate.key(day))));
        }
        table.addView(grid);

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
    private int COL_GREG = 110;
    private int COL_TIME = 63;
    private static final int GREEN = 0xFF17544D;
    private static final int CREAM = 0xFFE5DFB6;
    private static final int GOLD = 0xFFD9BA74;

    private static final String[] WEEKDAYS = {
            "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };

    private static final String[] TIME_COLUMNS = {
            "الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"
    };

    private static final String[] GREG_MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو",
            "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    private TextView cell(String text, int widthPx, float sp, int color, boolean bold, int lines) {
        TextView tv = Ui.text(this, text, sp, color, bold);
        tv.setLayoutParams(new LinearLayout.LayoutParams(widthPx,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setMaxLines(lines);
        tv.setSingleLine(lines == 1);
        tv.setEllipsize(null);
        // مسافة جوه كل خانة عشان الأرقام ما تلمسش اللي جنبها.
        int ph = dp(3);
        tv.setPadding(ph, dp(2), ph, dp(2));
        return tv;
    }

    /** صف العناوين: أخضر التطبيق ونص كريمي/ذهبي. */
    private View headerRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setBackgroundColor(GREEN);
        row.setPadding(0, dp(9), 0, dp(9));
        row.addView(cell("اليوم", COL_DAY, 10f, CREAM, true, 1));
        row.addView(cell("هجري", COL_DATE, 10f, CREAM, true, 1));
        row.addView(cell("ميلادي", COL_GREG, 10f, CREAM, true, 1));
        // ص/م مرة واحدة في العنوان، وكل عمود وقت بياخد نفس المساحة بالظبط.
        String[] withSuffix = {"فجر\nص", "شروق\nص", "ظهر\nم", "عصر\nم", "مغرب\nم", "عشاء\nم"};
        for (String h : withSuffix) {
            TextView c = cell(h, 0, 9f, GOLD, true, 2);
            c.setSingleLine(false);
            c.setMaxLines(2);
            c.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(c);
        }
        return row;
    }

    /** صف يوم: التاريخ الميلادي والفجر والشروق والظهر والعصر والمغرب والعشاء. */
    private View dayRow(Calendar d, int ramadanDay, PrayerTimes p, boolean isToday) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(0, dp(8), 0, dp(8));
        if (isToday) {
            row.setBackgroundColor(0x33D9BA74);
        }
        int textColor = isToday ? 0xFFFFFFFF : CREAM;
        int timeColor = isToday ? 0xFFFFFFFF : GOLD;

        String weekday = WEEKDAYS[Math.floorMod(d.get(Calendar.DAY_OF_WEEK) - 1, 7)];
        row.addView(cell(weekday, COL_DAY, 10f, textColor, isToday, 1));
        row.addView(cell(Text.num(ramadanDay) + " رمضان", COL_DATE, 10f, textColor, isToday, 1));
        row.addView(cell(Text.num(d.get(Calendar.DAY_OF_MONTH)) + " "
                + GREG_MONTHS[d.get(Calendar.MONTH)], COL_GREG, 9.5f, textColor, isToday, 1));

        int[] order = {PrayerTimes.FAJR, PrayerTimes.SUNRISE, PrayerTimes.DHUHR,
                PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        for (int idx : order) {
            // الوقت من غير ص/م (موجودين في العنوان)، وكل عمود بياخد نفس الوزن.
            String t = p.formatted(idx).replace("\u0635", "").replace("\u0645", "").trim();
            TextView c = cell(t, 0, 9f, timeColor, false, 1);
            c.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(c);
        }
        return row;
    }

    private Calendar nextDay(Calendar base) {
        Calendar c = (Calendar) base.clone();
        c.add(Calendar.DAY_OF_YEAR, 1);
        return c;
    }
}
