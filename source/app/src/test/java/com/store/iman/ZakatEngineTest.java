package com.store.iman;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * كل حالات الزكاة من الملف zakat_cases.csv (٦٦ حالة، كلها آلية):
 * ٤٧ حالة محرك · ١١ حالة تحليل مدخلات · ٨ حالات أسعار بمصدر وساعة ومخزن وهميين.
 * كله على JVM عادية — مفيش أندرويد ولا شبكة.
 */
public class ZakatEngineTest {

    private static final long NOW = 1767000000000L;

    @Test
    public void engineCases() throws Exception {
        run("engine", 40);
    }

    @Test
    public void parseCases() throws Exception {
        run("parse", 8);
    }

    @Test
    public void priceCases() throws Exception {
        run("price", 8);
    }

    private void run(String layer, int min) throws Exception {
        List<String[]> rows = load();
        String[] head = rows.get(0);
        List<String> failures = new ArrayList<String>();
        int checked = 0;
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (!layer.equals(get(head, r, "layer"))) continue;
            checked++;
            String id = get(head, r, "id");
            List<String> bad = new ArrayList<String>();
            if ("parse".equals(layer)) checkParse(r, head, bad);
            else if ("price".equals(layer)) checkPrice(r, head, bad);
            else checkEngine(r, head, bad);
            if (!bad.isEmpty()) failures.add(id + " → " + bad);
        }
        assertTrue("عدد حالات " + layer + " أقل من المتوقع: " + checked, checked >= min);
        assertTrue("حالات فشلت (" + layer + "):\n" + join(failures), failures.isEmpty());
    }

    private static List<String[]> load() throws Exception {
        InputStream in = ZakatEngineTest.class.getResourceAsStream("/zakat_cases.csv");
        assertTrue("ملف الحالات مش موجود في test/resources", in != null);
        List<String[]> rows = new ArrayList<String[]>();
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String line;
        while ((line = br.readLine()) != null) {
            if (line.trim().isEmpty()) continue;
            rows.add(line.split(",", -1));
        }
        br.close();
        assertTrue("ملف الحالات فاضي", rows.size() > 60);
        return rows;
    }

    private static void checkEngine(String[] r, String[] head, List<String> bad) {
        Zakat.Result res = ZakatEngine.compute(input(r, head));
        String st = get(head, r, "expect_state");
        if (!st.isEmpty() && !st.equals(res.state.name()))
            bad.add("state متوقع " + st + " وطلع " + res.state.name() + " (" + res.problem + ")");
        String re = get(head, r, "expect_reached");
        if (!re.isEmpty() && Boolean.parseBoolean(re) != res.reached)
            bad.add("reached متوقع " + re + " وطلع " + res.reached);
        String du = get(head, r, "expect_due");
        if (!du.isEmpty() && Boolean.parseBoolean(du) != res.due)
            bad.add("due متوقع " + du + " وطلع " + res.due);
        String z = get(head, r, "expect_zakat");
        if (!z.isEmpty() && Math.abs(Double.parseDouble(z) - res.zakat) > 0.0001)
            bad.add("zakat متوقع " + z + " وطلع " + res.zakat);
        String az = get(head, r, "expect_alt_zakat");
        if (!az.isEmpty() && Math.abs(Double.parseDouble(az) - res.altZakat) > 0.0001)
            bad.add("altZakat متوقع " + az + " وطلع " + res.altZakat);
        String ng = get(head, r, "expect_nisab_gold");
        if (!ng.isEmpty() && Math.abs(Double.parseDouble(ng) - res.nisabGold) > 0.01)
            bad.add("nisabGold متوقع " + ng + " وطلع " + res.nisabGold);
        String ns = get(head, r, "expect_nisab_silver");
        if (!ns.isEmpty() && Math.abs(Double.parseDouble(ns) - res.nisabSilver) > 0.01)
            bad.add("nisabSilver متوقع " + ns + " وطلع " + res.nisabSilver);
    }

    private static void checkParse(String[] r, String[] head, List<String> bad) {
        String txt = get(head, r, "input_text");
        String exp = get(head, r, "expect_parse");
        Zakat.Parsed p = Zakat.parseAmount(txt);
        if ("EMPTY".equals(exp)) {
            if (!p.empty) bad.add("متوقع فاضي");
        } else if ("ERR".equals(exp)) {
            if (p.error == null) bad.add("متوقع رفض وطلع " + p.value);
        } else if ("WARN".equals(exp)) {
            if (!p.warning || p.error != null)
                bad.add("متوقع تحذير وطلع " + (p.error == null ? String.valueOf(p.value) : p.error));
        } else if (exp.startsWith("OK:")) {
            double want = Double.parseDouble(exp.substring(3));
            if (p.error != null) bad.add("متوقع قبول وطلع رفض: " + p.error);
            else if (Math.abs(p.value - want) > 0.0000001) bad.add("متوقع " + want + " وطلع " + p.value);
        }
    }

    private static void checkPrice(String[] r, String[] head, List<String> bad) {
        final boolean fails = "true".equals(get(head, r, "source_fails"));
        final double g24 = d(get(head, r, "price_gold24"));
        final double slv = d(get(head, r, "price_silver"));
        final double bid = d(get(head, r, "price_bid"));
        ZakatPriceFeed.Source src = new ZakatPriceFeed.Source() {
            @Override
            public ZakatPriceFeed.Rates fetch() throws Exception {
                if (fails) throw new Exception("network down");
                ZakatPriceFeed.Rates rt = new ZakatPriceFeed.Rates();
                rt.gold24 = g24;
                rt.silver = slv;
                rt.bid = bid;
                return rt;
            }
        };
        ZakatPriceFeed.Clock clock = new ZakatPriceFeed.Clock() {
            @Override
            public long now() {
                return NOW;
            }
        };
        final ZakatPriceFeed.Cached cache = new ZakatPriceFeed.Cached();
        cache.gold21 = d(get(head, r, "cache_gold21"));
        cache.silver = d(get(head, r, "cache_silver"));
        cache.at = NOW - (long) (d(get(head, r, "cache_age_h")) * 3600000L);
        final ZakatPriceFeed.Manual man = new ZakatPriceFeed.Manual();
        man.gold21 = d(get(head, r, "manual_gold21"));
        man.silver = d(get(head, r, "manual_silver"));
        ZakatPriceFeed.Store store = new ZakatPriceFeed.Store() {
            @Override
            public ZakatPriceFeed.Cached loadCache() {
                return cache;
            }

            @Override
            public void saveCache(ZakatPriceFeed.Cached c) {
                cache.gold21 = c.gold21;
                cache.silver = c.silver;
                cache.at = c.at;
            }

            @Override
            public ZakatPriceFeed.Manual loadManual() {
                return man;
            }

            @Override
            public void saveManual(ZakatPriceFeed.Manual m) {
                man.gold21 = m.gold21;
                man.silver = m.silver;
            }

            @Override
            public void clearManual() {
                man.gold21 = 0;
                man.silver = 0;
            }
        };
        ZakatPriceFeed.Decision dec = ZakatPriceFeed.resolve(src, clock, store);

        String st = get(head, r, "expect_price_state");
        if (!st.isEmpty() && !st.equals(dec.state.name()))
            bad.add("price state متوقع " + st + " وطلع " + dec.state.name());
        String w = get(head, r, "expect_price_warn");
        if (!w.isEmpty() && Boolean.parseBoolean(w) != dec.warn)
            bad.add("warn متوقع " + w + " وطلع " + dec.warn);
        String g = get(head, r, "expect_price_gold21");
        if (!g.isEmpty() && Math.abs(Double.parseDouble(g) - dec.gold21) > 0.05)
            bad.add("gold21 متوقع " + g + " وطلع " + dec.gold21);
    }

    private static Zakat.Input input(String[] r, String[] head) {
        Zakat.Input in = new Zakat.Input();
        in.cash = d(get(head, r, "cash"));
        in.bank = d(get(head, r, "bank"));
        in.wallets = d(get(head, r, "wallets"));
        in.deposits = d(get(head, r, "deposits"));
        in.receivables = d(get(head, r, "receivables"));
        in.debts = d(get(head, r, "debts"));
        in.basis = "GOLD".equals(get(head, r, "basis")) ? Zakat.Basis.GOLD : Zakat.Basis.SILVER;
        in.goldGrams = d(get(head, r, "gold_grams"));
        int k = (int) d(get(head, r, "karat"));
        in.karat = k == 0 ? Zakat.DEFAULT_KARAT : k;
        String purpose = get(head, r, "purpose");
        in.purpose = "ADORNMENT".equals(purpose) ? Zakat.Purpose.ADORNMENT
                : ("TRADE".equals(purpose) ? Zakat.Purpose.TRADE : Zakat.Purpose.SAVINGS);
        in.silverGrams = d(get(head, r, "silver_grams"));
        in.silverPurity = get(head, r, "silver_purity").isEmpty() ? 100.0 : d(get(head, r, "silver_purity"));
        in.goldPrice21 = d(get(head, r, "gold_price21"));
        in.silverPrice = d(get(head, r, "silver_price"));
        in.hawlKnown = "true".equals(get(head, r, "hawl_known"));
        in.hawlPassed = "true".equals(get(head, r, "hawl_passed"));
        in.jewelryView = "HANAFI".equals(get(head, r, "jewelry_view"))
                ? Zakat.JewelryView.HANAFI : Zakat.JewelryView.JUMHUR;
        return in;
    }

    private static String get(String[] head, String[] r, String key) {
        for (int i = 0; i < head.length; i++) if (head[i].equals(key)) return i < r.length ? r[i].trim() : "";
        return "";
    }

    private static double d(String s) {
        if (s == null || s.isEmpty()) return 0;
        return Double.parseDouble(s);
    }

    private static String join(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String s : items) sb.append("\n  - ").append(s);
        return sb.toString();
    }
}
