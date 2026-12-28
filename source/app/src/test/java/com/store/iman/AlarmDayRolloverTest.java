package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmPlanner;
import com.store.iman.sched.AlarmSync;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * تدوير اليوم: من غير ما منبه منتصف الليل يشتغل، منبهات بكرة (الفجر أذان/إقامة/شروق)
 * لازم تكون متسجلة على النظام قبل نص الليل. وبعد كده: لو المنبهات ضاعت والسجل فاضي،
 * الفحص لازم يقول ناقص ويصلّح.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class AlarmDayRolloverTest {

    private Context ctx;
    private Prefs prefs;
    private AlarmManager am;
    private TimeZone tz;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        prefs.setSunriseAlertEnabled(true);
        tz = TimeZone.getDefault();
        Shadows.shadowOf(am).getScheduledAlarms().clear();
    }

    private AlarmSync syncAt(final long[] now) {
        return new AlarmSync(
                new PrefsAlarmLedger(ctx),
                new AlarmPlanner(new AndroidDays(prefs), new AndroidAlarmPrefs(prefs)),
                new AndroidAlarmGateway(ctx),
                new AlarmSync.Clock() {
                    @Override
                    public long now() {
                        return now[0];
                    }
                });
    }

    /** الأحد ٦:٤٠ م — بعد ما إقامة العشاء ضربت. */
    /**
     * «النهاردة ٦:٤٠ م» — مش تاريخ ثابت: AndroidDays بيحسب اليوم من ساعة النظام،
     * فتاريخ مكتوب في التيست كان بيخلي كل منبهات الصلاة برّه الخطة.
     */
    private static long sunday1840() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 18);
        c.set(Calendar.MINUTE, 40);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void tomorrowsFajrIsScheduledBeforeMidnight() {
        final long[] now = {sunday1840()};
        AlarmSync sync = syncAt(now);
        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.MANUAL, tz);
        assertTrue("الخطة فيها منبهات", report.planned > 0);

        // بكرة = الاثنين: فجر أذان + إقامة + شروق لازم يكونوا في السجل
        Calendar tomorrow = Calendar.getInstance(tz);
        tomorrow.setTimeInMillis(now[0]);
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        int day = tomorrow.get(Calendar.YEAR) * 10000 + (tomorrow.get(Calendar.MONTH) + 1) * 100
                + tomorrow.get(Calendar.DAY_OF_MONTH);
        boolean adhan = false, iqama = false, sunrise = false;
        List<AlarmEntry> entries = new PrefsAlarmLedger(ctx).entries();
        StringBuilder ids = new StringBuilder();
        for (AlarmEntry e : entries) {
            ids.append(e.key().id()).append(' ');
            if (e.key().day() != day) continue;
            if (e.key().kind() == com.store.iman.sched.AlarmKind.ADHAN
                    && e.key().prayer() == PrayerTimes.FAJR) adhan = true;
            if (e.key().kind() == com.store.iman.sched.AlarmKind.IQAMA
                    && e.key().prayer() == PrayerTimes.FAJR) iqama = true;
            if (e.key().kind() == com.store.iman.sched.AlarmKind.SUNRISE) sunrise = true;
        }
        System.out.println("IDS " + ids);
        assertTrue("أذان فجر بكرة متسجل قبل نص الليل", adhan);
        assertTrue("إقامة فجر بكرة متسجلة قبل نص الليل", iqama);
        assertTrue("شروق بكرة متسجل قبل نص الليل", sunrise);

        // وعلى النظام نفسه: فيه منبهات متسجلة، ومنبه منتصف الليل مسلّح لبكرة
        assertTrue("منبهات على النظام", Shadows.shadowOf(am).getScheduledAlarms().size() > 0);
        long armed = AndroidAlarmGateway.heartbeatArmedAt(ctx);
        assertTrue("منبه منتصف الليل مسلّح لبكرة", armed > now[0]);
        // السجل فيه سطور «اتجدول» — قبل كده كان مستحيل نعرف إذا المنبه اتسجل ولا لأ
        String events = ctx.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE)
                .getString("events", "");
        int scheduledLines = 0;
        for (String line : events.split("\n")) if (line.contains("|اتجدول|")) scheduledLines++;
        boolean heartbeatLine = events.contains("اليوم الجديد");
        assertTrue("سطور «اتجدول» في السجل: " + scheduledLines, scheduledLines > 0);
        assertTrue("سطر «جدولة اليوم الجديد» في السجل", heartbeatLine);
        System.out.println("LOG scheduledLines=" + scheduledLines + " heartbeatLine=" + heartbeatLine);
        System.out.println("ROLLOVER planned=" + report.planned + " scheduled=" + report.scheduled
                + " onSystem=" + Shadows.shadowOf(am).getScheduledAlarms().size()
                + " heartbeatAt=" + armed + " tomorrowDay=" + day);
    }

    @Test
    public void theWeekIsFullAndStaysFullOnASecondTopUp() {
        final long[] now = {sunday1840()};
        AlarmSync sync = syncAt(now);
        AlarmSync.Report first = sync.rebuild(AlarmSync.Reason.MANUAL, tz);
        int firstCount = new PrefsAlarmLedger(ctx).entries().size();
        long furthest1 = furthestUpcoming();

        // تعبئة تانية على نفس اللحظة: نفس العدد بالظبط، مفيش تكرار
        AlarmSync.Report second = sync.rebuild(AlarmSync.Reason.KEEPER, tz);
        int secondCount = new PrefsAlarmLedger(ctx).entries().size();
        long furthest2 = furthestUpcoming();

        assertEquals("التعبئة التانية ماكرّمتش ولا ضاعفت", firstCount, secondCount);
        assertEquals("نفس الأفق بعد التعبئة التانية", furthest1, furthest2);
        long sixDays = now[0] + 6 * 86_400_000L;
        assertTrue("الأفق أسبوع قدام: " + (furthest1 - now[0]) / 86_400_000L + " يوم",
                furthest1 > sixDays);
        System.out.println("WEEK first=" + first.scheduled + " second=" + second.scheduled
                + " entries=" + secondCount + " onSystem="
                + Shadows.shadowOf(am).getScheduledAlarms().size()
                + " horizonDays=" + ((furthest1 - now[0]) / 86_400_000L));
    }

    @Test
    public void locationChangeRebuildsOnlyWhenItReallyMoved() {
        final long[] now = {sunday1840()};
        syncAt(now).rebuild(AlarmSync.Reason.MANUAL, tz);
        prefs.setScheduledCoords(30.0131, 31.2089);
        int before = Shadows.shadowOf(am).getScheduledAlarms().size();

        assertTrue("نفس المكان مش تغيير", !LocationUpdater.movedEnough(prefs, 30.0131, 31.2089));
        assertTrue("٣٠٠ متر مش تغيير", !LocationUpdater.movedEnough(prefs, 30.0158, 31.2089));
        assertTrue("الإسكندرية تغيير فعلي", LocationUpdater.movedEnough(prefs, 31.2001, 29.9187));
        System.out.println("LOCATION before=" + before);
    }

    private long furthestUpcoming() {
        long furthest = 0L;
        for (AlarmEntry e : new PrefsAlarmLedger(ctx).entries()) {
            if (e.scheduledAt() > furthest) furthest = e.scheduledAt();
        }
        return furthest;
    }

    @Test
    public void aLostDayIsReportedAndRepaired() {
        final long[] now = {sunday1840()};
        syncAt(now).rebuild(AlarmSync.Reason.MANUAL, tz);

        // كل المنبهات ضاعت + السجل اتفرّغ (زي ما بيحصل لما النظام يوقف التطبيق)
        Shadows.shadowOf(am).getScheduledAlarms().clear();
        new PrefsAlarmLedger(ctx).clear();

        List<String> missing = PrayerScheduler.audit(ctx);
        boolean day = false;
        for (String m : missing) if (m.contains("مفيش أي منبه جاي")) day = true;
        assertTrue("الفحص لازم يقول اليوم فاضي: " + missing, day);

        // الحارس بيصلّح
        PrayerScheduler.rescheduleAll(ctx, AlarmSync.Reason.KEEPER);
        assertTrue("منبهات رجعت على النظام",
                Shadows.shadowOf(am).getScheduledAlarms().size() > 0);
        List<String> after = PrayerScheduler.audit(ctx);
        boolean stillDay = false;
        for (String m : after) if (m.contains("مفيش أي منبه جاي")) stillDay = true;
        assertTrue("بعد التصليح مفيش «يوم فاضي»: " + after, !stillDay);
        System.out.println("REPAIR before=" + missing.size() + " after=" + after.size()
                + " onSystem=" + Shadows.shadowOf(am).getScheduledAlarms().size());
    }
}
