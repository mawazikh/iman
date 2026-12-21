package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** السحور على نفس مسار الإقامة: ملف صوت مضمّن، حجز واحد، وتشغيل فعلي. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class SuhoorPathTest {

    @Test
    public void suhoorHasItsOwnSoundFile() {
        Context ctx = RuntimeEnvironment.getApplication();
        int raw = Notifications.rawIdFor(ctx, Notifications.KIND_SUHOOR, PrayerTimes.FAJR, null);
        assertTrue("السحور لازم يبقى له ملف صوت مضمّن", raw != 0);
    }

    @Test
    public void suhoorPlaysThroughTheSharedPathOnceOnly() {
        Context ctx = RuntimeEnvironment.getApplication();
        int[] calls = {0};
        Alerts.PlayAttempt counting = (c, kind, prayer, at, adhanId) -> {
            calls[0]++;
            return true;
        };
        long at = System.currentTimeMillis();
        assertTrue(Alerts.deliverAlert(ctx, Notifications.KIND_SUHOOR, PrayerTimes.FAJR, at, null, counting));
        assertFalse("التاني مرفوض — حجز واحد بس",
                Alerts.deliverAlert(ctx, Notifications.KIND_SUHOOR, PrayerTimes.FAJR, at, null, counting));
        assertEquals("التشغيل حصل مرة واحدة", 1, calls[0]);
    }

    @Test
    public void suhoorFailureReleasesTheClaim() {
        Context ctx = RuntimeEnvironment.getApplication();
        long at = System.currentTimeMillis();
        boolean ok = Alerts.deliverAlert(ctx, Notifications.KIND_SUHOOR, PrayerTimes.FAJR, at, null,
                (c, kind, prayer, at2, adhanId) -> {
                    throw new IllegalStateException("فشل");
                });
        assertFalse("فشل", ok);
        assertTrue("الحجز اتفك", Alerts.claimAlertSafe(ctx,
                Alerts.claimKey(Notifications.KIND_SUHOOR, PrayerTimes.FAJR)));
    }

    @Test
    public void suhoorNotificationHasStopButtonAndChannel() {
        Context ctx = RuntimeEnvironment.getApplication();
        Notification n = Notifications.build(ctx, Notifications.KIND_SUHOOR, PrayerTimes.FAJR,
                System.currentTimeMillis(), null, true, true);
        assertNotNull(n);
        assertNotNull("القناة موجودة", n.getChannelId());
        assertTrue("زرار إيقاف", n.actions != null && n.actions.length == 1);
        assertEquals("إيقاف", String.valueOf(n.actions[0].title));
    }
}
