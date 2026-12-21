package com.store.iman;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;

/** مطابقة تقويم التطبيق مع حساب Aladhan الفلكي لما النت متاح، مع بقاء حساب أم القرى شغال أوفلاين. */
public class HijriSync {

    public interface Callback {
        void done(boolean ok, String message);
    }

    public static final String PROVIDER = "Aladhan";

    /** سطر بيوضّح مصدر التاريخ: حساب أم القرى أو مطابقة Aladhan الفلكية. */
    public static String sourceLabel(Context c) {
        Prefs p = new Prefs(c);
        if (!p.isHijriOnline()) return "المصدر: حساب فلكي (أم القرى) — أوفلاين";
        if (HijriDate.todayKey().equals(p.getHijriSyncDate())) {
            return "المصدر: حساب فلكي (أم القرى) — مطابقة " + PROVIDER + " — " + deltaText(p.getHijriSyncDelta());
        }
        if (!p.getHijriLastDate().isEmpty()) {
            return "المصدر: حساب فلكي (أم القرى) — فرق محفوظ من " + PROVIDER + " — " + deltaText(p.getHijriLastDelta());
        }
        return "المصدر: حساب فلكي (أم القرى) — آخر مطابقة مع " + PROVIDER + " مش متاحة";
    }

    /** وصف الفرق بكلام مفهوم. */
    public static String deltaText(int d) {
        if (d == 0) return "مطابق";
        return "فرق " + Text.num(Math.abs(d)) + (d > 0 ? " يوم مقدّم" : " يوم متأخر");
    }

    public static void refresh(final Context context, final Callback cb) {
        final Context app = context.getApplicationContext();
        final Prefs prefs = new Prefs(app);
        if (!prefs.isHijriOnline()) {
            if (cb != null) post(cb, false, "المطابقة مع Aladhan مقفولة من الإعدادات");
            return;
        }
        final String iso = prefs.getGeoIso();
        final int adj = prefs.getHijriOffsetFor(iso);
        Calendar cal = Calendar.getInstance();
        final String key = HijriDate.key(cal.getTimeInMillis());
        final String date = pad(cal.get(Calendar.DAY_OF_MONTH)) + "-" + pad(cal.get(Calendar.MONTH) + 1) + "-" + cal.get(Calendar.YEAR);
        final String url = "https://api.aladhan.com/v1/gToH/" + date + "?adjustment=" + adj;
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                String msg;
                try {
                    JSONObject root = new JSONObject(fetch(url));
                    JSONObject h = root.getJSONObject("data").getJSONObject("hijri");
                    int y = h.getInt("year");
                    int m = h.getJSONObject("month").getInt("number");
                    int d = h.getInt("day");
                    int saved = HijriDate.offsetDays();
                    HijriDate.setOffsetDays(prefs.getHijriOffsetFor(iso));
                    int[] local = HijriDate.parts(System.currentTimeMillis());
                    int delta = HijriDate.dayDiff(new int[]{y, m, d}, local);
                    HijriDate.setOffsetDays(saved);
                    if (delta > 2) delta = 2;
                    if (delta < -2) delta = -2;
                    prefs.setHijriSync(key, delta, PROVIDER);
                    HijriDate.applyOffset(prefs);
                    ok = true;
                    msg = "تمت المطابقة مع Aladhan: " + HijriDate.format(System.currentTimeMillis());
                } catch (Throwable t) {
                    int last = prefs.getHijriLastDelta();
                    msg = !prefs.getHijriLastDate().isEmpty()
                            ? "مش قادر أوصل لـAladhan دلوقتي — التقويم شغال بآخر مطابقة محفوظة (" + deltaText(last) + ")"
                            : "مش قادر أوصل لـAladhan دلوقتي — التقويم شغال بحساب أم القرى";
                }
                if (cb != null) post(cb, ok, msg);
            }
        }, "hijri-sync").start();
    }

    private static void post(final Callback cb, final boolean ok, final String msg) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                cb.done(ok, msg);
            }
        });
    }

    private static String pad(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Accept", "application/json");
        conn.setInstanceFollowRedirects(true);
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new java.io.IOException("HTTP " + code);
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();
            return new String(buf.toByteArray(), "UTF-8");
        } finally {
            conn.disconnect();
        }
    }
}
