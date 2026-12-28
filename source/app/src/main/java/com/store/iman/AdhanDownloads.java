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

    /** عدد المحاولات قبل ما نعلن الفشل، والمهلة بينهم (backoff). */
    private static final int ATTEMPTS = 3;
    private static final long[] BACKOFF_MS = {5_000L, 15_000L};

    private void download(Context ctx, AdhanCatalog.Adhan a) {
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            try {
                fetchOnce(ctx, a);
                errors.remove(a.id);
                progress.put(a.id, 100);
                return;
            } catch (Throwable t) {
                // محاولة فاشلة: بنمسح الناقص ونستنى شوية ونجرب تاني.
                deletePart(ctx, a);
                if (attempt == ATTEMPTS - 1) {
                    progress.put(a.id, -1);
                    errors.put(a.id, "صوت المؤذن ده مش بينزل — " + reason(t));
                    AlarmLog.note(ctx, "تنزيل صوت " + a.muezzin + " فشل بعد "
                            + ATTEMPTS + " محاولات: " + reason(t));
                    return;
                }
                AlarmLog.note(ctx, "تنزيل صوت " + a.muezzin + ": المحاولة " + (attempt + 1)
                        + " فشلت (" + reason(t) + ") — بنعيد بعد " + (BACKOFF_MS[attempt] / 1000) + " ثانية");
                progress.put(a.id, 0);
                try {
                    Thread.sleep(BACKOFF_MS[attempt]);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static void deletePart(Context ctx, AdhanCatalog.Adhan a) {
        try {
            File part = new File(new File(ctx.getFilesDir(), "adhan"), a.adhanFile + ".part");
            if (part.exists()) part.delete();
        } catch (Throwable ignored) {
        }
    }

    /** محاولة تنزيل واحدة. بترمي استثناء لو الملف مش سليم أو الحجم مش مطابق. */
    private void fetchOnce(Context ctx, AdhanCatalog.Adhan a) throws Exception {
        String id = a.id;
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            progress.put(id, 0);
            File dir = new File(ctx.getFilesDir(), "adhan");
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("مش قادر أعمل مجلد");
            File tmp = new File(dir, a.adhanFile + ".part");
            if (tmp.exists()) tmp.delete();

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

            // تحقق قبل ما الملف يتحسب «جاهز»: الحجم لازم يطابق اللي السيرفر قاله،
            // ويكون أكبر من حد أدنى، ويبدأ بهيدر mp3 حقيقي. غير كده الملف بيتحذف
            // والتنزيل يعيد من الأول — عشان ما يتشغّلش ملف مقطوع وقت الأذان.
            long got = tmp.length();
            if (total > 0 && done != total) throw new Exception("نزل " + done + " من " + total);
            if (got < MIN_BYTES) throw new Exception("الملف صغير: " + got + " بايت");
            if (!looksLikeMp3(tmp)) throw new Exception("الملف مش mp3 سليم");

            File target = new File(dir, a.adhanFile + ".mp3");
            if (target.exists()) target.delete();
            if (!tmp.renameTo(target)) throw new Exception("مش قادر أحفظ الملف");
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

    /** أصغر ملف أذان معقول (ثانية واحدة تقريبًا) — أي حاجة أقل = تنزيل مقطوع. */
    static final long MIN_BYTES = 200L * 1024L;

    /** هيدر mp3/id3 حقيقي؟ (MPEG frame sync أو ID3v2) */
    static boolean looksLikeMp3(File f) {
        java.io.FileInputStream in = null;
        try {
            if (f == null || !f.exists() || f.length() < 1024) return false;
            in = new java.io.FileInputStream(f);
            byte[] h = new byte[10];
            int r = in.read(h);
            if (r < 4) return false;
            if (h[0] == 'I' && h[1] == 'D' && h[2] == '3') return true;          // ID3v2
            return (h[0] & 0xFF) == 0xFF && (h[1] & 0xE0) == 0xE0;              // MPEG sync
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (in != null) in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** سبب الفشل بلغة المالك، مش اسم كلاس جافا. */
    private static String reason(Throwable t) {
        if (t == null) return "سبب غير معروف";
        String m = t.getMessage();
        if (t instanceof java.net.UnknownHostException || t instanceof java.net.ConnectException) {
            return "مفيش إنترنت";
        }
        if (t instanceof java.net.SocketTimeoutException) return "الاتصال بطيء وقطع";
        if (m != null && m.length() > 0) return m;
        return t.getClass().getSimpleName();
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
