package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmSync;

/**
 * إعادة الجدولة من السجل بعد أي حدث بيبطّل المنبهات:
 * الريستارت، تحديث التطبيق، تغيير الوقت أو التوقيت، تغيير إذن المنبهات، ومنتصف الليل.
 */
public class BootReceiver extends BroadcastReceiver {

    /** للتستات: تنفيذ الشغل في نفس الثريد عشان التأكيدات تبقى حتمية. */
    public static volatile boolean SYNC_FOR_TESTS = false;

    @Override
    public void onReceive(final Context context, final Intent intent) {
        final PendingResult pending;
        try {
            pending = goAsync();
        } catch (Throwable t) {
            work(context, intent);
            return;
        }
        if (SYNC_FOR_TESTS) {
            try {
                work(context, intent);
            } finally {
                if (pending != null) {
                    try {
                        pending.finish();
                    } catch (Throwable ignored) {
                    }
                }
            }
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    work(context, intent);
                } finally {
                    if (pending != null) {
                        try {
                            pending.finish();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }, "boot-reschedule");
        t.setDaemon(true);
        t.start();
    }

    /** الشغل كله بره الـmain thread: إعادة البناء بتقرا الموقع والمواقيت وبتلمس AlarmManager. */
    static void work(Context context, Intent intent) {
        String action = intent == null ? "intent=null" : String.valueOf(intent.getAction());
        // قبل فك القفل مفيش وصول لتخزين التطبيق (المواقيت والإعدادات فيه).
        // بنسجّل الحدث في تخزين محمي بالجهاز (متاح قبل القفل)، والشغل الكامل
        // بيحصل على BOOT_COMPLETED بعد فك القفل.
        if (Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)) {
            try {
                Context dp = context.createDeviceProtectedStorageContext();
                dp.getSharedPreferences("iman_boot", Context.MODE_PRIVATE).edit()
                        .putLong("locked_boot_at", System.currentTimeMillis()).apply();
            } catch (Throwable ignored) {
            }
            return;
        }
        try {
            AlarmLog.note(context, "BootReceiver اتنادى: " + action);
            AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "إعادة جدولة بسبب: " + action);
            SuhoorCatalog.syncSeason(new Prefs(context));
            // بعد تحديث التطبيق: إعادة بناء كاملة فورًا، وسطر في السجل بالعدد —
            // «اتسلح كام» مش «اتنادت إعادة البناء». من غير الرقم السطر مش دليل.
            com.store.iman.sched.AlarmSync.Report report =
                    Alarms.rebuild(context, reason(action));
            if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
                AlarmLog.note(context, "إعادة جدولة بعد التحديث — "
                        + (report == null ? "فشلت" : report.scheduled + " منبه اتسلح"));
            }
            // الحارس الدوري بيتسجل هنا كمان: لو النظام شاله (بعض الشركات بتشيل المهام
            // بعد الريستارت) بنرجّعه، والنداء آمن لو كان موجود أصلًا.
            AlarmKeeperService.ensure(context);
            HijriAlert.check(context);
        } catch (Throwable t2) {
            AlarmLog.note(context, "BootReceiver فشل (" + t2.getClass().getSimpleName() + ")");
        }
    }

    /** سبب إعادة البناء زي ما هو في السجل. */
    static AlarmSync.Reason reason(String action) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) return AlarmSync.Reason.BOOT;
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) return AlarmSync.Reason.UPDATE;
        if (Intent.ACTION_TIME_CHANGED.equals(action)) return AlarmSync.Reason.TIME_CHANGED;
        if (Intent.ACTION_TIMEZONE_CHANGED.equals(action)) return AlarmSync.Reason.TIMEZONE_CHANGED;
        if (Intent.ACTION_DATE_CHANGED.equals(action)) return AlarmSync.Reason.DATE_CHANGED;
        if (PrayerScheduler.ACTION_MIDNIGHT.equals(action)) return AlarmSync.Reason.MIDNIGHT;
        if ("android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action)) {
            return AlarmSync.Reason.PERMISSION_CHANGED;
        }
        return AlarmSync.Reason.MANUAL;
    }
}
