package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.Application;
import android.content.Context;
import android.content.Intent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * محاكاة على مواقيت الصلاة الحقيقية (مش زرار تجربة): الأذان والإقامة والشروق والسحور
 * كل واحد بيمشي من الـreceiver للخدمة، ولازم يسيب سطر واحد في سجل المنبهات.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AlarmKindLogSimTest {

    private static final double LAT = 30.0131;
    private static final double LON = 31.2089;
    private Context ctx;

    @Before
    public void setUp() {
        AlertReceiver.SYNC_FOR_TESTS = true;
        ctx = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", LAT, LON);
        for (int i = 0; i < 6; i++) {
            p.setAdhanEnabled(i, true);
            p.setIqamaEnabled(i, true);
            p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + i);
            p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_IQAMA + "_" + i);
        }
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_SUNRISE + "_" + PrayerTimes.FAJR);
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_SUHOOR + "_" + PrayerTimes.FAJR);
        new PrefsAlarmLedger(ctx).clear();
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        ShadowAlarmManager sam = Shadows.shadowOf((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE));
        sam.setCanScheduleExactAlarms(true);
        sam.getScheduledAlarms().clear();
        Foreground.reset();
        ctx.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit()
                .remove("entries").remove("events").commit();
    }

    private PrayerTimes times() {
        Prefs p = new Prefs(ctx);
        return PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(p.getPrayerMethod()), p.isHanafiAsr());
    }

    private List<AlarmLog.Entry> log() {
        return AlarmLog.entries(ctx);
    }

    private void fire(String action, int prayer, long at, String adhanId) {
        Intent i = new Intent(ctx, AlertReceiver.class).setAction(action)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, prayer)
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        if (adhanId != null) i.putExtra(PrayerScheduler.EXTRA_ADHAN_ID, adhanId);
        new AlertReceiver().onReceive(ctx, i);
        Intent started = Shadows.shadowOf((Application) ctx).getNextStartedService();
        // مسارين ممكنين وكلاهما لازم يسيب سطر: الخدمة (في وقته) أو الاحتياطي المسموع (متأخر)
        if (started != null) {
            Robolectric.buildService(AlertService.class, started).create().startCommand(0, 0).get();
        }
    }

    /** أذان العصر على وقته الحقيقي النهاردة. */
    @Test
    public void adhanOnItsRealTimeLeavesOneLine() {
        PrayerTimes pt = times();
        assertTrue("المواقيت محسوبة", pt.isValid());
        long at = System.currentTimeMillis();
        System.out.println("SIM adhan asr_scheduled=" + pt.timeMillis[PrayerTimes.ASR] + " fired_at=" + at);
        fire(PrayerScheduler.ACTION_ADHAN, PrayerTimes.ASR, at, new Prefs(ctx).getAdhanId(PrayerTimes.ASR));
        List<AlarmLog.Entry> es = log();
        assertEquals("سطر واحد للأذان: " + AlarmLog.recent(ctx), 1, es.size());
        assertEquals(Notifications.KIND_ADHAN, es.get(0).kind);
        assertEquals(PrayerTimes.ASR, es.get(0).prayer);
    }

    /** إقامة العصر على وقتها الحقيقي (وقت الأذان + دقايق الإقامة). */
    @Test
    public void iqamaOnItsRealTimeLeavesOneLine() {
        Prefs p = new Prefs(ctx);
        p.setIqamaMinutes(PrayerTimes.ASR, 15);
        PrayerTimes pt = times();
        long at = System.currentTimeMillis();
        System.out.println("SIM iqama asr_scheduled=" + (pt.timeMillis[PrayerTimes.ASR] + 15 * 60000L) + " fired_at=" + at);
        fire(PrayerScheduler.ACTION_IQAMA, PrayerTimes.ASR, at, null);
        List<AlarmLog.Entry> es = log();
        assertEquals("سطر واحد للإقامة: " + AlarmLog.recent(ctx), 1, es.size());
        assertEquals(Notifications.KIND_IQAMA, es.get(0).kind);
        assertEquals(PrayerTimes.ASR, es.get(0).prayer);
    }

    /** الشروق على وقته الحقيقي. */
    @Test
    public void sunriseOnItsRealTimeLeavesOneLine() {
        PrayerTimes pt = times();
        long at = System.currentTimeMillis();
        System.out.println("SIM sunrise_scheduled=" + pt.timeMillis[PrayerTimes.SUNRISE] + " fired_at=" + at);
        fire(PrayerScheduler.ACTION_SUNRISE, PrayerTimes.FAJR, at, null);
        List<AlarmLog.Entry> es = log();
        assertEquals("سطر واحد للشروق: " + AlarmLog.recent(ctx), 1, es.size());
        assertEquals(Notifications.KIND_SUNRISE, es.get(0).kind);
    }

    /** السحور على وقته الحقيقي. */
    @Test
    public void suhoorOnItsRealTimeLeavesOneLine() {
        PrayerTimes pt = times();
        long at = System.currentTimeMillis();
        System.out.println("SIM suhoor_scheduled=" + (pt.timeMillis[PrayerTimes.FAJR] - 30 * 60000L) + " fired_at=" + at);
        fire(PrayerScheduler.ACTION_SUHOOR, PrayerTimes.FAJR, at, null);
        List<AlarmLog.Entry> es = log();
        assertEquals("سطر واحد للسحور: " + AlarmLog.recent(ctx), 1, es.size());
        assertEquals(Notifications.KIND_SUHOOR, es.get(0).kind);
    }
}
