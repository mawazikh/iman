package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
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
import org.robolectric.shadows.ShadowNotificationManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * إقامة العصر: (١) قناة الإشعار القديمة الساكتة على الجهاز بتتبدّل،
 * (٢) منبه الإقامة بيفضل مجدول بعد ما الأذان يشتغل ويعيد الجدولة،
 * (٣) وقت الإقامة المحاكى بيشغّل الصوت فعلاً.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class IqamaFixTest {

    private static final double LAT = 30.0131;
    private static final double LON = 31.2089;

    private Context seed() {
        Context c = RuntimeEnvironment.getApplication();
        // إذن الإشعارات ممنوح: النشر الفاشل مابقاش يتسجل «اتشغّل»، فالتست لازم يبقى في
        // نفس حالة التطبيق الحقيقية (الإذن مطلوب وممنوح).
        Shadows.shadowOf((android.app.Application) c)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Prefs p = new Prefs(c);
        p.setGeo("EG", "الجيزة", LAT, LON);
        for (int i = 0; i < 6; i++) {
            p.setAdhanEnabled(i, true);
            p.setIqamaEnabled(i, true);
        }
        p.setIqamaMinutes(PrayerTimes.ASR, 20);
        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        sam.setCanScheduleExactAlarms(true);
        sam.getScheduledAlarms().clear();
        Foreground.reset();
        return c;
    }

    private static String iqamaId(Context c) {
        return Notifications.iqamaChannel(c);
    }

    private static long asrTime(Context c) {
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        assertTrue("المواقيت محسوبة", pt.isValid());
        return pt.timeMillis[PrayerTimes.ASR];
    }

    /** القناة اللي على جهاز المستخدم من نسخة قديمة: ساكتة، وصوتها فاضي. */
    @org.junit.Before
    public void enableSyncReceivers() {
        AlertReceiver.SYNC_FOR_TESTS = true;
    }

    @Test
    public void staleSilentIqamaChannelIsReplaced() {
        Context c = RuntimeEnvironment.getApplication();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        String raw = IqamaCatalog.rawNameFor(c, "mishary");

        NotificationChannel dead = new NotificationChannel("iqama_v3_" + raw, "الإقامة",
                NotificationManager.IMPORTANCE_NONE);
        dead.setSound(null, null);
        nm.createNotificationChannel(dead);
        NotificationChannel dead2 = new NotificationChannel("iqama_v3_iqama_short_esam", "الإقامة",
                NotificationManager.IMPORTANCE_LOW);
        nm.createNotificationChannel(dead2);

        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);

        assertNull("قناة v3 الساكتة لازم تتمسح", nm.getNotificationChannel("iqama_v3_" + raw));
        assertNull("أي قناة إقامة قديمة تانية تتمسح", nm.getNotificationChannel("iqama_v3_iqama_short_esam"));
        NotificationChannel now = nm.getNotificationChannel(iqamaId(c));
        assertNotNull("قناة الإقامة الجديدة", now);
        assertEquals("الأهمية عالية", NotificationManager.IMPORTANCE_HIGH, now.getImportance());
        assertNotNull("صوت القناة موجود", now.getSound());
    }

    /** الصلاة اللي أذانها وإقامتها لسه جايين النهاردة (العصر لو لسه مجاش، وإلا اللي بعده). */
    private int nextPrayer(Context c) {
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        long now = System.currentTimeMillis();
        int[] order = {PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA, PrayerTimes.FAJR, PrayerTimes.DHUHR};
        for (int p : order) {
            if (pt.timeMillis[p] + 20 * 60000L > now + 5 * 60000L) return p;
        }
        return PrayerTimes.ASR;
    }

    /** أول إقامة لسه جاية (النهاردة أو بكرة) — وقتها الحقيقي من المواقيت. */
    private long[] firstFutureIqama(Context c) {
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        long now = System.currentTimeMillis();
        int[] order = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        for (int p : order) {
            long iq = pt.timeMillis[p] + 20 * 60000L;
            if (iq > now + 5 * 60000L) return new long[]{p, iq};
        }
        Calendar c2 = Calendar.getInstance(TimeZone.getDefault());
        c2.add(Calendar.DAY_OF_YEAR, 1);
        PrayerTimes tomorrow = PrayerTimes.compute(c2, LAT, LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        return new long[]{PrayerTimes.FAJR, tomorrow.timeMillis[PrayerTimes.FAJR] + 20 * 60000L};
    }

    /** منبه الإقامة لازم يفضل موجود بعد إعادة بناء الجدولة (اللي بتحصل بعد كل أذان). */
    @Test
    public void iqamaAlarmSurvivesTheAdhanReschedule() {
        Context c = seed();
        PrayerScheduler.rescheduleAll(c);
        long[] next = firstFutureIqama(c);
        int prayer = (int) next[0];
        long want = next[1];
        assertEquals("منبه الإقامة قبل إعادة البناء", 1, countIqamaAlarms(c, want, prayer));
        Alarms.rebuild(c, com.store.iman.sched.AlarmSync.Reason.AFTER_ALERT);
        assertEquals("منبه الإقامة بعد إعادة البناء", 1, countIqamaAlarms(c, want, prayer));
    }

    private static int countIqamaAlarms(Context c, long want, int prayer) {
        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        int n = 0;
        for (ShadowAlarmManager.ScheduledAlarm a : sam.getScheduledAlarms()) {
            Intent i = a.operation == null ? null : Shadows.shadowOf(a.operation).getSavedIntent();
            if (i == null) continue;
            if (!PrayerScheduler.ACTION_IQAMA.equals(i.getAction())) continue;
            if (i.getIntExtra(PrayerScheduler.EXTRA_PRAYER, -1) != prayer) continue;
            if (a.triggerAtTime == want) n++;
        }
        return n;
    }

    /** وقت الإقامة المحاكى: الخدمة تشتغل، والإشعار يطلع على قناة موجودة فعلاً. */
    @Test
    public void iqamaAtSimulatedTimePlaysAndPostsOnARealChannel() {
        Context c = seed();
        Notifications.ensureChannels(c, AdhanCatalog.DEFAULT_ID);
        long at = System.currentTimeMillis() - 5000L;

        Intent i = new Intent(c, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_IQAMA)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        new AlertReceiver().onReceive(c, i);

        Intent started = Shadows.shadowOf((Application) c).getNextStartedService();
        assertNotNull("الإقامة لازم تشغّل الخدمة", started);
        assertEquals(AlertService.ACTION_PLAY, started.getAction());
        assertEquals(Notifications.KIND_IQAMA, started.getStringExtra("kind"));

        AlertService svc = Robolectric.buildService(AlertService.class, started)
                .create().startCommand(0, 0).get();
        assertNotNull(svc);

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        ShadowNotificationManager snm = Shadows.shadowOf(nm);
        List<Notification> posted = new ArrayList<>(snm.getAllNotifications());
        assertTrue("الإقامة لازم تعمل إشعار", posted.size() > 0);
        for (Notification n : posted) {
            String ch = n.getChannelId();
            System.out.println("IQAMA_NOTIF channel=" + ch);
            if (ch != null && ch.startsWith("iqama")) {
                assertNotNull("قناة الإشعار لازم تكون موجودة", nm.getNotificationChannel(ch));
            }
        }
    }
}
