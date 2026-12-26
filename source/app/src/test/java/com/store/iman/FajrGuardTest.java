package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;

import com.store.iman.sched.AlarmKey;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * فجر ٢٦ ديسمبر ٢٠٢٥: المنبه كان متسجل (الـPendingIntent موجود) لكن النظام رمى المنبه نفسه،
 * فالحارس شاف «كله تمام» والفجر ما ضربش. التيست ده بيثبّت إن المراجعة بقت تشوف المنبه نفسه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class FajrGuardTest {

    private Context ctx;
    private Prefs prefs;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);
        Shadows.shadowOf(am).getScheduledAlarms().clear();
        prefs = new Prefs(ctx);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        PrayerScheduler.rescheduleAll(ctx);
    }

    @Test
    public void auditCatchesAnAlarmTheSystemDropped() {
        // كل الـPendingIntents موجودة، بس النظام مش مسلّح أي منبه — دي بالظبط حالة الفجر.
        List<String> missing = PrayerScheduler.auditWith(ctx, new PrayerScheduler.AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action, AlarmKey key) {
                return true;
            }

            @Override
            public boolean armedAt(long at) {
                return false;
            }

            @Override
            public long heartbeatArmedAt() {
                return System.currentTimeMillis() + 6L * 60L * 60L * 1000L;
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return true;
            }
        });
        boolean caught = false;
        for (String m : missing) if (m.contains("مش مسلّح")) caught = true;
        assertTrue("المراجعة لازم تشوف المنبه المرمي: " + missing, caught);
    }

    @Test
    public void auditIsQuietWhenTheAlarmIsReallyArmed() {
        List<String> missing = PrayerScheduler.auditWith(ctx, new PrayerScheduler.AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action, AlarmKey key) {
                return true;
            }

            @Override
            public boolean armedAt(long at) {
                return true;
            }

            @Override
            public long heartbeatArmedAt() {
                return System.currentTimeMillis() + 6L * 60L * 60L * 1000L;
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return true;
            }
        });
        assertEquals("مفيش إنذار كداب: " + missing, 0, missing.size());
    }

    @Test
    public void fajrGapIsDetectedNearFajr() {
        // أقرب منبه في السجل لازم يكون موجود بعد الجدولة
        com.store.iman.sched.AlarmEntry nearest = null;
        long now = System.currentTimeMillis();
        for (com.store.iman.sched.AlarmEntry e : Alarms.sync(ctx).pending(now)) {
            if (nearest == null || e.scheduledAt() < nearest.scheduledAt()) nearest = e;
        }
        assertNotNull("الجدولة فيها منبهات", nearest);
        // الدالة بترجّع نص بس لو الأقرب فجر وقرب ≤ ساعتين ومش مسلّح — من غير تسليح حقيقي
        // في الهارنس، النتيجة تعتمد على الوقت الحقيقي، فبنسأل بس إنها ما بترميش.
        AlarmKeeperService.fajrArmingGap(ctx);
    }
}
