package com.store.iman;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** NaN: صلاة مش محسوبة تتشال لوحدها، مش اليوم كله. */
public class NaNPerPrayerTest {

    private static PrayerTimes compute(String tzId, double lat, double lon, int y, int mo, int d) {
        TimeZone tz = TimeZone.getTimeZone(tzId);
        Calendar c = Calendar.getInstance(tz);
        c.clear();
        c.set(y, mo - 1, d, 12, 0, 0);
        return PrayerTimes.compute(c, lat, lon, PrayerTimes.method("egypt"), false);
    }

    @Test
    public void highLatitudeFajrAndIshaAreNotMidnight() {
        // لندن ١٥ يونيو: الفجر والعشاء مش بيتحسبوا (لا شفق فلكي)
        PrayerTimes pt = compute("Europe/London", 51.5074, -0.1278, 2027, 6, 15);
        assertFalse("الفجر لازم يبقى مش محسوب", pt.isValid(PrayerTimes.FAJR));
        assertFalse("العشاء لازم يبقى مش محسوب", pt.isValid(PrayerTimes.ISHA));
        assertEquals("الفجر مش منتصف ليل", 0L, pt.timeMillis[PrayerTimes.FAJR]);
        assertEquals("العشاء مش منتصف ليل", 0L, pt.timeMillis[PrayerTimes.ISHA]);
    }

    @Test
    public void otherPrayersSurviveWhenOneIsNaN() {
        PrayerTimes pt = compute("Europe/London", 51.5074, -0.1278, 2027, 6, 15);
        assertTrue("الشروق محسوب", pt.isValid(PrayerTimes.SUNRISE));
        assertTrue("الظهر محسوب", pt.isValid(PrayerTimes.DHUHR));
        assertTrue("العصر محسوب", pt.isValid(PrayerTimes.ASR));
        assertTrue("المغرب محسوب", pt.isValid(PrayerTimes.MAGHRIB));
        assertTrue("اليوم فيه صلوات صالحة", pt.hasAnyValid());
    }

    @Test
    public void cairoAllPrayersValid() {
        PrayerTimes pt = compute("Africa/Cairo", 30.0444, 31.2357, 2027, 4, 30);
        for (int i = 0; i < 6; i++) {
            assertTrue("صلاة " + i + " لازم تكون صالحة", pt.isValid(i));
        }
        assertTrue(pt.isValid());
    }
}
