package com.store.iman;

import android.content.Context;

import com.store.iman.sched.AlarmSync;

import java.util.Calendar;

/**
 * منبه آية وحديث اليوم: مرة كل يوم الساعة ٨ الصبح.
 * الجدولة بقت جزء من المسار الواحد (Alarms) — مفيش AlarmManager هنا.
 */
public class DailyAlarm {

    public static final String ACTION_DAILY = "com.store.iman.DAILY_VERSE";
    /** ساعة الإشعار اليومي. */
    public static final int HOUR = 8;

    private DailyAlarm() {
    }

    /** أول مرة الإشعار هتضرب: بكرة الساعة ٨ لو الوقت عدّى ٨، وإلا النهاردة ٨. */
    static long nextFire(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, HOUR);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long at = c.getTimeInMillis();
        if (at <= now) at += 86400000L;
        return at;
    }

    /** الجدولة بقت جزء من المسار الواحد: إعادة بناء من السجل. */
    public static void schedule(Context context) {
        Alarms.rebuild(context, AlarmSync.Reason.SETTINGS_CHANGED);
    }
}
