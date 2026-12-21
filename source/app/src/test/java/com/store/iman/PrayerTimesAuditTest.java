package com.store.iman;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Calendar;
import java.util.TimeZone;

/** تدقيق مواقيت الصلاة: الجيزة، الطريقة المصرية، النهاردة وبكرة، وتغيير التوقيت. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PrayerTimesAuditTest {

    private static String fmt(long ms, TimeZone tz) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
        f.setTimeZone(tz);
        return f.format(new java.util.Date(ms));
    }

    private void dump(String label, Calendar day, double lat, double lon, TimeZone tz) {
        PrayerTimes pt = PrayerTimes.compute(day, lat, lon, PrayerTimes.method("egypt"), false);
        StringBuilder sb = new StringBuilder(label + " valid=" + pt.isValid() + " | ");
        String[] names = {"FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA"};
        for (int i = 0; i < 6; i++) sb.append(names[i]).append('=').append(fmt(pt.timeMillis[i], tz)).append(' ');
        System.out.println(sb);
    }

    @Test
    public void gizaTodayTomorrowAndAnotherZone() {
        TimeZone cairo = TimeZone.getTimeZone("Africa/Cairo");
        TimeZone.setDefault(cairo);
        Calendar today = Calendar.getInstance(cairo);
        today.set(2026, Calendar.DECEMBER, 21, 12, 0, 0);
        dump("GIZA 21Dec (egypt)", today, 30.0131, 31.2089, cairo);
        Calendar tomorrow = (Calendar) today.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        dump("GIZA 22Dec (egypt)", tomorrow, 30.0131, 31.2089, cairo);
        // نفس اللحظة بتوقيت تاني (لندن): المفروض نفس اللحظات المطلقة
        TimeZone london = TimeZone.getTimeZone("Europe/London");
        dump("GIZA 21Dec seen from London tz", today, 30.0131, 31.2089, london);
        // مكان تاني: الإسكندرية
        dump("ALEX 21Dec (egypt)", today, 31.2001, 29.9187, cairo);
    }
}
