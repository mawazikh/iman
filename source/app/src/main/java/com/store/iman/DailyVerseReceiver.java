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
                // مهلة قصيرة: التحميل ما يمسكش الإشعار. لو ما خلّصش في ٢ ثانية
                // بنعرض اللي متاح (الحديث) وبننهي — السكوت ممنوع.
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                        new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    show(app);
                                } catch (Throwable t2) {
                                    AlarmLog.note(app, "آية اليوم: عرض احتياطي فشل ("
                                            + t2.getClass().getSimpleName() + ")");
                                }
                                finish.run();
                            }
                        }, 2000L);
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
        String ayah = null;
        String label = "";
        try {
            int[] ref = DailyVerse.today();
            ayah = DailyVerse.text(ref[0], ref[1]);
            label = DailyVerse.label(ref[0], ref[1]);
        } catch (Throwable ignored) {
        }
        DailyHadith.Item h = DailyHadith.today();
        String hadithLabel = h == null ? "" : h.label();
        // الإشعار ما ينفعش يطلع فاضي: لو نص الآية مش جاهز (المصحف لسه ما اتحمّلش)
        // بنعرض الحديث — متاح من غير أي تحميل — بنصه الكامل.
        if (ayah == null || ayah.trim().length() == 0) {
            String body = h == null ? "" : h.cardText();
            if (body.trim().length() == 0) body = hadithLabel;
            Notifications.showDaily(context, hadithLabel, body, "");
            return;
        }
        Notifications.showDaily(context, label, ayah, hadithLabel);
    }
}
