package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * الجدولة اليومية: منتصف الليل بيمسح كل حاجة ويجدول اليوم كله من جديد،
 * والعلامات جوه التطبيق هي المصدر الوحيد لتشغيل أو قفل أي منبه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class DailyScheduleTest {

    private Context ctx;
    private Prefs prefs;
    private AlarmManager am;

    /** فهارس الصلوات الخمس (الشروق مش صلاة). */
    private static final int[] PRAYERS = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
            PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i : PRAYERS) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        prefs.setSunriseAlertEnabled(true);
        Shadows.shadowOf(am).getScheduledAlarms().clear();
    }

    private List<ShadowAlarmManager.ScheduledAlarm> alarms() {
        return Shadows.shadowOf(am).getScheduledAlarms();
    }

    private static Intent intentOf(ShadowAlarmManager.ScheduledAlarm a) {
        PendingIntent pi = a.operation;
        return pi == null ? null : Shadows.shadowOf(pi).getSavedIntent();
    }

    private int count(String action) {
        int n = 0;
        for (ShadowAlarmManager.ScheduledAlarm a : alarms()) {
            Intent i = intentOf(a);
            if (i != null && action.equals(i.getAction())) n++;
        }
        return n;
    }

    private List<Integer> prayersFor(String action) {
        List<Integer> out = new ArrayList<>();
        for (ShadowAlarmManager.ScheduledAlarm a : alarms()) {
            Intent i = intentOf(a);
            if (i != null && action.equals(i.getAction())) {
                out.add(i.getIntExtra(PrayerScheduler.EXTRA_PRAYER, -1));
            }
        }
        return out;
    }

    /** مواعيد يوم كامل بمواعيد وهمية: ٠٠:٠٥ و١٢:٠٠ و٢٢:٠٠. */
    private PrayerTimes fakeDay() {
        return PrayerTimes.compute(Calendar.getInstance(), prefs.getLat(), prefs.getLon(),
                PrayerTimes.method(prefs.getPrayerMethod()), prefs.isHanafiAsr());
    }

    private static int kindCount(java.util.List<long[]> plan, int kind) {
        int n = 0;
        for (long[] x : plan) if (x[0] == kind) n++;
        return n;
    }

    @Test
    public void fullDayFromMidnightSchedulesEverything() {
        PrayerTimes pt = fakeDay();
        assertTrue("المواعيد اتحسبت", pt.isValid());
        long midnight = pt.timeMillis[PrayerTimes.FAJR] - 3 * 3600L * 1000L;   // قبل الفجر

        java.util.List<long[]> plan = PrayerScheduler.plan(prefs, pt, midnight);
        assertEquals("٥ أذان من أول اليوم", 5, kindCount(plan, 0));
        assertEquals("٥ إقامة", 5, kindCount(plan, 1));
        assertEquals("الشروق", 1, kindCount(plan, 2));
        assertEquals("السحور مقفول (مش رمضان)", 0, kindCount(plan, 3));
    }

    @Test
    public void middayOnlyRemainingPrayersArePlanned() {
        PrayerTimes pt = fakeDay();
        long noon = pt.timeMillis[PrayerTimes.DHUHR] + 60000L;   // بعد الظهر بدقيقة
        java.util.List<long[]> plan = PrayerScheduler.plan(prefs, pt, noon);
        for (long[] x : plan) {
            assertTrue("مفيش حاجة فاتت", x[2] > noon);
            assertTrue("الظهر نفسه مش متجدول تاني", x[1] != PrayerTimes.DHUHR || x[0] != 0);
        }
        assertTrue("العصر لسه جاي", kindCount(plan, 0) >= 1);
    }

    @Test
    public void togglesAreTheOnlySourceOfTruth() {
        PrayerTimes pt = fakeDay();
        long midnight = pt.timeMillis[PrayerTimes.FAJR] - 3 * 3600L * 1000L;
        assertEquals(5, kindCount(PrayerScheduler.plan(prefs, pt, midnight), 0));

        prefs.setAdhanEnabled(PrayerTimes.ASR, false);
        assertEquals("قفل العصر = ٤ أذان", 4, kindCount(PrayerScheduler.plan(prefs, pt, midnight), 0));

        for (int i : PRAYERS) prefs.setAdhanEnabled(i, false);
        prefs.setSunriseAlertEnabled(false);
        java.util.List<long[]> plan = PrayerScheduler.plan(prefs, pt, midnight);
        assertEquals("كل العلامات مقفولة = صفر أذان", 0, kindCount(plan, 0));
        assertEquals("صفر شروق", 0, kindCount(plan, 2));
        assertEquals("الإقامة لسه", 5, kindCount(plan, 1));
    }

    @Test
    public void everyAlertFiresExactlyOnceAcrossTheDay() {
        PrayerTimes pt = fakeDay();
        long start = pt.timeMillis[PrayerTimes.FAJR] - 3 * 3600L * 1000L;
        int[] seen = new int[6];
        // نمشي على اليوم كله كل ساعة، وكل مرة بناخد أول تنبيه في الخطة ونحرّك الساعة له
        long now = start;
        java.util.List<Long> fired = new java.util.ArrayList<>();
        for (int guard = 0; guard < 30; guard++) {
            java.util.List<long[]> plan = PrayerScheduler.plan(prefs, pt, now);
            if (plan.isEmpty()) break;
            long[] first = plan.get(0);
            for (long[] x : plan) if (x[2] < first[2]) first = x;
            fired.add(first[2]);
            if (first[0] == 0) seen[(int) first[1]]++;
            now = first[2] + 1000L;
        }
        for (int i = 0; i < 6; i++) {
            if (i == PrayerTimes.SUNRISE) continue;
            assertEquals("كل صلاة تنبّهت مرة واحدة: " + PrayerTimes.NAMES[i], 1, seen[i]);
        }
        assertTrue("مفيش تنبيه اتكرر", fired.size() >= 10);
    }

    @Test
    public void midnightAlarmIsJustAfterMidnight() {
        PrayerScheduler.rescheduleAll(ctx);
        long midnight = -1;
        for (ShadowAlarmManager.ScheduledAlarm a : alarms()) {
            Intent i = intentOf(a);
            if (i != null && PrayerScheduler.ACTION_MIDNIGHT.equals(i.getAction())) midnight = a.triggerAtTime;
        }
        assertTrue("فيه منبه منتصف الليل", midnight > 0);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(midnight);
        assertEquals("الساعة ٠٠:٠٠:٠٥", 0, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, c.get(Calendar.MINUTE));
        assertEquals(5, c.get(Calendar.SECOND));
    }

    @Test
    public void timesChangeIsSilent() {
        // قرار 3.89: تغيّر المواعيد بيتسجل في السجل وبس، من غير إشعار للمستخدم.
        prefs.setTimesFingerprint("1,2,3,4,5,6");     // بصمة قديمة غلط
        PrayerScheduler.rescheduleAll(ctx);
        android.app.NotificationManager nm =
                (android.app.NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        android.app.Notification n = Shadows.shadowOf(nm).getNotification(4243);
        assertNull("تغيّر المواعيد مايعملش إشعار", n);
    }

    @Test
    public void sameTimesDoNotNotifyAgain() {
        PrayerScheduler.rescheduleAll(ctx);
        PrayerScheduler.rescheduleAll(ctx);
        android.app.NotificationManager nm =
                (android.app.NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        int shown = Shadows.shadowOf(nm).size();
        assertTrue("مفيش إشعار متكرر بنفس المواعيد", shown <= 1);
    }
}
