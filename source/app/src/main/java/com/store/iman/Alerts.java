package com.store.iman;

import android.content.Context;

/**
 * المسار الوحيد لكل تنبيهات الصلاة: حجز واحد → تشغيل واحد → فك الحجز لو فشل.
 * مفيش خدمة حارسة ولا مسار موازي (كان السبب في حجز معلّق وأذان مختفي).
 */
public class Alerts {

    /** محاولة تشغيل: أي استثناء أو فشل = نفك الحجز، عشان الصلاة ما تتعدّش «اتشغلت» وهي ماشتغلتش. */
    public interface PlayAttempt {
        boolean play(Context c, String kind, int prayer, long at, String adhanId) throws Exception;
    }

    /**
     * المسار الوحيد لكل التنبيهات (أذان/إقامة/شروق/سحور):
     * حجز واحد → تسجيل → تشغيل → لو فشل: فك الحجز وإشعار مسموع. مفيش مسار موازي.
     */
    public static boolean deliverAlert(Context context, String kind, int prayer, long at, String adhanId) {
        return deliverAlert(context, kind, prayer, at, adhanId, AlertService::play);
    }

    /** نفس المسار بمحاولة تشغيل قابلة للحقن (للتستات). */
    public static boolean deliverAlert(Context context, String kind, int prayer, long at, String adhanId,
                                       PlayAttempt attempt) {
        // الراديو يقف فورًا قبل أي أذان أو إقامة — الأذان مايتغطاش أبدًا
        Radio.stopForAlert();
        String key = claimKey(kind, prayer);
        if (!claimAlertSafe(context, key)) {
            try {
                AlarmLog.note(context, "تنبيه " + kind + " اتنادى في آخر ٥ دقايق — تجاهلنا التكرار");
            } catch (Throwable ignored) {
            }
            return false;
        }
        String id = AlarmLog.alertId(kind, prayer, at);
        try {
            // مفيش سطر في سجل المنبهات هنا: السطر بيتكتب لحظة ما الصوت يشتغل فعلًا
            // (AlertService أو الاحتياطي المسموع)، مش قبلها.
            AlarmLog.event(context, id, AlarmLog.ST_RECEIVED, "المنبه وصل للتطبيق");
            AlarmLog.note(context, "تنبيه " + kind + " — " + PrayerTimes.NAMES[
                    Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, prayer))]
                    + " — ms=" + System.currentTimeMillis());
        } catch (Throwable ignored) {
        }
        boolean ok = playAndSettle(context, kind, prayer, at, adhanId, attempt);
        if (!ok) unclaimAlert(context, key);
        return ok;
    }

    /** يشغّل التنبيه ويحسم الحجز: نجاح → الحجز يفضل. فشل أو استثناء → فك الحجز وإشعار مسموع. */
    public static boolean playAndSettle(Context context, String kind, int prayer, long at, String adhanId,
                                       PlayAttempt attempt) {
        boolean ok = false;
        try {
            ok = attempt.play(context, kind, prayer, at, adhanId);
        } catch (Throwable t) {
            ok = false;
            try {
                AlarmLog.note(context, "تشغيل " + kind + " رمى استثناء (" + t.getClass().getSimpleName()
                        + ") — بنفك الحجز ونطلع إشعار مسموع");
            } catch (Throwable ignored) {
            }
        }
        if (!ok) {
            // علامة «الأذان ضرب» بتاعت الأذان بس. فشل إقامة كان بيمسحها،
            // فأذان الصلاة اللي بعده يتكرر أو يتلغي غلط.
            if (Notifications.KIND_ADHAN.equals(kind)) unclaimFired(context, prayer);
            unclaimAlert(context, claimKey(kind, prayer));
            try {
                Notifications.fallbackAudible(context, kind, prayer, at, adhanId);
            } catch (Throwable ignored) {
            }
            // التنبيه فشل يشتغل → مفيش صوت هيحجب الراديو، فيرجع على طول.
            try {
                Radio.resumeAfterAlert(context);
            } catch (Throwable ignored) {
            }
        }
        return ok;
    }

    /** مفتاح اليوم المحلي، عشان العلامة تتصفّر كل يوم. */
    public static String dayKey() {
        return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                .format(new java.util.Date());
    }

    public static boolean isFired(Context context, int prayer) {
        try {
            return new Prefs(context).isPrayerFired(dayKey(), prayer);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * حجز ذرّي للصلاة: true لأول واحد بس. بيفشل مفتوح: لو الحجز رمى استثناء بنرجّع true
     * عشان الأذان يتشغّل — السكوت أسوأ من التكرار.
     */
    public static boolean claimFired(Context context, int prayer) {
        try {
            return new Prefs(context).claimPrayerFire(dayKey(), prayer);
        } catch (Throwable t) {
            try {
                AlarmLog.note(context, "الحجز فشل (" + t.getClass().getSimpleName()
                        + ") — بنكمل ونشغّل الأذان");
            } catch (Throwable ignored) {
            }
            return true;
        }
    }

    /** مفتاح حجز الإقامة/الشروق/السحور (الأذان ليه مساره الخاص في fired_<اليوم>_<الصلاة>). */
    public static String claimKey(String kind, int prayer) {
        String day = dayKey();
        if (Notifications.KIND_ADHAN.equals(kind)) return "fired_" + day + "_" + prayer;
        if (Notifications.KIND_IQAMA.equals(kind)) return "iqama_" + day + "_" + prayer;
        if (Notifications.KIND_SUNRISE.equals(kind)) return "sunrise_" + day;
        if (Notifications.KIND_SUHOOR.equals(kind)) return "suhoor_" + day;
        return null;
    }

    /** حجز حر بيفشل مفتوح: أي استثناء معناه «كمّل وطلّع التنبيه». */
    public static boolean claimAlertSafe(Context context, String key) {
        try {
            return new Prefs(context).claimAlert(key);
        } catch (Throwable t) {
            try {
                AlarmLog.note(context, "حجز " + key + " فشل (" + t.getClass().getSimpleName()
                        + ") — بنكمل");
            } catch (Throwable ignored) {
            }
            return true;
        }
    }

    /** فك حجز حر. */
    public static void unclaimAlert(Context context, String key) {
        try {
            new Prefs(context).clearAlert(key);
            AlarmLog.note(context, "فكّينا حجز " + key + " (التنبيه فشل)");
        } catch (Throwable ignored) {
        }
    }

    /**
     * فك حجز من غير سطر «فشل» في السجل: بيستخدمه مسار الضرب العادي (FIRED) اللي بيفك
     * حجز محاولة ماتت قبل ما ياخد حجزه هو في نفس الثريد. ده مش فشل، فالسجل مايتلوّثش
     * بسطر «فشل» قبل كل أذان عادي — المالك بيقرا السجل كدليل.
     */
    public static void unclaimAlertQuiet(Context context, String key) {
        try {
            new Prefs(context).clearAlert(key);
        } catch (Throwable ignored) {
        }
    }

    /** يفك الحجز لما التشغيل يفشل، عشان المحاولة اللي بعدها تشتغل. */
    public static void unclaimFired(Context context, int prayer) {
        try {
            new Prefs(context).clearPrayerFired(dayKey(), prayer);
            AlarmLog.note(context, "فكّينا حجز أذان " + PrayerTimes.NAMES[prayer] + " (التشغيل فشل)");
        } catch (Throwable ignored) {
        }
    }

    public static void markFired(Context context, int prayer) {
        try {
            new Prefs(context).markPrayerFired(dayKey(), prayer);
        } catch (Throwable ignored) {
        }
}
}
