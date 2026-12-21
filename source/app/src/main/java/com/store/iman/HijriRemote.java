package com.store.iman;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** تنزيل جدول فروق التقويم الهجري من رابط أونلاين (مرة كل ٢٤ ساعة بالكتير)، ولو فشل بيفضل الملف المحلي. */
public class HijriRemote {

    private static final long DAY = 86400000L;

    /** ينزّل الجدول لو الرابط متظبط وعدّى ٢٤ ساعة على آخر محاولة. صامت تمامًا. */
    public static void refreshIfDue(final Context context) {
        final String base = BuildConfig.HIJRI_OFFSETS_URL;
        if (base == null || base.trim().length() == 0) return;
        final Context app = context.getApplicationContext();
        final Prefs prefs = new Prefs(app);
        long now = System.currentTimeMillis();
        if (now - prefs.getHijriRemoteTry() < DAY) return;
        prefs.setHijriRemoteTry(now);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    download(app, base.trim());
                } catch (Throwable ignored) {
                    // فشل التحميل: نكمل بالملف المحلي من غير أي رسالة
                }
            }
        }, "hijri-remote").start();
    }

    private static void download(Context app, String base) throws Exception {
        String url = base + (base.indexOf('?') >= 0 ? "&" : "?") + "t=" + System.currentTimeMillis();
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Cache-Control", "no-cache");
        conn.setRequestProperty("Accept", "application/json");
        conn.setInstanceFollowRedirects(true);
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return;
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();
            String body = new String(buf.toByteArray(), "UTF-8");
            JSONObject root = new JSONObject(body);
            String incoming = root.optString("updated", "");
            if (incoming.length() < 10) return;
            if (root.optJSONObject("offsets") == null) return;
            String current = HijriOffsets.updated(app);
            if (current != null && current.length() >= 10 && incoming.compareTo(current) <= 0) return;
            File target = new File(app.getFilesDir(), HijriOffsets.FILE_REMOTE);
            File temp = new File(app.getFilesDir(), HijriOffsets.FILE_REMOTE + ".tmp");
            FileOutputStream out = new FileOutputStream(temp);
            out.write(body.getBytes("UTF-8"));
            out.close();
            if (target.exists()) target.delete();
            if (!temp.renameTo(target)) return;
            HijriOffsets.reload();
            HijriDate.applyOffset(new Prefs(app));
        } finally {
            conn.disconnect();
        }
    }
}
