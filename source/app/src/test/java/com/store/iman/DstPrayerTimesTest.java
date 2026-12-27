package com.store.iman;

import org.junit.Test;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * إصلاح DST: المواقيت في يوم التحوّل الصيفي وفي الأيام العادية.
 * المرجع: AlAdhan API، method=5 (الهيئة المصرية)، نفس الإحداثيات.
 * المقارنة بدقيقة واحدة (المرجع بيتقرّب لدقيقة).
 */
public class DstPrayerTimesTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");
    private static final double LAT = 30.0444, LON = 31.2357;

    private static PrayerTimes at(int y, int mo, int d) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.clear();
        c.set(y, mo - 1, d, 12, 0, 0);
        return PrayerTimes.compute(c, LAT, LON, PrayerTimes.method("egypt"), false);
    }

    /** دقايق من منتصف ليل اليوم المدني بتوقيت القاهرة. */
    private static int minutesOfDay(PrayerTimes pt, int prayer) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.setTimeInMillis(pt.timeMillis[prayer]);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    private static void near(String label, int expected, int actual) {
        int diff = Math.abs(expected - actual);
        assertTrue(label + " — المتوقع " + expected + " دقيقة، والطلع " + actual, diff <= 1);
    }

    @Test
    public void dstStartDayMatchesReference() {
        // ٣٠ أبريل ٢٠٢٧ = يوم بداية التوقيت الصيفي في مصر
        PrayerTimes pt = at(2027, 4, 30);
        assertTrue("اليوم لازم يكون صالح", pt.hasAnyValid());
        near("فجر ٣٠ أبريل", 4 * 60 + 39, minutesOfDay(pt, PrayerTimes.FAJR));
        near("شروق ٣٠ أبريل", 6 * 60 + 13, minutesOfDay(pt, PrayerTimes.SUNRISE));
        near("ظهر ٣٠ أبريل", 12 * 60 + 52, minutesOfDay(pt, PrayerTimes.DHUHR));
        near("عصر ٣٠ أبريل", 16 * 60 + 28, minutesOfDay(pt, PrayerTimes.ASR));
        near("مغرب ٣٠ أبريل", 19 * 60 + 32, minutesOfDay(pt, PrayerTimes.MAGHRIB));
        near("عشاء ٣٠ أبريل", 20 * 60 + 56, minutesOfDay(pt, PrayerTimes.ISHA));
    }

    @Test
    public void dstEndDayMatchesReference() {
        // ٢٨ أكتوبر ٢٠٢٧ = آخر يوم في التوقيت الصيفي
        PrayerTimes pt = at(2027, 10, 28);
        near("ظهر ٢٨ أكتوبر", 12 * 60 + 39, minutesOfDay(pt, PrayerTimes.DHUHR));
        near("فجر ٢٨ أكتوبر", 5 * 60 + 38, minutesOfDay(pt, PrayerTimes.FAJR));
        near("عشاء ٢٨ أكتوبر", 19 * 60 + 30, minutesOfDay(pt, PrayerTimes.ISHA));
    }

    @Test
    public void ordinaryDaysUnchanged() {
        PrayerTimes before = at(2027, 4, 29);
        near("ظهر ٢٩ أبريل", 11 * 60 + 52, minutesOfDay(before, PrayerTimes.DHUHR));
        PrayerTimes after = at(2027, 5, 1);
        near("ظهر ١ مايو", 12 * 60 + 52, minutesOfDay(after, PrayerTimes.DHUHR));
        PrayerTimes afterEnd = at(2027, 10, 29);
        near("ظهر ٢٩ أكتوبر", 11 * 60 + 39, minutesOfDay(afterEnd, PrayerTimes.DHUHR));
    }

    @Test
    public void noHourJumpAcrossDstStart() {
        // الظهر بيتحرك ثانية واحدة في اليوم تقريبًا — مش ساعة كاملة.
        int d29 = minutesOfDay(at(2027, 4, 29), PrayerTimes.DHUHR);
        int d30 = minutesOfDay(at(2027, 4, 30), PrayerTimes.DHUHR);
        int d1 = minutesOfDay(at(2027, 5, 1), PrayerTimes.DHUHR);
        assertEquals("فرق ٢٩→٣٠ لازم يبقى ساعة (تحوّل التوقيت) مش ساعتين", 60, d30 - d29);
        assertTrue("فرق ٣٠→١ مايو لازم يبقى دقيقة أو أقل، مش ساعة", Math.abs(d1 - d30) <= 1);
    }
}
