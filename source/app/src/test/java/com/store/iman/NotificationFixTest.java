package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmPlanner;
import com.store.iman.sched.AlarmRequest;
import com.store.iman.sched.DayTimes;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * الإشعارات: مفيش إشعار بيسقط في صمت.
 * ١) إذن الإشعارات مرفوض → مفيش نشر، والسبب متسجل، والعلم بيتحفظ للتحذير في الرئيسية.
 * ٢) إذن ممنوح → الإشعار بيتنشر فعلاً.
 * ٣) التذكيرات: التأخير ما بيلغيهاش — بتتنفّذ متأخر لحد ساعتين.
 * ٤) أذكار الصلاة: إقامة + ١٠ دقايق، أو أذان + ٣٠ دقيقة لو الإقامة مقفولة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class NotificationFixTest {

    private Context ctx;
    private NotificationManager nm;
    private Prefs prefs;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        new PrefsAlarmLedger(ctx).clear();
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancelAll();
        Shadows.shadowOf(nm).setNotificationsEnabled(true);
    }

    private String alarmLog() {
        // سجل الملاحظات (AlarmLog.note) مفتاحه «notes» جوه نفس المخزن.
        return ctx.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE)
                .getString("notes", "");
    }

    @Test
    public void deniedPermissionPostsNothingAndIsRecorded() {
        Shadows.shadowOf((android.app.Application) ctx)
                .denyPermissions("android.permission.POST_NOTIFICATIONS");
        assertFalse("الفحص لازم يقول ممنوع", Notifications.canPost(ctx));

        Notifications.showAdhkar(ctx, PrayerTimes.FAJR, System.currentTimeMillis());

        assertEquals("مفيش إشعار اتنشر", 0,
                Shadows.shadowOf(nm).getAllNotifications().size());
        assertTrue("العلم محفوظ للتحذير", prefs.notificationsBlocked());
        assertTrue("السبب مكتوب في السجل: " + alarmLog(), alarmLog().contains("إذن الإشعارات"));
    }

    @Test
    public void grantedPermissionPostsTheNotification() {
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        assertTrue("الفحص لازم يقول مسموح", Notifications.canPost(ctx));

        Notifications.showAdhkar(ctx, PrayerTimes.FAJR, System.currentTimeMillis());

        assertTrue("الإشعار اتنشر فعلاً",
                Shadows.shadowOf(nm).getAllNotifications().size() > 0);
        assertFalse("العلم اترفع بعد نجاح النشر", prefs.notificationsBlocked());
    }

    @Test
    public void aReminderThatCameLateStillRuns() {
        long at = System.currentTimeMillis() - 30L * 60L * 1000L;
        Intent i = new Intent(ctx, AdhkarReceiver.class);
        i.setAction(PrayerScheduler.ACTION_ADHKAR);
        i.putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
        i.putExtra(PrayerScheduler.EXTRA_TIME, at);

        boolean run = Alarms.acceptReminder(ctx, i, AlarmKind.ADHKAR);

        assertTrue("تذكير متأخر ٣٠ دقيقة لازم يتنفّذ", run);
    }

    @Test
    public void aReminderOlderThanTheWindowIsOnlyLogged() {
        long at = System.currentTimeMillis() - 3L * 60L * 60L * 1000L;
        Intent i = new Intent(ctx, AdhkarReceiver.class);
        i.setAction(PrayerScheduler.ACTION_ADHKAR);
        i.putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
        i.putExtra(PrayerScheduler.EXTRA_TIME, at);

        boolean run = Alarms.acceptReminder(ctx, i, AlarmKind.ADHKAR);

        assertFalse("تذكير فات ٣ ساعات ميتنفذش", run);
        assertTrue("بس لازم يبقى له أثر في السجل: " + alarmLog(),
                alarmLog().contains("تذكير فات بكتير"));
    }

    @Test
    public void anAdhanStillKeepsItsStrictTolerance() {
        long at = System.currentTimeMillis() - 30L * 60L * 1000L;
        Intent i = new Intent(ctx, AlertReceiver.class);
        i.setAction(PrayerScheduler.ACTION_ADHAN);
        i.putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR);
        i.putExtra(PrayerScheduler.EXTRA_TIME, at);

        assertFalse("الأذان زي ما هو: متأخر ٣٠ دقيقة ميتضربش",
                Alarms.accept(ctx, i, AlarmKind.ADHAN));
    }

    /** أذكار الصلاة: لكل صلاة تنبيه واحد، بوقته المحسوب من الإقامة أو من الأذان. */
    @Test
    public void prayerAdhkarIsPlannedForEachPrayer() {
        for (int p = 0; p < 5; p++) {
            prefs.setAdhanEnabled(p, true);
            prefs.setIqamaEnabled(p, false);
            prefs.setIqamaMinutes(p, 20);
        }
        prefs.setIqamaEnabled(PrayerTimes.DHUHR, true);

        TimeZone tz = TimeZone.getDefault();
        Calendar c = Calendar.getInstance(tz);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 1);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long now = c.getTimeInMillis();

        AndroidDays days = new AndroidDays(prefs);
        DayTimes today = days.day(0, tz);
        AlarmPlanner planner = new AlarmPlanner(days, new AndroidAlarmPrefs(prefs));
        List<AlarmRequest> plan = planner.plan(now, now + 3L * 86_400_000L, tz);

        Calendar d0 = Calendar.getInstance(tz);
        int day = d0.get(Calendar.YEAR) * 10000 + (d0.get(Calendar.MONTH) + 1) * 100
                + d0.get(Calendar.DAY_OF_MONTH);
        int found = 0;
        for (AlarmRequest r : plan) {
            if (r.key().kind() != AlarmKind.PRAYER_ADHKAR) continue;
            if (r.key().day() != day) continue;      // يوم النهارده بس
            int p = r.key().prayer();
            if (p == PrayerTimes.SUNRISE) continue;
            long adhan = today.at(p);
            if (adhan <= 0L) continue;
            long expected;
            if (p == PrayerTimes.DHUHR) {
                expected = adhan + 20L * 60_000L + 10L * 60_000L;   // إقامة + ١٠
            } else {
                expected = adhan + 30L * 60_000L;                    // أذان + ٣٠
            }
            assertEquals("وقت أذكار " + PrayerTimes.NAMES[p], expected, r.atMillis());
            found++;
        }
        assertTrue("لازم يبقى فيه تنبيهات أذكار صلاة في الخطة: " + found, found >= 5);
    }
}
