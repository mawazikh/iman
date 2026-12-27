package com.store.iman;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/**
 * تنبيه قبل رمضان وعيد الفطر وعيد الأضحى بيومين، عشان المستخدم يتأكد من إعلان دار الإفتاء
 * ويعدّل فرق التقويم الهجري من الإعدادات لو الشهر بدأ في يوم تاني.
 */
public class HijriAlert {

    private static final String CHANNEL = "hijri_alert";
    private static final int ID = 1104;   // كان 1004 = نفس رقم إشعار الشروق
    private static final long DAY = 86400000L;

    /** بيتنادى عند فتح التطبيق وبعد إعادة التشغيل وعبر تنبيه التحديث اليومي. */
    public static void check(Context context) {
        try {
            Context c = context.getApplicationContext();
            Prefs prefs = new Prefs(c);
            HijriDate.init(c);

            long now = System.currentTimeMillis();
            int hy = HijriDate.parts(now)[0];

            long ramadan = pick(now, HijriDate.hijriToMillis(hy, 9, 1), HijriDate.hijriToMillis(hy + 1, 9, 1));
            long fitr = pick(now, HijriDate.hijriToMillis(hy, 10, 1), HijriDate.hijriToMillis(hy + 1, 10, 1));
            long adha = pick(now, HijriDate.hijriToMillis(hy, 12, 10), HijriDate.hijriToMillis(hy + 1, 12, 10));

            maybeNotify(c, prefs, now, "ramadan", ramadan, "رمضان");
            maybeNotify(c, prefs, now, "fitr", fitr, "عيد الفطر");
            maybeNotify(c, prefs, now, "adha", adha, "عيد الأضحى");
        } catch (Throwable ignored) {
            // التنبيه مش حرج، منكسرش التطبيق لو حصلت مشكلة
        }
    }

    private static long pick(long now, long thisYear, long nextYear) {
        return thisYear >= startOfDay(now) ? thisYear : nextYear;
    }

    private static void maybeNotify(Context c, Prefs prefs, long now, String key, long at, String label) {
        long days = Math.round((at - startOfDay(now)) / (double) DAY);
        if (days != 2) return;

        int hYear = HijriDate.parts(at)[0];
        String flag = key + "_" + hYear;
        if (prefs.isHijriAlertDone(flag)) return;

        String title = "باقي يومين على " + label;
        String body = "اتأكد من إعلان دار الإفتاء. لو الشهر بدأ في يوم غير المحسوب، "
                + "عدّل الفرق من الإعدادات.";

        ensureChannel(c);
        Notification.Builder b = builder(c);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body + " (حسب الحساب: " + HijriDate.gregorianShort(at) + ")"))
                .setAutoCancel(true)
                .setContentIntent(settingsIntent(c));
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.notify(ID, b.build());
        prefs.markHijriAlertDone(flag);
    }

    private static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "تنبيه التقويم الهجري",
                NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("تنبيه قبل رمضان والعيدين للتأكد من إعلان دار الإفتاء");
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
    }

    private static Notification.Builder builder(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Notification.Builder(c, CHANNEL);
        }
        Notification.Builder b = new Notification.Builder(c);
        b.setPriority(Notification.PRIORITY_DEFAULT);
        return b;
    }

    private static PendingIntent settingsIntent(Context c) {
        Intent intent = new Intent(c, SettingsActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(c, 11, intent, flags);
    }

    private static long startOfDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
