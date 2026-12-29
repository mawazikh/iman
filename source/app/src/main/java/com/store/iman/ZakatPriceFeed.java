package com.store.iman;

/**
 * منطق أسعار الزكاة — نقي من أندرويد ومن الشبكة عشان يتختبر آليًا.
 * المصدر والساعة والمخزن كلهم بيتحقنوا من برّه (وهميين في الاختبار، حقيقيين في التطبيق).
 *
 * القواعد (موثّقة في مستند التصور):
 * - سعر أقل من ١٢ ساعة يعتبر طازج، ومش بنطلب الشبكة أصلًا.
 * - لو المصدر فشل أو رجّع صفر/سالب، بنستخدم آخر سعر محفوظ بتاريخه ونعلّمه قديم.
 * - لو مفيش أي سعر، الحالة NO_PRICE — وممنوع نختلق سعر.
 * - سعر يدوي بيتخطى المصدر والمخزن تمامًا.
 * - فرق أكبر من ٢٪ بين سعر المصدر الأساسي والمصدر التاني → تحذير للمستخدم.
 */
public class ZakatPriceFeed {

    /** عمر السعر اللي بعده بنحدّث: ١٢ ساعة. */
    public static final long FRESH_MS = 12L * 60L * 60L * 1000L;
    /** فرق المصدرين اللي بنحذّر عنده. */
    public static final double MISMATCH = 0.02;

    public interface Source {
        /** بيرمي استثناء لو الشبكة فشلت. */
        Rates fetch() throws Exception;
    }

    public interface Clock {
        long now();
    }

    public interface Store {
        Cached loadCache();

        void saveCache(Cached c);

        Manual loadManual();

        void saveManual(Manual m);

        void clearManual();
    }

    public static class Rates {
        /** سعر جرام عيار ٢٤ بالجنيه، وسعر جرام الفضة الخالصة، وسعر المصدر التاني للمقارنة. */
        public double gold24, silver, bid;
    }

    public static class Cached {
        public double gold21, silver;
        public long at;
    }

    public static class Manual {
        public double gold21, silver;
    }

    public enum State {LIVE, CACHE_FRESH, REFRESHED, CACHE_STALE, NO_PRICE, MANUAL}

    public static class Decision {
        public State state = State.NO_PRICE;
        public double gold21, silver;
        public long at;
        public boolean known, warn, fromCache, manual, stale;
        public String note;
    }

    private ZakatPriceFeed() {
    }

    public static Decision resolve(Source src, Clock clock, Store store) {
        return resolve(src, clock, store, false);
    }

    /** force = true معناها اطلب الشبكة دلوقتي حتى لو الكاش طازج (زرار «تحديث الأسعار»). */
    public static Decision resolve(Source src, Clock clock, Store store, boolean force) {
        Decision d = new Decision();
        Manual m = store.loadManual();
        if (m != null && m.gold21 > 0 && m.silver > 0) {
            d.state = State.MANUAL;
            d.manual = true;
            d.known = true;
            d.gold21 = m.gold21;
            d.silver = m.silver;
            d.at = 0;
            return d;
        }

        Cached c = store.loadCache();
        long now = clock.now();
        boolean cacheOk = c != null && c.gold21 > 0 && c.silver > 0;
        if (!force && cacheOk && (now - c.at) <= FRESH_MS) {
            d.state = State.CACHE_FRESH;
            d.fromCache = true;
            d.known = true;
            d.gold21 = c.gold21;
            d.silver = c.silver;
            d.at = c.at;
            return d;
        }

        Rates r = null;
        try {
            r = src.fetch();
        } catch (Throwable t) {
            r = null;
        }
        boolean ok = r != null && r.gold24 > 0 && r.silver > 0
                && !Double.isNaN(r.gold24) && !Double.isInfinite(r.gold24)
                && !Double.isNaN(r.silver) && !Double.isInfinite(r.silver);

        if (ok) {
            double gold21 = r.gold24 * 21.0 / 24.0;
            if (gold21 > 0) {
                d.state = State.REFRESHED;
                d.known = true;
                d.gold21 = gold21;
                d.silver = r.silver;
                d.at = now;
                if (r.bid > 0) {
                    double diff = Math.abs(r.bid - r.gold24) / r.bid;
                    if (diff > MISMATCH) {
                        d.warn = true;
                        d.note = "في فرق بين المصدرين أكبر من ٢٪ — راجع السعر قبل ما تعتمد النتيجة.";
                    }
                }
                Cached nc = new Cached();
                nc.gold21 = gold21;
                nc.silver = r.silver;
                nc.at = now;
                store.saveCache(nc);
                return d;
            }
        }

        if (cacheOk) {
            d.state = State.CACHE_STALE;
            d.fromCache = true;
            d.stale = true;
            d.known = true;
            d.gold21 = c.gold21;
            d.silver = c.silver;
            d.at = c.at;
            return d;
        }

        d.state = State.NO_PRICE;
        return d;
    }
}
