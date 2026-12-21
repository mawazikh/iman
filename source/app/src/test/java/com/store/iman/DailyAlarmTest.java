package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowLooper;

import java.util.Calendar;
import java.util.List;

/** إشعار آية وحديث اليوم: منبه يومي الساعة ٨، وإشعار بيطلع بالآية والحديث. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class DailyAlarmTest {

    @org.junit.Before
    public void grantNotifications() {
        Shadows.shadowOf((android.app.Application) RuntimeEnvironment.getApplication())
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
    }

    private static long at(int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void nextFireIsEightOClockTomorrowIfPassed() {
        long morning = DailyAlarm.nextFire(at(6, 0));
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(morning);
        assertEquals("الساعة ٨", 8, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, c.get(Calendar.MINUTE));
        assertTrue("بعد ٦ الصبح", morning > at(6, 0));

        long evening = DailyAlarm.nextFire(at(23, 0));
        Calendar e = Calendar.getInstance();
        e.setTimeInMillis(evening);
        assertEquals(8, e.get(Calendar.HOUR_OF_DAY));
        assertTrue("بكرة مش النهاردة", evening > at(23, 0));
    }

    @Test
    public void scheduleSetsADailyAlarm() {
        Context c = RuntimeEnvironment.getApplication();
        DailyAlarm.schedule(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        ShadowAlarmManager shadow = Shadows.shadowOf(am);
        List<ShadowAlarmManager.ScheduledAlarm> alarms = shadow.getScheduledAlarms();
        assertTrue("فيه منبه متسجّل", alarms.size() >= 1);
        boolean daily = false;
        for (ShadowAlarmManager.ScheduledAlarm a : alarms) {
            if (a.operation != null && a.operation.getCreatorPackage() != null) daily = true;
        }
        assertTrue("المنبه بتاع التطبيق", daily);
    }

    @Test
    public void notificationCarriesTheAyahAndTheHadith() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        QuranData.preload(c, null);
        for (int i = 0; i < 100 && !QuranData.get().isLoaded(); i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(20);
        }
        assertTrue("القرآن اتحمّل", QuranData.get().isLoaded());
        DailyHadith.load(c);

        int[] ref = DailyVerse.today();
        Notifications.showDaily(c, DailyVerse.label(ref[0], ref[1]),
                DailyVerse.text(ref[0], ref[1]),
                DailyHadith.today() == null ? "" : DailyHadith.today().label());

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification n = Shadows.shadowOf(nm).getNotification(Notifications.ID_DAILY);
        assertNotNull("الإشعار اتعرض", n);
        assertEquals("آية وحديث اليوم", n.extras.getString(Notification.EXTRA_TITLE));
        String text = n.extras.getString(Notification.EXTRA_TEXT);
        assertNotNull(text);
        assertTrue("فيه اسم السورة: " + text, text.contains("سورة"));
        assertNotNull("قناة الإشعار", n.getChannelId());
        assertEquals(Notifications.CHANNEL_DAILY, n.getChannelId());
    }
}
