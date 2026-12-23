package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.PendingIntent;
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
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.List;

/**
 * الفحص اللي قبل كل صلاة بخمس دقايق: بيسأل «التنبيه الجاي متسجل عند النظام؟»
 * ولو مش متسجل بيعيد تسليحه في اللحظة — من غير صوت ومن غير إشعار.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PreflightTest {

    private Context ctx;
    private Prefs prefs;
    private ShadowAlarmManager shadow;
    private AlarmManager am;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        shadow = Shadows.shadowOf(am);
        shadow.setCanScheduleExactAlarms(true);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        prefs.setSunriseAlertEnabled(true);
        shadow.getScheduledAlarms().clear();
        AlertReceiver.SYNC_FOR_TESTS = true;
    }

    /** سلسلة البيانات اللي بيعرف بيها منبه الحدث: iman-alarm://<نوع>/<صلاة>/<يوم>. */
    private static String uriOf(AlarmEntry e) {
        return "iman-alarm://" + e.key().kind().code() + "/" + e.key().prayer() + "/" + e.key().day();
    }

    private static int countWithUri(ShadowAlarmManager shadow, String uri) {
        int n = 0;
        for (ShadowAlarmManager.ScheduledAlarm sa : shadow.getScheduledAlarms()) {
            PendingIntent op = sa.operation;
            if (op == null) continue;
            Intent saved = Shadows.shadowOf(op).getSavedIntent();
            String data = saved == null || saved.getData() == null ? "" : saved.getData().toString();
            if (uri.equals(data)) n++;
        }
        return n;
    }

    /** مسح منبه واحد من النظام بس — من غير ما نلمس السجل (زي ما النظام بيعمل). */
    private static int drop(AlarmManager am, ShadowAlarmManager shadow, String uri) {
        java.util.List<PendingIntent> doomed = new java.util.ArrayList<PendingIntent>();
        for (ShadowAlarmManager.ScheduledAlarm sa : shadow.getScheduledAlarms()) {
            PendingIntent op = sa.operation;
            if (op == null) continue;
            Intent saved = Shadows.shadowOf(op).getSavedIntent();
            String data = saved == null || saved.getData() == null ? "" : saved.getData().toString();
            if (uri.equals(data)) doomed.add(op);
        }
        for (PendingIntent op : doomed) { am.cancel(op); op.cancel(); }
        return doomed.size();
    }

    private AlarmEntry firstPending(AlarmKind kind) {
        AlarmSync sync = Alarms.sync(ctx);
        long now = System.currentTimeMillis();
        AlarmEntry best = null;
        for (AlarmEntry e : sync.pending(now)) {
            if (e.key().kind() != kind) continue;
            if (e.key().prayer() != PrayerTimes.FAJR) continue;
            if (best == null || e.scheduledAt() < best.scheduledAt()) best = e;
        }
        return best;
    }

    @Test
    public void preflightBringsBackAnAlertTheSystemDropped() {
        Alarms.rebuild(ctx, AlarmSync.Reason.MANUAL);
        int before = shadow.getScheduledAlarms().size();
        assertTrue("الخطة اتسلّحت", before > 0);

        AlarmEntry target = firstPending(AlarmKind.ADHAN);
        AlarmEntry check = firstPending(AlarmKind.PREFLIGHT);
        assertNotNull("في أذان فجر جاي", target);
        assertNotNull("في فحص قبل الفجر", check);

        String targetUri = uriOf(target);
        assertEquals("الأذان متسجل قبل المسح", 1, countWithUri(shadow, targetUri));
        assertEquals("اتمسح من النظام", 1, drop(am, shadow, targetUri));
        assertEquals("بقى ناقص فعلًا", 0, countWithUri(shadow, targetUri));

        // الفحص بيوصل قبل الصلاة بخمس دقايق ويلاقي الأذان ناقص → يعيد تسليحه
        Intent intent = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_PREFLIGHT)
                .putExtra(AndroidAlarmGateway.EXTRA_KEY, check.key().id())
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR)
                .putExtra(PrayerScheduler.EXTRA_TIME, check.scheduledAt());
        AlertReceiver.run(ctx, intent, AlarmKind.PREFLIGHT, null);

        assertEquals("الأذان رجع متسجل", 1, countWithUri(shadow, targetUri));
        assertEquals("الخطة رجعت لكمالها", before, shadow.getScheduledAlarms().size());
    }

    @Test
    public void preflightIsSilentAndLeavesThePlanAloneWhenEverythingIsThere() {
        Alarms.rebuild(ctx, AlarmSync.Reason.MANUAL);
        int before = shadow.getScheduledAlarms().size();

        AlarmEntry check = firstPending(AlarmKind.PREFLIGHT);
        assertNotNull("في فحص قبل الفجر", check);

        Intent intent = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_PREFLIGHT)
                .putExtra(AndroidAlarmGateway.EXTRA_KEY, check.key().id())
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR)
                .putExtra(PrayerScheduler.EXTRA_TIME, check.scheduledAt());
        AlertReceiver.run(ctx, intent, AlarmKind.PREFLIGHT, null);

        assertEquals("مفيش لمس للجدولة وهي سليمة", before, shadow.getScheduledAlarms().size());
        List<AlarmLog.Entry> played = AlarmLog.entries(ctx);
        assertEquals("الفحص نفسه مالوش صوت ولا سطر تشغيل", 0, played.size());
    }
}
