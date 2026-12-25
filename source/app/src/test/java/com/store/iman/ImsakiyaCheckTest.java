package com.store.iman;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

/** يطبع مواقيت ثلاثة أيام من رمضان ١٤٤٨ للقاهرة بالطريقة المصرية للمقارنة. */
public class ImsakiyaCheckTest {

    @Test
    public void threeDays() {
        TimeZone tz = TimeZone.getTimeZone("Africa/Cairo");
        int[][] days = {{2026, Calendar.DECEMBER, 25}, {2026, Calendar.FEBRUARY, 8},
                {2026, Calendar.FEBRUARY, 20}, {2026, Calendar.MARCH, 1}};
        for (int[] d : days) {
            Calendar c = Calendar.getInstance(tz);
            c.set(d[0], d[1], d[2], 12, 0, 0);
            PrayerTimes p = PrayerTimes.compute(c, 30.0444, 31.2357,
                    PrayerTimes.method("egypt"), false);
            System.out.println("IMSAK " + d[2] + "/" + (d[1] + 1)
                    + " fajr=" + p.formatted(PrayerTimes.FAJR)
                    + " shuruq=" + p.formatted(PrayerTimes.SUNRISE)
                    + " dhuhr=" + p.formatted(PrayerTimes.DHUHR)
                    + " asr=" + p.formatted(PrayerTimes.ASR)
                    + " maghrib=" + p.formatted(PrayerTimes.MAGHRIB)
                    + " isha=" + p.formatted(PrayerTimes.ISHA));
        }
    }
}
