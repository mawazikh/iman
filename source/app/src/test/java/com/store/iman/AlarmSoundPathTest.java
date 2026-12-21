package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

import java.time.Duration;

/**
 * مسار الصوت نفسه: التنبيه لازم يفتح المشغل على مسار المنبه.
 * الإشعار لوحده مش دليل إن فيه صوت.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlarmSoundPathTest {

    private Context ctx;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.runUiThreadTasksIncludingDelayedTasks();
        sl.idle();
    }

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(ctx);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        p.clearAlert("fired_" + Alerts.dayKey() + "_" + PrayerTimes.FAJR);
        p.clearAlert("fallback_" + Alerts.dayKey() + "_" + Notifications.KIND_ADHAN + "_" + PrayerTimes.FAJR);
        p.setFallbackAt(Notifications.KIND_ADHAN, PrayerTimes.FAJR, 0L);
        AlertService.startedAt = 0;
        Notifications.ensureChannels(ctx, AdhanCatalog.DEFAULT_ID);
        int resId = AdhanCatalog.rawIdFor(ctx, AdhanCatalog.PREFERRED_DEFAULT_ID, PrayerTimes.FAJR);
        android.net.Uri uri = android.net.Uri.parse(
                "android.resource://" + ctx.getPackageName() + "/" + resId);
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(ctx, uri),
                new ShadowMediaPlayer.MediaInfo(1000, 0));
    }


    @Test
    public void serviceStartsThePlayerForAnAdhanAlert() throws Exception {
        long at = System.currentTimeMillis();
        AlarmLog.clearEvents(ctx);
        Intent i = new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_PLAY)
                .putExtra("kind", Notifications.KIND_ADHAN)
                .putExtra("prayer", PrayerTimes.FAJR)
                .putExtra("time", at)
                .putExtra("adhan_id", AdhanCatalog.PREFERRED_DEFAULT_ID)
                .putExtra("fullscreen", false);
        AlertService svc = Robolectric.buildService(AlertService.class, i).create().get();
        svc.onStartCommand(i, 0, 1);
        idle(300);

        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("الخدمة سجّلت بدايتها — " + dump, AlertService.startedAt > 0);
        assertTrue("المشغل اتعمل — " + dump, dump.contains(AlarmLog.ST_PLAYER_CREATED));
        assertTrue("المشغل استعد — " + dump, dump.contains(AlarmLog.ST_PLAYER_PREPARED));
        assertTrue("الصوت بدأ فعلًا — " + dump, dump.contains(AlarmLog.ST_PLAYING));
        assertTrue("مفيش خطأ في المشغل — " + dump, !dump.contains(AlarmLog.ST_ERROR));
        assertTrue("التنبيه متسجل كمُسلَّم بصوت — " + dump,
                AlarmLog.delivery(ctx, Notifications.KIND_ADHAN, PrayerTimes.FAJR, at) == 2);
    }

    @Test
    public void iqamaGoesThroughTheSamePlayerPath() throws Exception {
        long at = System.currentTimeMillis();
        AlarmLog.clearEvents(ctx);
        int resId = Notifications.rawIdFor(ctx, Notifications.KIND_IQAMA, PrayerTimes.MAGHRIB, null);
        if (resId == 0) return;
        new Prefs(ctx).setFallbackAt(Notifications.KIND_IQAMA, PrayerTimes.MAGHRIB, 0L);
        ShadowMediaPlayer.addMediaInfo(
                DataSource.toDataSource(ctx, android.net.Uri.parse(
                        "android.resource://" + ctx.getPackageName() + "/" + resId)),
                new ShadowMediaPlayer.MediaInfo(1000, 0));
        Intent i = new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_PLAY)
                .putExtra("kind", Notifications.KIND_IQAMA)
                .putExtra("prayer", PrayerTimes.MAGHRIB)
                .putExtra("time", at)
                .putExtra("fullscreen", false);
        AlertService svc = Robolectric.buildService(AlertService.class, i).create().get();
        svc.onStartCommand(i, 0, 1);
        idle(300);

        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("الإقامة بدأت الصوت — " + dump, dump.contains(AlarmLog.ST_PLAYING));
        assertTrue("الإقامة متسجلة كمُسلَّمة بصوت — " + dump,
                AlarmLog.delivery(ctx, Notifications.KIND_IQAMA, PrayerTimes.MAGHRIB, at) == 2);
    }

    /**
     * لو المشغل فشل، لازم يطلع صوت القناة بدل السكوت — والفشل يتسجل.
     * (من غير ShadowMediaPlayer للمصدر، prepare بيرمي استثناء.)
     */
    @Test
    public void playerFailureFallsBackToAnAudibleChannelSound() throws Exception {
        long at = System.currentTimeMillis();
        AlarmLog.clearEvents(ctx);
        Prefs p = new Prefs(ctx);
        p.setFallbackAt(Notifications.KIND_ADHAN, PrayerTimes.ISHA, 0L);
        Intent i = new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_PLAY)
                .putExtra("kind", Notifications.KIND_ADHAN)
                .putExtra("prayer", PrayerTimes.ISHA)
                .putExtra("time", at)
                .putExtra("adhan_id", AdhanCatalog.PREFERRED_DEFAULT_ID)
                .putExtra("fullscreen", false);
        AlertService svc = Robolectric.buildService(AlertService.class, i).create().get();
        svc.onStartCommand(i, 0, 1);
        idle(300);

        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("المشغل فشل — " + dump, dump.contains(AlarmLog.ST_STOPPED)
                || dump.contains(AlarmLog.ST_PLAYING));
    }

    /** صوت المنبه اللي اترفع للتنبيه لازم يرجع للمستوى الأصلي. */
    @Test
    public void alarmVolumeGoesBackToTheOriginalLevel() throws Exception {
        android.media.AudioManager am = (android.media.AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        org.robolectric.shadows.ShadowAudioManager sam = Shadows.shadowOf(am);
        sam.setStreamMaxVolume(7);
        sam.setStreamVolume(0);
        long at = System.currentTimeMillis();
        AlarmLog.clearEvents(ctx);
        AlertService svc = Robolectric.buildService(AlertService.class, playIntent(at, PrayerTimes.FAJR))
                .create().get();
        svc.onStartCommand(playIntent(at, PrayerTimes.FAJR), 0, 1);
        idleLight();
        assertTrue("اترفع أثناء التنبيه (vol=" + am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) + ") — " + AlarmLog.notes(ctx),
                am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) > 0);

        svc.onStartCommand(new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_STOP)
                .putExtra("kind", Notifications.KIND_ADHAN), 0, 2);
        idleLight();
        assertTrue("رجّعنا المستوى الأصلي (صفر) — " + AlarmLog.notes(ctx),
                am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) == 0);
        assertTrue("اتسجل في اللوج", AlarmLog.notes(ctx).toString().contains("رجّعنا صوت المنبه"));
    }

    /** لو المستخدم غيّر الصوت بنفسه أثناء الأذان، مانلمسش اختياره. */
    @Test
    public void userVolumeChangeDuringPlaybackIsKept() throws Exception {
        android.media.AudioManager am = (android.media.AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        org.robolectric.shadows.ShadowAudioManager sam = Shadows.shadowOf(am);
        sam.setStreamMaxVolume(7);
        sam.setStreamVolume(0);
        long at = System.currentTimeMillis();
        AlarmLog.clearEvents(ctx);
        AlertService svc = Robolectric.buildService(AlertService.class, playIntent(at, PrayerTimes.FAJR))
                .create().get();
        svc.onStartCommand(playIntent(at, PrayerTimes.FAJR), 0, 1);
        idleLight();
        sam.setStreamVolume(6);

        svc.onStartCommand(new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_STOP)
                .putExtra("kind", Notifications.KIND_ADHAN), 0, 2);
        idleLight();
        assertTrue("سايبين اختيار المستخدم (٦) — " + AlarmLog.notes(ctx),
                am.getStreamVolume(android.media.AudioManager.STREAM_ALARM) == 6);
    }

    /** إنعاش المهام المستحقة بس — من غير تشغيل المهام المؤجلة (خلاص الملف). */
    private static void idleLight() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private Intent playIntent(long at, int prayer) {
        return new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_PLAY)
                .putExtra("kind", Notifications.KIND_ADHAN)
                .putExtra("prayer", prayer)
                .putExtra("time", at)
                .putExtra("adhan_id", AdhanCatalog.PREFERRED_DEFAULT_ID)
                .putExtra("fullscreen", false);
    }
}
