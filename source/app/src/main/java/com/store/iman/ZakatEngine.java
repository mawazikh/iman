package com.store.iman;

/**
 * محرك حساب الزكاة — كل الأرقام هنا، والشاشات بتعرض بس.
 * نقي من أندرويد عشان الاختبارات تشتغل على JVM.
 *
 * المنهج (موثّق في مستند التصور):
 * - صافي المال = النقد + الأرصدة + المحافظ + الودائع + فلوس ليك عند الناس + قيمة الذهب
 *   + قيمة الفضة − الديون. دار الإفتاء ١٥٩٢٨ (المختار: الدين يستغرق النصاب يمنع الوجوب ويُزكى الفاضل).
 * - النصاب = ٨٥ جم × سعر جرام عيار ٢١، أو ٥٩٥ جم × سعر جرام الفضة. ١٦٨٢٧ · ٢٢٤٨٤ · ٢٠٥٥.
 * - الزكاة = الصافي × ٢٫٥٪ بعد بلوغ النصاب وحولان الحول. ١٦٨٢٧.
 * - حُلي الزينة: الرأيان بيتحسبوا مع بعض — الجمهور (لا تجب) والحنفية (تجب). ٢٢٤٨٤ · مركز فتوى الأزهر.
 */
public class ZakatEngine {

    private ZakatEngine() {
    }

    public static Zakat.Result compute(Zakat.Input in) {
        Zakat.Result r = new Zakat.Result();
        if (in == null) {
            r.state = Zakat.State.INVALID;
            r.problem = "مفيش بيانات.";
            return r;
        }
        r.basis = in.basis == null ? Zakat.Basis.SILVER : in.basis;
        r.purpose = in.purpose == null ? Zakat.Purpose.SAVINGS : in.purpose;
        r.jewelryView = in.jewelryView == null ? Zakat.JewelryView.JUMHUR : in.jewelryView;

        if (in.cash < 0 || in.bank < 0 || in.wallets < 0 || in.deposits < 0
                || in.receivables < 0 || in.debts < 0 || in.goldGrams < 0
                || in.silverGrams < 0 || in.goldPrice21 < 0 || in.silverPrice < 0) {
            r.state = Zakat.State.INVALID;
            r.problem = "في رقم سالب. اكتب كل المبالغ بالموجب.";
            return r;
        }
        if (in.goldGrams > 0 && !Zakat.karatAllowed(in.karat)) {
            r.state = Zakat.State.INVALID;
            r.problem = "العيار لازم يكون واحد من: ٢٤ أو ٢٢ أو ٢١ أو ١٨ أو ١٤.";
            return r;
        }
        if (in.silverPurity < 0 || in.silverPurity > 100) {
            r.state = Zakat.State.INVALID;
            r.problem = "نسبة نقاء الفضة بين ٠ و١٠٠.";
            return r;
        }

        r.inCash = in.cash;
        r.inBank = in.bank;
        r.inWallets = in.wallets;
        r.inDeposits = in.deposits;
        r.inReceivables = in.receivables;
        r.inDebts = in.debts;
        r.inGoldGrams = in.goldGrams;
        r.inSilverGrams = in.silverGrams;
        r.inSilverPurity = in.silverPurity;
        r.inKarat = in.karat;
        r.inGoldPrice21 = in.goldPrice21;
        r.inSilverPrice = in.silverPrice;

        r.hasGold = in.goldGrams > 0;
        r.hasSilver = in.silverGrams > 0;

        if (r.hasGold) {
            r.goldEquiv21 = Zakat.equivalent21(in.goldGrams, in.karat);
            if (in.goldPrice21 > 0) {
                r.goldValue = in.goldGrams * Zakat.gramPriceForKarat(in.goldPrice21, in.karat);
            }
        }
        if (r.hasSilver) {
            r.silverPure = in.silverGrams * in.silverPurity / 100.0;
            if (in.silverPrice > 0) {
                r.silverValue = r.silverPure * in.silverPrice;
            }
        }

        boolean jewelry = r.hasGold && r.purpose == Zakat.Purpose.ADORNMENT;
        if (jewelry && r.jewelryView != Zakat.JewelryView.HANAFI) {
            r.jewelryExcluded = r.goldValue;
        }

        r.gross = in.cash + in.bank + in.wallets + in.deposits + in.receivables
                + r.goldValue + r.silverValue - r.jewelryExcluded;
        r.net = r.gross - in.debts;

        boolean goldKnown = in.goldPrice21 > 0;
        boolean silverKnown = in.silverPrice > 0;
        if (!goldKnown || !silverKnown) {
            r.state = Zakat.State.NO_PRICE;
            if (!goldKnown && !silverKnown) {
                r.problem = "مفيش سعر لجرام الذهب ولا الفضة، فمش ممكن نحسب النصاب.";
            } else if (!goldKnown) {
                r.problem = "مفيش سعر لجرام الذهب، فمش ممكن نحسب نصاب الذهب.";
            } else {
                r.problem = "مفيش سعر لجرام الفضة، فمش ممكن نحسب نصاب الفضة.";
            }
            return r;
        }

        r.nisabGold = Zakat.GOLD_NISAB_GRAMS * in.goldPrice21;
        r.nisabSilver = Zakat.SILVER_NISAB_GRAMS * in.silverPrice;
        r.nisab = r.basis == Zakat.Basis.GOLD ? r.nisabGold : r.nisabSilver;
        r.nisabKnown = true;

        if (r.net <= 0) {
            r.state = Zakat.State.NET_ZERO;
            // لو السبب إن حُلي الزينة اتستبعدت (رأي الجمهور) لازم الرسالة تقول كده —
            // «الديون أكبر من الأموال» غلط في الحالة دي.
            r.problem = r.jewelryExcluded > 0
                    ? "حُلي الزينة مستبعدة (رأي الجمهور) — مفيش مال زكوي باقي. على رأي الحنفية بتُحسب."
                    : "صافي المال صفر أو أقل (الديون أكبر من الأموال).";
            return r;
        }

        r.reached = r.net >= r.nisab;
        r.hawlPassed = in.hawlKnown && in.hawlPassed;

        if (r.reached && r.hawlPassed) {
            r.state = Zakat.State.DUE;
            r.due = true;
            r.zakatExact = r.net * Zakat.RATE;
            r.zakat = Math.ceil(r.zakatExact);
        } else if (r.reached) {
            r.state = Zakat.State.NO_HAWL;
            r.problem = "المال بلغ النصاب، بس الحول لسه ماكمّلش.";
        } else {
            r.state = Zakat.State.BELOW_NISAB;
            r.problem = null;
        }

        if (jewelry) {
            r.altKnown = true;
            double otherNet = r.gross + r.jewelryExcluded - in.debts;
            r.altZakat = (otherNet >= r.nisab && r.hawlPassed) ? Math.ceil(otherNet * Zakat.RATE) : 0;
        }
        return r;
    }
}
