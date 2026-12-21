package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
 * الفشل اللي المستخدم شافه في v118: منبه اتأخر أكتر من ٦٠ ثانية كان بيختفي تمامًا
 * (لا صوت ولا إشعار). دلوقتي: تأخير لحد ١٠ دقايق → الصوت يطلع متأخر،
 * وأكتر من كده → إشعار صامت. مفيش صلاة تختفي من غير أثر.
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

    @Test
    public void lateByFiveMinutesStillMakesSound() {
        long at = System.currentTimeMillis() - 5L * 60L * 1000L;
        boolean fired = Alarms.accept(ctx, alarmFor(PrayerTimes.ASR, at), AlarmKind.ADHAN);

        assertFalse("متأخر أكتر من ٦٠ ثانية فمش «في وقته»", fired);
        assertTrue("لازم يبقى فيه إشعار — الصلاة ما تختفيش",
                Shadows.shadowOf(nm).getAllNotifications().size() > 0);
        assertEquals("الحالة في السجل MISSED",
                AlarmState.MISSED, new PrefsAlarmLedger(ctx).get(
                        com.store.iman.sched.AlarmKey.of(AlarmKind.ADHAN, PrayerTimes.ASR,
                                com.store.iman.sched.AlarmKey.dayOf(at, java.util.TimeZone.getDefault()))).state());
    }

    @Test
    public void lateByHalfAnHourStillLeavesATrace() {
        long at = System.currentTimeMillis() - 30L * 60L * 1000L;
        boolean fired = Alarms.accept(ctx, alarmFor(PrayerTimes.MAGHRIB, at), AlarmKind.ADHAN);

        assertFalse(fired);
        assertTrue("إشعار صامت على الأقل",
                Shadows.shadowOf(nm).getAllNotifications().size() > 0);
    }
}
