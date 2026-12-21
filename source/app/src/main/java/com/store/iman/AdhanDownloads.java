package com.store.iman;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** تنزيل أصوات الأذان عند الطلب، في خدمة أمامية عشان ما يتقطعش لو الشاشة قفلت. */
public class AdhanDownloads extends Service {

    public static final String ACTION_START = "com.store.iman.ADHAN_DOWNLOAD";

    private static final String EXTRA_ID = "id";
    private static final int NOTIF_ID = 2201;

    /** تقدّم التنزيل لكل صوت: 0..100، و-1 لو فشل. */
    public static final Map<String, Integer> progress = new HashMap<String, Integer>();
    public static final Map<String, String> errors = new HashMap<String, String>();

    public static void start(Context c, String id) {
        Intent i = new Intent(c, AdhanDownloads.class).setAction(ACTION_START).putExtra(EXTRA_ID, id);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            errors.put(id, "مش قادر أبدأ التنزيل");
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String id = intent == null ? null : intent.getStringExtra(EXTRA_ID);
        if (id == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        final AdhanCatalog.Adhan a = AdhanCatalog.find(this, id);
        if (a == null || a.adhanUrl == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Notifications.ensureChannels(this, AdhanCatalog.DEFAULT_ID);
        startForeground(NOTIF_ID, notification("بينزّل صوت " + a.muezzin, 0));

        final Context ctx = this;
        new Thread(new Runnable() {
            @Override
            public void run() {
                download(ctx, a);
                stopForeground(true);
                stopSelf();
            }
        }).start();
        return START_NOT_STICKY;
    }

    private void download(Context ctx, AdhanCatalog.Adhan a) {
        String id = a.id;
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            progress.put(id, 0);
            File dir = new File(ctx.getFilesDir(), "adhan");
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("مش قادر أعمل مجلد");
            File tmp = new File(dir, a.adhanFile + ".part");

            URL url = new URL(a.adhanUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "ommati");
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("السيرفر رجّع " + code);
            int total = conn.getContentLength();
            in = conn.getInputStream();
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            long done = 0;
            int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
                done += r;
                int pct = total > 0 ? (int) (done * 100 / total) : 0;
                progress.put(id, pct);
                notifyProgress(a, pct);
            }
            out.flush();
            out.close();
            out = null;
            in.close();
            in = null;

            File target = new File(dir, a.adhanFile + ".mp3");
            if (target.exists()) target.delete();
            if (!tmp.renameTo(target)) throw new Exception("مش قادر أحفظ الملف");

            progress.put(id, 100);
        } catch (Throwable t) {
            progress.put(id, -1);
            errors.put(id, "التنزيل فشل، اتأكد من الإنترنت وحاول تاني");
        } finally {
            try {
                if (out != null) out.close();
            } catch (Throwable ignored) {
            }
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
            if (conn != null) conn.disconnect();
        }
    }

    private void notifyProgress(AdhanCatalog.Adhan a, int pct) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, notification("بينزّل صوت " + a.muezzin, pct));
    }

    private Notification notification(String title, int pct) {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, AdhanActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, Notifications.CHANNEL_PLAYBACK)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentIntent(open)
                .setOngoing(true)
                .setProgress(100, pct, pct == 0);
        return b.build();
    }
}
