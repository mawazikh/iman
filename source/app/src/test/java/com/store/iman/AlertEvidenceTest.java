package com.store.iman;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.media.MediaPlayer;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/** يطبع دليل الإشعار + إعدادات الصوت لكل نوع تنبيه، من كائنات النظام نفسها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlertEvidenceTest {

    private void dump(String label, String kind, int prayer, String adhanId) {
        Context ctx = RuntimeEnvironment.getApplication();
        long t = 1700000000000L;
        Notification n = Notifications.build(ctx, kind, prayer, t, adhanId, false, true);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        StringBuilder acts = new StringBuilder();
        if (n.actions != null) {
            for (Notification.Action a : n.actions) acts.append(a.title).append(" | ");
        }
        String ch = n.getChannelId();
        NotificationChannelInfo(ctx, ch);
        System.out.println("EV|" + label
                + "|channel=" + ch
                + "|title=" + n.extras.getCharSequence(Notification.EXTRA_TITLE)
                + "|text=" + n.extras.getCharSequence(Notification.EXTRA_TEXT)
                + "|sub=" + n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
                + "|actions=" + acts
                + "|fullscreen=" + (n.fullScreenIntent != null)
                + "|ongoing=" + ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0));
    }

    private void NotificationChannelInfo(Context ctx, String ch) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            android.app.NotificationChannel c = nm.getNotificationChannel(ch);
            System.out.println("EVCH|" + ch + "|exists=" + (c != null)
                    + "|sound=" + (c == null || c.getSound() == null ? "null" : c.getSound().toString())
                    + "|importance=" + (c == null ? -1 : c.getImportance()));
        } catch (Throwable t) {
            System.out.println("EVCH|" + ch + "|err=" + t.getClass().getSimpleName());
        }
    }

    private void playerDump(String label, String kind, int prayer, String adhanId) {
        Context ctx = RuntimeEnvironment.getApplication();
        android.content.Intent i = new android.content.Intent(ctx, AlertService.class)
                .setAction(AlertService.ACTION_PLAY)
                .putExtra("kind", kind)
                .putExtra("prayer", prayer)
                .putExtra("time", 1700000000000L)
                .putExtra("adhan_id", adhanId);
        AlertService svc = Robolectric.buildService(AlertService.class, i).create().get();
        svc.onStartCommand(i, 0, 1);
        try {
            java.lang.reflect.Field f = AlertService.class.getDeclaredField("player");
            f.setAccessible(true);
            MediaPlayer mp = (MediaPlayer) f.get(svc);
            if (mp == null) { System.out.println("EVPL|" + label + "|player=null"); return; }
            String src = "?";
            try {
                src = String.valueOf(Shadows.shadowOf(mp).getDataSource());
            } catch (Throwable ignored) {
            }
            System.out.println("EVPL|" + label + "|source=" + src);
        } catch (Throwable t) {
            System.out.println("EVPL|" + label + "|err=" + t.getClass().getSimpleName());
        }
    }

    @Test
    public void fourKindsNotificationAndAudio() {
        dump("ADHAN", Notifications.KIND_ADHAN, PrayerTimes.ASR, AdhanCatalog.PREFERRED_DEFAULT_ID);
        dump("IQAMA", Notifications.KIND_IQAMA, PrayerTimes.ASR, null);
        dump("SUNRISE", Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE, null);
        dump("SUHOOR", Notifications.KIND_SUHOOR, PrayerTimes.FAJR, null);

        playerDump("ADHAN", Notifications.KIND_ADHAN, PrayerTimes.ASR, AdhanCatalog.PREFERRED_DEFAULT_ID);
        playerDump("IQAMA", Notifications.KIND_IQAMA, PrayerTimes.ASR, null);
        playerDump("SUNRISE", Notifications.KIND_SUNRISE, PrayerTimes.SUNRISE, null);
        playerDump("SUHOOR", Notifications.KIND_SUHOOR, PrayerTimes.FAJR, null);
    }
}
