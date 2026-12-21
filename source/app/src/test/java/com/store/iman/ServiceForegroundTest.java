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
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;

/**
 * الخدمة لازم تبقى foreground من أول أمر. قبل كده كان startForeground بيتنادى
 * جوه التشغيل بس، فأي أمر تاني (تقديم/إيقاف/تغيير طابور) على أندرويد ٨+
 * كان ممكن يقتل الخدمة لأن النظام مستني startForeground خلال ٥ ثواني.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ServiceForegroundTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Test
    public void anyCommandStartsForegroundWithTheMediaNotification() {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = new Intent(c, QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_SEEK)
                .putExtra(QuranPlaybackService.EXTRA_SEEK_MS, -10000);
        ServiceController<QuranPlaybackService> ctl =
                Robolectric.buildService(QuranPlaybackService.class, i);
        QuranPlaybackService s = ctl.create().get();
        ctl.startCommand(0, 0);
        idle(100);
        assertNotNull("الإشعار رُفع مع أول أمر",
                Shadows.shadowOf(s).getLastForegroundNotification());
        ctl.destroy();
    }

    @Test
    public void mediaSessionHandlesHardwareButtons() {
        Context c = RuntimeEnvironment.getApplication();
        QuranPlaybackService s = Robolectric.buildService(QuranPlaybackService.class,
                new Intent(c, QuranPlaybackService.class)).create().get();
        android.media.session.MediaSession session = s.sessionForTest();
        assertNotNull(session);
        int flags = s.sessionFlagsForTest();
        assertTrue("أزرار الميديا متسابة", (flags & android.media.session.MediaSession
                .FLAG_HANDLES_MEDIA_BUTTONS) != 0);
        assertTrue("أزرار النقل متسابة", (flags & android.media.session.MediaSession
                .FLAG_HANDLES_TRANSPORT_CONTROLS) != 0);
    }
}
