package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * السجل لازم يقول الحقيقة في الاتجاهين:
 * مفيش سطر قبل ما التنبيه يشتغل فعلًا، ومفيش تشغيل حقيقي من غير سطر.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlarmLogTruthTest {

    private Context ctx;

    @Before
    public void setUp() {
        AlertReceiver.SYNC_FOR_TESTS = true;
        ctx = RuntimeEnvironment.getApplication();
        // إذن الإشعارات ممنوح: من غيره مفيش نشر، وبالتالي مفيش سطر «اتشغّل من القناة» —
        // وده السلوك الصح (الإشعار اللي مااتنشرش مش تشغيل صوتي).
        Shadows.shadowOf((android.app.Application) ctx)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");
        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        new PrefsAlarmLedger(ctx).clear();
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        clearLog();
        for (int i = 0; i < 6; i++) {
            p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_IQAMA + "_" + i);
            p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + i);
        }
    }

    private void clearLog() {
        ctx.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit()
                .remove("entries").commit();
    }

    private List<AlarmLog.Entry> log() {
        return AlarmLog.entries(ctx);
    }

    /**
     * حالة الإقامة اللي المستخدم شافها: السطر اتكتب والتنبيه ماشتغلش.
     * دلوقتي: تشغيل فاشل + مفيش احتياطي = مفيش سطر.
     */
    @Test
    public void failedPlaybackWithNoFallbackLeavesNoLogLine() {
        long at = System.currentTimeMillis();
        // الاحتياطي محجوز من قبل، فمش هيطلع صوت
        new Prefs(ctx).claimAlert("fallback_" + Alerts.dayKey() + "_"
                + Notifications.KIND_IQAMA + "_" + PrayerTimes.DHUHR);
        boolean ok = Alerts.deliverAlert(ctx, Notifications.KIND_IQAMA, PrayerTimes.DHUHR, at, null,
                new Alerts.PlayAttempt() {
                    @Override
                    public boolean play(Context c, String kind, int prayer, long t, String adhanId) {
                        return false;
                    }
                });
        assertFalse(ok);
        assertTrue("مفيش صوت = مفيش سطر في سجل المنبهات: " + AlarmLog.recent(ctx), log().isEmpty());
    }

    /** نفس الفشل بس الاحتياطي المسموع اشتغل: صوت حصل، فلازم سطر. */
    @Test
    public void audibleFallbackWritesTheLogLine() {
        long at = System.currentTimeMillis();
        boolean ok = Alerts.deliverAlert(ctx, Notifications.KIND_IQAMA, PrayerTimes.DHUHR, at, null,
                new Alerts.PlayAttempt() {
                    @Override
                    public boolean play(Context c, String kind, int prayer, long t, String adhanId) {
                        return false;
                    }
                });
        assertFalse(ok);
        List<AlarmLog.Entry> es = log();
        assertEquals("سطر واحد للتنبيه: " + AlarmLog.recent(ctx), 1, es.size());
        assertEquals(Notifications.KIND_IQAMA, es.get(0).kind);
        assertEquals("مكتوب إنه جه من صوت الإشعار", AlarmLog.VIA_FALLBACK, es.get(0).via);
    }

    /**
     * قاعدة المستخدم: مفيش تنبيه يتأخر أكتر من دقيقة. أذان متأخر ٥ دقايق
     * ما بيتشغّلش خالص، وبيتسجل «فات» في السجل — من غير سطر تشغيل كداب.
     */
    @Test
    public void adhanMoreThanTenMinutesLateIsRecordedNotPlayed() {
        long at = System.currentTimeMillis() - 12L * 60L * 1000L;
        Intent i = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_ADHAN)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        assertFalse("١٢ دقيقة متأخر = مفيش تشغيل", Alarms.accept(ctx, i, com.store.iman.sched.AlarmKind.ADHAN));
        assertEquals("مفيش سطر تشغيل", 0, log().size());
        assertTrue("السجل فيه سطر فوات", AlarmLog.eventsDump(ctx).indexOf(AlarmLog.ST_MISSED) >= 0);
    }

    /** أذان متأخر ثواني (أقل من دقيقة) لسه بيضرب — التأخير بيتسجل مش بيبلع. */
    @Test
    public void adhanSecondsLateStillPlays() {
        long at = System.currentTimeMillis() - 20_000L;
        Intent i = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_ADHAN)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        assertTrue("٢٠ ثانية متأخر = لسه بيضرب",
                Alarms.accept(ctx, i, com.store.iman.sched.AlarmKind.ADHAN));
    }

    /**
     * أذان عادي: مفيش سطر «فكّينا حجز ... (التنبيه فشل)» قبل سطر التنبيه نفسه.
     * فك الحجز في فرع FIRED بيفك حجز محاولة ماتت قبل الصوت — ده مش فشل،
     * والمالك بيقرا السجل كدليل، فسطر «فشل» قبل كل أذان يضلّله.
     */
    @Test
    public void normalAdhanWritesNoFailureLine() {
        ctx.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit().clear().commit();
        long at = System.currentTimeMillis();
        Intent i = new Intent(ctx, AlertReceiver.class)
                .setAction(PrayerScheduler.ACTION_ADHAN)
                .putExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.ASR)
                .putExtra(PrayerScheduler.EXTRA_TIME, at);
        assertTrue("أذان في وقته = بيضرب", Alarms.accept(ctx, i, com.store.iman.sched.AlarmKind.ADHAN));
        for (String n : AlarmLog.notes(ctx)) {
            assertFalse("سطر فشل كداب على أذان عادي: " + n, n.indexOf("فكّينا حجز") >= 0);
        }
    }

    /** النسخة الساكتة بتفك الحجز من غير سطر «فشل»، والنسخة العادية لسه بتكتبه. */
    @Test
    public void quietUnclaimReleasesTheClaimWithoutAFailureLine() {
        ctx.getSharedPreferences("islami_alarm_log", Context.MODE_PRIVATE).edit().clear().commit();
        Prefs p = new Prefs(ctx);
        String key = Alerts.claimKey(Notifications.KIND_ADHAN, PrayerTimes.ASR);
        p.claimAlert(key);
        Alerts.unclaimAlertQuiet(ctx, key);
        assertTrue("الحجز اتفك فعلًا (نقدر ناخده تاني)", p.claimAlert(key));
        assertTrue("مفيش أي سطر: " + AlarmLog.notes(ctx), AlarmLog.notes(ctx).isEmpty());

        Alerts.unclaimAlert(ctx, key);
        assertEquals("النسخة العادية لسه بتكتب سطر الفشل", 1, AlarmLog.notes(ctx).size());
        assertTrue("ونصه فيه «فشل»", AlarmLog.notes(ctx).get(0).indexOf("فشل") > 0);
    }

    /** السطر مش بيتكرر لما الخدمة والاحتياطي يشتغلوا لنفس التنبيه. */
    @Test
    public void sameAlertIsLoggedOnce() {
        long at = System.currentTimeMillis();
        AlarmLog.recordPlayed(ctx, Notifications.KIND_ADHAN, PrayerTimes.MAGHRIB, at, AlarmLog.VIA_PLAYER);
        AlarmLog.recordPlayed(ctx, Notifications.KIND_ADHAN, PrayerTimes.MAGHRIB, at, AlarmLog.VIA_FALLBACK);
        assertEquals("سطر واحد", 1, log().size());
        assertEquals("الطريق الأول اللي اتسجل", AlarmLog.VIA_PLAYER, log().get(0).via);
    }
}
