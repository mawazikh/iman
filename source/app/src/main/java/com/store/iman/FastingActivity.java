package com.store.iman;

import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** إشعارات الصيام: الاثنين والخميس والأيام البيض. */
public class FastingActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "إشعارات الصيام";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "أيام الصيام"));

        CheckBox monThu = check("تذكيري بصيام يومَي الاثنين والخميس", prefs.isFastingMondayThursday());
        monThu.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setFastingMondayThursday(checked);
                PrayerScheduler.rescheduleAll(FastingActivity.this);
            }
        });
        card.addView(monThu);

        CheckBox white = check("تذكيري بالأيام البيض (الثالث عشر والرابع عشر والخامس عشر من الشهر الهجري)", prefs.isFastingWhiteDays());
        white.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setFastingWhiteDays(checked);
                PrayerScheduler.rescheduleAll(FastingActivity.this);
            }
        });
        card.addView(white);

        CheckBox ramadan = check("تذكيري بكل أيام رمضان", prefs.isFastingRamadan());
        ramadan.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                prefs.setFastingRamadan(checked);
                PrayerScheduler.rescheduleAll(FastingActivity.this);
            }
        });
        card.addView(ramadan);

        card.addView(Ui.note(this, "يصل التنبيه في الساعة " + hourWord(prefs.getFastingHour()) + (prefs.getFastingHour() < 12 ? " صباحًا" : " مساءً") + " من اليوم السابق ليوم الصيام."));
        body.addView(card);

        LinearLayout list = Ui.card(this);
        list.addView(Ui.heading(this, "أيام الصيام القادمة"));
        long now = System.currentTimeMillis();
        int shown = 0;
        for (int i = 0; i < 40 && shown < 6; i++) {
            long day = now + (long) i * 86400000L;
            String reason = reasonToFast(day);
            if (reason == null) continue;
            list.addView(Ui.divider(this));
            LinearLayout row = Ui.row(this);
            TextView left = Ui.text(this, HijriDate.format(day), 14f, Ui.TEXT, false);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView right = Ui.text(this, reason, 12f, Ui.PRIMARY, true);
            row.addView(left);
            row.addView(right);
            list.addView(row);
            shown++;
        }
        if (shown == 0) list.addView(Ui.paragraph(this, "مفيش أيام صيام في الأربعين يوم الجايين."));
        body.addView(list);

    }

    /** سبب الصيام ليوم معيّن، أو null لو مش يوم صيام. بيستخدمه الإشعار كمان. */
    public static String reasonToFast(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int dow = c.get(Calendar.DAY_OF_WEEK);
        int[] parts = HijriDate.parts(millis);
        // رمضان: كل يوم صيام، مش بس الاثنين والخميس والأيام البيض.
        if (parts[1] == 9) {
            return "رمضان";
        }
        if (parts[2] == 13 || parts[2] == 14 || parts[2] == 15) {
            return "يوم أبيض";
        }
        if (dow == Calendar.MONDAY || dow == Calendar.THURSDAY) {
            return dow == Calendar.MONDAY ? "الاثنين" : "الخميس";
        }
        return null;
    }

    private String hourWord(int hour24) {
        String[] w = {"الثانية عشرة", "الواحدة", "الثانية", "الثالثة", "الرابعة", "الخامسة", "السادسة",
                "السابعة", "الثامنة", "التاسعة", "العاشرة", "الحادية عشرة"};
        return w[hour24 % 12];
    }

    private String hourLabel(int hour24) {
        int h = hour24 % 12;
        if (h == 0) h = 12;
        return Text.num(h) + (hour24 < 12 ? " الصبح" : " بالليل");
    }

    private CheckBox check(String label, boolean value) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(15f);
        c.setTextColor(Ui.TEXT);
        c.setChecked(value);
        c.setPadding(0, dp(4), 0, dp(4));
        c.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }
}
