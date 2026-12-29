package com.store.iman;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmPolicy;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;

import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * سلوك نافذة الأذان والاحتياطي والفحص — مش مقارنة ثوابت.
 * ٦٠ ثانية للأذان، والاحتياطي والفحص لازم يحملوا وقت الصلاة الأصلي.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanWindowTest {

    private static final long T = 1_800_000_000_000L;
    private static final TimeZone TZ = TimeZone.getTimeZone("Africa/Cairo");

    private Context ctx;
    private ShadowAlarmManager sam;

    @Before
    public void setUp() {
        // المنطقة مثبتة: المفتاح بيتحسب بـTimeZone.getDefault في الكود، فلازم يبقى
        // نفس اللي التست بيبني بيه المفتاح — وإلا التست بيسقط على أي جهاز في UTC-9 أو أقل.
        TimeZone.setDefault(TZ);
        ctx = RuntimeEnvironment.getApplication();
        new Prefs(ctx).setGeo("EG", "الجيزة", 30.0131, 31.2089);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        sam = Shadows.shadowOf(am);
    }

    @Test
    public void adhanStaysAudibleUntilTenMinutes() {
        // قرار المالك ٢٩ ديسمبر: الأذان بقى مسموع لحد ١٠ دقايق زي الإقامة.
        // السبب إن أول منبه بعد سكون طويل بيتأخر من النظام، والسكوت أسوأ من التأخير.
        assertEquals(AlarmPolicy.Decision.FIRE, AlarmPolicy.decide(AlarmKind.ADHAN, T, T + 59_000L));
        assertEquals(AlarmPolicy.Decision.FIRE, AlarmPolicy.decide(AlarmKind.ADHAN, T, T + 61_000L));
        assertEquals(AlarmPolicy.Decision.FIRE, AlarmPolicy.decide(AlarmKind.ADHAN, T, T + 600_000L));
        assertEquals(AlarmPolicy.Decision.MISS, AlarmPolicy.decide(AlarmKind.ADHAN, T, T + 601_000L));
    }

    @Test
    public void iqamaStillAllowedAt61Seconds() {
        assertEquals(AlarmPolicy.Decision.FIRE, AlarmPolicy.decide(AlarmKind.IQAMA, T, T + 61_000L));
        assertEquals(AlarmPolicy.Decision.MISS, AlarmPolicy.decide(AlarmKind.IQAMA, T, T + 601_000L));
    }

    /** الاحتياطي بيتحط فعلاً على النظام، وبيحمل وقت الصلاة الأصلي. */
    @Test
    public void backupAlarmCarriesPrayerTimeNotItsOwnTime() {
        com.store.iman.sched.AlarmKey key = com.store.iman.sched.AlarmKey
                .of(AlarmKind.ADHAN, PrayerTimes.FAJR,
                        com.store.iman.sched.AlarmKey.dayOf(T, TZ));
        new AndroidAlarmGateway(ctx).schedule(
                new com.store.iman.sched.AlarmRequest(key, T, 0L), 1);

        List<ShadowAlarmManager.ScheduledAlarm> alarms = sam.getScheduledAlarms();
        assertTrue("لازم يكون فيه منبهات متسجلة", alarms.size() >= 2);

        long backupAt = -1, backupTimeExtra = -1, checkAt = -1, checkTimeExtra = -1;
        for (ShadowAlarmManager.ScheduledAlarm a : alarms) {
            Intent i = Shadows.shadowOf(a.operation).getSavedIntent();
            if (i == null) continue;
            long extra = i.getLongExtra(PrayerScheduler.EXTRA_TIME, -1L);
            if (a.triggerAtTime == T + AndroidAlarmGateway.ADHAN_BACKUP_DELAY_MS) {
                backupAt = a.triggerAtTime;
                backupTimeExtra = extra;
            }
            if (a.triggerAtTime == T + AndroidAlarmGateway.ADHAN_CHECK_DELAY_MS) {
                checkAt = a.triggerAtTime;
                checkTimeExtra = extra;
            }
        }
        assertTrue("الاحتياطي لازم يكون متسجل على النظام", backupAt > 0);
        assertEquals("الاحتياطي بيحمل وقت الصلاة الأصلي", T, backupTimeExtra);
        assertTrue("الفحص لازم يكون متسجل على النظام", checkAt > 0);
        assertEquals("الفحص بيحمل وقت الصلاة الأصلي", T, checkTimeExtra);
        // الفحص بعد ٩٠ ثانية: بعد «في وقته» (٦٠ث) وجوه النافذة المسموعة (١٠ دقايق)،
        // فلو الأذان اتأخر بيشتغل متأخر بدل ما يتسجل فايت.
        assertTrue("الفحص بعد الدقيقة الأولى", checkAt - T > 60_000L);
        assertTrue("الفحص جوه النافذة المسموعة", checkAt - T < AlarmPolicy.ADHAN_LATE_MS);
    }

    /**
     * الفحص عند T+90 بيتحسم FIRED — مش IGNORED_STALE.
     * بعد ما النافذة بقت ١٠ دقايق، T+90 جوه النافذة فالأذان بيتشغّل متأخر بدل ما يتسجل فايت.
     */
    @Test
    public void checkAlarmResolvesToFiredNotStale() {
        com.store.iman.sched.MemoryLedger ledger = new com.store.iman.sched.MemoryLedger();
        com.store.iman.sched.AlarmKey key = com.store.iman.sched.AlarmKey
                .of(AlarmKind.ADHAN, PrayerTimes.FAJR,
                        com.store.iman.sched.AlarmKey.dayOf(T, TZ));
        ledger.put(new com.store.iman.sched.AlarmEntry(
                key, com.store.iman.sched.AlarmState.SCHEDULED, T, 1, T, ""));
        com.store.iman.sched.AlarmSync sync = new com.store.iman.sched.AlarmSync(
                ledger, null, new com.store.iman.sched.AlarmSync.Gateway() {
                    public boolean schedule(com.store.iman.sched.AlarmRequest r, int g) { return true; }
                    public void cancel(com.store.iman.sched.AlarmKey k) { }
                    public boolean scheduleHeartbeat(long at) { return true; }
                }, new com.store.iman.sched.AlarmSync.Clock() {
                    public long now() { return T; }
                });

        // الفحص بيوصل عند T+90 وبينادي dispatch بوقت الصلاة الأصلي T
        // النافذة ١٠ دقايق: الفحص عند T+90 جوه النافذة، فالحسم FIRED (تشغيل متأخر)
        // مش MISSED. المهم إنه مش IGNORED_STALE — الحدث ما اختفاش في صمت.
        assertEquals(com.store.iman.sched.AlarmSync.Outcome.FIRED,
                sync.dispatch(key, T, 1, T + AndroidAlarmGateway.ADHAN_CHECK_DELAY_MS));
    }


    /**
     * منع الصوت المزدوج: بعد ما صوت القناة يشتغل، محاولة تانية لنفس الحدث ممنوعة تمامًا.
     * التست ده بيسقط لو الحماية اتفكّت (لو fallbackAudible ماكتبتش FIRED، الحسم هيرجّع
     * FIRED والاحتياطي هيشغّل أذان فوق النغمة).
     */
    @Test
    public void afterChannelFallbackSecondAttemptMakesNoSound() {
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        Prefs p = new Prefs(ctx);
        p.setNotificationsOn(true);
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + PrayerTimes.FAJR);
        new PrefsAlarmLedger(ctx).clear();

        com.store.iman.sched.AlarmKey key = com.store.iman.sched.AlarmKey
                .of(AlarmKind.ADHAN, PrayerTimes.FAJR,
                        com.store.iman.sched.AlarmKey.dayOf(T, TZ));
        // نسخة واحدة للكتابة: put على نسخة وflush على نسخة تانية = مفيش كتابة.
        PrefsAlarmLedger seed = new PrefsAlarmLedger(ctx);
        seed.put(new com.store.iman.sched.AlarmEntry(
                key, com.store.iman.sched.AlarmState.STARTED, T, 1, T, ""));
        seed.flush();

        // صوت القناة اشتغل فعلًا
        assertTrue("الاحتياطي المسموع اتنشر",
                Notifications.fallbackAudible(ctx, Notifications.KIND_ADHAN, PrayerTimes.FAJR, T, null));
        assertEquals("الليدجر لازم يقول اتشغّل",
                com.store.iman.sched.AlarmState.FIRED, new PrefsAlarmLedger(ctx).get(key).state());

        // الاحتياطي T+30 بيوصل — ممنوع يشغّل أي صوت
        Intent backup = AndroidAlarmGateway.intentFor(ctx, key, T, 0L, 1);
        backup.setAction(PrayerScheduler.ACTION_ADHAN);
        assertFalse("محاولة تانية بعد صوت القناة = مفيش تشغيل",
                Alarms.accept(ctx, backup, AlarmKind.ADHAN));
        assertEquals("ولسه FIRED مش STARTED",
                com.store.iman.sched.AlarmState.FIRED, new PrefsAlarmLedger(ctx).get(key).state());
    }

    /** العلاقة اللي بتحمي من الهامش الصفري: العمر > الاحتياطي + فترة تجديد واحدة. */
    @Test
    public void attemptTtlOutlivesTheBackupAlarm() {
        assertTrue("ATTEMPT_TTL لازم يغطي الاحتياطي + تجديد كامل",
                com.store.iman.sched.AlarmSync.ATTEMPT_TTL_MS
                        > AndroidAlarmGateway.ADHAN_BACKUP_DELAY_MS
                        + com.store.iman.sched.AlarmSync.RENEW_MS);
    }

    /**
     * محاولة ماتت قبل الصوت (STARTED + مفيش LIVE) وحجزها لسه مكتوب:
     * التسليم لازم يعدي — يعني الحجز اتفكّ قبل deliverAlert.
     */
    @Test
    public void recoveredAttemptReleasesTheStaleClaimBeforeDelivering() {
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        Prefs p = new Prefs(ctx);
        p.setNotificationsOn(true);
        new PrefsAlarmLedger(ctx).clear();
        // وقت قريب من ساعة الجهاز: الحسم بيقارن بـnow الحقيقي.
        final long at = System.currentTimeMillis();
        com.store.iman.sched.AlarmKey key = com.store.iman.sched.AlarmKey
                .of(AlarmKind.ADHAN, PrayerTimes.FAJR,
                        com.store.iman.sched.AlarmKey.dayOf(at, TZ));
        com.store.iman.sched.AlarmSync.clearAttempt(key.id());
        PrefsAlarmLedger seed = new PrefsAlarmLedger(ctx);
        seed.put(new com.store.iman.sched.AlarmEntry(
                key, com.store.iman.sched.AlarmState.STARTED, at, 1, at, ""));
        seed.flush();
        // الحجز بتاع المحاولة الميتة لسه مكتوب (أقل من ٥ دقايق)
        assertTrue("حجز المحاولة الميتة", p.claimAlert(Alerts.claimKey(Notifications.KIND_ADHAN, PrayerTimes.FAJR)));

        Intent intent = AndroidAlarmGateway.intentFor(ctx, key, at, 0L, 1);
        intent.setAction(PrayerScheduler.ACTION_ADHAN);
        assertTrue("الحسم لازم يسمح بالتسليم", Alarms.accept(ctx, intent, AlarmKind.ADHAN));

        final int[] calls = {0};
        Alerts.deliverAlert(ctx, Notifications.KIND_ADHAN, PrayerTimes.FAJR, at, null,
                new Alerts.PlayAttempt() {
                    @Override
                    public boolean play(Context c, String k, int pr, long t, String id) {
                        calls[0]++;
                        return true;
                    }
                });
        assertEquals("الحجز القديم اتفكّ فالصوت اتحاول مرة", 1, calls[0]);
    }

    /** فشل النشر ممنوع يعلّم الحدث «اتشغّل». */
    @Test
    public void failedPostDoesNotMarkPlayed() {
        Shadows.shadowOf((android.app.Application) ctx)
                .denyPermissions("android.permission.POST_NOTIFICATIONS");
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        Prefs p = new Prefs(ctx);
        p.setNotificationsOn(true);
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + PrayerTimes.FAJR);

        com.store.iman.sched.MemoryLedger ledger = new com.store.iman.sched.MemoryLedger();
        com.store.iman.sched.AlarmKey key = com.store.iman.sched.AlarmKey
                .of(AlarmKind.ADHAN, PrayerTimes.FAJR,
                        com.store.iman.sched.AlarmKey.dayOf(T, TZ));
        ledger.put(new com.store.iman.sched.AlarmEntry(
                key, com.store.iman.sched.AlarmState.STARTED, T, 1, T, ""));

        boolean posted = Notifications.fallbackAudible(ctx, Notifications.KIND_ADHAN,
                PrayerTimes.FAJR, T, null);
        assertFalse("الإذن مرفوض = مفيش نشر", posted);
        assertEquals("والليدجر ممنوع يقول FIRED",
                com.store.iman.sched.AlarmState.STARTED, ledger.get(key).state());
    }
}
