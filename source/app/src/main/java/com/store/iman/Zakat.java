package com.store.iman;

/**
 * الزكاة: الثوابت والنماذج وتحليل المدخلات. مفيش أي اعتماد على أندرويد هنا،
 * عشان المحرك يتختبر على JVM عادية.
 *
 * المصادر الشرعية للأرقام دي (كلها موثّقة في مستند التصور):
 * - النصاب: ٨٥ جم ذهب عيار ٢١ أو ما يساويه من العيارات، أو ٥٩٥ جم فضة.
 *   دار الإفتاء المصرية ١٦٨٢٧ و٢٢٤٨٤ · إسلام ويب ٢٠٥٥ · وزارة الأوقاف المصرية.
 * - النسبة: ربع العشر ٢٫٥٪. دار الإفتاء ١٦٨٢٧.
 */
public class Zakat {

    /** نصاب الذهب بالجرام من عيار ٢١ — دار الإفتاء ١٦٨٢٧ و٢٢٤٨٤. */
    public static final double GOLD_NISAB_GRAMS = 85.0;
    /** نصاب الفضة بالجرام الخالص — إسلام ويب ٢٠٥٥ ووزارة الأوقاف. */
    public static final double SILVER_NISAB_GRAMS = 595.0;
    /** ربع العشر — دار الإفتاء ١٦٨٢٧. */
    public static final double RATE = 0.025;
    /** عدد جرامات الأونصة — تحويل حسابي لسعر السوق. */
    public static final double OUNCE_GRAMS = 31.1034768;

    public static final int[] KARATS = {24, 22, 21, 18, 14};
    public static final int DEFAULT_KARAT = 21;

    /** سقف الرقم اللي بنقبله قبل ما ننبّه إنه كبير غير منطقي. */
    public static final double HUGE_AMOUNT = 1000000000.0;

    /** أساس النصاب: الفضة افتراضيًا (نصابها أقل، فهي الأحوط) — قرار المستخدم. */
    public enum Basis {GOLD, SILVER}

    /** الغرض من الذهب — بيغيّر الحكم في الحُلي. */
    public enum Purpose {ADORNMENT, SAVINGS, TRADE}

    /** رأي فقهي في زكاة حُلي الزينة: الجمهور (لا تجب) أو الحنفية (تجب). */
    public enum JewelryView {JUMHUR, HANAFI}

    /** حالة النتيجة — بتتختبر في كل الحالات. */
    public enum State {
        DUE,          // بلغ النصاب وحال الحول → الزكاة واجبة
        BELOW_NISAB,  // تحت النصاب
        NO_HAWL,      // بلغ النصاب والحول لم يكتمل
        NO_PRICE,     // مفيش سعر → مش ممكن نعرف النصاب
        NET_ZERO,     // صافي المال صفر أو أقل
        INVALID       // مدخل غير صالح
    }

    public static class Input {
        public double cash, bank, wallets, deposits, receivables, debts;
        public Basis basis = Basis.SILVER;

        public double goldGrams;
        public int karat = DEFAULT_KARAT;
        public Purpose purpose = Purpose.SAVINGS;

        public double silverGrams, silverPurity = 100.0;

        /** سعر جرام عيار ٢١ بالجنيه، وسعر جرام الفضة الخالصة بالجنيه. */
        public double goldPrice21, silverPrice;

        public boolean hawlKnown, hawlPassed;
        /** باقي كام يوم على الحول — للعرض بس (-١ يعني مش محسوب). */
        public int hawlRemainingDays = -1;

        public JewelryView jewelryView = JewelryView.JUMHUR;
    }

    public static class Result {
        public State state = State.INVALID;
        /** رسالة للمستخدم عند الحاجة، أو null. */
        public String problem;

        public boolean hasGold, hasSilver;
        public double goldEquiv21, goldValue, silverPure, silverValue, jewelryExcluded;

        public double gross, net;

        public boolean nisabKnown;
        public double nisabGold, nisabSilver, nisab;
        public Basis basis = Basis.SILVER;

        public boolean reached, hawlPassed, due;
        public double zakatExact, zakat;

        /** الرأي الآخر في حُلي الزينة. */
        public boolean altKnown;
        public double altZakat;

        public Purpose purpose = Purpose.SAVINGS;
        public JewelryView jewelryView = JewelryView.JUMHUR;

        /** المدخلات كما دخلت المحرك — الشاشة بتعرضها من هنا، مش بتحسبها. */
        public double inCash, inBank, inWallets, inDeposits, inReceivables, inDebts;
        public double inGoldGrams, inSilverGrams, inSilverPurity;
        public int inKarat = DEFAULT_KARAT;
        public double inGoldPrice21, inSilverPrice;
    }

    /** نتيجة تحليل خانة رقمية. */
    public static class Parsed {
        public double value;
        public String error;
        public boolean warning;
        public boolean empty;
    }

    private Zakat() {
    }

    public static boolean karatAllowed(int karat) {
        for (int k : KARATS) {
            if (k == karat) return true;
        }
        return false;
    }

    /**
     * سعر جرام أي عيار من سعر عيار ٢١: سعر عيار ٢٤ = سعر ٢١ × ٢٤ ÷ ٢١،
     * وسعر العيار = سعر ٢٤ × العيار ÷ ٢٤ — فالنتيجة سعر ٢١ × العيار ÷ ٢١.
     */
    public static double gramPriceForKarat(double price21, int karat) {
        return price21 * karat / 21.0;
    }

    /** مكافئ الوزن بعيار ٢١ — نص ٢٢٤٨٤: «أو ما يساويه من العيارات الأخرى». */
    public static double equivalent21(double grams, int karat) {
        return grams * karat / 21.0;
    }

    /**
     * تحليل خانة رقمية: بيقبل الأرقام العربية-الهندية والفاصلة العشرية العربية (٫)
     * أو النقطة، والفاصلة العادية كفاصل آلاف. ويرفض الحروف والسالب والفاصلة العُليا (٬).
     */
    public static Parsed parseAmount(String raw) {
        Parsed p = new Parsed();
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            p.empty = true;
            p.value = 0;
            return p;
        }
        if (s.indexOf('\u066C') >= 0) {
            p.error = "شيل فاصل الآلاف (٬) واكتب الرقم متصل.";
            return p;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') {
                sb.append((char) ('0' + (c - '\u0660')));
            } else if (c == '\u066B') {
                sb.append('.');
            } else {
                sb.append(c);
            }
        }
        String t = sb.toString();
        if (t.indexOf('-') >= 0 || t.indexOf('\u2212') >= 0) {
            p.error = "المبلغ لازم يكون بالموجب.";
            return p;
        }
        if (t.indexOf(',') >= 0) {
            if (!t.matches("\\d{1,3}(,\\d{3})+(\\.\\d+)?")) {
                p.error = "الفاصلة للآلاف بس. اكتب الكسر العشري بنقطة.";
                return p;
            }
            t = t.replace(",", "");
        }
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || c == '.';
            if (!ok) {
                p.error = "اكتب رقمًا من غير حروف.";
                return p;
            }
        }
        double v;
        try {
            v = Double.parseDouble(t);
        } catch (Exception e) {
            p.error = "الرقم مش مقروء. راجعه.";
            return p;
        }
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            p.error = "الرقم كبير أوي.";
            return p;
        }
        if (v > HUGE_AMOUNT) {
            p.warning = true;
        }
        p.value = v;
        return p;
    }
}
