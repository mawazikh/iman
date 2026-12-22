package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;

/**
 * تذكير أذكار الصباح (بعد الفجر) وأذكار المساء (بعد العصر).
 * نفس مسار التنبيهات الواحد: الحسم في Alarms.accept، وبعده إعادة بناء الجدولة.
 */
public class AdhkarReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(final Context context, final Intent intent) {
        final Context app = context.getApplicationContext();
        if (intent == null || !Alarms.acceptReminder(app, intent, AlarmKind.ADHKAR)) return;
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
        }, "adhkar-alert");
        t.setDaemon(true);
        t.start();
    }

    /** الشغل كله بره الـmain thread — زي AlertReceiver. */
    static void handle(Context app, Intent intent) {
        try {
            int prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
            long at = intent.getLongExtra(PrayerScheduler.EXTRA_TIME, System.currentTimeMillis());
            Notifications.showAdhkar(app, prayer, at);
            AlarmLog.event(app, AlarmLog.alertId(Notifications.KIND_ADHKAR, prayer, at),
                    AlarmLog.ST_RECEIVED, "تذكير الأذكار");
        } catch (Throwable t) {
            AlarmLog.note(app, "تذكير الأذكار فشل (" + t.getClass().getSimpleName() + ")");
            // فشل الإشعار الأساسي ما يسيبش المستخدم من غير أي حاجة: إشعار بديل بسيط.
            try {
                Notifications.showFallback(app, "تذكير الأذكار",
                        "افتح التطبيق لقراءة أذكار الصباح والمساء");
            } catch (Throwable ignored) {
            }
        } finally {
            AlertReceiver.afterAlertSafely(app);
        }
    }
}
