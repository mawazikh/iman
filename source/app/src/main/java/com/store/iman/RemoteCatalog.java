package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * الكاتالوج الريموت: بيحدّث كتالوج الدروس ودولة التلاوة والقراء من غير APK جديد.
 *
 * <p>الشكل على الريبو: {@code catalog/manifest.json} + ملفات JSON منفصلة، وكل ملف
 * ليه بصمة sha256 في الـmanifest.
 *
 * <p>الترتيب في القراءة (٣ طبقات):
 * <ol>
 *   <li>الملف النشط محليًا (اللي نزل واتحقق منه).</li>
 *   <li>لو مش موجود أو تالف: الملفات المضمّنة في assets (النسخة اللي جوه الـAPK).</li>
 *   <li>لو حتى دي فشلت: آخر نسخة سليمة محفوظة (نفس الملف النشط قبل آخر تحديث).</li>
 * </ol>
 * يعني التطبيق بيفضل شغال أوفلاين ولو النت قطع أو السيرفر رجع ملف تالف.
 *
 * <p>مفيش أي محتوى بيتولّد هنا: كل اللي بيحصل تنزيل ونسخ لملفات المصدر.
 */
public final class RemoteCatalog {

    /** مكان الملفات الريموت. المستودع public فالمسار شغال من غير مفتاح. */
    public static final String BASE =
            "https://raw.githubusercontent.com/mawazikh/iman/main/catalog/";

    private static final String PREFS = "catalog_remote";
    private static final String K_ETAG = "etag";
    private static final String K_LAST = "last_check";
    private static final String K_BUILD = "build";

    /** الفحص بيحصل مرة كل ١٢ ساعة بالكتير. */
    public static final long INTERVAL_MS = 12L * 60L * 60L * 1000L;
    private static final int TIMEOUT_MS = 8000;

    private RemoteCatalog() {
    }

    /** نتيجة التحديث — للاختبار واللوج. */
    public static final class Result {
        public boolean checked;
        public boolean changed;
        public int downloaded;
        public String error;

        @Override
        public String toString() {
            return "checked=" + checked + " changed=" + changed
                    + " downloaded=" + downloaded + (error == null ? "" : " error=" + error);
        }
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "catalog");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static File active(Context c, String path) {
        return new File(dir(c), "active/" + path);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------------------------------------------------------------- تحديث

    /** بينزّل التحديث لو عدّى ١٢ ساعة من آخر فحص. بيعمل الشبكة على الثريد اللي بيتنادى منه. */
    public static Result syncIfDue(Context c) {
        Result r = new Result();
        SharedPreferences p = prefs(c);
        long now = System.currentTimeMillis();
        if (now - p.getLong(K_LAST, 0L) < INTERVAL_MS) {
            return r;
        }
        r.checked = true;
        try {
            sync(c, r);
        } catch (Throwable t) {
            // أي فشل شبكة/تحليل: بنسيب اللي عندنا زي ما هو.
            r.error = t.getClass().getSimpleName() + ": " + t.getMessage();
        }
        p.edit().putLong(K_LAST, now).apply();
        return r;
    }

    private static volatile boolean running;

    /** بيشغّل الفحص على ثريد في الخلفية من غير ما يعلّق الشاشة. */
    public static void refreshIfDue(final Context context) {
        if (running) return;
        final Context app = context.getApplicationContext();
        if (System.currentTimeMillis() - prefs(app).getLong(K_LAST, 0L) < INTERVAL_MS) return;
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Result r = syncIfDue(app);
                    if (r.changed) LecturesDb.markStale(app);
                } catch (Throwable ignored) {
                    // مفيش نت أو السيرفر واقع: الكاتالوج المضمّن شغال زي ما هو.
                } finally {
                    running = false;
                }
            }
        }, "catalog-sync").start();
    }

    private static void sync(Context c, Result r) throws Exception {
        HttpURLConnection conn = open(BASE + "manifest.json");
        String etag = prefs(c).getString(K_ETAG, "");
        if (etag.length() > 0) conn.setRequestProperty("If-None-Match", etag);
        int code = conn.getResponseCode();
        if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
            conn.disconnect();
            return;                       // مفيش جديد
        }
        if (code != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            throw new IOException("manifest HTTP " + code);
        }
        String newEtag = conn.getHeaderField("ETag");
        JSONObject manifest = new JSONObject(readAll(conn.getInputStream()));
        conn.disconnect();

        if (manifest.optInt("schema", 0) != 1) throw new IOException("schema غير مدعوم");
        String build = manifest.optString("build", "");
        if (build.length() == 0) throw new IOException("manifest من غير build");
        JSONArray files = manifest.optJSONArray("files");
        if (files == null || files.length() == 0) throw new IOException("manifest من غير ملفات");

        JSONObject index = index(c);
        boolean buildSame = build.equals(index.optString("build", ""));
        List<JSONObject> changed = new ArrayList<>();
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            String path = f.optString("path", "");
            String sha = f.optString("sha256", "");
            if (path.length() == 0 || sha.length() == 0) continue;
            boolean same = buildSame && sha.equals(index.optJSONObject(path) == null
                    ? "" : index.optJSONObject(path).optString("sha256", ""));
            if (!same || !active(c, path).exists()) changed.add(f);
        }
        if (changed.isEmpty()) {
            if (newEtag != null) prefs(c).edit().putString(K_ETAG, newEtag).apply();
            return;
        }

        // بننزّل كل اللي اتغيّر الأول في مجلد مؤقت، وبنحط في الـindex بس بعد ما يتحقق.
        File tmp = new File(dir(c), "tmp");
        deleteTree(tmp);
        tmp.mkdirs();
        for (JSONObject f : changed) {
            String path = f.getString("path");
            String sha = f.getString("sha256");
            File out = new File(tmp, path);
            File parent = out.getParentFile();
            if (parent != null) parent.mkdirs();
            download(BASE + path, out);
            String got = sha256(out);
            if (!got.equals(sha)) throw new IOException("بصمة مختلفة: " + path);
            checkJson(out, path);
            r.downloaded++;
        }

        // الاستبدال: rename ذري لكل ملف، ولو حصلت مشكلة في أي لحظة الملف القديم بيفضل.
        for (JSONObject f : changed) {
            String path = f.getString("path");
            File src = new File(tmp, path);
            File dst = active(c, path);
            File parent = dst.getParentFile();
            if (parent != null) parent.mkdirs();
            if (dst.exists() && !dst.delete()) throw new IOException("مش قادر أستبدل " + path);
            if (!src.renameTo(dst)) throw new IOException("rename فشل: " + path);
            JSONObject entry = new JSONObject();
            entry.put("sha256", f.optString("sha256"));
            entry.put("bytes", f.optLong("bytes", 0));
            index.put(path, entry);
        }
        index.put("build", build);
        writeIndex(c, index);
        if (newEtag != null) prefs(c).edit().putString(K_ETAG, newEtag).apply();
        prefs(c).edit().putString(K_BUILD, build).apply();
        deleteTree(tmp);
        r.changed = true;
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);
        conn.setRequestProperty("Accept-Encoding", "identity");
        conn.setInstanceFollowRedirects(true);
        return conn;
    }

    private static void download(String url, File out) throws IOException {
        HttpURLConnection conn = open(url);
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new IOException("HTTP " + code + " " + url);
            InputStream in = new BufferedInputStream(conn.getInputStream(), 16384);
            FileOutputStream os = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.close();
            in.close();
        } finally {
            conn.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    /** التحقق: JSON صالح + المفاتيح المطلوبة موجودة. الملف اللي يفشل بيترمي. */
    private static void checkJson(File f, String path) throws Exception {
        JSONObject o = new JSONObject(readGz(f));
        if (path.startsWith("lectures/") || path.startsWith("tilawa/")) {
            if (!o.has("build")) throw new IOException("ملف من غير build: " + path);
        }
        if (path.startsWith("lectures/videos") || path.startsWith("tilawa/videos")) {
            if (!o.has("videos")) throw new IOException("ملف فيديو من غير videos: " + path);
        }
        if (path.equals("lectures/sections.json.gz") && !o.has("sections")) {
            throw new IOException("sections ناقصة");
        }
        if (path.equals("lectures/sheikhs.json.gz") && !o.has("sheikhs")) {
            throw new IOException("sheikhs ناقصة");
        }
        if (path.equals("quran/reciters.json.gz") && !o.has("reciters")) {
            throw new IOException("reciters ناقصة");
        }
    }

    // ---------------------------------------------------------------- قراءة

    private static JSONObject index(Context c) {
        File f = new File(dir(c), "index.json");
        if (!f.exists()) return new JSONObject();
        try {
            return new JSONObject(readText(f));
        } catch (Throwable t) {
            return new JSONObject();
        }
    }

    private static void writeIndex(Context c, JSONObject index) throws Exception {
        File f = new File(dir(c), "index.json");
        File tmp = new File(dir(c), "index.json.tmp");
        FileOutputStream os = new FileOutputStream(tmp);
        os.write(index.toString().getBytes("UTF-8"));
        os.close();
        if (f.exists() && !f.delete()) throw new IOException("index مش قادر يتستبدل");
        if (!tmp.renameTo(f)) throw new IOException("index rename فشل");
    }

    /** الملف النشط لو موجود ومطابق لبصمته في الـindex، وإلا null. */
    public static File local(Context c, String path) {
        File f = active(c, path);
        if (!f.exists() || f.length() < 16) return null;
        JSONObject e = index(c).optJSONObject(path);
        if (e == null) return null;
        try {
            if (!sha256(f).equals(e.optString("sha256", ""))) return null;
        } catch (Throwable t) {
            return null;
        }
        return f;
    }

    /** نسخة الـbuild الحالية: من الـindex لو فيه ملفات نازلة، وإلا من الـassets. */
    public static String build(Context c) {
        String local = index(c).optString("build", "");
        if (local.length() > 0 && local(c, "lectures/sections.json.gz") != null) return local;
        return LecturesDb.assetBuild(c);
    }

    /**
     * كتالوج الدروس كامل في نفس شكل الملف القديم (sections/sheikhs/series/videos).
     * بيفضّل الملفات النازلة، ويرجع لـassets لو أي ملف ناقص.
     */
    public static JSONObject lecturesRoot(Context c) throws Exception {
        JSONObject root = fromLocal(c);
        if (root != null) return root;
        return fromAsset(c);
    }

    private static JSONObject fromLocal(Context c) throws Exception {
        File sections = local(c, "lectures/sections.json.gz");
        File sheikhs = local(c, "lectures/sheikhs.json.gz");
        File series = local(c, "lectures/series.json.gz");
        if (sections == null || sheikhs == null || series == null) return null;

        JSONArray vids = new JSONArray();
        for (int n = 1; n < 100; n++) {
            File f = local(c, "lectures/videos-" + n + ".json.gz");
            if (f == null) break;
            JSONObject o = new JSONObject(readGz(f));
            JSONArray a = o.optJSONArray("videos");
            if (a == null) return null;
            for (int i = 0; i < a.length(); i++) vids.put(a.get(i));
        }
        if (vids.length() == 0) return null;

        JSONObject s = new JSONObject(readGz(sections));
        JSONObject sh = new JSONObject(readGz(sheikhs));
        JSONObject se = new JSONObject(readGz(series));
        JSONObject root = new JSONObject();
        root.put("build", s.optString("build"));
        root.put("sections", s.optJSONArray("sections"));
        root.put("sheikhs", sh.optJSONArray("sheikhs"));
        root.put("series", se.optJSONArray("series"));
        root.put("videos", vids);
        return root;
    }

    private static JSONObject fromAsset(Context c) throws Exception {
        InputStream raw = c.getAssets().open(LecturesDb.ASSET);
        BufferedReader in = new BufferedReader(
                new InputStreamReader(new GZIPInputStream(new BufferedInputStream(raw, 65536)), "UTF-8"), 65536);
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) sb.append(line);
        in.close();
        return new JSONObject(sb.toString());
    }

    // ---------------------------------------------------------------- أدوات

    /** ملف نصي عادي (index.json مثلاً). */
    static String readText(File f) throws Exception {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    /** ملفات الكاتالوج الريموت مضغوطة gzip؛ بنفكّها هنا وبنرجّع النص. */
    static String readGz(File f) throws Exception {
        InputStream in = new GZIPInputStream(
                new BufferedInputStream(new FileInputStream(f), 65536), 65536);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        FileInputStream in = new FileInputStream(f);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        in.close();
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    /** للاختبار: بيمسح الكاتالوج النازل والـetag، وبيرجّع التطبيق لنسخة الـassets. */
    public static void resetForTest(Context c) {
        deleteTree(dir(c));
        prefs(c).edit().clear().apply();
    }

    /** للاختبار: بيحط ملف نازل من غير شبكة. */
    public static void putForTest(Context c, String path, byte[] bytes, String build) throws Exception {
        File dst = active(c, path);
        File parent = dst.getParentFile();
        if (parent != null) parent.mkdirs();
        FileOutputStream os = new FileOutputStream(dst);
        os.write(bytes);
        os.close();
        JSONObject index = index(c);
        JSONObject entry = new JSONObject();
        entry.put("sha256", sha256(dst));
        entry.put("bytes", bytes.length);
        index.put(path, entry);
        index.put("build", build);
        writeIndex(c, index);
    }

    /** للاختبار: عدد الملفات النازلة. */
    public static int localCount(Context c) {
        JSONObject idx = index(c);
        int n = 0;
        Iterator<String> it = idx.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (idx.optJSONObject(k) != null && active(c, k).exists()) n++;
        }
        return n;
    }
}
