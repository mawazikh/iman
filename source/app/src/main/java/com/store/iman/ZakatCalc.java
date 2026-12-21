package com.store.iman;

/**
 * حساب الزكاة: كل الأرقام هنا، والشاشة بتعرض بس.
 *
 * القاعدة: صافي المال = النقد + فلوس ليك عند الناس + قيمة الذهب + قيمة الفضة − الديون اللي حلّ أجلها.
 * النصاب = ٨٥ جرام ذهب أو ٥٩٥ جرام فضة بسعر الجرام اللي المستخدم بيدخله (مش رقم يكتبه من عنده).
 * لو الصافي بلغ النصاب: الزكاة ٢٫٥٪، وبتتقرّب لفوق لأقرب جنيه (الزكاة بتُخرج بالتقريب لفوق احتياطًا).
 */
public class ZakatCalc {

    public static final double GOLD_NISAB_GRAMS = 85.0;
    public static final double SILVER_NISAB_GRAMS = 595.0;
    public static final double RATE = 0.025;

    /** أساس النصاب: ذهب أو فضة. الفضة نصابها أقل، فهي الأحوط والأرحم للفقراء. */
    public enum Basis {GOLD, SILVER}

    public static class Result {
        public double cash, receivables, goldGrams, goldPrice, silverGrams, silverPrice, debtsDue;
        public double goldValue, silverValue, total, nisab;
        public Basis basis = Basis.SILVER;
        /** false لو مفيش سعر للجرام فمش ممكن نعرف النصاب. */
        public boolean nisabKnown;
        /** true لو الصافي بلغ النصاب. */
        public boolean due;
        /** الزكاة المستحقة بعد التقريب لفوق (٠ لو مش واجبة). */
        public double zakat;
        /** سبب عدم الحساب، أو null لو الحساب تمام. */
        public String problem;
    }

    private ZakatCalc() {
    }

    public static Result compute(double cash, double receivables,
                                 double goldGrams, double goldPrice,
                                 double silverGrams, double silverPrice,
                                 double debtsDue, Basis basis) {
        Result r = new Result();
        r.cash = Math.max(0, cash);
        r.receivables = Math.max(0, receivables);
        r.goldGrams = Math.max(0, goldGrams);
        r.goldPrice = Math.max(0, goldPrice);
        r.silverGrams = Math.max(0, silverGrams);
        r.silverPrice = Math.max(0, silverPrice);
        r.debtsDue = Math.max(0, debtsDue);
        r.basis = basis == null ? Basis.SILVER : basis;

        r.goldValue = r.goldGrams * r.goldPrice;
        r.silverValue = r.silverGrams * r.silverPrice;
        r.total = r.cash + r.receivables + r.goldValue + r.silverValue - r.debtsDue;

        double price = r.basis == Basis.GOLD ? r.goldPrice : r.silverPrice;
        double grams = r.basis == Basis.GOLD ? GOLD_NISAB_GRAMS : SILVER_NISAB_GRAMS;
        r.nisab = price * grams;
        r.nisabKnown = price > 0;

        if (!r.nisabKnown) {
            r.problem = r.basis == Basis.GOLD
                    ? "اكتب سعر جرام الذهب عشان نحسب النصاب."
                    : "اكتب سعر جرام الفضة عشان نحسب النصاب.";
            return r;
        }
        if (r.total <= 0) {
            r.problem = "صافي مالك صفر أو أقل (الديون اللي حلّ أجلها أكبر من أموالك).";
            return r;
        }
        r.due = r.total >= r.nisab;
        r.zakat = r.due ? Math.ceil(r.total * RATE) : 0;
        return r;
    }
}
