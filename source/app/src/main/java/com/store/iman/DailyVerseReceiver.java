package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;

/**
 * بيستقبل منبه آية وحديث اليوم: بيعرض الإشعار، وبعدها إعادة البناء بتجدول بكرة.
 * النص القرآني بيتقرا من بيانات المصحف، فبنستنى تحميلها في الخلفية.
 */
public class DailyVerseReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (!Alarms.acceptReminder(context, intent, AlarmKind.DAILY)) return;
        final Context app = context.getApplicationContext();
        final PendingResult pending;
        try {
            pending = goAsync();
        } catch (Throwable t) {
            return;
        }
        // التحميل والقراءة بيتعملوا في الثريد، مش على المين ثريد: preload قبل فتح الثريد
        // كان بيحجب الريسيفر (خطر ANR)، وfinish لازم يتنفذ مهما حصل.
        final java.util.concurrent.atomic.AtomicBoolean done =
                new java.util.concurrent.atomic.AtomicBoolean();
        final Runnable finish = new Runnable() {
            @Override
            public void run() {
                if (!done.compareAndSet(false, true)) return;
                try {
                    Alarms.afterAlert(app);
                } catch (Throwable t2) {
                    AlarmLog.note(app, "آية اليوم: إعادة الجدولة فشلت ("
                            + t2.getClass().getSimpleName() + ")");
                }
                try {
                    pending.finish();
                } catch (Throwable ignored) {
                }
            }
        };
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    QuranData.preload(app, new QuranData.Ready() {
                        @Override
                        public void onReady(boolean ok) {
                            try {
                                show(app);
                            } catch (Throwable t2) {
                                AlarmLog.note(app, "آية اليوم: العرض فشل ("
                                        + t2.getClass().getSimpleName() + ")");
                            } finally {
                                // finish جوّه الـcallback: preload ممكن ترجع قبل ما onReady تتنفذ.
                                finish.run();
                            }
                        }
                    });
                } catch (Throwable t2) {
                    AlarmLog.note(app, "آية اليوم: التحميل فشل ("
                            + t2.getClass().getSimpleName() + ")");
                    finish.run();
                }
            }
        }, "daily-verse");
        t.setDaemon(true);
        t.start();
    }

    private void show(Context context) {
        DailyHadith.load(context);
        int[] ref = DailyVerse.today();
        String ayah = DailyVerse.text(ref[0], ref[1]);
        String label = DailyVerse.label(ref[0], ref[1]);
        DailyHadith.Item h = DailyHadith.today();
        String hadithLabel = h == null ? "" : h.label();
        if (ayah == null) {
            ayah = "";
        }
        Notifications.showDaily(context, label, ayah, hadithLabel);
    }
}
