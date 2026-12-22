package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

/** «إنهاء» لازم ينهي فعلاً: المشغّل يتحرّر والخدمة تقف — من الإشعار ومن شيل التطبيق من الحديثة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class StopPlaybackTest {

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static void idle(int rounds) throws Exception {
        for (int i = 0; i < rounds; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(40);
        }
    }

    private static QuranData load() throws Exception {
        QuranData.preload(ctx(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    private static void register(QuranData data, QuranData.Reciter rec, int surah) {
        for (int ayah = 1; ayah <= 2; ayah++) {
            String u = data.audioUrl(rec, surah, ayah);
            if (u == null || u.startsWith("asset:")) continue;
            ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(ctx(), Uri.parse(u)),
                    new ShadowMediaPlayer.MediaInfo(1000, 0));
        }
    }

    private static QuranPlaybackService start(int surah, boolean reading) throws Exception {
        Intent i = new Intent(ctx(), QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_PLAY)
                .putExtra("surah", surah)
                .putExtra("ayah", 1);
        if (reading) {
            i.putExtra("end_surah", surah).putExtra("end_ayah", 7);
        }
        QuranPlaybackService s = Robolectric.buildService(QuranPlaybackService.class, i).create().get();
        s.onStartCommand(i, 0, surah);
        idle(12);
        return s;
    }

    @Test
    public void taskRemovedReleasesEverything() throws Exception {
        QuranData data = load();
        QuranData.Reciter rec = data.reciter(new Prefs(ctx()).getQuranPlayerReciter());
        if (rec == null) rec = data.reciter("Abdul_Basit_Murattal_192kbps");
        register(data, rec, 1);

        QuranPlaybackService svc = start(1, true);
        System.out.println("PLAYING|playing=" + QuranPlaybackService.playingPlayersForTest()
                + "|live=" + QuranPlaybackService.livePlayersForTest());
        assertTrue("فيه صوت شغال قبل الإنهاء", QuranPlaybackService.playingPlayersForTest() >= 1);

        svc.onTaskRemoved(new Intent());
        idle(8);
        System.out.println("AFTER_TASK_REMOVED|playing=" + QuranPlaybackService.playingPlayersForTest()
                + "|live=" + QuranPlaybackService.livePlayersForTest()
                + "|stoppedBySelf=" + Shadows.shadowOf((Service) svc).isStoppedBySelf());
        assertEquals("كل المشغّلات اتحرّرت", 0, QuranPlaybackService.livePlayersForTest());
        assertEquals("مفيش صوت شغال", 0, QuranPlaybackService.playingPlayersForTest());
        assertTrue("الخدمة طلبت تقف", Shadows.shadowOf((Service) svc).isStoppedBySelf());
    }

    @Test
    public void listeningKeepsPlayingAfterTaskRemoved() throws Exception {
        QuranData data = load();
        QuranData.Reciter rec = data.reciter(new Prefs(ctx()).getQuranPlayerReciter());
        if (rec == null) rec = data.reciter("Abdul_Basit_Murattal_192kbps");
        register(data, rec, 3);

        QuranPlaybackService svc = start(3, false);   // استماع: مفيش حد صفحة
        assertTrue("الاستماع شغال", QuranPlaybackService.playingPlayersForTest() >= 1);
        svc.onTaskRemoved(new Intent());
        idle(8);
        System.out.println("LISTEN_AFTER_REMOVED|playing=" + QuranPlaybackService.playingPlayersForTest()
                + "|live=" + QuranPlaybackService.livePlayersForTest()
                + "|stoppedBySelf=" + Shadows.shadowOf((Service) svc).isStoppedBySelf());
        assertTrue("الاستماع بيكمّل زي ما طلب المالك", QuranPlaybackService.playingPlayersForTest() >= 1);
        assertEquals("الخدمة ما وقفتش", false, Shadows.shadowOf((Service) svc).isStoppedBySelf());
    }

    @Test
    public void stopActionReleasesEverything() throws Exception {
        QuranData data = load();
        QuranData.Reciter rec = data.reciter(new Prefs(ctx()).getQuranPlayerReciter());
        if (rec == null) rec = data.reciter("Abdul_Basit_Murattal_192kbps");
        register(data, rec, 2);

        QuranPlaybackService svc = start(2, true);
        assertTrue("فيه صوت شغال قبل الإيقاف", QuranPlaybackService.playingPlayersForTest() >= 1);

        Intent stop = new Intent(ctx(), QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_STOP);
        svc.onStartCommand(stop, 0, 9);
        idle(8);
        System.out.println("AFTER_STOP_ACTION|playing=" + QuranPlaybackService.playingPlayersForTest()
                + "|live=" + QuranPlaybackService.livePlayersForTest()
                + "|stoppedBySelf=" + Shadows.shadowOf((Service) svc).isStoppedBySelf());
        assertEquals("كل المشغّلات اتحرّرت", 0, QuranPlaybackService.livePlayersForTest());
        assertTrue("الخدمة طلبت تقف", Shadows.shadowOf((Service) svc).isStoppedBySelf());
    }
}
