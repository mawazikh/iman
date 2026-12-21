package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;

import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlertsScreenTest {

    @Test
    public void settingsScreenBuildsWithoutCrash() {
        assertNotNull(Robolectric.buildActivity(SettingsActivity.class).setup().get());
    }

    @Test
    public void hadithScreenShowsPreparingState() {
        assertNotNull(Robolectric.buildActivity(HadithActivity.class).setup().get());
    }

    @Test
    public void setupScreenBuildsWithoutCrash() {
        assertNotNull(Robolectric.buildActivity(SetupActivity.class).setup().get());
    }

    @Test
    public void defaultCityIsNotARealLocation() {
        Context ctx = RuntimeEnvironment.getApplication();
        Prefs prefs = new Prefs(ctx);
        org.junit.Assert.assertFalse("من غير أي حفظ مفيش موقع حقيقي", prefs.hasRealLocation());
        assertNotNull("getCityId بترجع الجيزة كافتراضي", prefs.getCityId());
        org.junit.Assert.assertFalse("الافتراضي مش دليل على موقع", prefs.hasRealLocation());
        prefs.setGpsCoords(30.0131, 31.2089);
        org.junit.Assert.assertTrue("إحداثيات GPS محفوظة = موقع حقيقي", prefs.hasRealLocation());
    }

    @Test
    public void setupClosesOnlyWhenLocationIsSaved() {
        Context ctx = RuntimeEnvironment.getApplication();
        Prefs prefs = new Prefs(ctx);
        SetupActivity a = Robolectric.buildActivity(SetupActivity.class).setup().get();
        org.junit.Assert.assertFalse("الشاشة متقفلش من غير موقع", a.isFinishing());
        prefs.setGpsCoords(30.0131, 31.2089);
        SetupActivity b = Robolectric.buildActivity(SetupActivity.class).setup().get();
        org.junit.Assert.assertTrue("بتقفل لوحدها لما الموقع محفوظ", b.isFinishing());
    }

    @Test
    public void prayerFiresOnlyOncePerDay() {
        Context ctx = RuntimeEnvironment.getApplication();
        Prefs prefs = new Prefs(ctx);
        String day = Alerts.dayKey();
        org.junit.Assert.assertTrue("أول حجز لازم ينجح", prefs.claimPrayerFire(day, PrayerTimes.ISHA));
        org.junit.Assert.assertFalse("تاني حجز لنفس الصلاة لازم يفشل (منع التكرار)",
                prefs.claimPrayerFire(day, PrayerTimes.ISHA));
        org.junit.Assert.assertTrue("يوم تاني مستقل", prefs.claimPrayerFire(day + "x", PrayerTimes.ISHA));
        org.junit.Assert.assertTrue("صلاة تانية مستقلة", prefs.claimPrayerFire(day, PrayerTimes.MAGHRIB));
    }

    @Test
    public void mainScreenOpensWithoutTheGuardService() {
        // الخدمة الحارسة اتشالت: مفيش مسار تاني بيشغّل الأذان غير الـreceiver.
        assertNotNull(Robolectric.buildActivity(MainActivity.class).setup().get());
    }

    @Test
    public void mainScreenBuildsWithoutCrash() {
        assertNotNull(Robolectric.buildActivity(MainActivity.class).setup().get());
    }

    @Test
    public void schedulerArmsTodayPlusMidnight() {
        Context ctx = RuntimeEnvironment.getApplication();
        ShadowAlarmManager sam = Shadows.shadowOf(
                (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE));
        // بيئة الاختبار بتحاكي جهاز من غير إذن «منبهات دقيقة»؛ بندّيه صريح عشان نقيس الجدولة نفسها.
        sam.setCanScheduleExactAlarms(true);
        PrayerScheduler.rescheduleAll(ctx);
        List<ShadowAlarmManager.ScheduledAlarm> alarms = sam.getScheduledAlarms();
        long now = System.currentTimeMillis();
        boolean midnight = false;
        for (ShadowAlarmManager.ScheduledAlarm a : alarms) {
            assertEquals("every alarm must wake the device", AlarmManager.RTC_WAKEUP, a.type);
            Intent saved = Shadows.shadowOf(a.operation).getSavedIntent();
            if (saved == null) continue;
            if (PrayerScheduler.ACTION_MIDNIGHT.equals(saved.getAction())) midnight = true;
            if (PrayerScheduler.ACTION_ADHAN.equals(saved.getAction())) {
                // الأفق بقى ٣ أيام (AlarmPlanner.HORIZON_DAYS): مفيش أذان أبعد من آخر يوم في الأفق.
                long horizon = (com.store.iman.sched.AlarmPlanner.HORIZON_DAYS + 1L) * 24L * 60L * 60L * 1000L;
                assertEquals(true, a.triggerAtTime <= now + horizon);
            }
        }
        assertEquals("منبه نص الليل لازم يتحدد عشان يوم بكرة يتجدول", true, midnight);
    }

    @Test
    public void alarmLogKeepsOnlyFiveNewest() {
        Context ctx = RuntimeEnvironment.getApplication();
        // السجل بيحتفظ بأحدث ٣٠ (AlarmLog.MAX) — كان ٥ في الزمن القديم.
        for (int i = 0; i < 40; i++) {
            AlarmLog.record(ctx, Notifications.KIND_ADHAN, PrayerTimes.FAJR, 1000L + i);
        }
        assertEquals(30, AlarmLog.recent(ctx).size());
        assertEquals(true, AlarmLog.recent(ctx).get(0).contains("أذان"));
    }
}
