package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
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

/**
 * تركيب مشغّل جديد لازم يقفل اللي قبله: ده كان سبب إن صوت سورة قديمة يكمل
 * مع صوت السورة الجديدة (سورتين مع بعض).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class OnePlayerOnlyTest {

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static void idle(int rounds) throws Exception {
        for (int i = 0; i < rounds; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(40);
        }
    }

    private static MediaPlayer player(String url) throws Exception {
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(ctx(), Uri.parse(url)),
                new ShadowMediaPlayer.MediaInfo(1000, 0));
        MediaPlayer mp = new MediaPlayer();
        mp.setAudioAttributes(new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                .build());
        mp.setDataSource(url);
        return mp;
    }

    @Test
    public void attachingASecondPlayerKillsTheFirst() throws Exception {
        Intent i = new Intent(ctx(), QuranPlaybackService.class);
        QuranPlaybackService svc = Robolectric.buildService(QuranPlaybackService.class, i).create().get();

        MediaPlayer a = player("https://example.test/a.mp3");
        svc.attachPlayer(a);
        idle(10);
        System.out.println("AFTER_A|playing=" + QuranPlaybackService.playingPlayersForTest()
                + "|attached=" + QuranPlaybackService.attachedPlayersForTest()
                + "|aPlaying=" + a.isPlaying());

        MediaPlayer b = player("https://example.test/b.mp3");
        svc.attachPlayer(b);
        idle(10);
        int playing = QuranPlaybackService.playingPlayersForTest();
        int attached = QuranPlaybackService.attachedPlayersForTest();
        boolean aStill = false;
        try { aStill = a.isPlaying(); } catch (Throwable ignored) { }
        System.out.println("AFTER_B|playing=" + playing + "|attached=" + attached
                + "|aPlaying=" + aStill + "|bPlaying=" + b.isPlaying());

        assertTrue("المشغّل الجديد بيشتغل فعلاً", b.isPlaying());
        assertFalse("المشغّل القديم اتقفل ومبقاش شغال", aStill);
        assertEquals("مشغّل واحد مركّب بس", 1, attached);
        assertEquals("مشغّل واحد شغال بس", 1, playing);
    }
}
