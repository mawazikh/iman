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

import java.io.File;
import java.io.IOException;

/**
 * تنزيل التحديث في الخلفية، مستقل تمامًا عن الشاشة.
 *
 * قبل كده التنزيل كان thread جوه الـActivity: أول ما المستخدم يقفل الديالوج أو يخرج
 * من التطبيق الـprocess يتقتل والتنزيل يقف. دلوقتي السيرفس هو اللي بينزّل (foreground
 * + إشعار تقدّم)، فالقفل أو الخروج مش بيوقف حاجة.
 *
 * الملفات الناقصة بتفضل على الديسك باسم {@code .tmp} وبنكمّل منها بـRange،
 * فإعادة المحاولة مش بتبدأ من الصفر.
 */
public class UpdateService extends Service {

    static final String ACTION_START = "com.store.iman.action.UPDATE_START";
    static final String EXTRA_INFO = "update_info";

    private static final int NOTIF_PROGRESS = 7101;
    private static final int NOTIF_READY = 7102;

    private static final int MAX_ATTEMPTS = 3;

    private Thread worker;

    /** بيبدأ التنزيل. الـinfo هو JSON جاهز من {@link Updater#infoToJson(Updater.Info)}. */
    public static void start(Context c, String infoJson) {
        if (c == null || infoJson == null || infoJson.isEmpty()) return;
        Intent i = new Intent(c, UpdateService.class);
        i.setAction(ACTION_START);
        i.putExtra(EXTRA_INFO, infoJson);
        try {
            c.startForegroundService(i);
        } catch (Throwable t) {
            try {
                c.startService(i);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String json = intent == null ? null : intent.getStringExtra(EXTRA_INFO);
        if (json == null || json.isEmpty()) {
            // رجوع من غير شغل (START_STICKY بعد ما الـprocess اتقتل): بنقرا آخر بيانات محفوظة.
            json = Updater.savedInfoJson(this);
        }
        if (json == null || json.isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Notifications.ensureUpdateChannels(this);
        startForeground(NOTIF_PROGRESS, progressNotification(0, "بنبدأ التنزيل…"));
        Updater.saveInfoJson(this, json);
        if (worker == null || !worker.isAlive()) {
            final String payload = json;
            worker = new Thread(new Runnable() {
                @Override
                public void run() {
                    work(payload);
                }
            }, "update-worker");
            worker.start();
        }
        // الـprocess لو اتقتل، أندرويد يرجّع السيرفس ويقرا آخر معلومات محفوظة ويكمّل.
        return START_STICKY;
    }

    private void work(String json) {
        Updater.Info info = Updater.infoFromJson(json);
        if (info == null) {
            fail("بيانات التحديث مش مقروءة");
            return;
        }

        File apk = null;
        boolean tryPatch = info.hasPatch(this) && !Updater.patchKnownBad(this, info.versionCode);
        if (tryPatch) {
            apk = runPatch(info);
            if (apk == null) {
                // نفس السلوك القديم: الباتش ما نفعش → النسخة الكاملة. مفيش طريق مسدود.
                UpdateState.set(UpdateState.DOWNLOADING, 0,
                        "التحديث الصغير مش نافع، بننزّل النسخة الكاملة…");
                notifyProgress(0, "بننزّل النسخة الكاملة…");
            }
        }
        if (apk == null) apk = runFull(info);
        if (apk == null) {
            fail("التنزيل فشل. جرّب تاني.");
            return;
        }

        Updater.saveInfoJson(this, "");
        UpdateState.set(UpdateState.READY, 100, "التحديث جاهز — دوس للتسطيب");
        notifyReady(apk, info);
        stopForeground(true);
        stopSelf();
    }

    // ---------------- المسار الفرقي ----------------

    private File runPatch(Updater.Info info) {
        File dir = PatchUpdate.workDir(this);
        if (dir != null && !dir.exists()) dir.mkdirs();
        // الباتش المطابق للنسخة المثبتة (ممكن يكون واحد من عدة باتشات في version.json).
        org.json.JSONObject patchInfo = info.patchFor(this);
        if (patchInfo == null) return null;
        File patch = new File(dir, "patch-" + info.versionCode + ".gz");
        String url = patchInfo.optString("url", "");
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                PatchUpdate.downloadResumable(url, patch, new PatchUpdate.Progress() {
                    @Override
                    public void onProgress(int pc) {
                        UpdateState.set(UpdateState.DOWNLOADING, pc,
                                "بنزّل التحديث الصغير… " + pc + "%");
                        notifyProgress(pc, "بنزّل التحديث الصغير… " + pc + "%");
                    }
                });

                int size = patchInfo.optInt("size", 0);
                if (size > 0 && patch.length() != size) {
                    throw new IOException("حجم الباتش مش مطابق");
                }
                String sha = patchInfo.optString("sha256", "");
                if (sha.length() > 0 && !Updater.sha256(patch).equalsIgnoreCase(sha)) {
                    patch.delete();   // البصمة غلط: الملف تالف، مفيش فايدة من استكماله
                    throw new IOException("بصمة الباتش مش مطابقة");
                }

                UpdateState.set(UpdateState.APPLYING, 100, "بنطبّق التحديث…");
                notifyProgress(100, "بنطبّق التحديث…");
                String[] err = new String[1];
                String expected = patchInfo.optString("result_sha256", info.sha256);
                File out = PatchUpdate.apply(this, PatchUpdate.installedApk(this), patch,
                        expected, dir, err);
                patch.delete();
                if (out != null) return out;
            } catch (Throwable t) {
                if (attempt == MAX_ATTEMPTS) break;
                pause(attempt);
            }
        }
        patch.delete();
        return null;
    }

    // ---------------- النسخة الكاملة ----------------

    private File runFull(Updater.Info info) {
        if (info.parts == null || info.parts.length() == 0) return null;
        File dir = ApkProvider.downloadDir(this);
        if (dir != null && !dir.exists()) dir.mkdirs();
        final int count = info.parts.length();

        for (int i = 0; i < count; i++) {
            final int index = i;
            org.json.JSONObject part = info.parts.optJSONObject(i);
            if (part == null) return null;
            String url = part.optString("url", "");
            final long declaredSize = part.optLong("bytes", 0);
            final String declaredSha = part.optString("sha256", "");
            File target = new File(dir, "iman-" + info.versionCode + "-part" + (i + 1) + ".bin");

            boolean done = false;
            for (int attempt = 1; attempt <= MAX_ATTEMPTS && !done; attempt++) {
                try {
                    PatchUpdate.downloadResumable(url, target, new PatchUpdate.Progress() {
                        @Override
                        public void onProgress(int pc) {
                            int overall = (int) ((index + pc / 100.0) * 100 / count);
                            UpdateState.set(UpdateState.DOWNLOADING, overall,
                                    "بنزّل التحديث… " + overall + "%");
                            notifyProgress(overall, "بنزّل التحديث… " + overall + "%");
                        }
                    });
                    if (declaredSize > 0 && target.length() != declaredSize) {
                        throw new IOException("حجم الجزء مش مطابق");
                    }
                    if (declaredSha.length() > 0
                            && !Updater.sha256(target).equalsIgnoreCase(declaredSha)) {
                        target.delete();
                        throw new IOException("بصمة الجزء مش مطابقة");
                    }
                    done = true;
                } catch (Throwable t) {
                    if (attempt == MAX_ATTEMPTS) return null;
                    pause(attempt);
                }
            }
        }

        UpdateState.set(UpdateState.APPLYING, 100, "بنجهّز التنصيب…");
        notifyProgress(100, "بنجهّز التنصيب…");
        String[] err = new String[1];
        // نفس دالة التجميع والتحقق القديمة — الحجم والبصمة النهائية زي ما هما.
        return Updater.joinPartsByCount(this, info, count, err);
    }

    // ---------------- مساعدات ----------------

    private void pause(int attempt) {
        try {
            Thread.sleep(2000L * attempt);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void fail(String message) {
        UpdateState.set(UpdateState.FAILED, 0, message);
        Updater.saveInfoJson(this, "");
        try {
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_PROGRESS, failedNotification(message));
        } catch (Throwable ignored) {
        }
        stopForeground(true);
        stopSelf();
    }

    private Notification progressNotification(int percent, String text) {
        Notification.Builder b = builder(Notifications.CHANNEL_UPDATE_PROGRESS);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("تنزيل تحديث إيمان")
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, Math.max(0, Math.min(100, percent)), percent <= 0);
        return b.build();
    }

    private void notifyProgress(int percent, String text) {
        try {
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_PROGRESS, progressNotification(percent, text));
        } catch (Throwable ignored) {
        }
    }

    private Notification failedNotification(String text) {
        Notification.Builder b = builder(Notifications.CHANNEL_UPDATE_READY);
        b.setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("تنزيل التحديث وقف")
                .setContentText(text)
                .setAutoCancel(true);
        return b.build();
    }

    private void notifyReady(File apk, Updater.Info info) {
        Intent install = Updater.installIntent(this, apk);
        PendingIntent pi = install == null ? null : PendingIntent.getActivity(this, 7102, install,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = builder(Notifications.CHANNEL_UPDATE_READY);
        b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("التحديث جاهز")
                .setContentText(info.versionName.isEmpty()
                        ? "دوس للتسطيب" : "نسخة " + info.versionName + " — دوس للتسطيب")
                .setAutoCancel(true)
                .setContentIntent(pi);
        if (pi != null) b.setFullScreenIntent(pi, false);
        try {
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_READY, b.build());
        } catch (Throwable ignored) {
        }
        // لو التطبيق قدام المستخدم دلوقتي: نفتح شاشة التثبيت على طول بدل ما يدوس على الإشعار.
        Updater.installIfVisible(this, apk);
    }

    private Notification.Builder builder(String channel) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Notification.Builder(this, channel);
        }
        return new Notification.Builder(this);
    }
}
