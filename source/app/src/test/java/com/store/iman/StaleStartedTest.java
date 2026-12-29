package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmKey;
import com.store.iman.sched.AlarmPlanner;
import com.store.iman.sched.AlarmState;
import com.store.iman.sched.AlarmSync;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.TimeZone;

/**
 * الفتحة اللي كانت بتخلي شبكة الأمان تخرس: منبه وصل التطبيق (STARTED) وبعدين
 * العملية ماتت قبل ما الصوت يبدأ. المدخل كان بيفضل STARTED للأبد — لا MISSED
 * ولا إشعار، لأن الفرع الأول في إعادة البناء بيبص على SCHEDULED بس.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class StaleStartedTest {

    private Context ctx;
    private Prefs prefs;
    private TimeZone tz;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Shadows.shadowOf(am).setCanScheduleExactAlarms(true);
        Shadows.shadowOf(am).getScheduledAlarms().clear();
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        for (int i = 0; i < 5; i++) {
            prefs.setAdhanEnabled(i, true);
            prefs.setIqamaEnabled(i, true);
        }
        prefs.setSunriseAlertEnabled(true);
        tz = TimeZone.getDefault();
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

    /** STARTED عدّت نافذته (٢٠ دقيقة) من غير FIRED → لازم تتحسم MISSED في إعادة البناء. */
    @Test
    public void staleStartedBecomesMissedOnRebuild() {
        long now = System.currentTimeMillis();
        long at = now - 20L * 60L * 1000L;
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, PrayerTimes.FAJR, AlarmKey.dayOf(at, tz));
        PrefsAlarmLedger ledger = new PrefsAlarmLedger(ctx);
        ledger.put(new AlarmEntry(key, AlarmState.STARTED, at, 1, at, "تأخير 0ث"));
        ledger.flush();

        final long[] clock = {now};
        AlarmSync.Report report = syncAt(clock).rebuild(AlarmSync.Reason.KEEPER, tz);

        AlarmEntry after = new PrefsAlarmLedger(ctx).get(key);
        assertEquals("المدخل اتجمّد STARTED قبل كده — دلوقتي لازم يبقى فات",
                AlarmState.MISSED, after.state());
        assertTrue("ولازم يتحسب في التقرير عشان الإشعار يطلع", report.missed >= 1);
        assertTrue("ومرهون في justMissed", report.justMissed.size() >= 1);
    }

    /** منبه لسه جوه نافذته (٣ دقايق) مايتحسمش فايت — لسه في وقته. */
    @Test
    public void freshStartedIsLeftAlone() {
        long now = System.currentTimeMillis();
        long at = now - 3L * 60L * 1000L;
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, PrayerTimes.FAJR, AlarmKey.dayOf(at, tz));
        PrefsAlarmLedger ledger = new PrefsAlarmLedger(ctx);
        ledger.put(new AlarmEntry(key, AlarmState.STARTED, at, 1, at, "تأخير 0ث"));
        ledger.flush();

        final long[] clock = {now};
        syncAt(clock).rebuild(AlarmSync.Reason.KEEPER, tz);

        AlarmEntry after = new PrefsAlarmLedger(ctx).get(key);
        assertEquals("٣ دقايق جوه نافذة العشر دقايق — مايتحسمش",
                AlarmState.STARTED, after.state());
    }
}
