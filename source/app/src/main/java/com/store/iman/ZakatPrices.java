package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * أسعار الذهب والفضة للتطبيق: بينفّذ المصدر (شبكة) والمخزن (SharedPreferences) والساعة،
 * وبيسلّمهم لمنطق ZakatPriceFeed النقي اللي بيتختبر آليًا.
 *
 * المصادر (اتجربت فعليًا قبل الاعتماد):
 * - api.gold-api.com/price/XAU و /XAG — دولار للأونصة، مجاني بدون مفتاح، استخدام تجاري مسموح.
 * - open.er-api.com/v6/latest/USD — سعر الدولار بالجنيه، مجاني بدون مفتاح.
 * - forex-data-feed.swissquote.com — للمقارنة بس.
 * مفيش أي بيانات مالية للمستخدم بتطلع من الجهاز — الطلب سعر بس.
 */
public class ZakatPrices {

    private static final String SP = "zakat_prices";
    private static final String K_GOLD = "gold21";
    private static final String K_SILVER = "silver";
    private static final String K_AT = "at";
    private static final String K_MANUAL_GOLD = "manual_gold21";
    private static final String K_MANUAL_SILVER = "manual_silver";

    public static class Quote {
        public double gold21, silver;
        public long at;
        public boolean known, fromCache, stale, manual;
        public String note;
    }

    public interface Callback {
        void onQuote(Quote q);
    }

    private ZakatPrices() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    private static ZakatPriceFeed.Clock clock() {
        return new ZakatPriceFeed.Clock() {
            @Override
            public long now() {
                return System.currentTimeMillis();
            }
        };
    }

    private static ZakatPriceFeed.Store store(final Context c) {
        return new ZakatPriceFeed.Store() {
            @Override
            public ZakatPriceFeed.Cached loadCache() {
                SharedPreferences p = sp(c);
                ZakatPriceFeed.Cached x = new ZakatPriceFeed.Cached();
                x.gold21 = p.getFloat(K_GOLD, 0f);
                x.silver = p.getFloat(K_SILVER, 0f);
                x.at = p.getLong(K_AT, 0L);
                return x;
            }

            @Override
            public void saveCache(ZakatPriceFeed.Cached x) {
                sp(c).edit().putFloat(K_GOLD, (float) x.gold21)
                        .putFloat(K_SILVER, (float) x.silver)
                        .putLong(K_AT, x.at).apply();
            }

            @Override
            public ZakatPriceFeed.Manual loadManual() {
                SharedPreferences p = sp(c);
                ZakatPriceFeed.Manual m = new ZakatPriceFeed.Manual();
                m.gold21 = p.getFloat(K_MANUAL_GOLD, 0f);
                m.silver = p.getFloat(K_MANUAL_SILVER, 0f);
                return m;
            }

            @Override
            public void saveManual(ZakatPriceFeed.Manual m) {
                sp(c).edit().putFloat(K_MANUAL_GOLD, (float) m.gold21)
                        .putFloat(K_MANUAL_SILVER, (float) m.silver).apply();
            }

            @Override
            public void clearManual() {
                sp(c).edit().remove(K_MANUAL_GOLD).remove(K_MANUAL_SILVER).apply();
            }
        };
    }

    private static ZakatPriceFeed.Source httpSource() {
        return new ZakatPriceFeed.Source() {
            @Override
            public ZakatPriceFeed.Rates fetch() throws Exception {
                double xau = price("https://api.gold-api.com/price/XAU", "price");
                double xag = price("https://api.gold-api.com/price/XAG", "price");
                double usd = usdEgp();
                ZakatPriceFeed.Rates r = new ZakatPriceFeed.Rates();
                if (xau <= 0 || xag <= 0 || usd <= 0) {
                    r.gold24 = 0;
                    return r;
                }
                r.gold24 = xau / Zakat.OUNCE_GRAMS * usd;
                r.silver = xag / Zakat.OUNCE_GRAMS * usd;
                double bid = swissquoteGold();
                r.bid = bid > 0 ? bid / Zakat.OUNCE_GRAMS * usd : 0;
                return r;
            }
        };
    }

    private static ZakatPriceFeed.Source noNetwork() {
        return new ZakatPriceFeed.Source() {
            @Override
            public ZakatPriceFeed.Rates fetch() throws Exception {
                throw new IllegalStateException("no network in cached()");
            }
        };
    }

    /** آخر سعر متاح من غير أي شبكة: اليدوي أولًا، وبعده الكاش (طازج أو قديم). */
    public static Quote cached(Context c) {
        return quote(ZakatPriceFeed.resolve(noNetwork(), clock(), store(c)));
    }

    public static void setManual(Context c, double gold21, double silver) {
        ZakatPriceFeed.Manual m = new ZakatPriceFeed.Manual();
        m.gold21 = gold21;
        m.silver = silver;
        store(c).saveManual(m);
    }

    public static void clearManual(Context c) {
        store(c).clearManual();
    }

    /** بيحدّث لو الكاش قديم أو مفيش — بيحترم قاعدة الـ١٢ ساعة. */
    public static void refreshIfStale(Context context, Callback cb) {
        run(context, cb, false);
    }

    /** بيطلب الشبكة دلوقتي حتى لو الكاش طازج (زرار «تحديث الأسعار»). */
    public static void refresh(Context context, Callback cb) {
        run(context, cb, true);
    }

    private static void run(final Context context, final Callback cb, final boolean force) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Quote q = quote(ZakatPriceFeed.resolve(httpSource(), clock(), store(context), force));
                if (cb == null) return;
                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            cb.onQuote(q);
                        }
                    });
                } else {
                    cb.onQuote(q);
                }
            }
        }, "zakat-prices").start();
    }

    private static Quote quote(ZakatPriceFeed.Decision d) {
        Quote q = new Quote();
        q.gold21 = d.gold21;
        q.silver = d.silver;
        q.at = d.at;
        q.known = d.known;
        q.fromCache = d.fromCache;
        q.stale = d.stale;
        q.manual = d.manual;
        q.note = d.note;
        return q;
    }

    /**
     * عنوان أساسي **للاختبار فقط**: لما يبقى مضبوط، كل طلب شبكة بيروح للسيرفر المحلي ده
     * بدل الإنترنت. في الإنتاج بيفضل {@code null} دايمًا، فمفيش أي تغيير في السلوك.
     * الطريقة دي بتخلّي «الجلب الحي» قابل للإثبات من غير شبكة حقيقية.
     */
    private static volatile String baseUrlForTest = null;

    /** نقطة حقن للتست بس — مش مستخدمة في أي كود إنتاج. */
    public static void setBaseUrlForTest(String base) {
        baseUrlForTest = base;
    }

    private static double price(String url, String field) throws Exception {
        JSONObject o = new JSONObject(get(url));
        return o.optDouble(field, 0);
    }

    private static double usdEgp() throws Exception {
        JSONObject o = new JSONObject(get("https://open.er-api.com/v6/latest/USD"));
        JSONObject rates = o.optJSONObject("rates");
        if (rates == null) return 0;
        return rates.optDouble("EGP", 0);
    }

    private static double swissquoteGold() {
        try {
            JSONArray arr = new JSONArray(get(
                    "https://forex-data-feed.swissquote.com/public-quotes/bboquotes/instrument/XAU/USD"));
            if (arr.length() == 0) return 0;
            JSONObject first = arr.getJSONObject(0);
            JSONArray prof = first.optJSONArray("spreadProfilePrices");
            if (prof == null || prof.length() == 0) return 0;
            return prof.getJSONObject(0).optDouble("bid", 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String get(String url) throws Exception {
        String target = url;
        String base = baseUrlForTest;
        if (base != null) {
            // بنحافظ على المسار الأصلي وبنبدّل الأصل بس (سيرفر التست بيردّ على نفس المسارات).
            java.net.URI u = new java.net.URI(url);
            target = base + (u.getPath() == null ? "" : u.getPath());
        }
        HttpURLConnection conn = (HttpURLConnection) new URL(target).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Accept", "application/json");
        conn.setInstanceFollowRedirects(true);
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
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
