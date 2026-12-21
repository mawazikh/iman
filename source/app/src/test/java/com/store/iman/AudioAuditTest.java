package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowMediaPlayer;

import java.util.List;

/** أوديت صوت ملف-بملف: الملف موجود ومش فاضي، مربوط بالصلاة الصح، بيتشغّل، والزرار بيرجع «استمع». */
@RunWith(RobolectricTestRunner.class)
public class AudioAuditTest {

    private static long rawBytes(Context c, int resId) {
        android.content.res.AssetFileDescriptor fd = null;
        try {
            fd = c.getResources().openRawResourceFd(resId);
            return fd == null ? -1 : fd.getLength();
        } catch (Throwable t) {
            return -1;
        } finally {
            if (fd != null) try { fd.close(); } catch (Throwable ignored) { }
        }
    }

    private static void registerPlayable(Context c, int resId) {
        android.net.Uri uri = android.net.Uri.parse(
                "android.resource://" + c.getPackageName() + "/" + resId);
        ShadowMediaPlayer.addMediaInfo(org.robolectric.shadows.util.DataSource.toDataSource(c, uri),
                new ShadowMediaPlayer.MediaInfo(1000, 0));
    }

    @Test
    public void everyBundledAudioFileIsValidWiredAndPlayable() {
        Context c = RuntimeEnvironment.getApplication();
        AdhanActivity screen = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        int ok = 0, bad = 0;
        List<AdhanCatalog.Adhan> choices = AdhanCatalog.choices(c);
        for (AdhanCatalog.Adhan a : choices) {
            if (AdhanCatalog.DEFAULT_ID.equals(a.id)) continue;
            int id = AdhanCatalog.rawIdFor(c, a.id, PrayerTimes.DHUHR);
            long bytes = rawBytes(c, id);
            int wired = 0;
            for (int pr : new int[]{PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
                    PrayerTimes.MAGHRIB, PrayerTimes.ISHA}) {
                if (AdhanCatalog.rawIdFor(c, a.id, pr) == id) wired++;
            }
            String play = "n/a";
            String after = "n/a";
            try {
                registerPlayable(c, id);
                screen.togglePreview(a);
                if (screen.preview != null) {
                    play = Shadows.shadowOf(screen.preview).getState().name();
                    ShadowMediaPlayer smp = Shadows.shadowOf(screen.preview);
                    android.media.MediaPlayer.OnCompletionListener l = smp.getOnCompletionListener();
                    if (l != null) l.onCompletion(screen.preview);
                    after = AdhanActivity.markLabel(screen.previewId, a.id);
                }
            } catch (Throwable t) {
                play = "ERR:" + t.getClass().getSimpleName();
            }
            boolean pass = id != 0 && bytes > 0 && wired == 5 && "STARTED".equals(play)
                    && "استمع".equals(after);
            if (pass) ok++; else bad++;
            System.out.println("AUDIO|" + a.adhanFile + "|" + a.label
                    + "|bytes=" + bytes + "|wired=" + wired + "/5|play=" + play
                    + "|after=" + after + "|" + (pass ? "OK" : "FAIL"));
        }

        for (IqamaCatalog.Sound s : IqamaCatalog.all(c)) {
            int id = IqamaCatalog.rawId(c, s.id);
            long bytes = rawBytes(c, id);
            boolean pass = id != 0 && bytes > 0;
            if (pass) ok++; else bad++;
            System.out.println("AUDIO|iqama:" + s.rawName + "|" + s.label
                    + "|bytes=" + bytes + "|" + (pass ? "OK" : "FAIL"));
        }

        int sun = Notifications.rawIdFor(c, Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE,
                AdhanCatalog.DEFAULT_ID);
        long sunBytes = rawBytes(c, sun);
        boolean sunOk = sun != 0 && sunBytes > 0;
        if (sunOk) ok++; else bad++;
        System.out.println("AUDIO|sunrise_039069|الشروق|bytes=" + sunBytes + "|"
                + (sunOk ? "OK" : "FAIL"));

        int suh = Notifications.rawIdFor(c, Notifications.KIND_SUHOOR, PrayerTimes.FAJR,
                "abdulbasit");
        long suhBytes = rawBytes(c, suh);
        boolean suhOk = suh != 0 && suhBytes > 0;
        if (suhOk) ok++; else bad++;
        System.out.println("AUDIO|suhoor(adhan abdulbasit)|السحور|bytes=" + suhBytes + "|"
                + (suhOk ? "OK" : "FAIL"));

        System.out.println("AUDIO_TOTAL ok=" + ok + " bad=" + bad);
        assertEquals("ملفات صوت فاشلة", 0, bad);
        assertTrue("لازم نفحص ملفات", ok > 0);
    }
}
