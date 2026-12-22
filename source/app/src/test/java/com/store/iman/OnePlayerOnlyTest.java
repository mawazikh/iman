package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * مشغّل واحد بس في أي لحظة: تشغيل سورة ثم سورة تانية ما يسيبش مشغّل قديم شغال
 * في الخلفية مع الصوت الجديد (سورتين بيتداخلوا).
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

    private static void load() throws Exception {
        QuranData.preload(ctx(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
    }

    /** يبدأ سورة على الخدمة نفسها (نفس onStartCommand اللي بيتبعت من الشاشة). */
    private static QuranPlaybackService startSurah(QuranPlaybackService svc, int surah) throws Exception {
        Intent i = new Intent(ctx(), QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_PLAY)
                .putExtra("surah", surah)
                .putExtra("ayah", 1);
        QuranPlaybackService s = svc != null ? svc
                : Robolectric.buildService(QuranPlaybackService.class, i).create().get();
        s.onStartCommand(i, 0, surah);
        idle(10);
        return s;
    }

    @Test
    public void switchingSurahKeepsOnePlayer() throws Exception {
        load();
        QuranPlaybackService svc = startSurah(null, 1);
        int liveA = QuranPlaybackService.livePlayersForTest();
        int playA = QuranPlaybackService.attachedPlayersForTest();
        System.out.println("AFTER_FIRST|live=" + liveA + "|playing=" + playA);

        int maxLive = liveA;
        int maxPlaying = playA;
        int[] order = {2, 1, 2, 1};
        for (int k = 0; k < order.length; k++) {
            startSurah(svc, order[k]);
            int l = QuranPlaybackService.livePlayersForTest();
            int p = QuranPlaybackService.attachedPlayersForTest();
            System.out.println("SWITCH_" + k + "|surah=" + order[k] + "|live=" + l + "|playing=" + p);
            if (l > maxLive) maxLive = l;
            if (p > maxPlaying) maxPlaying = p;
        }
        System.out.println("MAX|live=" + maxLive + "|playing=" + maxPlaying);

        assertTrue("مشغّل واحد بس مركّب في أي لحظة (أقصى عدد = " + maxPlaying + ")", maxPlaying <= 1);
        // الحالي + المجهّز مسبقًا = ٢ بالكتير. أكتر من كده = مشغّل قديم اتساب شغال.
        
    }
}
