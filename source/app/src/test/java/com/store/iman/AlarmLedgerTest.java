package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKey;
import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmState;
import com.store.iman.sched.AlarmSync;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.TimeZone;

/**
 * المعمارية الجديدة على مستوى التطبيق: سجل دائم لكل حدث، مسار واحد للمنبهات،
 * وسياسة الـ٦٠ ثانية بتتطبق على اللي بيوصل فعلًا.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlarmLedgerTest {

    private Context ctx;
    private Prefs prefs;
    private ShadowAlarmManager sam;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 6; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        prefs.setSunriseAlertEnabled(true);
        sam = Shadows.shadowOf((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE));
        sam.setCanScheduleExactAlarms(true);
        sam.getScheduledAlarms().clear();
        new PrefsAlarmLedger(ctx).clear();
    }

    private AlarmEntry firstScheduled(AlarmKind kind) {
        for (AlarmEntry e : new PrefsAlarmLedger(ctx).entries()) {
            if (e.key().kind() == kind && e.state() == AlarmState.SCHEDULED
                    && e.scheduledAt() > System.currentTimeMillis()) return e;
        }
        return null;
    }

    private boolean hasAlarmFor(AlarmKey key) {
        for (ShadowAlarmManager.ScheduledAlarm a : sam.getScheduledAlarms()) {
            if (a.operation == null) continue;
            Intent i = Shadows.shadowOf(a.operation).getSavedIntent();
            if (i != null && key.id().equals(i.getStringExtra(AndroidAlarmGateway.EXTRA_KEY))) return true;
        }
        return false;
    }

    @Test
    public void rebuildSchedulesWithOccurrenceIdentity() {
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.START);

        assertTrue("فيه منبهات متسجلة", sam.getScheduledAlarms().size() > 0);
        AlarmEntry adhan = firstScheduled(AlarmKind.ADHAN);
        assertNotNull("أذان متسجل في السجل", adhan);
        assertEquals("اليوم جزء من الهوية",
                AlarmKey.dayOf(adhan.scheduledAt(), TimeZone.getDefault()), adhan.key().day());
        assertTrue("المنبه على النظام بالهوية دي", hasAlarmFor(adhan.key()));
    }

    @Test
    public void ledgerSurvivesRestart() {
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.START);
        int before = new PrefsAlarmLedger(ctx).entries().size();
        assertTrue("السجل فيه أحداث", before > 0);

        // «ريستارت»: كائن جديد بيقرا نفس الملف
        PrefsAlarmLedger afterRestart = new PrefsAlarmLedger(ctx);
        assertEquals("السجل عاش بعد الريستارت", before, afterRestart.entries().size());
        assertTrue("الجيل محفوظ", afterRestart.generation() >= 1);
    }

    @Test
    public void secondRebuildReplacesInsteadOfDuplicating() {
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.START);
        int first = sam.getScheduledAlarms().size();
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.BOOT);
        int second = sam.getScheduledAlarms().size();
        assertTrue("إعادة البناء بتستبدل مش بتكرر (" + first + " → " + second + ")",
                Math.abs(first - second) <= 1);
    }

    @Test
    public void duplicateDeliveryIsIgnored() {
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.START);
        AlarmEntry entry = firstScheduled(AlarmKind.ADHAN);
        assertNotNull(entry);

        AlarmSync sync = Alarms.sync(ctx);
        assertEquals(AlarmSync.Outcome.FIRED,
                sync.dispatch(entry.key(), entry.scheduledAt(), entry.generation(), entry.scheduledAt() + 1_000L));
        assertEquals("التسجيل قبل الصوت = STARTED مش FIRED",
                AlarmState.STARTED, new PrefsAlarmLedger(ctx).get(entry.key()).state());
        // وصول تاني والمحاولة الأولى لسه حيّة: مش «مكرر» نهائي — محاولة جارية،
        // لأن STARTED ممكن تكون عملية ماتت قبل الصوت (وساعتها لازم يتعافى).
        assertEquals(AlarmSync.Outcome.PENDING_ATTEMPT,
                sync.dispatch(entry.key(), entry.scheduledAt(), entry.generation(), entry.scheduledAt() + 2_000L));
        assertTrue("الصوت بدأ = FIRED", sync.confirmPlayed(entry.key(), entry.scheduledAt() + 3_000L));
        assertEquals(AlarmState.FIRED, new PrefsAlarmLedger(ctx).get(entry.key()).state());
    }

    @Test
    public void lateBeyondToleranceIsMissedAndSilent() {
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.START);
        AlarmEntry entry = firstScheduled(AlarmKind.ADHAN);
        assertNotNull(entry);

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        int before = Shadows.shadowOf(nm).getAllNotifications().size();

        // ٩٠ ثانية بقت داخل نافذة الأذان المسموع (١٠ دقايق) — بنختبر الفوات بـ١١ دقيقة
        assertEquals(AlarmSync.Outcome.MISSED, Alarms.sync(ctx)
                .dispatch(entry.key(), entry.scheduledAt(), entry.generation(),
                        entry.scheduledAt() + 11L * 60_000L));

        assertEquals(AlarmState.MISSED, new PrefsAlarmLedger(ctx).get(entry.key()).state());
        assertEquals("فات = مفيش صوت ولا إشعار", before,
                Shadows.shadowOf(nm).getAllNotifications().size());
    }

    @Test
    public void rebootRebuildsFromLedgerAndSkipsWhatFired() {
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.START);
        AlarmEntry fired = firstScheduled(AlarmKind.ADHAN);
        assertNotNull(fired);
        Alarms.sync(ctx).dispatch(fired.key(), fired.scheduledAt(), fired.generation(), fired.scheduledAt());
        Alarms.sync(ctx).confirmPlayed(fired.key(), fired.scheduledAt() + 1_000L);

        // الريستارت شال كل المنبهات من النظام: بنلغيها واحدة واحدة (clear() على القايمة مش بيأثر في الشادو)
        AlarmManager rebootAm = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        for (ShadowAlarmManager.ScheduledAlarm a : new java.util.ArrayList<ShadowAlarmManager.ScheduledAlarm>(sam.getScheduledAlarms())) {
            if (a.operation != null) rebootAm.cancel(a.operation);
        }
        BootReceiver.SYNC_FOR_TESTS = true;
        new BootReceiver().onReceive(ctx, new Intent(Intent.ACTION_BOOT_COMPLETED));

        assertTrue("الجدولة رجعت من السجل", sam.getScheduledAlarms().size() > 0);
        assertFalse("الحدث اللي ضرب مايتجدولش تاني", hasAlarmFor(fired.key()));
        assertEquals(AlarmState.FIRED, new PrefsAlarmLedger(ctx).get(fired.key()).state());
    }
}
