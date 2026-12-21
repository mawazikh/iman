package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * باج أذان العصر: الحجز لازم يتفك لو التشغيل رمى استثناء،
 * والجدولة لازم تتجدد حتى لو الـreceiver رجع بدري.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanClaimTest {

    @org.junit.Before
    public void enableSyncReceivers() {
        AlertReceiver.SYNC_FOR_TESTS = true;
    }

    @Test
    public void playExceptionReleasesTheClaim() {
        Context ctx = RuntimeEnvironment.getApplication();
        assertTrue("الحجز الأول لازم ينجح", Alerts.claimFired(ctx, PrayerTimes.ASR));
        assertTrue("بعد الحجز الصلاة محجوزة", Alerts.isFired(ctx, PrayerTimes.ASR));

        boolean ok = Alerts.playAndSettle(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR,
                System.currentTimeMillis(), null, (c, kind, prayer, at, adhanId) -> {
                    throw new IllegalStateException("التشغيل وقع");
                });

        assertFalse("التشغيل فشل", ok);
        assertFalse("الحجز لازم يتفك عشان المنبه مايتخطاش", Alerts.isFired(ctx, PrayerTimes.ASR));
    }

    @Test
    public void successfulPlayKeepsTheClaim() {
        Context ctx = RuntimeEnvironment.getApplication();
        assertTrue(Alerts.claimFired(ctx, PrayerTimes.ASR));
        boolean ok = Alerts.playAndSettle(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR,
                System.currentTimeMillis(), null, (c, kind, prayer, at, adhanId) -> true);
        assertTrue("التشغيل نجح", ok);
        assertTrue("الحجز بيفضل عشان مايتكررش", Alerts.isFired(ctx, PrayerTimes.ASR));
    }

    @Test
    public void receiverArmsMidnightEvenWhenAlreadyClaimed() {
        Context ctx = RuntimeEnvironment.getApplication();
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);

        // الحارس سبق وحجز العصر → الـreceiver هيرجع من غير تشغيل
        assertTrue(Alerts.claimFired(ctx, PrayerTimes.ASR));
        Shadows.shadowOf(am).getScheduledAlarms().clear();

        Intent i = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_ADHAN)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, System.currentTimeMillis());
        new AlertReceiver().onReceive(ctx, i);

        int midnight = 0;
        for (org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm a
                : Shadows.shadowOf(am).getScheduledAlarms()) {
            if (a == null || a.operation == null) continue;
            Intent saved = Shadows.shadowOf(a.operation).getSavedIntent();
            if (saved != null && PrayerScheduler.ACTION_MIDNIGHT.equals(saved.getAction())) midnight++;
        }
        assertTrue("الجدولة لازم تتجدد حتى لو الحجز موجود (منبه نص الليل)", midnight > 0);
    }

    @Test
    public void adhanPlaysOnceEvenIfDeliveryIsCalledTwice() {
        Context ctx = RuntimeEnvironment.getApplication();
        int[] calls = {0};
        Alerts.PlayAttempt counting = (c, kind, prayer, at, adhanId) -> {
            calls[0]++;
            return true;
        };
        long at = System.currentTimeMillis();
        boolean first = Alerts.deliverAlert(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR, at, null, counting);
        boolean second = Alerts.deliverAlert(ctx, Notifications.KIND_ADHAN, PrayerTimes.ASR, at, null, counting);
        assertTrue("أول مرة بتشغّل", first);
        assertFalse("التانية لازم ترفض لأن الحجز موجود", second);
        assertTrue("التشغيل حصل مرة واحدة بس", calls[0] == 1);
    }
}
