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

/** تحميل التلاوات أوفلاين: سورة محددة أو القارئ كله، في خدمة أمامية. */
public class QuranDownloads extends Service {

    public static final String ACTION_START = "com.store.iman.QURAN_DL";

    private static final String EXTRA_RECITER = "reciter";
    private static final String EXTRA_SURAH = "surah";
    private static final int NOTIF_ID = 2301;

    /** مفتاح: reciter/surah (أو reciter/all) → 0..100، -1 فشل. */
    public static final Map<String, Integer> progress = new HashMap<String, Integer>();

    public static String key(String reciterId, int surah) {
        return reciterId + "/" + (surah <= 0 ? "all" : String.valueOf(surah));
    }

    public static File dirFor(Context c, String reciterId) {
        return new File(new File(c.getFilesDir(), "quran"), reciterId);
    }

    public static File fileFor(Context c, String reciterId, int surah, int ayah, boolean single) {
        File d = dirFor(c, reciterId);
        return single ? new File(d, surah + ".mp3") : new File(d, surah + "-" + ayah + ".mp3");
    }

    /** المسار المحلي للآية لو موجود. */
    public static String localPath(Context c, QuranData.Reciter r, int surah, int ayah) {
        if (r == null) return null;
        boolean single = QuranData.get().isSingleFile(r, surah);
        File f = fileFor(c, r.id, surah, ayah, single);
        return f.exists() && f.length() > 0 ? f.getAbsolutePath() : null;
    }

    public static long sizeOnDisk(Context c, String reciterId, int surah) {
        File d = dirFor(c, reciterId);
        if (!d.exists()) return 0;
        long total = 0;
        File[] files = d.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            if (surah > 0 && !f.getName().startsWith(surah + "-") && !f.getName().equals(surah + ".mp3")) continue;
            total += f.length();
        }
        return total;
    }

    public static boolean isDownloaded(Context c, QuranData.Reciter r, int surah) {
        if (r == null) return false;
        if (QuranData.get().isSingleFile(r, surah)) {
            return localPath(c, r, surah, 1) != null;
        }
        QuranData.Surah s = QuranData.get().surah(surah);
        if (s == null) return false;
        for (int a = 1; a <= s.count; a++) {
            if (localPath(c, r, surah, a) == null) return false;
        }
        return true;
    }

    public static void start(Context c, String reciterId, int surah) {
        Intent i = new Intent(c, QuranDownloads.class).setAction(ACTION_START)
                .putExtra(EXTRA_RECITER, reciterId).putExtra(EXTRA_SURAH, surah);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            progress.put(key(reciterId, surah), -1);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String reciterId = intent == null ? null : intent.getStringExtra(EXTRA_RECITER);
        int surah = intent == null ? 0 : intent.getIntExtra(EXTRA_SURAH, 0);
        if (reciterId == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Notifications.ensureChannels(this, AdhanCatalog.DEFAULT_ID);
        startForeground(NOTIF_ID, notification("بينزّل التلاوة", 0));

        final String rid = reciterId;
        final int s = surah;
        new Thread(new Runnable() {
            @Override
            public void run() {
                download(rid, s);
                stopForeground(true);
                stopSelf();
            }
        }).start();
        return START_NOT_STICKY;
    }

    private void download(String reciterId, int surah) {
        QuranData data = QuranData.get();
        QuranData.Reciter r = data.reciter(reciterId);
        String k = key(reciterId, surah);
        if (r == null) {
            progress.put(k, -1);
            return;
        }
        int from = surah > 0 ? surah : 1;
        int to = surah > 0 ? surah : 114;
        int done = 0;
        int total = 0;
        for (int s = from; s <= to; s++) {
            QuranData.Surah su = data.surah(s);
            if (su != null) total += data.isSingleFile(r, s) ? 1 : su.count;
        }
        progress.put(k, 0);
        for (int s = from; s <= to; s++) {
            QuranData.Surah su = data.surah(s);
            if (su == null) continue;
            boolean single = data.isSingleFile(r, s);
            int count = single ? 1 : su.count;
            for (int a = 1; a <= count; a++) {
                String url = data.audioUrl(r, s, a);
                if (url == null) continue;
                File target = fileFor(this, reciterId, s, a, single);
                if (!(target.exists() && target.length() > 0)) {
                    if (!fetch(url, r, target)) {
                        progress.put(k, -1);
                        return;
                    }
                }
                done++;
                int pct = total > 0 ? (int) (done * 100L / total) : 0;
                progress.put(k, pct);
                if (done % 5 == 0) notifyProgress(pct);
            }
        }
        progress.put(k, 100);
    }

    private boolean fetch(String url, QuranData.Reciter r, File target) {
        if (url.startsWith("asset:")) {
            // ملف مضمّن في التطبيق: بننسخه بدل ما ننزّله
            java.io.InputStream ain = null;
            java.io.FileOutputStream aout = null;
            try {
                ain = getAssets().open(url.substring("asset:".length()));
                File dir = target.getParentFile();
                if (dir != null && !dir.exists()) dir.mkdirs();
                aout = new java.io.FileOutputStream(target);
                byte[] buf = new byte[8192];
                int n;
                while ((n = ain.read(buf)) > 0) aout.write(buf, 0, n);
                return true;
            } catch (Throwable t) {
                return false;
            } finally {
                try { if (ain != null) ain.close(); } catch (Throwable ignored) { }
                try { if (aout != null) aout.close(); } catch (Throwable ignored) { }
            }
        }
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            File dir = target.getParentFile();
            if (dir != null && !dir.exists() && !dir.mkdirs()) return false;
            File tmp = new File(target.getAbsolutePath() + ".part");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "ommati");
            if (r.headers != null) {
                for (Map.Entry<String, String> e : r.headers.entrySet()) {
                    conn.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            if (conn.getResponseCode() != 200) return false;
            in = conn.getInputStream();
            out = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            out.close();
            out = null;
            in.close();
            in = null;
            if (target.exists()) target.delete();
            return tmp.renameTo(target);
        } catch (Throwable t) {
            return false;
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

    private void notifyProgress(int pct) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, notification("بينزّل التلاوة", pct));
    }

    private Notification notification(String title, int pct) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, DownloadsActivity.class),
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
