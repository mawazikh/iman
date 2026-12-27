package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Looper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;


/**
 * فقدان تركيز الصوت مايوقفش الأذان: إعلان أو مكالمة من تطبيق تاني كانوا بيقطعوا الأذان
 * لأن AUDIOFOCUS_LOSS كان بينادي finishPlayback. التركيز مش إذن بالإسكات.
 * الإيقاف لسه بيد المستخدم أو نهاية الملف أو خطأ المشغل.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AudioFocusTest {

    private Context ctx;
    private AudioManager am;

    /** بس المهام المستحقة: من غير تشغيل المهام المؤجلة (وإلا المشغل يخلص فورًا). */
    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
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
                new ShadowMediaPlayer.MediaInfo(60_000, 0));
        am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
    }

    private Intent playIntent(long at) {
        return new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_PLAY)
                .putExtra("kind", Notifications.KIND_ADHAN)
                .putExtra("prayer", PrayerTimes.FAJR)
                .putExtra("time", at)
                .putExtra("adhan_id", AdhanCatalog.PREFERRED_DEFAULT_ID)
                .putExtra("fullscreen", false);
    }

    /** خدمة شغّالة فعلًا: الصوت بدأ (مش مجرد إن المشغل اتعمل). */
    private AlertService playing() {
        long at = System.currentTimeMillis();
        AlarmLog.clearEvents(ctx);
        Intent i = playIntent(at);
        AlertService svc = Robolectric.buildService(AlertService.class, i).create().get();
        svc.onStartCommand(i, 0, 1);
        idle();
        idle();
        idle();
        String dump = AlarmLog.eventsDump(ctx);
        assertTrue("الصوت بدأ الأول قبل التجربة — " + dump, dump.contains(AlarmLog.ST_PLAYING));
        assertNotNull("المشغل مفتوح — " + dump, svc.playerForTest());
        return svc;
    }

    /** المستمع اللي الخدمة سجّلته عند requestAudioFocus — نفس اللي النظام بينادي عليه. */
    private AudioManager.OnAudioFocusChangeListener focusListener() {
        org.robolectric.shadows.ShadowAudioManager.AudioFocusRequest req =
                Shadows.shadowOf(am).getLastAudioFocusRequest();
        assertNotNull("الخدمة طلبت تركيز الصوت", req);
        assertNotNull("الطلب معاه مستمع", req.listener);
        return req.listener;
    }

    /** بعد فقدان التركيز: نفس المشغل، لسه شغّال، والخدمة ماوقفتش. */
    private void assertStillPlaying(AlertService svc, MediaPlayer player, String label) {
        String dump = AlarmLog.eventsDump(ctx);
        assertSame(label + ": نفس المشغل", player, svc.playerForTest());
        assertEquals(label + ": المشغل لسه في حالة تشغيل",
                ShadowMediaPlayer.State.STARTED, Shadows.shadowOf(player).getState());
        assertFalse(label + ": مفيش سطر إيقاف — " + dump, dump.contains(AlarmLog.ST_STOPPED));
        assertFalse(label + ": الخدمة ماوقفتش نفسها", Shadows.shadowOf(svc).isStoppedBySelf());
        assertTrue(label + ": السبب متسجل في اللوج — " + AlarmLog.notes(ctx),
                AlarmLog.notes(ctx).toString().contains("تركيز"));
    }

    @Test
    public void permanentFocusLossKeepsTheAdhanPlaying() {
        AlertService svc = playing();
        MediaPlayer player = svc.playerForTest();
        focusListener().onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS);
        idle();
        assertStillPlaying(svc, player, "فقدان التركيز النهائي");
    }

    @Test
    public void transientFocusLossKeepsTheAdhanPlaying() {
        AlertService svc = playing();
        MediaPlayer player = svc.playerForTest();
        focusListener().onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        idle();
        assertStillPlaying(svc, player, "الفقدان المؤقت");
    }

    @Test
    public void duckFocusLossKeepsTheAdhanPlaying() {
        AlertService svc = playing();
        MediaPlayer player = svc.playerForTest();
        focusListener().onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK);
        idle();
        assertStillPlaying(svc, player, "الفقدان المؤقت القابل للخفض");
    }

    /** فقدان التركيز بكل أنواعه مايحررش المشغل ولا يبلّغ الشاشة إن التشغيل خلص. */
    @Test
    public void focusLossNeverReleasesThePlayer() {
        AlertService svc = playing();
        MediaPlayer player = svc.playerForTest();
        AudioManager.OnAudioFocusChangeListener l = focusListener();
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS);
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK);
        idle();

        assertNotNull("المشغل ماتحررش", svc.playerForTest());
        assertSame("ونفس المشغل بالظبط", player, svc.playerForTest());
        assertEquals(ShadowMediaPlayer.State.STARTED, Shadows.shadowOf(player).getState());
        for (Intent b : Shadows.shadowOf((android.app.Application) ctx).getBroadcastIntents()) {
            assertFalse("مفيش بلاغ «التشغيل خلص» للشاشة: " + b.getAction(),
                    AlertService.ACTION_FINISHED.equals(b.getAction()));
        }
    }

    /** الإيقاف اليدوي ونهاية الملف الطبيعية لسه بيوقفوا ويحرروا المشغل. */
    @Test
    public void manualStopStillStops() {
        AlertService svc = playing();
        svc.onStartCommand(new Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_STOP)
                .putExtra("kind", Notifications.KIND_ADHAN), 0, 2);
        idle();
        assertTrue("زرار الإيقاف لسه بيوقف — " + AlarmLog.eventsDump(ctx),
                AlarmLog.eventsDump(ctx).contains(AlarmLog.ST_STOPPED));
        assertNull("والمشغل اتحرر", svc.playerForTest());
        assertTrue("والخدمة وقفت نفسها", Shadows.shadowOf(svc).isStoppedBySelf());
    }

    @Test
    public void naturalEndStillStops() {
        AlertService svc = playing();
        MediaPlayer player = svc.playerForTest();
        Shadows.shadowOf(player).invokeCompletionListener();
        idle();
        assertTrue("نهاية الملف لسه بتوقف — " + AlarmLog.eventsDump(ctx),
                AlarmLog.eventsDump(ctx).contains(AlarmLog.ST_STOPPED));
        assertNull("والمشغل اتحرر", svc.playerForTest());
    }
}
