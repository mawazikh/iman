package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.List;

/**
 * مراجعة الجدولة كل نص ساعة: بتلاقي المنبهات الناقصة، بترجّعها، وبتنبّه المستخدم
 * لما النقص يتكرر أكتر من مرة في نفس اليوم.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ScheduleKeeperTest {

    private Context ctx;
    private Prefs prefs;
    private AlarmManager am;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        prefs = new Prefs(ctx);
        am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        Shadows.shadowOf(am).getScheduledAlarms().clear();
    }

    @Test
    public void auditIsEmptyRightAfterScheduling() {
        PrayerScheduler.rescheduleAll(ctx);
        List<String> missing = PrayerScheduler.audit(ctx);
        assertEquals("بعد الجدولة مفيش ناقص: " + missing, 0, missing.size());
    }

    @Test
    public void auditReportsTheMidnightAlarmWhenItIsMissing() {
        // فحص بيقول إن منبه منتصف الليل مش موجود، وكل حاجة تانية موجودة.
        java.util.List<String> missing = PrayerScheduler.auditWith(ctx, new PrayerScheduler.AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action,
                                  com.store.iman.sched.AlarmKey key) {
                return true;
            }

            @Override
            public long heartbeatArmedAt() {
                return 0L;   // منبه منتصف الليل ضايع
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return true;
            }
        });
        boolean midnight = false;
        for (String m : missing) {
            if (m.contains("منتصف الليل")) midnight = true;
        }
        assertTrue("منبه منتصف الليل لازم يبان ناقص: " + missing, midnight);
    }

    @Test
    public void auditReportsAMissingDayWhenNothingIsUpcoming() {
        // سجل من غير أي منبه جاي (اليوم كله مااتجدولش) لازم يبان ناقص، مش «كله تمام».
        java.util.List<String> missing = PrayerScheduler.auditWith(ctx, new PrayerScheduler.AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action,
                                  com.store.iman.sched.AlarmKey key) {
                return true;
            }

            @Override
            public long heartbeatArmedAt() {
                return System.currentTimeMillis() + 3600_000L;
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return true;
            }
        });
        boolean day = false;
        for (String m : missing) {
            if (m.contains("مفيش أي منبه جاي")) day = true;
        }
        assertTrue("يوم فاضي لازم يبان: " + missing, day);
    }

    @Test
    public void auditReportsNothingWhenEverythingExists() {
        PrayerScheduler.rescheduleAll(ctx);   // الجدولة موجودة، والفاحص بيأكد إنها على النظام
        java.util.List<String> missing = PrayerScheduler.auditWith(ctx, new PrayerScheduler.AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action,
                                  com.store.iman.sched.AlarmKey key) {
                return true;
            }

            @Override
            public long heartbeatArmedAt() {
                return System.currentTimeMillis() + 3600_000L;
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return true;
            }
        });
        assertEquals("كل حاجة موجودة = مفيش ناقص: " + missing, 0, missing.size());
    }

    @Test
    public void repairBringsTheAlarmsBack() {
        PrayerScheduler.rescheduleAll(ctx);
        PrayerScheduler.cancelAll(ctx, am);
        PrayerScheduler.rescheduleAll(ctx);
        java.util.List<String> missing = PrayerScheduler.auditWith(ctx, new PrayerScheduler.AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action,
                                  com.store.iman.sched.AlarmKey key) {
                return true;
            }

            @Override
            public long heartbeatArmedAt() {
                return System.currentTimeMillis() + 3600_000L;
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return true;
            }
        });
        assertEquals("بعد التصليح مفيش ناقص", 0, missing.size());
        assertTrue("منبهات النظام موجودة بعد التصليح",
                Shadows.shadowOf(am).getScheduledAlarms().size() > 0);
    }

    @Test
    public void keeperJobRunsEveryThirtyMinutes() {
        AlarmKeeperService.ensure(ctx);
        JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        JobInfo found = null;
        for (JobInfo j : js.getAllPendingJobs()) {
            if (j.getId() == AlarmKeeperService.JOB_ID) found = j;
        }
        assertNotNull("مهمة المراجعة اتجدولت", found);
        assertEquals("كل ٣٠ دقيقة", 30L * 60L * 1000L, found.getIntervalMillis());
    }

    @Test
    public void oldSixHourJobIsReplaced() {
        JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        js.schedule(new JobInfo.Builder(AlarmKeeperService.JOB_ID,
                new ComponentName(ctx, AlarmKeeperService.class))
                .setPeriodic(6L * 60L * 60L * 1000L)
                .build());
        AlarmKeeperService.ensure(ctx);
        JobInfo found = null;
        for (JobInfo j : js.getAllPendingJobs()) {
            if (j.getId() == AlarmKeeperService.JOB_ID) found = j;
        }
        assertNotNull(found);
        assertEquals("المهمة القديمة بتتستبدل بالمدى الجديد", 30L * 60L * 1000L, found.getIntervalMillis());
    }

    @Test
    public void gapCounterAndOneNotificationPerDay() {
        assertEquals("أول مرة", 1, prefs.bumpScheduleGap());
        assertEquals("تاني مرة", 2, prefs.bumpScheduleGap());
        assertEquals("العدّاد النهاردة", 2, prefs.getScheduleGapCount());
        assertEquals("لسه مفيش إشعار", false, prefs.isScheduleGapNotified());

        Notifications.showScheduleDropping(ctx, Collections.singletonList("أذان العصر"));
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull("إشعار «الجدولة بتضيع» طلع",
                Shadows.shadowOf(nm).getNotification(Notifications.ID_SCHEDULE_DROP));

        prefs.markScheduleGapNotified();
        assertEquals(true, prefs.isScheduleGapNotified());
    }
}
