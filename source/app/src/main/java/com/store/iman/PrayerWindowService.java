package com.store.iman;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/**
 * خدمة أمامية حوالين وقت الصلاة: بتبدأ قبل الوقت بـ١٠ دقايق وتقف بعده بـ٥ دقايق.
 *
 * <p>السبب: النظام (خصوصًا Honor/Huawei) بيقتل التطبيق في الخلفية، فساعات بيبلع
 * منبهات كانت متسلّحة صح. الخدمة بتخلّي التطبيق «صاحي» في النافذة الحرجة بس —
 * مش طول اليوم، عشان مفيش إشعار دايم.
 *
 * <p>الخدمة مالهاش أي سلوك تنبيه: الأذان/الإقامة بيفضلوا منبهات النظام زي ما هم.
 * دي بس شبكة أمان للعملية نفسها. ولو النظام رفض الخدمة، كل حاجة بتكمل عادي.
 */
public class PrayerWindowService extends Service {

    public static final String ACTION_START = "com.store.iman.WINDOW_START";
    public static final String ACTION_STOP = "com.store.iman.WINDOW_STOP";
    private static final String CHANNEL = "prayer_window";
    private static final int NOTIFICATION_ID = 4712;
    /** أقصى مدة تفضل فيها الخدمة شغالة لو منبه النهاية ضاع (ساعة). */
    private static final long DEFAULT_MAX_MS = 60L * 60L * 1000L;

    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable stopRunnable = new Runnable() {
        @Override
        public void run() {
            AlarmLog.note(PrayerWindowService.this, "نافذة الصلاة: قفلت بالمؤقّت الاحتياطي");
            stopSelf();
        }
    };

    public static void start(Context c, String label, long stopAt) {
        try {
            Intent i = new Intent(c, PrayerWindowService.class)
                    .setAction(ACTION_START)
                    .putExtra("label", label == null ? "" : label)
                    .putExtra("stopAt", stopAt);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            AlarmLog.note(c, "نافذة الصلاة: النظام رفض تشغيل الخدمة (" + t.getClass().getSimpleName()
                    + ") — المنبهات شغالة زي ما هي");
        }
    }

    public static void stop(Context c) {
        try {
            c.startService(new Intent(c, PrayerWindowService.class).setAction(ACTION_STOP));
        } catch (Throwable ignored) {
            // الخدمة مش شغالة أصلًا: مفيش حاجة نعملها.
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        String label = intent == null ? "" : intent.getStringExtra("label");
        try {
            startForeground(NOTIFICATION_ID, notification(label));
        } catch (Throwable t) {
            // مفيش صلاحية إشعارات: بنقفل بهدوء بدل ما نقع.
            stopSelf();
            return START_NOT_STICKY;
        }
        // شبكة أمان: لو منبه نهاية النافذة ضاع، الخدمة تقفل لوحدها بعد المدة.
        long stopAt = intent == null ? 0L : intent.getLongExtra("stopAt", 0L);
        long after = stopAt > 0L ? Math.max(60_000L, stopAt - System.currentTimeMillis() + 120_000L)
                                 : DEFAULT_MAX_MS;
        handler.removeCallbacks(stopRunnable);
        handler.postDelayed(stopRunnable, Math.min(after, DEFAULT_MAX_MS));

        // الفايدة الحقيقية: التطبيق صاحي في النافذة، فبنراجع التسليح في اللحظة دي كمان.
        try {
            PrayerScheduler.rescheduleAll(this, com.store.iman.sched.AlarmSync.Reason.KEEPER);
            AlarmLog.note(this, "نافذة الصلاة بدأت (" + label + ") — التطبيق صاحي"
                    + " · " + Notifications.scheduleRiskReason(this));
        } catch (Throwable t) {
            AlarmLog.note(this, "نافذة الصلاة: مراجعة التسليح فشلت (" + t.getClass().getSimpleName() + ")");
        }
        return START_STICKY;
    }

    /** نفس الإشعار اللي الخدمة بتبنيه — مكشوف عشان التيست يرسمه ويتشاف. */
    public static Notification buildNotification(Context context, String label) {
        NotificationManager nm = (NotificationManager) context.getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "نافذة الصلاة",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.enableVibration(false);
            ch.setSound(null, null);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(context, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(context, 0, open, flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        b.setContentTitle(label == null || label.length() == 0 ? "وقت الصلاة" : label)
                .setContentText("التطبيق صاحي لحد ما الأذان والإقامة يعدّوا")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(Notification.PRIORITY_LOW)
                .setContentIntent(pi);
        return b.build();
    }

    private Notification notification(String label) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "نافذة الصلاة",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.enableVibration(false);
            ch.setSound(null, null);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setContentTitle(label == null || label.length() == 0 ? "وقت الصلاة" : label)
                .setContentText("التطبيق صاحي لحد ما الأذان والإقامة يعدّوا")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(Notification.PRIORITY_LOW)
                .setContentIntent(pi);
        return b.build();
    }

    @Override
    public void onDestroy() {
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
