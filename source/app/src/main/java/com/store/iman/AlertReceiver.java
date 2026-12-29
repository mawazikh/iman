package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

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

    /** قفل صحوة ١٢٠ ثانية — سقف أمان، والشغل عادة بيخلص في ثواني. */
    static PowerManager.WakeLock takeWakeLock(Context c) {
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm == null) return null;
            PowerManager.WakeLock w = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "iman:alert-rx");
            w.setReferenceCounted(false);
            w.acquire(120_000L);
            return w;
        } catch (Throwable t) {
            return null;
        }
    }

    static void releaseWakeLock(PowerManager.WakeLock w) {
        try {
            if (w != null && w.isHeld()) w.release();
        } catch (Throwable ignored) {
        }
    }

    /** الشغل كله بره الـmain thread، والـPendingResult بيتقفل في الآخر. */
    static void run(final Context context, final Intent intent, final AlarmKind kind,
                    final PendingResult pending) {
        final Context app = context.getApplicationContext();
        // قفل صحوة من الريسيفر نفسه: بين ما الإشعار يوصل وبين ما الخدمة تصحى الجهاز
        // ممكن ينام تاني والمنبه يضيع. القفل ده بيتشال بعد ما الشغل يخلص.
        final PowerManager.WakeLock lock = takeWakeLock(app);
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
                releaseWakeLock(lock);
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
                    releaseWakeLock(lock);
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
        if (kind == AlarmKind.SOUND_CHECK) {
            handleSoundCheck(context, intent);
            return;
        }
        if (kind == AlarmKind.WINDOW) {
            int p = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
            if (p < 0 || p >= PrayerTimes.NAMES.length) p = PrayerTimes.FAJR;
            long winAt = intent.getLongExtra(PrayerScheduler.EXTRA_TIME, 0L);
            long winDelay = winAt > 0L ? (System.currentTimeMillis() - winAt) / 1000L : 0L;
            PrayerWindowService.start(context, "تنبيهات قريبة", intent.getLongExtra("windowEnd", 0L));
            // تسجيل تأخير النافذة نفسها: لو الإيقاظ المسبق وصل متأخر، ده الدليل في السجل.
            AlarmLog.event(context, "window-" + p, AlarmLog.ST_SCHEDULED,
                    winDelay > 0L ? "نافذة الصلاة بدأت متأخرة " + winDelay + "ث"
                            : "نافذة الصلاة بدأت");
            return;
        }
        if (kind == AlarmKind.WINDOW_END) {
            PrayerWindowService.stop(context);
            AlarmLog.event(context, "window", AlarmLog.ST_CANCELED, "نافذة الصلاة خلصت");
            return;
        }
        if (kind == AlarmKind.FASTING) {
            handleFasting(context, intent);
            return;
        }
        if (kind == AlarmKind.OCCASION) {
            handleOccasion(context, intent);
            return;
        }
        if (kind == AlarmKind.PRE_ADHAN || kind == AlarmKind.PRE_ADHAN_2) {
            handlePreAdhan(context, intent, kind == AlarmKind.PRE_ADHAN_2 ? 2 : 5);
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
            boolean ramadan = prefs.isFastingRamadan();
            if (!monThu && !white && !ramadan) return;
            String reason = FastingActivity.reasonToFast(System.currentTimeMillis() + 86400000L);
            if (reason == null) return;
            if (reason.indexOf("رمضان") >= 0) {
                if (!ramadan) return;
            } else {
                boolean isWhite = reason.indexOf("أبيض") >= 0;
                if (isWhite ? !white : !monThu) return;
            }
            Notifications.showFasting(context, reason);
            // التسجيل بعد ما الإشعار اتنشر فعلًا، مش قبله
            AlarmLog.record(context, "fasting", PrayerTimes.FAJR, System.currentTimeMillis());
        } finally {
            afterAlertSafely(context);
        }
    }

    /** تنبيه قبل الأذان: إشعار «اقتربت صلاة …» بس، من غير صوت. */
    private static void handlePreAdhan(Context context, Intent intent, int leadMinutes) {
        try {
            if (!Alarms.accept(context, intent, leadMinutes == 2
                    ? AlarmKind.PRE_ADHAN_2 : AlarmKind.PRE_ADHAN)) return;
            int prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
            if (prayer < 0 || prayer >= PrayerTimes.NAMES.length) prayer = PrayerTimes.FAJR;
            long at = intent.getLongExtra(PrayerScheduler.EXTRA_TIME, 0L);
            long late = at > 0L ? (System.currentTimeMillis() - at) / 1000L : 0L;
            Notifications.showPreAdhan(context, prayer, at);
            AlarmLog.record(context, "pre_adhan", prayer, System.currentTimeMillis());
            // التنبيه المسبق بيمدّ نافذة الصلاة لحد الأذان + ٥ دقايق، فالجهاز يفضل صاحي
            // والمنبه الحقيقي يلاقيه مش نايم.
            long windowEnd = at > 0L ? at + 5L * 60_000L : System.currentTimeMillis() + 10L * 60_000L;
            try {
                PrayerWindowService.start(context, "اقتربت الصلاة", windowEnd);
            } catch (Throwable ignored) {
            }
            AlarmLog.note(context, "التنبيه المسبق " + leadMinutes + "د وصل — تأخير "
                    + late + "ث (صلاة " + PrayerTimes.NAMES[prayer] + ")");
        } finally {
            afterAlertSafely(context);
        }
    }

    /** تنبيه المناسبة: إشعار بس، في الليلة اللي قبل يوم المناسبة. */
    private static void handleOccasion(Context context, Intent intent) {
        try {
            if (!Alarms.accept(context, intent, AlarmKind.OCCASION)) return;
            String name = Occasions.nameAt(System.currentTimeMillis() + 86400000L);
            if (name == null) return;
            Notifications.showOccasion(context, name);
            AlarmLog.record(context, "occasion", PrayerTimes.FAJR, System.currentTimeMillis());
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
        if (PrayerScheduler.ACTION_PRE_ADHAN.equals(action)) return AlarmKind.PRE_ADHAN;
        if (PrayerScheduler.ACTION_PRE_ADHAN_2.equals(action)) return AlarmKind.PRE_ADHAN_2;
        if (PrayerScheduler.ACTION_IQAMA.equals(action)) return AlarmKind.IQAMA;
        if (PrayerScheduler.ACTION_SUNRISE.equals(action)) return AlarmKind.SUNRISE;
        if (PrayerScheduler.ACTION_SUHOOR.equals(action)) return AlarmKind.SUHOOR;
        if (PrayerScheduler.ACTION_FASTING.equals(action)) return AlarmKind.FASTING;
        if (PrayerScheduler.ACTION_OCCASION.equals(action)) return AlarmKind.OCCASION;
        if (PrayerScheduler.ACTION_PREFLIGHT.equals(action)) return AlarmKind.PREFLIGHT;
        if (PrayerScheduler.ACTION_SOUND_CHECK.equals(action)) return AlarmKind.SOUND_CHECK;
        if (PrayerScheduler.ACTION_WINDOW.equals(action)) return AlarmKind.WINDOW;
        if (PrayerScheduler.ACTION_WINDOW_END.equals(action)) return AlarmKind.WINDOW_END;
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
            // الأذان والإقامة بيتفحصوا كل واحد لوحده: لو الأذان وقته عدّى، الإقامة
            // اللي بعده مش بديل عنه — أذان ضايع لازم يتكشف مش يتخطى.
            com.store.iman.sched.AlarmEntry[] targets = {
                    nextOf(sync, now, prayer, AlarmKind.ADHAN),
                    nextOf(sync, now, prayer, AlarmKind.IQAMA)};
            int verdict = PRE_CONFIRMED;
            boolean any = false;
            for (com.store.iman.sched.AlarmEntry t : targets) {
                if (t == null) continue;
                any = true;
                int v = checkOne(context, t);
                if (v > verdict) verdict = v;
            }
            if (!any) verdict = PRE_MISSING;
            if (verdict == PRE_CONFIRMED) {
                AlarmLog.note(context, "فحص قبل " + name + ": التنبيه الجاي متسجل ومؤكد من النظام — تمام");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": مؤكد من النظام");
            } else if (verdict == PRE_UNCONFIRMED) {
                AlarmLog.note(context, "فحص قبل " + name + ": متسجل بس مش مؤكد من النظام — بنعيد تسليحه");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": مش مؤكد — إعادة تسليح");
                PrayerScheduler.rescheduleAll(context, com.store.iman.sched.AlarmSync.Reason.KEEPER);
            } else {
                AlarmLog.note(context, "فحص قبل " + name + ": مش متسجل عند النظام — بنعيد تسليحه");
                AlarmLog.event(context, null, AlarmLog.ST_SYSTEM, "فحص قبل " + name + ": مش متسجل — إعادة تسليح");
                PrayerScheduler.rescheduleAll(context, com.store.iman.sched.AlarmSync.Reason.KEEPER);
            }
        } catch (Throwable t) {
            AlarmLog.note(context, "فحص قبل " + name + " فشل: " + t.getClass().getSimpleName());
        }
    }

    /**
     * فحص صوت الأذان قبل الوقت بعشرين دقيقة: لو المؤذن اللي المستخدم اختاره مش جاهز،
     * التنزيل يبدأ فورًا والمالك ياخد إشعار باسم المؤذن والسبب — عنده وقت يلحق.
     */
    static void handleSoundCheck(Context context, Intent intent) {
        int prayer = intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
        if (prayer < 0 || prayer >= PrayerTimes.NAMES.length) prayer = PrayerTimes.FAJR;
        try {
            Alarms.markHandled(context, intent.getStringExtra(AndroidAlarmGateway.EXTRA_KEY));
        } catch (Throwable ignored) {
        }
        try {
            AdhanReadiness.check(context, prayer, true);
        } catch (Throwable t) {
            AlarmLog.note(context, "فحص صوت الأذان فشل: " + t.getClass().getSimpleName());
        }
    }

    /** نتيجـة الفحص: 0 مؤكد، 1 متسجل بس مش مؤكد، 2 ناقص. */
    private static final int PRE_CONFIRMED = 0;
    private static final int PRE_UNCONFIRMED = 1;
    private static final int PRE_MISSING = 2;

    /** أول حدث جاي من النوع ده للصلاة دي (الأذان أو الإقامة، كل واحد لوحده). */
    private static com.store.iman.sched.AlarmEntry nextOf(com.store.iman.sched.AlarmSync sync,
                                                         long now, int prayer, AlarmKind kind) {
        com.store.iman.sched.AlarmEntry best = null;
        for (com.store.iman.sched.AlarmEntry e : sync.pending(now)) {
            if (e.key().kind() != kind) continue;
            if (e.key().prayer() != prayer) continue;
            if (e.scheduledAt() < now - com.store.iman.sched.AlarmPolicy.TOLERANCE_MS) continue;
            if (best == null || e.scheduledAt() < best.scheduledAt()) best = e;
        }
        return best;
    }

    /**
     * فحص حدث واحد: موجود في السجل؟ ومتسجل عند النظام؟ ومؤكد إن منبه الساعة الجاي بتاعنا؟
     * وجود الـPendingIntent لوحده مش دليل — النظام بيسيبه ويرمي المنبه.
     */
    private static int checkOne(Context context, com.store.iman.sched.AlarmEntry e) {
        boolean there = AndroidAlarmGateway.exists(context, e.key(),
                AndroidAlarmGateway.codeFor(e.key()),
                AndroidAlarmGateway.receiverFor(e.key().kind()),
                AndroidAlarmGateway.actionFor(e.key().kind()));
        if (!there) return PRE_MISSING;
        long systemNext = AndroidAlarmGateway.nextAlarmClockAt(context);
        if (systemNext <= 0L) return PRE_MISSING;
        return AndroidAlarmGateway.alarmClockArmedAt(context, e.scheduledAt())
                ? PRE_CONFIRMED : PRE_UNCONFIRMED;
    }
}
