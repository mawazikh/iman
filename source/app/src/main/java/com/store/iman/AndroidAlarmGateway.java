package com.store.iman;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.util.TimeZone;

import com.store.iman.sched.AlarmKey;
import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmRequest;
import com.store.iman.sched.AlarmSync;

/**
 * المكان الوحيد في التطبيق اللي بيلمس AlarmManager.
 * كل منبه بيتعرف بهوية حدثه (نوع + صلاة + يوم) عن طريق data URI،
 * فمنبهين لنفس الصلاة في يومين مختلفين بيبقوا PendingIntentين مختلفين،
 * ونفس الحدث بيتستبدل بدل ما يتكرر.
 */
public final class AndroidAlarmGateway implements AlarmSync.Gateway {

    public static final String EXTRA_KEY = "alarm_key";
    public static final String EXTRA_GENERATION = "alarm_generation";

    /** كود ثابت لمنبه منتصف الليل (نبضة إعادة البناء اليومية). */
    public static final int CODE_MIDNIGHT = 906;

    private static final String SCHEME = "iman-alarm";

    /** منبه احتياطي بعد ٩٠ ثانية من الموعد: لو الأساسي ضاع (بث مقطوع/جهاز نايم) يضرب هو. */
    public static final long BACKUP_DELAY_MS = 90_000L;
    /** إزاحة رقم الطلب للاحتياطي — عشان يبقى PendingIntent تاني مش نفس الأساسي. */
    static final int BACKUP_CODE_OFFSET = 5000;
    /** علامة على الـIntent إن ده الاحتياطي (للسجل والتست). */
    public static final String EXTRA_BACKUP = "backup_alarm";

    /** التنبيهات اللي صوتها مهم — دي اللي بتاخد احتياطي. */
    static boolean needsBackup(AlarmKind kind) {
        return kind == AlarmKind.ADHAN || kind == AlarmKind.IQAMA
                || kind == AlarmKind.SUNRISE || kind == AlarmKind.SUHOOR;
    }

    /** عشان منبعتش إشعار «الأذان مش هيشتغل» أكتر من مرة في نفس تشغيل التطبيق. */
    private static boolean blockedNotified;

    private final Context context;

    public AndroidAlarmGateway(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public boolean schedule(AlarmRequest request, int generation) {
        AlarmManager am = alarmManager();
        if (am == null || request == null) return false;
        PendingIntent pi = pendingIntent(context, request.key(), request.atMillis(), request.meta(),
                generation, PendingIntent.FLAG_UPDATE_CURRENT);
        if (pi == null) {
            AlarmLog.note(context, label(request.key()) + " — الـPendingIntent اتعمل null");
            return false;
        }
        boolean ok = setExact(am, request.atMillis(), pi, label(request.key()));
        // احتياطي +٩٠ ثانية للتنبيهات المسموعة: الأساسي لو ضاع، الاحتياطي بيضرب.
        // التكرار ممنوع من السجل (AlarmSync بيرجّع IGNORED_DUPLICATE لنفس المفتاح).
        if (ok && needsBackup(request.key().kind())) {
            scheduleBackup(am, request, generation);
        }
        // سطر «اتجدول» في السجل: عشان نعرف نفرّق «مااتجدولش» من «اتجدول وضاع»
        if (ok) {
            AlarmLog.event(context, request.key().id(), AlarmLog.ST_SCHEDULED, label(request.key()) + " — "
                    + Text.time(request.atMillis(), TimeZone.getDefault()));
        }
        return ok;
    }

    /** يحط المنبه الاحتياطي بعد ٩٠ ثانية، ويسجّل إنه اتحط. */
    private void scheduleBackup(AlarmManager am, AlarmRequest request, int generation) {
        try {
            long at = request.atMillis() + BACKUP_DELAY_MS;
            PendingIntent bp = backupPendingIntent(context, request.key(), at, request.meta(), generation);
            if (bp == null) return;
            boolean ok = setExact(am, at, bp, label(request.key()) + " احتياطي");
            if (ok) {
                AlarmLog.note(context, "احتياطي: " + label(request.key()) + " +٩٠ث");
            } else {
                AlarmLog.note(context, "احتياطي: " + label(request.key()) + " مااتحطش");
            }
        } catch (Throwable ignored) {
        }
    }

    private static PendingIntent backupPendingIntent(Context context, AlarmKey key, long at,
                                                     long meta, int generation) {
        try {
            Intent intent = intentFor(context, key, at, meta, generation);
            // data مختلف عشان PendingIntent مختلف (نفس البيانات = نفس الـPI)
            intent.setData(Uri.parse(SCHEME + "://" + key.kind().code() + "/" + key.prayer()
                    + "/" + key.day() + "/b"));
            intent.putExtra(EXTRA_BACKUP, true);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    ? PendingIntent.FLAG_IMMUTABLE : 0);
            return PendingIntent.getBroadcast(context, codeFor(key) + BACKUP_CODE_OFFSET, intent, flags);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public void cancel(AlarmKey key) {
        AlarmManager am = alarmManager();
        if (am == null || key == null) return;
        PendingIntent pi = pendingIntent(context, key, 0L, 0L, 0,
                PendingIntent.FLAG_NO_CREATE);
        if (pi == null) return;
        am.cancel(pi);
        pi.cancel();
        // الاحتياطي كمان بيتلغي — وإلا كان هيضرب بعد ما المستخدم لغى التنبيه.
        PendingIntent backup = PendingIntent.getBroadcast(context,
                codeFor(key) + BACKUP_CODE_OFFSET,
                intentFor(context, key, 0L, 0L, 0).setData(Uri.parse(SCHEME + "://"
                        + key.kind().code() + "/" + key.prayer() + "/" + key.day() + "/b")),
                PendingIntent.FLAG_NO_CREATE | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? PendingIntent.FLAG_IMMUTABLE : 0));
        if (backup != null) {
            am.cancel(backup);
            backup.cancel();
        }
        AlarmLog.event(context, null, AlarmLog.ST_CANCELED, key.id());
    }

    /** مفتاح وقت تسليح منبه منتصف الليل — الفحص بيقارن بيه بدل وجود الـPendingIntent. */
    private static final String PREFS = "iman_alarms";
    private static final String KEY_HEARTBEAT = "heartbeat_armed_at";

    @Override
    public boolean scheduleHeartbeat(long atMillis) {
        AlarmManager am = alarmManager();
        if (am == null) {
            AlarmLog.note(context, "جدولة اليوم الجديد — AlarmManager مش موجود");
            return false;
        }
        Intent intent = new Intent(context, BootReceiver.class).setAction(PrayerScheduler.ACTION_MIDNIGHT);
        PendingIntent pi = PendingIntent.getBroadcast(context, CODE_MIDNIGHT, intent, pendingFlags());
        boolean ok = setExact(am, atMillis, pi, "جدولة اليوم الجديد");
        if (ok) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putLong(KEY_HEARTBEAT, atMillis).apply();
            AlarmLog.event(context, null, AlarmLog.ST_SCHEDULED, "جدولة اليوم الجديد — "
                    + Text.time(atMillis, TimeZone.getDefault()));
        } else {
            // منبه منتصف الليل هو اللي بيعيد بناء اليوم الجديد: لو اتسجّلش، اليوم اللي بعده
            // مش هيتجدول، فلازم يبان في السجل وفي الفحص مش يتساب صامت.
            AlarmLog.note(context, "جدولة اليوم الجديد فشلت — اليوم اللي بعده مش هيتجدول");
            AlarmLog.event(context, null, AlarmLog.ST_ERROR, "منبه منتصف الليل مااتسجلش");
        }
        return ok;
    }

    /** المنبهات الدقيقة مسموحة؟ على أندرويد ١٢+ السحب بيمسح كل منبهات setAlarmClock. */
    public static boolean exactAlarmsAllowed(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        try {
            AlarmManager am = (AlarmManager) context.getApplicationContext()
                    .getSystemService(Context.ALARM_SERVICE);
            // ما نقدرش نتأكد؟ يبقى مش مسموح — الفحص اللي بيفشل مفتوح بيدّي طمأنينة كدابة.
            if (am == null) return false;
            return am.canScheduleExactAlarms();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * تأكيد من النظام نفسه: هل منبه الساعة الجاي عند النظام هو الوقت ده بالظبط؟
     * وجود الـPendingIntent مش دليل إن المنبه نفسه متسجل — النظام بيسيب الـPendingIntent
     * ويرمي المنبه. فبنقارن بالوقت اللي النظام نفسه بيقوله.
     */
    public static boolean alarmClockArmedAt(Context context, long at) {
        try {
            AlarmManager am = (AlarmManager) context.getApplicationContext()
                    .getSystemService(Context.ALARM_SERVICE);
            if (am == null) return false;
            AlarmManager.AlarmClockInfo info = am.getNextAlarmClock();
            if (info == null) return false;
            if (Math.abs(info.getTriggerTime() - at) > 1500L) return false;
            // منبه الساعة الجاي عند النظام مش ملكنا بالضرورة: ممكن يكون منبه تطبيق الساعة
            // بتاع الموبايل. بنتأكد من صاحب المنبه من الـshowIntent بتاعه.
            android.app.PendingIntent show = info.getShowIntent();
            if (show == null) return false;
            String owner = show.getCreatorPackage();
            return owner != null && owner.equals(context.getApplicationContext().getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    /** وقت منبه الساعة الجاي عند النظام (0 = مفيش ولا واحد). */
    public static long nextAlarmClockAt(Context context) {
        try {
            AlarmManager am = (AlarmManager) context.getApplicationContext()
                    .getSystemService(Context.ALARM_SERVICE);
            if (am == null) return 0L;
            AlarmManager.AlarmClockInfo info = am.getNextAlarmClock();
            return info == null ? 0L : info.getTriggerTime();
        } catch (Throwable t) {
            return 0L;
        }
    }

    /** الوقت اللي منبه منتصف الليل متسلّح عليه، أو 0 لو مااتسجلش ولا مرة. */    public static long heartbeatArmedAt(Context context) {
        try {
            return context.getApplicationContext()
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getLong(KEY_HEARTBEAT, 0L);
        } catch (Throwable t) {
            return 0L;
        }
    }

    /**
     * المراجعة الدورية: هل الـPendingIntent بتاع المنبه لسه موجود؟
     * ده دليل ضعيف: أندرويد مش بيدّي طريقة تسأل AlarmManager عن منبه معيّن، فوجود
     * الـPendingIntent مش معناه إن المنبه نفسه متسجل. بنستخدمه كإشارة نقص بس
     * (بعد ريستارت الـPendingIntents بتروح، فبنعرف نعيد الجدولة).
     */
    public static boolean exists(Context context, AlarmKey key, int code, Class<?> receiver, String action) {
        try {
            Context c = context.getApplicationContext();
            PendingIntent pi;
            if (key != null) {
                pi = pendingIntent(c, key, 0L, 0L, 0, PendingIntent.FLAG_NO_CREATE);
            } else {
                Intent intent = new Intent(c, receiver).setAction(action);
                pi = PendingIntent.getBroadcast(c, code, intent, noCreateFlags());
            }
            return pi != null;
        } catch (Throwable t) {
            // لو الفحص نفسه اترفض، مش هنقول للمستخدم إن فيه ناقص.
            return true;
        }
    }

    public static int codeFor(AlarmKey key) {
        if (key == null) return CODE_MIDNIGHT;
        return key.kind().ordinal() * 100 + (key.prayer() + 1);
    }

    public static Class<?> receiverFor(AlarmKind kind) {
        // الريسيفر الموحّد للتنبيهات الصوتية بس. الأذكار وآية اليوم إشعارات ساكتة
        // وليهم ريسيفراتهم — لو وجهناهم هنا كان الـAlertReceiver بيرمي الأكشنز دي
        // (kindOf مش بيعرفها) والإشعار يختفي من غير أثر.
        if (kind == AlarmKind.ADHKAR) return AdhkarReceiver.class;
        if (kind == AlarmKind.PRAYER_ADHKAR) return PrayerAdhkarReceiver.class;
        if (kind == AlarmKind.DAILY) return DailyVerseReceiver.class;
        return AlertReceiver.class;
    }

    public static String actionFor(AlarmKind kind) {
        if (kind == AlarmKind.ADHAN) return PrayerScheduler.ACTION_ADHAN;
        if (kind == AlarmKind.SUNRISE) return PrayerScheduler.ACTION_SUNRISE;
        if (kind == AlarmKind.FASTING) return PrayerScheduler.ACTION_FASTING;
        if (kind == AlarmKind.DAILY) return DailyAlarm.ACTION_DAILY;
        if (kind == AlarmKind.ADHKAR) return PrayerScheduler.ACTION_ADHKAR;
        if (kind == AlarmKind.PRAYER_ADHKAR) return PrayerScheduler.ACTION_PRAYER_ADHKAR;
        if (kind == AlarmKind.PREFLIGHT) return PrayerScheduler.ACTION_PREFLIGHT;
        if (kind == AlarmKind.SUHOOR) return PrayerScheduler.ACTION_SUHOOR;
        if (kind == AlarmKind.OCCASION) return PrayerScheduler.ACTION_OCCASION;
        return PrayerScheduler.ACTION_IQAMA;
    }

    /** بيانات الحدث على الـIntent: الهوية + الوقت + الجيل. */
    public static Intent intentFor(Context context, AlarmKey key, long at, long meta, int generation) {
        Intent intent = new Intent(context, receiverFor(key.kind()));
        intent.setAction(actionFor(key.kind()));
        intent.setData(Uri.parse(SCHEME + "://" + key.kind().code() + "/" + key.prayer() + "/" + key.day()));
        intent.putExtra(EXTRA_KEY, key.id());
        intent.putExtra(EXTRA_GENERATION, generation);
        intent.putExtra(PrayerScheduler.EXTRA_TIME, at);
        intent.putExtra(PrayerScheduler.EXTRA_PRAYER, key.prayer());
        if (key.kind() == AlarmKind.SUHOOR) {
            intent.putExtra(PrayerScheduler.EXTRA_FAJR, meta);
        }
        if (key.kind() == AlarmKind.ADHAN) {
            intent.putExtra(PrayerScheduler.EXTRA_ADHAN_ID, new Prefs(context).getAdhanId(key.prayer()));
        }
        return intent;
    }

    private static PendingIntent pendingIntent(Context context, AlarmKey key, long at, long meta,
                                               int generation, int baseFlags) {
        try {
            Intent intent = intentFor(context, key, at, meta, generation);
            int flags = baseFlags | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    ? PendingIntent.FLAG_IMMUTABLE : 0);
            return PendingIntent.getBroadcast(context, codeFor(key), intent, flags);
        } catch (Throwable t) {
            return null;
        }
    }

    private AlarmManager alarmManager() {
        return (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    }

    /**
     * منبه الساعة (setAlarmClock) هو الوحيد المستثنى من Doze ومن تحسين البطارية،
     * فبنسجّل بيه كل منبهات الصلاة. لو النظام رفضه لأي سبب بنرجع للمنبه الدقيق العادي.
     */
    private boolean setExact(AlarmManager am, long at, PendingIntent pi, String tag) {
        String when = Text.time(at, TimeZone.getDefault());
        try {
            PendingIntent show = PendingIntent.getActivity(context, 905,
                    new Intent(context, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                            ? PendingIntent.FLAG_IMMUTABLE : 0));
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
            AlarmLog.note(context, tag + " " + when + " — alarmClock ✓");
            return true;
        } catch (Throwable t) {
            AlarmLog.note(context, tag + " " + when + " — alarmClock فشل: " + name(t));
            if (t instanceof SecurityException) {
                // نفس الصلاحية المطلوبة لـsetExactAndAllowWhileIdle: الرجوع لها ما بيفيدش،
                // بنقول حالة الصلاحية بدل ما نحاول تاني وندّي إحساس كداب بالنجاح.
                AlarmLog.note(context, tag + " — الصلاحية: exact=" + exactAlarmsAllowed(context));
                notifyBlocked(t);
                return false;
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            }
            AlarmLog.note(context, tag + " " + when + " — exactAndAllow ✓");
            return true;
        } catch (Throwable t) {
            AlarmLog.note(context, tag + " " + when + " — فشل كامل: " + name(t));
            if (t instanceof SecurityException) notifyBlocked(t);
            return false;
        }
    }

    private void notifyBlocked(Throwable t) {
        if (blockedNotified) return;
        blockedNotified = true;
        try {
            Notifications.showAlarmBlocked(context);
        } catch (Throwable ignored) {
        }
    }

    private static String name(Throwable t) {
        if (t == null) return "?";
        String m = t.getMessage();
        return t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
    }

    private static int pendingFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return flags;
    }

    private static int noCreateFlags() {
        int flags = PendingIntent.FLAG_NO_CREATE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return flags;
    }

    /** اسم التنبيه بالعربي للعرض في السجل — عام عشان شاشة السجل ترسم الخطة بنفس الأسامي. */
    public static String label(AlarmKey key) {
        if (key == null) return "?";
        int prayer = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, key.prayer()));
        switch (key.kind()) {
            case ADHAN:
                return "أذان " + PrayerTimes.NAMES[prayer];
            case IQAMA:
                return "إقامة " + PrayerTimes.NAMES[prayer];
            case SUNRISE:
                return "الشروق";
            case SUHOOR:
                return "السحور";
            case FASTING:
                return "تذكير الصيام";
            case OCCASION:
                return "مناسبة بكرة";
            case PREFLIGHT:
                return "فحص قبل " + PrayerTimes.NAMES[prayer];
            case ADHKAR:
                // أذكار الصباح مربوطة بالفجر، وأذكار المساء بالعصر (AlarmPlanner).
                return key.prayer() == PrayerTimes.ASR ? "أذكار المساء" : "أذكار الصباح";
            case PRAYER_ADHKAR:
                return "أذكار بعد " + PrayerTimes.NAMES[prayer];
            case DAILY:
                return "آية وحديث اليوم";
            default:
                // أي نوع جديد لازم ياخد اسمه — ممنوع يورث اسم «آية وحديث اليوم»،
                // كان بيلبّس السجل: كل الأذكار كانت بتظهر باسم الآية والحديث.
                return key.kind().code();
        }
    }
}
