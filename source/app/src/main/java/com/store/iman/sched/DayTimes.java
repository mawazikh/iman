package com.store.iman.sched;

/** مواقيت يوم واحد. الفهارس زي PrayerTimes (٠ فجر … ٥ عشاء). */
public interface DayTimes {

    boolean valid();


    /** وقت الصلاة بالمللي ثانية، أو ٠ لو مش معروف. */
    long at(int prayer);
}
