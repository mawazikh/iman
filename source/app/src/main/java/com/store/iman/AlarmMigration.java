package com.store.iman;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * تنظيف منبهات النسخ القديمة مرة واحدة بعد التحديث.
 *
 * النسخ اللي قبل إعادة البناء كانت بتسجل بأكواد أرقام بس (بدون هوية حدث)،
 * فلو سيبتها على الجهاز هتفضل تصحّي التطبيق بنوايا قديمة. بنلغيها كلها مرة واحدة،
 * وبعدها الجدولة بقت كلها من السجل بهوية الحدث.
 */
final class AlarmMigration {

    private static final String STORE = "alarm_ledger";
    private static final String KEY_DONE = "legacy_cleared";
    /** مرة واحدة بعد v122: نلغي منبهات الريسيفرات القديمة ونعيد بناء الجدولة على الريسيفر الموحّد. */
    private static final String KEY_UNIFIED = "unified_receiver_122";
    private static final int LEGACY_CODE_MIDNIGHT = 906;
    private static final int LEGACY_CODE_DAILY = 907;

    private AlarmMigration() {
    }

    static void clearLegacyOnce(Context context) {
        try {
            Context c = context.getApplicationContext();
            SharedPreferences sp = c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            if (sp.getBoolean(KEY_DONE, false)) return;
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            int cancelled = 0;
            // الأكواد القديمة: dayOffset*100 + prayer*2 + kind، لمدة ٧ أيام زي ما كانت
            for (int dayOffset = 0; dayOffset < 7; dayOffset++) {
                for (int prayer = 0; prayer < 6; prayer++) {
                    cancelled += cancelLegacy(am, c, dayOffset * 100 + prayer * 2,
                            "com.store.iman.AdhanReceiver", PrayerScheduler.ACTION_ADHAN, null);
                    cancelled += cancelLegacy(am, c, dayOffset * 100 + prayer * 2 + 1,
                            "com.store.iman.IqamaReceiver", PrayerScheduler.ACTION_IQAMA, null);
                }
                cancelled += cancelLegacy(am, c, 900 + dayOffset, "com.store.iman.IqamaReceiver", PrayerScheduler.ACTION_SUHOOR, null);
                cancelled += cancelLegacy(am, c, 902 + dayOffset, "com.store.iman.SunriseReceiver", PrayerScheduler.ACTION_SUNRISE, null);
                cancelled += cancelLegacy(am, c, 904 + dayOffset, "com.store.iman.FastingReceiver", PrayerScheduler.ACTION_FASTING, null);
            }
            cancelled += cancel(am, c, LEGACY_CODE_MIDNIGHT, BootReceiver.class, PrayerScheduler.ACTION_MIDNIGHT);
            cancelled += cancel(am, c, LEGACY_CODE_DAILY, DailyVerseReceiver.class, DailyAlarm.ACTION_DAILY);
            sp.edit().putBoolean(KEY_DONE, true).apply();
            AlarmLog.note(c, "تنظيف منبهات النسخ القديمة: اتلغى " + cancelled);
        } catch (Throwable t) {
            AlarmLog.note(context, "تنظيف المنبهات القديمة فشل: " + t.getClass().getSimpleName());
        }
    }

    /**
     * ترحيل v122: الريسيفرات القديمة اتشالت من الكود، فالمنبهات اللي عليها كانت هتفضل
     * تصحّي التطبيق على لا شيء. بنلغيها بالاسم (الـPendingIntent بيتمطابق بالاسم مش بالكلاس)
     * وبعدها بنعيد بناء الجدولة كلها على AlertReceiver.
     */
    static boolean migrateToUnifiedReceiverOnce(Context context) {
        try {
            Context c = context.getApplicationContext();
            SharedPreferences sp = c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            if (sp.getBoolean(KEY_UNIFIED, false)) return false;
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return false;
            int cancelled = 0;
            // مش من الليدجر بس: أي منبه قديم على الريسيفرات دي بيتلغي بالاسم، لكل نوع
            // وكل صلاة ونهارده وبكرة. (الليدجر ممكن يكون ناقص أو اتمسح، والمنبه يفضل
            // على الجهاز بيصحّي على كلاس مش موجود.)
            java.util.TimeZone tz = java.util.TimeZone.getDefault();
            long now = System.currentTimeMillis();
            // أفق الجدولة نفسه (AlarmPlanner.HORIZON_DAYS + النهارده) مش يومين بس.
            int[] days = new int[com.store.iman.sched.AlarmPlanner.HORIZON_DAYS + 1];
            for (int d = 0; d < days.length; d++) {
                days[d] = com.store.iman.sched.AlarmKey.dayOf(now + d * 86400000L, tz);
            }
            com.store.iman.sched.AlarmKind[] kinds = {
                    com.store.iman.sched.AlarmKind.ADHAN,
                    com.store.iman.sched.AlarmKind.IQAMA,
                    com.store.iman.sched.AlarmKind.SUNRISE,
                    com.store.iman.sched.AlarmKind.SUHOOR,
                    com.store.iman.sched.AlarmKind.FASTING};
            for (com.store.iman.sched.AlarmKind k : kinds) {
                String action = AndroidAlarmGateway.actionFor(k);
                for (int prayer = 0; prayer < PrayerTimes.NAMES.length; prayer++) {
                    int code = k.ordinal() * 100 + (prayer + 1);
                    for (int day : days) {
                        // نفس الـdata URI اللي الـPendingIntent القديم اتعمل بيه.
                        String data = "iman-alarm://" + k.code() + "/" + prayer + "/" + day;
                        for (String cls : LEGACY_RECEIVERS) {
                            cancelled += cancelLegacy(am, c, code, cls, action, data);
                        }
                    }
                }
            }
            sp.edit().putBoolean(KEY_UNIFIED, true).apply();
            AlarmLog.note(c, "ترحيل v122: اتلغى " + cancelled
                    + " منبه من الريسيفرات القديمة — إعادة البناء بتحصل في نفس الدورة");
            // مفيش rebuild متداخل هنا: Alarms.rebuild اللي نادانا هو اللي بيكمّل البناء،
            // فمايبقاش rebuild -> migration -> rebuild في أول ترحيل.
            return true;
        } catch (Throwable t) {
            AlarmLog.note(context, "ترحيل v122 فشل: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** أسماء كلاسات الريسيفرات القديمة — بالاسم عشان الكلاسات نفسها اتشالت. */
    private static final String[] LEGACY_RECEIVERS = {
            "com.store.iman.AdhanReceiver",
            "com.store.iman.IqamaReceiver",
            "com.store.iman.SunriseReceiver",
            "com.store.iman.FastingReceiver",
    };

    private static int cancel(AlarmManager am, Context c, int code, Class<?> receiver, String action) {
        try {
            Intent intent = new Intent(c, receiver).setAction(action);
            int flags = PendingIntent.FLAG_NO_CREATE;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(c, code, intent, flags);
            if (pi == null) return 0;
            am.cancel(pi);
            pi.cancel();
            return 1;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int cancelLegacy(AlarmManager am, Context c, int code, String className,
                                    String action, String data) {
        try {
            Intent intent = new Intent().setClassName(c.getPackageName(), className).setAction(action);
            if (data != null) intent.setData(android.net.Uri.parse(data));
            int flags = PendingIntent.FLAG_NO_CREATE;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(c, code, intent, flags);
            if (pi == null) return 0;
            am.cancel(pi);
            pi.cancel();
            return 1;
        } catch (Throwable t) {
            return 0;
        }
    }
}
