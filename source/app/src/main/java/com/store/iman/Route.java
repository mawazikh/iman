package com.store.iman;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * مسار الطريق من موقع المستخدم للمسجد — من OSRM المجاني (من غير مفتاح).
 *
 * <p>الفايدة: المسافة والوقت على الطريق الحقيقي، والخط بيترسم جوه خريطة التطبيق،
 * بدل ما نفتح تطبيق خرائط تاني (جهاز المالك ماعليهوش واحد).
 *
 * <p>لو الشبكة فشلت أو الوقت عدّى: بترجع null، والشاشة بتفضل على الخط المستقيم
 * والمسافة — التطبيق مايقفش ومايعلّقش.
 */
public final class Route {

    /** مهلة قصيرة بالقصد: المسار رفاهية، مش حاجة تستنى عليها. */
    private static final int TIMEOUT_MS = 8000;
    private static final String BASE = "https://router.project-osrm.org/route/v1/driving/";

    /** نتيجة المسار: نقاط [lat, lon] بالترتيب، والمسافة بالمتر، والوقت بالثواني. */
    public static final class Path {
        public final List<double[]> points = new ArrayList<double[]>();
        public double meters;
        public double seconds;

        public boolean valid() {
            return points.size() >= 2 && meters > 0;
        }
    }

    private Route() {
    }

    /** كاش الجلسة: نفس المسجد مش بيتطلب مرتين في نفس التشغيل. */
    private static final java.util.HashMap<String, Path> CACHE = new java.util.HashMap<String, Path>();

    public static void clearCache() {
        CACHE.clear();
    }

    /** للاختبار: بيحط مسار جاهز في الكاش من غير شبكة. */
    public static void putForTest(double fromLat, double fromLon, double toLat, double toLon, Path p) {
        CACHE.put(key(fromLat, fromLon, toLat, toLon), p);
    }

    public static Path cached(double fromLat, double fromLon, double toLat, double toLon) {
        return CACHE.get(key(fromLat, fromLon, toLat, toLon));
    }

    private static String key(double a, double b, double c, double d) {
        return String.format(java.util.Locale.US, "%.5f,%.5f->%.5f,%.5f", a, b, c, d);
    }

    /** بيطلب المسار. بيتنادى من ثريد خلفي — بيرجّع null لو فشل. */
    public static Path fetch(double fromLat, double fromLon, double toLat, double toLon) {
        String k = key(fromLat, fromLon, toLat, toLon);
        Path hit = CACHE.get(k);
        if (hit != null) return hit;
        String url = BASE + String.format(java.util.Locale.US, "%.6f,%.6f;%.6f,%.6f",
                fromLon, fromLat, toLon, toLat) + "?overview=full&geometries=geojson";
        try {
            Path p = parse(get(url));
            if (p != null && p.valid()) {
                CACHE.put(k, p);
                return p;
            }
        } catch (Throwable ignored) {
            // مفيش نت أو الخدمة واقعة: الشاشة بترجع للخط المستقيم.
        }
        return null;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(TIMEOUT_MS);
        conn.setReadTimeout(TIMEOUT_MS);
        conn.setRequestProperty("Accept-Encoding", "identity");
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) return null;
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return new String(bo.toByteArray(), "UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    /** تحليل رد OSRM. عام عشان التيست يغذّيه برد جاهز من غير شبكة. */
    public static Path parse(String json) {
        if (json == null) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (!"Ok".equals(root.optString("code"))) return null;
            JSONArray routes = root.optJSONArray("routes");
            if (routes == null || routes.length() == 0) return null;
            JSONObject r = routes.getJSONObject(0);
            JSONObject g = r.optJSONObject("geometry");
            JSONArray coords = g == null ? null : g.optJSONArray("coordinates");
            if (coords == null || coords.length() < 2) return null;
            Path p = new Path();
            for (int i = 0; i < coords.length(); i++) {
                JSONArray c = coords.getJSONArray(i);
                p.points.add(new double[]{c.getDouble(1), c.getDouble(0)}); // OSRM: [lon, lat]
            }
            p.meters = r.optDouble("distance", 0d);
            p.seconds = r.optDouble("duration", 0d);
            return p;
        } catch (Throwable t) {
            return null;
        }
    }

    /** «٣٫١ كم · حوالي ٥ دقايق» — المسافة والوقت بصيغة مفهومة. */
    public static String summary(double meters, double seconds) {
        if (meters <= 0) return "";
        String dist;
        if (meters < 950) {
            dist = ArabicNum.of((int) Math.round(meters / 10d) * 10) + " متر";
        } else {
            double km = meters / 1000d;
            dist = ArabicNum.of(Math.round(km * 10) / 10d) + " كم";
        }
        int minutes = (int) Math.round(seconds / 60d);
        if (minutes < 1) minutes = 1;
        return dist + " · حوالي " + ArabicNum.of(minutes) + (minutes == 1 ? " دقيقة" : " دقيقة");
    }
}
