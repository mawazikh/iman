package com.store.iman;

import com.store.iman.sched.AlarmPrefs;

/** علامات التفعيل من إعدادات المستخدم — نفس مصدر الحقيقة اللي كان قبل كده. */
public final class AndroidAlarmPrefs implements AlarmPrefs {

    private final Prefs prefs;

    public AndroidAlarmPrefs(Prefs prefs) {
        this.prefs = prefs;
    }

    @Override
    public boolean adhanEnabled(int prayer) {
        return prefs.isAdhanEnabled(prayer);
    }

    @Override
    public boolean iqamaEnabled(int prayer) {
        return prefs.isIqamaEnabled(prayer);
    }

    @Override
    public int iqamaMinutes(int prayer) {
        return prefs.getIqamaMinutes(prayer);
    }

    @Override
    public boolean sunriseEnabled() {
        return prefs.isSunriseAlertEnabled();
    }

    @Override
    public boolean suhoorEnabled() {
        return PrayerScheduler.suhoorActive(prefs);
    }

    @Override
    public int suhoorMinutes() {
        return prefs.getSuhoorMinutes();
    }

    @Override
    public boolean fastingEnabled() {
        return prefs.isFastingMondayThursday() || prefs.isFastingWhiteDays()
                || prefs.isFastingRamadan();
    }

    @Override
    public int fastingHour() {
        return prefs.getFastingHour();
    }

    @Override
    public boolean adhkarEnabled() {
        // مفيش زرار إيقاف (المستخدم قال شغالين على طول). بس من غير موقع محفوظ
        // مفيش مواقيت حقيقية، فمفيش تذكير — قاعدة «مفيش موقع افتراضي».
        return prefs.hasRealLocation();
    }

    @Override
    public int adhkarMinutes() {
        return PrayerScheduler.ADHKAR_MINUTES;
    }

    @Override
    public boolean dailyEnabled() {
        return true;
    }

    @Override
    public int dailyHour() {
        return DailyAlarm.HOUR;
    }
}
