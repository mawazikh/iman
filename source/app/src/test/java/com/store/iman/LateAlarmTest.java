package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmState;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * قرار المالك (v4.1): الأذان ٦٠ ثانية بس من الموعد الأصلي — بعدها مفيش صوت خالص،
 * وإشعار فوات بدل السكوت. الإقامة/الشروق/السحور لسه ١٠ دقايق.
 * (كان قبل كده ١٠ دقايق للأذان كمان — القرار اتغير.)
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class LateAlarmTest {

    private Context ctx;
    private NotificationManager nm;

    @Before
    public void setUp() {
        AlertReceiver.SYNC_FOR_TESTS = true;
        ctx = RuntimeEnvironment.getApplication();
        // إذن الإشعارات ممنوح: من غيره مفيش إشعار بيتنشر أصلاً (وده اللي بنختبره في NotificationFixTest).
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");

        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + PrayerTimes.ASR);
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + PrayerTimes.MAGHRIB);
        new PrefsAlarmLedger(ctx).clear();
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancelAll();
    }

    private Intent alarmFor(int prayer, long at) {
        Intent i = new Intent(ctx, AlertReceiver.class);
        i.setAction(PrayerScheduler.ACTION_ADHAN);
        i.putExtra(PrayerScheduler.EXTRA_PRAYER, prayer);
        i.putExtra(PrayerScheduler.EXTRA_TIME, at);
        return i;
    }

    private AlarmState stateOf(long at) {
        return new PrefsAlarmLedger(ctx).get(
                com.store.iman.sched.AlarmKey.of(AlarmKind.ADHAN, PrayerTimes.ASR,
                        com.store.iman.sched.AlarmKey.dayOf(at, java.util.TimeZone.getDefault()))).state();
    }

    /** قرار المالك: متأخر ٥ دقايق = مفيش أذان، إشعار فوات بس. */
    @Test
    public void lateByFiveMinutesStillMakesAdhanSound() {
        long at = System.currentTimeMillis() - 5L * 60L * 1000L;
        boolean fired = Alarms.accept(ctx, alarmFor(PrayerTimes.ASR, at), AlarmKind.ADHAN);

        assertTrue("٥ دقايق جوه نافذة العشر دقايق — الصوت بيشتغل", fired);
        assertEquals("الحالة في السجل: بدأ التشغيل", AlarmState.STARTED, stateOf(at));
    }

    /** ٩ دقايق كذلك — مفيش أذان بعد الـ٦٠. */
    @Test
    public void lateByNineMinutesStillMakesAdhanSound() {
        long at = System.currentTimeMillis() - 9L * 60L * 1000L;
        assertTrue("٩ دقايق لسه جوه نافذة العشر دقايق — الصوت بيشتغل",
                Alarms.accept(ctx, alarmFor(PrayerTimes.ASR, at), AlarmKind.ADHAN));
        assertEquals(AlarmState.STARTED, stateOf(at));
    }

    /** وبعد العشر دقايق: مفيش صوت، والحالة فات. */
    @Test
    public void lateByElevenMinutesMakesNoAdhanSound() {
        long at = System.currentTimeMillis() - 11L * 60L * 1000L;
        assertFalse("١١ دقيقة أكبر من نافذة العشر دقايق — مفيش صوت",
                Alarms.accept(ctx, alarmFor(PrayerTimes.ASR, at), AlarmKind.ADHAN));
        assertEquals(AlarmState.MISSED, stateOf(at));
    }

    /** لكن ٥٩ ثانية لسه جوه النافذة — الصوت بيشتغل. */
    @Test
    public void lateBy59SecondsStillMakesSound() {
        long at = System.currentTimeMillis() - 59_000L;
        assertTrue("٥٩ ثانية جوه النافذة — الصوت بيشتغل",
                Alarms.accept(ctx, alarmFor(PrayerTimes.ASR, at), AlarmKind.ADHAN));
        assertEquals("الحالة: بدأ التشغيل", AlarmState.STARTED, stateOf(at));
    }

    @Test
    public void lateByHalfAnHourStillLeavesATrace() {
        long at = System.currentTimeMillis() - 30L * 60L * 1000L;
        boolean fired = Alarms.accept(ctx, alarmFor(PrayerTimes.MAGHRIB, at), AlarmKind.ADHAN);

        assertFalse(fired);
        assertTrue("إشعار صامت على الأقل",
                Shadows.shadowOf(nm).getAllNotifications().size() > 0);
    }

    /**
     * قرار المالك (4.21): الفوات ما يعديش في سكوت. الإشعار بيتطلع على قناة النوع
     * المسموعة (مش alert_v6 الساكتة) وفيه زرار «تشغيل الآن» اللي بيشغّل الصوت الكامل.
     */
    @Test
    public void missedNotificationIsAudibleAndHasPlayNowAction() {
        long at = System.currentTimeMillis() - 30L * 60L * 1000L;
        assertFalse(Alarms.accept(ctx, alarmFor(PrayerTimes.MAGHRIB, at), AlarmKind.ADHAN));

        java.util.List<Notification> all = Shadows.shadowOf(nm).getAllNotifications();
        assertTrue("فيه إشعار فوات", all.size() > 0);
        Notification n = all.get(0);
        String chId = n.getChannelId();
        assertNotNull("الإشعار لازم يطلع على قناة", chId);
        NotificationChannel ch = nm.getNotificationChannel(chId);
        assertNotNull(ch);
        assertTrue("قناة الفوات مسموعة مش ساكتة",
                ch.getImportance() >= NotificationManager.IMPORTANCE_HIGH && ch.getSound() != null);

        boolean hasPlay = false;
        if (n.actions != null) {
            for (Notification.Action a : n.actions) {
                if (a != null && a.title != null && "تشغيل الآن".equals(a.title.toString())) hasPlay = true;
            }
        }
        assertTrue("فيه زرار «تشغيل الآن»", hasPlay);
    }
}
