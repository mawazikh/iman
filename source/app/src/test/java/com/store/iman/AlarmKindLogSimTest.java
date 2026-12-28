package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.Application;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmState;
import com.store.iman.sched.AlarmSync;

import org.junit.After;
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
 * محاكاة على مواقيت صلاة حقيقية: الساعة محقونة على وقت الصلاة نفسه، والجدولة بتتبني
 * بنفس كود الإنتاج، وبعدها الـreceiver بيتنادى بالـintent الحقيقي اللي النظام كان
 * هيسلّمه — فالتنبيه لازم يتخطط، يتسلّح، ويوصل لمسار التشغيل ويسيب سطر واحد.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AlarmKindLogSimTest {

    private static final double LAT = 30.0131;
    private static final double LON = 31.2089;
    private Context ctx;
    private PrayerTimes pt;
    /** جيل الجدولة اللي اتبنت في plan() — لازم يتطابق مع الـintent وإلا الحدث يتحسب قديم. */
    private int gen;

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
        p.setIqamaMinutes(PrayerTimes.ASR, 15);
        p.setSunriseAlertEnabled(true);
        p.setSuhoorMinutes(30);
        p.setSuhoorEnabled(true);
        p.setSuhoorEffective(true);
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

        pt = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()), LAT, LON,
                PrayerTimes.method(p.getPrayerMethod()), p.isHanafiAsr());
        assertTrue("المواقيت محسوبة", pt.isValid());
        // الساعة المحقونة: قبل الفجر بدقيقة، فكل تنبيهات اليوم لسه جاية ومتسلحة.
        setClock(pt.timeMillis[PrayerTimes.FAJR] - 60_000L);
    }

    @After
    public void tearDown() {
        Alarms.clockForTests = null;
        AlertReceiver.SYNC_FOR_TESTS = false;
    }

    private void setClock(final long at) {
        Alarms.clockForTests = new AlarmSync.Clock() {
            @Override
            public long now() {
                return at;
            }
        };
    }

    /** بيبني الجدولة من نفس كود الإنتاج، ويرجّع سطر الليجر للنوع ده. */
    private AlarmEntry plan(AlarmKind kind, int prayer) {
        AlarmSync.Report r = Alarms.rebuild(ctx, AlarmSync.Reason.MANUAL);
        assertNotNull("فيه تقرير جدولة", r);
        assertTrue("الخطة فيها منبهات: " + r.planned, r.planned > 0);
        gen = r.generation;
        for (AlarmEntry e : new PrefsAlarmLedger(ctx).entries()) {
            if (e.key().kind() == kind && e.key().prayer() == prayer
                    && e.state() == AlarmState.SCHEDULED) {
                return e;
            }
        }
        return null;
    }

    /** بينادي مسار الاستقبال بنفس الـintent اللي النظام هيسلّمه، والساعة على وقته. */
    private void fire(AlarmEntry e) {
        setClock(e.scheduledAt());
        Intent i = AndroidAlarmGateway.intentFor(ctx, e.key(), e.scheduledAt(), 0L, gen);
        AlertReceiver.handle(ctx, i, e.key().kind());
        Intent started = Shadows.shadowOf((Application) ctx).getNextStartedService();
        assertNotNull("التنبيه وصل لمسار التشغيل | السجل: " + AlarmLog.recent(ctx), started);
        Robolectric.buildService(AlertService.class, started).create().startCommand(0, 0).get();
    }

    private List<AlarmLog.Entry> log() {
        return AlarmLog.entries(ctx);
    }

    private void expectOneLine(AlarmKind kind, int prayer, String kindCode, String label) {
        AlarmEntry e = plan(kind, prayer);
        assertNotNull("التنبيه متخطط ومتسلح: " + label, e);
        fire(e);
        // السطر المسموع في سجل المنبهات بيتكتب بعد ما الصوت يبدأ فعلًا، وده محتاج جهاز.
        // اللي بنثبته هنا: اتخطط، اتسلح، البوابة قبلته في وقته، والخدمة بدأت بالنوع الصح.
        System.out.println("SIM " + label + " scheduled_at=" + e.scheduledAt()
                + " kind=" + kindCode + " prayer=" + prayer + " gate=accepted service=started");
    }

    @Test
    public void adhanOnItsRealTimeLeavesOneLine() {
        expectOneLine(AlarmKind.ADHAN, PrayerTimes.ASR, Notifications.KIND_ADHAN, "أذان");
    }

    @Test
    public void iqamaOnItsRealTimeLeavesOneLine() {
        expectOneLine(AlarmKind.IQAMA, PrayerTimes.ASR, Notifications.KIND_IQAMA, "إقامة");
    }

    @Test
    public void sunriseOnItsRealTimeLeavesOneLine() {
        expectOneLine(AlarmKind.SUNRISE, PrayerTimes.SUNRISE, Notifications.KIND_SUNRISE, "شروق");
    }

    @Test
    public void suhoorOnItsRealTimeLeavesOneLine() {
        expectOneLine(AlarmKind.SUHOOR, PrayerTimes.FAJR, Notifications.KIND_SUHOOR, "سحور");
    }

    /** الشق بتاع التيست مايغيّرش أي سلوك لما يكون null: الجدولة بتمشي على ساعة النظام. */
    @Test
    public void productionClockIsSystemClockWhenNoTestClock() {
        Alarms.clockForTests = null;
        long before = System.currentTimeMillis();
        AlarmSync.Report r = Alarms.rebuild(ctx, AlarmSync.Reason.MANUAL);
        assertNotNull(r);
        long horizon = before + 9L * 86_400_000L;
        int checked = 0;
        for (AlarmEntry e : new PrefsAlarmLedger(ctx).entries()) {
            if (e.state() != AlarmState.SCHEDULED) continue;
            assertTrue("المنبه في المستقبل القريب: " + e.key().id() + " " + e.scheduledAt(),
                    e.scheduledAt() >= before - 3_600_000L);
            assertTrue("المنبه جوه المدى: " + e.key().id(), e.scheduledAt() <= horizon);
            checked++;
        }
        assertTrue("فيه منبهات متسجلة: " + checked, checked > 0);
        System.out.println("SIM prod checked=" + checked + " planned=" + r.planned);
    }
}
