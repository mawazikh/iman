package com.store.iman;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * مخزن صغير لآخر آيتين على المصادر البطيئة.
 *
 * السبب: عقدة archive.org بتسبايك لثواني (مقاس ٣٫٥ ث في محاولة من ٣). لما الآية
 * الجاية تكون محمّلة على الجهاز، السبايك مش بيبان كفجوة مسموعة.
 *
 * الحدود المقصودة:
 * - بيتعمله warm للمصادر البطيئة بس (archive.org)، مش لكل قارئ.
 * - سقف ٤ ملفات على القرص، والأقدم بيتشال (LRU بسيط على وقت التعديل).
 * - مفيش تنزيل لسورة كاملة ولا حتى جزء كبير: الملف الواحد آية واحدة.
 * - أي فشل في التنزيل أو الكتابة بيتجاهل بهدوء، والتشغيل بيكمل من الشبكة زي الأول.
 */
final class AyahCache {

    /** أقصى عدد ملفات محفوظة. */
    static final int MAX_FILES = 4;
    /** أقصى حجم للملف الواحد (الآية الطويلة نادرًا بتعدي ميجا). */
    static final long MAX_BYTES = 4L * 1024L * 1024L;
    private static final String DIR = "ayah-cache";

    private AyahCache() {
    }

    /** هل الرابط ده من مصدر بطيء يستاهل التخزين؟ (archive.org حاليًا) */
    static boolean slowSource(String url) {
        return url != null && url.startsWith("http") && url.contains("archive.org");
    }

    private static File dir(Context c) {
        File d = new File(c.getCacheDir(), DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** اسم الملف من بصمة الرابط — مفيش أي اعتماد على شكل الرابط. */
    static String nameOf(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10; i++) sb.append(String.format("%02x", h[i]));
            return sb.toString() + ".mp3";
        } catch (Throwable t) {
            return Integer.toHexString(url.hashCode()) + ".mp3";
        }
    }

    /** ملف جاهز للرابط ده، أو null. */
    static File get(Context c, String url) {
        if (url == null) return null;
        try {
            File f = new File(dir(c), nameOf(url));
            if (f.exists() && f.length() > 0) return f;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** يحمّل الرابط للمخزن (لو مش موجود) — بيتنادى من خيط خلفي. */
    static File fetch(Context c, String url) {
        if (!slowSource(url)) return null;
        File hit = get(c, url);
        if (hit != null) return hit;
        File tmp = null;
        HttpURLConnection conn = null;
        try {
            File f = new File(dir(c), nameOf(url));
            tmp = new File(f.getPath() + ".part");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Range", "bytes=0-" + (MAX_BYTES - 1));
            if (conn.getResponseCode() >= 400) return null;
            InputStream in = conn.getInputStream();
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[16 * 1024];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_BYTES) break;
                out.write(buf, 0, n);
            }
            out.close();
            in.close();
            if (tmp.length() == 0) {
                tmp.delete();
                return null;
            }
            if (!tmp.renameTo(f)) {
                tmp.delete();
                return null;
            }
            trim(c);
            return f;
        } catch (Throwable t) {
            if (tmp != null) tmp.delete();
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** بيخلي المخزن في سقفه: الأقدم تعديلًا بيتشال. */
    static void trim(Context c) {
        try {
            File[] all = dir(c).listFiles();
            if (all == null || all.length <= MAX_FILES) return;
            java.util.Arrays.sort(all, new java.util.Comparator<File>() {
                @Override public int compare(File a, File b) {
                    return Long.compare(a.lastModified(), b.lastModified());
                }
            });
            for (int i = 0; i < all.length - MAX_FILES; i++) all[i].delete();
        } catch (Throwable ignored) {
        }
    }

    /** للتيست: يفضّي المخزن. */
    static void clear(Context c) {
        try {
            File[] all = dir(c).listFiles();
            if (all != null) for (File f : all) f.delete();
        } catch (Throwable ignored) {
        }
    }
}
