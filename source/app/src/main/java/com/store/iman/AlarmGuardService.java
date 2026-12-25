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
 * خدمة حراسة دائمة (أولوية منخفضة، من غير صوت): وجودها في الخلفية بيمنع النظام
 * — خصوصًا على هواتف Honor/Huawei — من تحميل التطبيق من الذاكرة وقت النوم،
 * وده اللي كان بيخلي الفجر ما يضربش.
 *
 * مش بتعمل أي شغل تقيل: إشعار دايم وسلام. فيها مفتاح في الإعدادات (شغّالة افتراضيًا).
 */
public class AlarmGuardService extends Service {

    static final String CHANNEL = "alarm_guard";
    static final int NOTIF_ID = 2301;

    /** بتشتغل بس لو المفتاح مفتوح. */
    public static void startIfEnabled(Context c) {
        try {
            if (c == null) return;
            if (!new Prefs(c).isGuardEnabled()) return;
            start(c);
        } catch (Throwable ignored) {
        }
    }

    public static void start(Context c) {
        if (c == null) return;
        try {
            Intent i = new Intent(c, AlarmGuardService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    public static void stop(Context c) {
        if (c == null) return;
        try {
            c.stopService(new Intent(c, AlarmGuardService.class));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            createChannel();
            startForeground(NOTIF_ID, build());
        } catch (Throwable ignored) {
        }
        // لو المستخدم قفل المفتاح والخدمة لسه شغالة، تقف.
        if (!new Prefs(this).isGuardEnabled()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    /** التطبيق اتشال من قايمة الحديثة: الخدمة ترجع تاني (ده بالظبط اللي بيحمي المنبه). */
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        try {
            if (new Prefs(this).isGuardEnabled()) {
                Intent again = new Intent(this, AlarmGuardService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(again);
                else startService(again);
            }
        } catch (Throwable ignored) {
        }
        super.onTaskRemoved(rootIntent);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "حراسة الأذان",
                NotificationManager.IMPORTANCE_MIN);
        ch.setDescription("إشعار دائم صامت بيخلّي التطبيق ما يتقفلش في الخلفية");
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    private Notification build() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), flags);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("إيمان شغّال في الخلفية")
                .setContentText("عشان الأذان يضرب في وقته حتى والتطبيق مقفول")
                .setContentIntent(open)
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_MIN)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build();
    }
}
