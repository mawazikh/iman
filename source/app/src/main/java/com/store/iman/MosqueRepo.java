package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * بيانات المساجد: باكندل مصر جوه التطبيق كأساس بيشتغل من غير نت، وباك لكل بلد بيتنزّل
 * مرة واحدة ويتخزّن على الجهاز — مفيش أي استعلام حيّ على الشبكة.
 * الملفات: mosques/index.json (فهرس البلدان ونسخها) و mosques/&lt;cc&gt;.json (الباك).
 */
public class MosqueRepo {

    private static final String BASE = "https://raw.githubusercontent.com/mawazikh/iman/main/";
    private static final String INDEX_URL = BASE + "mosques/index.json";
    private static final String UA = "ImanApp/4.05 (mosque data; +https://github.com/mawazikh/iman)";

    public static class M {
        public String n = "";
        public String s = "";
        public double lat, lon, dist;
    }

    /** نتيجة البحث: القايمة، والبلد، وهل جت من الشبكة دلوقتي ولا لأ. */
    public static class Result {
        public final List<M> list = new ArrayList<M>();
        public String cc;
        public boolean live;
        public boolean liveFailed;
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "mosques");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** الفهرس: النسخة المنزّلة لو موجودة، وإلا اللي جوه التطبيق. */
    public static JSONObject index(Context c) {
        File f = new File(dir(c), "index.json");
        if (f.exists()) {
            try {
                return new JSONObject(read(new java.io.FileInputStream(f)));
            } catch (Throwable ignored) {
            }
        }
        try {
            return new JSONObject(read(c.getAssets().open("mosques_index.json")));
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** البلد اللي الموقع جواه من إطارات الفهرس — من غير أي خدمة خارجية. */
    public static String countryAt(Context c, double lat, double lon) {
        JSONObject idx = index(c);
        if (idx == null) return null;
        JSONArray arr = idx.optJSONArray("countries");
        if (arr == null) return null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            JSONArray b = o.optJSONArray("bbox");
            if (b == null || b.length() < 4) continue;
            if (lat >= b.optDouble(0) && lon >= b.optDouble(1)
                    && lat <= b.optDouble(2) && lon <= b.optDouble(3)) {
                return o.optString("c");
            }
        }
        return null;
    }

    /** صفوف بلد واحد: النسخة المنزّلة لو موجودة، وإلا الباكندل. */
    public static List<M> rows(Context c, String cc) {
        if (cc == null || cc.length() == 0) return new ArrayList<M>();
        String body = null;
        File f = new File(dir(c), cc + ".json");
        if (f.exists()) {
            try {
                body = read(new java.io.FileInputStream(f));
            } catch (Throwable ignored) {
            }
        }
        if (body == null) {
            try {
                body = read(c.getAssets().open("mosques_" + cc + ".json"));
            } catch (Throwable ignored) {
            }
        }
        List<M> out = new ArrayList<M>();
        if (body == null) return out;
        try {
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONArray r = arr.optJSONArray(i);
                if (r == null || r.length() < 4) continue;
                M m = new M();
                m.n = r.optString(0, "");
                m.s = r.optString(1, "");
                m.lat = r.optDouble(2);
                m.lon = r.optDouble(3);
                out.add(m);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** أقرب المساجد لموقع: من الباكندل/الباك المنزّل بس (مفيش شبكة). */
    public static Result near(Context c, double lat, double lon, int radius, int limit) {
        Result res = new Result();
        res.cc = countryAt(c, lat, lon);
        List<M> all = rows(c, res.cc);
        for (M m : all) m.dist = distance(lat, lon, m.lat, m.lon);
        List<M> near = new ArrayList<M>();
        for (M m : all) if (m.dist <= radius) near.add(m);
        // مفيش استعلام حيّ خلاص (قرار ٢٩ ديسمبر): المساجد بتيجي من الباك المضمّن
        // أو باك البلد المنزّل بس. لو مفيش نتايج، الشاشة بتقول كده وتوسّع النطاق.
        res.live = false;
        res.liveFailed = false;
        Collections.sort(near, new Comparator<M>() {
            @Override
            public int compare(M a, M b) {
                return Double.compare(a.dist, b.dist);
            }
        });
        for (int i = 0; i < near.size() && i < limit; i++) res.list.add(near.get(i));
        return res;
    }

    /** فحص النسخة: بينزّل الفهرس، ولو رقمه اتغيّر بينزّل باك البلد الحالي. */
    public static void refreshIfDue(Context c, double lat, double lon) {
        SharedPreferences sp = c.getSharedPreferences("mosque_sync", Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - sp.getLong("at", 0) < 86400000L) return;
        sp.edit().putLong("at", System.currentTimeMillis()).apply();
        String body = get(INDEX_URL);
        if (body == null) return;
        try {
            JSONObject idx = new JSONObject(body);
            int v = idx.optInt("version", 0);
            if (v <= sp.getInt("version", 0)) return;
            OutputStream os = new FileOutputStream(new File(dir(c), "index.json"));
            os.write(body.getBytes("UTF-8"));
            os.close();
            sp.edit().putInt("version", v).apply();
            String cc = countryAt(c, lat, lon);
            if (cc == null || "eg".equals(cc)) return; // مصر باكندلة جوه التطبيق
            JSONArray arr = idx.optJSONArray("countries");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !cc.equals(o.optString("c"))) continue;
                String file = o.optString("file");
                String pack = get(BASE + file);
                if (pack == null) return;
                OutputStream po = new FileOutputStream(new File(dir(c), cc + ".json"));
                po.write(pack.getBytes("UTF-8"));
                po.close();
                sp.edit().putInt("pack_" + cc, o.optInt("v", v)).apply();
                return;
            }
        } catch (Throwable ignored) {
        }
    }

    // ===== شبكة بسيطة =====

    private static String get(String url) {
        try {
            HttpURLConnection cn = (HttpURLConnection) new URL(url).openConnection();
            cn.setConnectTimeout(15000);
            cn.setReadTimeout(25000);
            cn.setRequestProperty("User-Agent", UA);
            InputStream in = cn.getInputStream();
            String s = read(in);
            in.close();
            return s;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int k;
        while ((k = in.read(buf)) > 0) bo.write(buf, 0, k);
        return new String(bo.toByteArray(), "UTF-8");
    }

    public static double distance(double la1, double lo1, double la2, double lo2) {
        double r = 6371000d;
        double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2);
        double dp = p2 - p1, dl = Math.toRadians(lo2 - lo1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }
}
