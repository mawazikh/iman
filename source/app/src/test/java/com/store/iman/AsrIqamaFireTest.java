package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.Application;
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

import java.util.Calendar;
import java.util.TimeZone;

/**
 * إقامة العصر: منبه حقيقي على وقت الإقامة، والتشغيل الكامل (خدمة + صوت + إشعار)
 * بنفس مسار الأذان. بيشتغل على وقت إقامة محاكى، من غير أي زرار تجربة في التطبيق.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AsrIqamaFireTest {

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
        p.setIqamaMinutes(prayer(c), 15);
        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        sam.setCanScheduleExactAlarms(true);
        sam.getScheduledAlarms().clear();
        Foreground.reset();
        return c;
    }

    /**
     * الصلاة اللي الاختبار بيشتغل عليها: العصر لو لسه مجاش النهاردة (ده اللي بيتأكد منه)،
     * وإلا أول صلاة بعدها — عشان الاختبار مايفشلش بعد العصر لمجرد إن الوقت عدّى.
     */
    private int prayer(Context c) {
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        long now = System.currentTimeMillis();
        int[] order = {PrayerTimes.ASR, PrayerTimes.MAGHRIB, PrayerTimes.ISHA, PrayerTimes.FAJR, PrayerTimes.DHUHR};
        for (int p : order) {
            if (pt.timeMillis[p] + 15 * 60000L > now + 5 * 60000L) return p;
        }
        return PrayerTimes.ASR;
    }

    private long asrTime(Context c) {
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(new Prefs(c).getPrayerMethod()), new Prefs(c).isHanafiAsr());
        assertTrue("المواقيت محسوبة", pt.isValid());
        return pt.timeMillis[prayer(c)];
    }

    /** خطة اليوم على وقت محاكى قبل العصر: لازم تحتوي أذان العصر وإقامة العصر على وقتها. */
    @org.junit.Before
    public void enableSyncReceivers() {
        AlertReceiver.SYNC_FOR_TESTS = true;
    }

    @Test
    public void planAtSimulatedTimeContainsAsrIqama() {
        Context c = seed();
        Prefs p = new Prefs(c);
        PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(p.getPrayerMethod()), p.isHanafiAsr());
        int pr = prayer(c);
        long asr = pt.timeMillis[pr];
        long now = asr - 60 * 60000L;
        java.util.List<long[]> plan = PrayerScheduler.plan(p, pt, now);
        boolean adhan = false, iqama = false;
        long iqamaAt = 0;
        for (long[] it : plan) {
            if (it[1] != pr) continue;
            if (it[0] == 0) adhan = true;
            if (it[0] == 1) { iqama = true; iqamaAt = it[2]; }
        }
        System.out.println("PLAN adhan=" + adhan + " iqama=" + iqama
                + " offset_min=" + ((iqamaAt - asr) / 60000));
        assertTrue("أذان العصر في الخطة", adhan);
        assertTrue("إقامة العصر في الخطة", iqama);
        assertEquals("فرق الإقامة", 15 * 60000L, iqamaAt - asr);

        java.util.List<long[]> afterAdhan = PrayerScheduler.plan(p, pt, asr + 60000L);
        boolean stillThere = false;
        for (long[] it : afterAdhan) if (it[0] == 1 && it[1] == pr) stillThere = true;
        System.out.println("PLAN_AFTER_ADHAN iqama=" + stillThere);
        assertTrue("الإقامة تفضل مجدولة بعد الأذان", stillThere);
    }

    /** المنبه لازم يكون متسجل على وقت الإقامة نفسه (العصر + ١٥ دقيقة). */
    @Test
    public void asrIqamaAlarmIsOnIqamaTime() {
        Context c = seed();
        PrayerScheduler.rescheduleAll(c);
        long asr = asrTime(c);
        long want = asr + 15 * 60000L;
        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        boolean found = false;

        for (ShadowAlarmManager.ScheduledAlarm a : sam.getScheduledAlarms()) {
            Intent i = a.operation == null ? null : Shadows.shadowOf(a.operation).getSavedIntent();
            if (i == null) continue;
            if (!PrayerScheduler.ACTION_IQAMA.equals(i.getAction())) continue;
            if (i.getIntExtra(PrayerScheduler.EXTRA_PRAYER, -1) != prayer(c)) continue;
            // أقرب مرة جاية للصلاة: النهاردة لو لسه، وإلا بكرة (والمواقيت بتفرق ثواني بين يوم ويوم)
            long nextDay = want + 86400000L;
            boolean sameDay = Math.abs(a.triggerAtTime - want) <= 5 * 60000L;
            boolean tomorrow = Math.abs(a.triggerAtTime - nextDay) <= 5 * 60000L;
            if (!sameDay && !tomorrow) continue;
            found = true;
            System.out.println("IQAMA_ALARM at=" + a.triggerAtTime + " want=" + want
                    + " diff_min=" + ((a.triggerAtTime - want) / 60000.0));
        }
        assertTrue("منبه إقامة العصر النهاردة لازم يكون متسجل على وقت الإقامة", found);
    }

    /** تشغيل مسار الإقامة كامل: خدمة أمامية + إشعار + صوت. */
    @Test
    public void asrIqamaStartsServiceAndPostsNotification() {
        Context c = seed();
        long at = System.currentTimeMillis() - 5000L;

        int rawId = Notifications.rawIdFor(c, Notifications.KIND_IQAMA, prayer(c), null);
        System.out.println("IQAMA_RAWID=" + rawId);

        Intent i = new Intent(c, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_IQAMA)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, prayer(c))
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        new AlertReceiver().onReceive(c, i);

        Intent started = Shadows.shadowOf((Application) c).getNextStartedService();
        System.out.println("STARTED_SERVICE=" + (started == null ? "null" : started.getAction()));
        assertNotNull("الإقامة لازم تطلب تشغيل الخدمة", started);
        assertEquals(AlertService.ACTION_PLAY, started.getAction());

        AlertService svc = Robolectric.buildService(AlertService.class, started)
                .create().startCommand(0, 0).get();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        ShadowNotificationManager snm = Shadows.shadowOf(nm);
        System.out.println("IQAMA_NOTIFICATIONS=" + snm.size());
        System.out.println("IQAMA_DUMP=\n" + AlarmLog.eventsDump(c));
        assertTrue("الإقامة لازم تعمل إشعار", snm.size() > 0);
        assertTrue("ملف صوت الإقامة لازم يتحل", rawId != 0);
    }

    /** نفس الفحص على الأذان، عشان المقارنة تبقى بنفس الأدوات. */
    @Test
    public void asrAdhanStartsServiceAndPostsNotification() {
        Context c = seed();
        long at = System.currentTimeMillis() - 5000L;
        Intent i = new Intent(c, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_ADHAN)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, at)
                .putExtra(PrayerScheduler.EXTRA_ADHAN_ID, new Prefs(c).getAdhanId(PrayerTimes.ASR));
        new AlertReceiver().onReceive(c, i);
        Intent started = Shadows.shadowOf((Application) c).getNextStartedService();
        assertNotNull("الأذان لازم يطلب تشغيل الخدمة", started);
        AlertService svc = Robolectric.buildService(AlertService.class, started)
                .create().startCommand(0, 0).get();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        ShadowNotificationManager snm = Shadows.shadowOf(nm);
        System.out.println("ADHAN_NOTIFICATIONS=" + snm.size());
        System.out.println("ADHAN_DUMP=\n" + AlarmLog.eventsDump(c));
        assertTrue("الأذان لازم يعمل إشعار", snm.size() > 0);
    }
}
