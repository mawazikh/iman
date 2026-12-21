package com.store.iman.sched;

/** العلامات اللي بتقرر أي تنبيه يتسجل — مصدر الحقيقة الوحيد زي ما هو في التطبيق. */
public interface AlarmPrefs {

    boolean adhanEnabled(int prayer);

    boolean iqamaEnabled(int prayer);

    int iqamaMinutes(int prayer);

    boolean sunriseEnabled();

    boolean suhoorEnabled();

    int suhoorMinutes();

    boolean fastingEnabled();

    int fastingHour();

    boolean adhkarEnabled();

    /** بعد الأذان بكام دقيقة يطلع تذكير الأذكار. */
    int adhkarMinutes();

    boolean dailyEnabled();

    int dailyHour();
}
