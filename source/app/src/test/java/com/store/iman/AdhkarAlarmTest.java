package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmSync;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * أذكار الصباح والمساء: تذكير واحد لكل فترة، مربوط بمواقيت الصلاة (فجر/عصر + ٢٠ دقيقة)،
 * على قناة مستقلة، والضغط بيفتح شاشة الأذكار على التاب الصح.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhkarAlarmTest {

    private static final double LAT = 30.0131, LON = 31.2089;
    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        // إذن الإشعارات ممنوح: من غيره مفيش إشعار بيتنشر أصلاً (وده اللي بنختبره في NotificationFixTest).
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");

        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", LAT, LON);
    }

    private PrayerTimes today() {
        Prefs p = new Prefs(ctx);
        return PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(p.getPrayerMethod()), p.isHanafiAsr());
    }

    @Test
    public void planHasMorningAndEveningTwentyMinutesAfterThePrayer() {
        PrayerTimes pt = today();
        assertTrue("المواقيت محسوبة", pt.isValid());
        long now = pt.timeMillis[PrayerTimes.FAJR] - 3 * 60 * 60 * 1000L;
        List<long[]> plan = PrayerScheduler.plan(new Prefs(ctx), pt, now);

        long morning = 0, evening = 0;
        int morningCount = 0, eveningCount = 0;
        for (long[] it : plan) {
            if (it[0] != 4) continue;
            if (it[1] == PrayerTimes.FAJR) { morning = it[2]; morningCount++; }
            if (it[1] == PrayerTimes.ASR) { evening = it[2]; eveningCount++; }
        }
        assertEquals("تذكير صباح واحد", 1, morningCount);
        assertEquals("تذكير مساء واحد", 1, eveningCount);
        assertEquals("الصباح بعد الفجر بـ٢٠ دقيقة", 20 * 60000L, morning - pt.timeMillis[PrayerTimes.FAJR]);
        assertEquals("المساء بعد العصر بـ٢٠ دقيقة", 20 * 60000L, evening - pt.timeMillis[PrayerTimes.ASR]);
    }

    @Test
    public void noSavedLocationMeansNoAdhkar() {
        // من غير موقع محفوظ: مفيش تذكير — قاعدة «مفيش موقع افتراضي».
        ctx.getSharedPreferences("islami_prefs", Context.MODE_PRIVATE).edit().clear().commit();
        Prefs p = new Prefs(ctx);
        assertTrue("مفيش موقع محفوظ", !p.hasRealLocation());
        com.store.iman.sched.AlarmPlanner planner = new com.store.iman.sched.AlarmPlanner(
                new AndroidDays(p), new AndroidAlarmPrefs(p));
        long now = System.currentTimeMillis();
        List<com.store.iman.sched.AlarmRequest> plan =
                planner.plan(now, now + 86_400_000L, TimeZone.getDefault());
        for (com.store.iman.sched.AlarmRequest r : plan) {
            assertTrue("مفيش أذكار من غير موقع", r.key().kind() != AlarmKind.ADHKAR);
        }
    }

    @Test
    public void notificationGoesOnItsOwnChannelAndOpensTheRightTab() {
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull("قناة الأذكار موجودة", nm.getNotificationChannel(Notifications.CHANNEL_ADHKAR));
        assertTrue("قناة مستقلة عن الأذان",
                !Notifications.CHANNEL_ADHKAR.equals(Notifications.CHANNEL_ALERT));

        long at = System.currentTimeMillis();
        Notifications.showAdhkar(ctx, PrayerTimes.FAJR, at);
        Notifications.showAdhkar(ctx, PrayerTimes.ASR, at);
        Notifications.showAdhkar(ctx, PrayerTimes.FAJR, at + 1000);

        ShadowNotificationManager snm = Shadows.shadowOf(nm);
        List<Notification> all = new ArrayList<Notification>(snm.getAllNotifications());
        assertEquals("إشعارين بس: صباح ومساء — مش بيتكدس", 2, all.size());

        Intent morning = Shadows.shadowOf(all.get(0).contentIntent).getSavedIntent();
        Intent evening = Shadows.shadowOf(all.get(1).contentIntent).getSavedIntent();
        assertNotNull(morning);
        assertNotNull(evening);
        assertTrue("بيفتح شاشة الأذكار",
                morning.getComponent().getClassName().endsWith("AdhkarSectionActivity"));
        int t1 = morning.getIntExtra(AdhkarSectionActivity.EXTRA_SECTION, -1);
        int t2 = evening.getIntExtra(AdhkarSectionActivity.EXTRA_SECTION, -1);
        assertTrue("تاب الصباح", t1 == AdhkarSections.TAB_MORNING || t2 == AdhkarSections.TAB_MORNING);
        assertTrue("تاب المساء", t1 == AdhkarSections.TAB_EVENING || t2 == AdhkarSections.TAB_EVENING);
    }

    /** آية وحديث اليوم: متسجلين كل يوم الساعة ٨ الصبح، ومش بيتلغوا. */
    @Test
    public void dailyVerseIsPlannedEveryDayAtEight() {
        AlarmSync sync = Alarms.sync(ctx);
        sync.rebuild(AlarmSync.Reason.START, TimeZone.getDefault());
        long now = System.currentTimeMillis();
        int found = 0;
        Calendar c = Calendar.getInstance();
        for (AlarmEntry e : sync.ledger().entries()) {
            if (e.key().kind() != AlarmKind.DAILY) continue;
            c.setTimeInMillis(e.scheduledAt());
            assertEquals("الساعة ٨ الصبح", 8, c.get(Calendar.HOUR_OF_DAY));
            assertEquals("بالظبط على الساعة", 0, c.get(Calendar.MINUTE));
            found++;
        }
        assertTrue("آية وحديث اليوم متسجلين في الأيام الجاية (" + found + ")", found >= 2);
    }
}
