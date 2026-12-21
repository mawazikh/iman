package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;

/**
 * تذكير أذكار بعد الصلاة: نفس مسار التنبيهات الواحد — الحسم في Alarms.acceptReminder
 * (التذكير بيتنفّذ متأخر بدل ما يختفي)، وبعده إعادة بناء الجدولة.
 */
public class PrayerAdhkarReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(final Context context, final Intent intent) {
        final Context app = context.getApplicationContext();
        if (intent == null || !Alarms.acceptReminder(app, intent, AlarmKind.PRAYER_ADHKAR)) return;
        final PendingResult pending;
        try {
            pending = goAsync();
        } catch (Throwable t) {
            handle(app, intent);
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    handle(app, intent);
                } finally {
                    if (pending != null) {
                        try {
                            pending.finish();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }, "prayer-adhkar-alert");
        t.setDaemon(true);
        t.start();
    }

    static void handle(Context app, Intent intent) {
        try {
            int prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
            long at = intent.getLongExtra(PrayerScheduler.EXTRA_TIME, System.currentTimeMillis());
            Notifications.showPrayerAdhkar(app, prayer, at);
            AlarmLog.event(app, AlarmLog.alertId(Notifications.KIND_PRAYER_ADHKAR, prayer, at),
                    AlarmLog.ST_RECEIVED, "تذكير أذكار بعد الصلاة");
        } catch (Throwable t) {
            AlarmLog.note(app, "تذكير أذكار الصلاة فشل (" + t.getClass().getSimpleName() + ")");
        } finally {
            AlertReceiver.afterAlertSafely(app);
        }
    }
}
