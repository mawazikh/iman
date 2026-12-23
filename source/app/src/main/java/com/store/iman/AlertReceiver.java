package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmKind;

/**
 * المسار الوحيد لكل منبهات الصوت (أذان/إقامة/شروق/سحور) — على نمط Fossify Clock:
 * الريسيفر بياخد goAsync ويسلّم الشغل لثريد، والخدمة هي اللي بتشغّل الصوت.
 * الريسيفرات القديمة (Adhan/Iqama/Sunrise) بقت بتنده هنا عشان مايبقاش فيه مسارين.
 */
public class AlertReceiver extends BroadcastReceiver {

    /** للتستات: تنفيذ الشغل في نفس الثريد عشان التأكيدات تبقى حتمية. */
    public static volatile boolean SYNC_FOR_TESTS = false;

    @Override
    public void onReceive(Context context, Intent intent) {
        PendingResult pending = null;
        try {
            pending = goAsync();
        } catch (Throwable ignored) {
        }
        // ممكن الـIntent يوصل null (نظام أو نية قديمة) — لازم نتأكد قبل ما نقرا منه.
        String action = intent == null ? null : intent.getAction();
        run(context, intent, kindOf(action), pending);
    }

    /** الشغل كله بره الـmain thread، والـPendingResult بيتقفل في الآخر. */
    static void run(final Context context, final Intent intent, final AlarmKind kind,
                    final PendingResult pending) {
        final Context app = context.getApplicationContext();
        if (SYNC_FOR_TESTS) {
            try {
                handle(app, intent, kind);
            } catch (Throwable t2) {
                AlarmLog.note(app, "استقبال " + (kind == null ? "?" : kind.code())
                        + " فشل (" + t2.getClass().getSimpleName() + ")");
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
                    handle(app, intent, kind);
                } catch (Throwable t2) {
                    AlarmLog.note(app, "استقبال " + (kind == null ? "?" : kind.code())
                            + " فشل (" + t2.getClass().getSimpleName() + ")");
                } finally {
                    if (pending != null) {
                        try {
                            pending.finish();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }, "alert-receive");
        t.setDaemon(true);
        t.start();
    }

    /** بوابة الحسم → تشغيل الخدمة → إعادة الجدولة. */
    static void handle(Context context, Intent intent, AlarmKind kind) {
        if (kind == null || intent == null) return;
        if (kind == AlarmKind.PREFLIGHT) {
            handlePreflight(context, intent);
            return;
        }
        if (kind == AlarmKind.FASTING) {
            handleFasting(context, intent);
            return;
        }
        if (!Alarms.accept(context, intent, kind)) return;
        String kindName = kindName(kind);
        int prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
        if (prayer < 0 || prayer >= PrayerTimes.NAMES.length) prayer = PrayerTimes.FAJR;
        long at = intent.getLongExtra(PrayerScheduler.EXTRA_TIME, System.currentTimeMillis());
        if (at <= 0L) at = intent.getLongExtra(PrayerScheduler.EXTRA_FAJR, System.currentTimeMillis());
        String adhanId = intent.getStringExtra(PrayerScheduler.EXTRA_ADHAN_ID);
        try {
            Alerts.deliverAlert(context, kindName, prayer, at, adhanId);
        } finally {
            afterAlertSafely(context);
        }
    }

    /** تذكير ليلة الصيام — إشعار بس، مفيش صوت منبه. */
    private static void handleFasting(Context context, Intent intent) {
        try {
            if (!Alarms.accept(context, intent, AlarmKind.FASTING)) return;
            Prefs prefs = new Prefs(context);
            boolean monThu = prefs.isFastingMondayThursday();
            boolean white = prefs.isFastingWhiteDays();
            if (!monThu && !white) return;
            String reason = FastingActivity.reasonToFast(System.currentTimeMillis() + 86400000L);
            if (reason == null) return;
            boolean isWhite = reason.indexOf("أبيض") >= 0;
            if (isWhite ? !white : !monThu) return;
            Notifications.showFasting(context, reason);
            // التسجيل بعد ما الإشعار اتنشر فعلًا، مش قبله
            AlarmLog.record(context, "fasting", PrayerTimes.FAJR, System.currentTimeMillis());
        } finally {
            afterAlertSafely(context);
        }
    }

    /** إعادة الجدولة بعد أي تنبيه — الفشل بيتسجل بدل ما يضيع. */
    static void afterAlertSafely(Context app) {
        try {
            Alarms.afterAlert(app);
        } catch (Throwable t) {
            AlarmLog.note(app, "إعادة الجدولة بعد التنبيه فشلت (" + t.getClass().getSimpleName() + ")");
        }
    }

    static String kindName(AlarmKind kind) {
        if (kind == AlarmKind.ADHAN) return Notifications.KIND_ADHAN;
        if (kind == AlarmKind.IQAMA) return Notifications.KIND_IQAMA;
        if (kind == AlarmKind.SUNRISE) return Notifications.KIND_SUNRISE;
        if (kind == AlarmKind.SUHOOR) return Notifications.KIND_SUHOOR;
        return kind.code();
    }

    static AlarmKind kindOf(String action) {
        if (PrayerScheduler.ACTION_ADHAN.equals(action)) return AlarmKind.ADHAN;
        if (PrayerScheduler.ACTION_IQAMA.equals(action)) return AlarmKind.IQAMA;
        if (PrayerScheduler.ACTION_SUNRISE.equals(action)) return AlarmKind.SUNRISE;
        if (PrayerScheduler.ACTION_SUHOOR.equals(action)) return AlarmKind.SUHOOR;
        if (PrayerScheduler.ACTION_FASTING.equals(action)) return AlarmKind.FASTING;
        if (PrayerScheduler.ACTION_PREFLIGHT.equals(action)) return AlarmKind.PREFLIGHT;
        return null;
    }

    /**
     * الفحص اللي قبل الصلاة بخمس دقايق: بيسأل سؤالين — التنبيه الجاي موجود في السجل؟
     * ومتسجل فعلاً عند النظام؟ ولو مش متسجل بيعيد تسليحه في اللحظة دي، قبل وقته.
     * مفيش صوت ومفيش إشعار — السطر في السجل هو اللي بيبان.
     */
    static void handlePreflight(Context context, Intent intent) {
        int prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
        if (prayer < 0 || prayer >= PrayerTimes.NAMES.length) prayer = PrayerTimes.FAJR;
        String name = PrayerTimes.NAMES[prayer];
        try {
            Alarms.markHandled(context, intent.getStringExtra(AndroidAlarmGateway.EXTRA_KEY));
            com.store.iman.sched.AlarmSync sync = Alarms.sync(context);
            long now = System.currentTimeMillis();
            com.store.iman.sched.AlarmEntry next = null;
            for (com.store.iman.sched.AlarmEntry e : sync.pending(now)) {
                if (e.key().kind() == AlarmKind.PREFLIGHT) continue;
                if (e.key().prayer() != prayer) continue;
                if (e.scheduledAt() < now - com.store.iman.sched.AlarmPolicy.TOLERANCE_MS) continue;
                if (next == null || e.scheduledAt() < next.scheduledAt()) next = e;
            }
            if (next == null) {
                AlarmLog.note(context, "فحص قبل " + name + ": مفيش تنبيه جاي في السجل — بنعيد البناء");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": مفيش تنبيه جاي — إعادة بناء");
                PrayerScheduler.rescheduleAll(context, com.store.iman.sched.AlarmSync.Reason.KEEPER);
                return;
            }
            boolean there = AndroidAlarmGateway.exists(context, next.key(),
                    AndroidAlarmGateway.codeFor(next.key()),
                    AndroidAlarmGateway.receiverFor(next.key().kind()),
                    AndroidAlarmGateway.actionFor(next.key().kind()));
            // وجود الـPendingIntent مش دليل إن المنبه نفسه متسجل: النظام بيسيب الـPendingIntent
            // ويرمي المنبه. فالسؤال الحقيقي: النظام نفسه شايف منبه ساعة جاي؟
            long systemNext = AndroidAlarmGateway.nextAlarmClockAt(context);
            boolean confirmed = AndroidAlarmGateway.alarmClockArmedAt(context, next.scheduledAt());
            if (!there || systemNext <= 0L) {
                AlarmLog.note(context, "فحص قبل " + name + ": "
                        + AndroidAlarmGateway.label(next.key()) + " مش متسجل عند النظام — بنعيد تسليحه");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": مش متسجل — إعادة تسليح");
                PrayerScheduler.rescheduleAll(context, com.store.iman.sched.AlarmSync.Reason.KEEPER);
            } else if (confirmed) {
                AlarmLog.note(context, "فحص قبل " + name + ": "
                        + AndroidAlarmGateway.label(next.key()) + " متسجل ومؤكد من النظام — تمام");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": تمام (مؤكد من النظام)");
            } else {
                AlarmLog.note(context, "فحص قبل " + name + ": "
                        + AndroidAlarmGateway.label(next.key()) + " متسجل بس مش مؤكد (منبه النظام الجاي مش هو) — تمام");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": تمام (مش مؤكد من النظام)");
            }
        } catch (Throwable t) {
            AlarmLog.note(context, "فحص قبل " + name + " فشل: " + t.getClass().getSimpleName());
        }
    }
}
