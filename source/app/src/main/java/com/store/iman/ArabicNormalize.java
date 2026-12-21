package com.store.iman;

/**
 * تطبيع عربي موحّد للبحث: نفس القواعد اللي بيتبني بيها النص المطبّع اللي في الـFTS،
 * وبتتطبّق على كلمة البحث بنفس الشكل.
 *
 * القواعد (زي search_normalization في ملف البيانات): شيل U+0610–061A و U+064B–065F
 * و U+0670 و U+06D6–06ED و U+0640، بعدين أ/إ/آ/ٱ ← ا، ى ← ي، ة ← ه، وأي حاجة
 * بره نطاق U+0600–U+06FF وبره الأرقام تتحول لمسافة، والمسافات الزايدة تتشال.
 * زيادة على المواصفة: علامات الترقيم العربية (، ؛ ؟ ٪ … ۔) بتتحول مسافة كمان،
 * وإلا الكلمة الملزوقة في فاصلة (٩٩٪ من الأحاديث) مش هتلاقيها.
 */
public class ArabicNormalize {

    private ArabicNormalize() {
    }

    /** النص المطبّع بس. */
    public static String normalize(String in) {
        return normalizeWithMap(in, null);
    }

    /**
     * النص المطبّع + خريطة بتربط كل حرف مطبّع بمكانه في النص الأصلي
     * (بتتستخدم في تظليل الكلمة في النص اللي فيه تشكيل).
     */
    public static String normalizeWithMap(String in, int[] mapOut) {
        if (in == null) in = "";
        StringBuilder sb = new StringBuilder(in.length());
        int[] map = new int[in.length() + 1];
        int n = 0;
        boolean lastSpace = true;

        for (int i = 0; i < in.length(); i++) {
            char c = in.charAt(i);

            if (c == 0x0640) continue;                       // تطويل
            if (c >= 0x0610 && c <= 0x061A) continue;        // علامات
            if (c >= 0x064B && c <= 0x065F) continue;        // تشكيل
            if (c == 0x0670) continue;                       // ألف خنجرية
            if (c >= 0x06D6 && c <= 0x06ED) continue;        // علامات قرآنية

            char m = c;
            if (c == 0x0623 || c == 0x0625 || c == 0x0622 || c == 0x0671) m = 0x0627; // أ إ آ ٱ ← ا
            else if (c == 0x0649) m = 0x064A;                                          // ى ← ي
            else if (c == 0x0629) m = 0x0647;                                          // ة ← ه

            boolean inBlock = (m >= 0x0600 && m <= 0x06FF);
            boolean digit = (m >= 0x0030 && m <= 0x0039);
            // علامات الترقيم العربية بتتحول مسافة: لو سيبناها ملزوقة بالكلمة
            // (زي «الصلاة،») البحث عن «الصلاة» مش هيلاقيها — وده بيحصل في ٩٩٪ من الأحاديث.
            boolean punct = m == 0x060C || m == 0x061B || m == 0x061F
                    || (m >= 0x066A && m <= 0x066D) || m == 0x06D4;

            if (!(inBlock && !punct) && !digit) {
                if (!lastSpace) {
                    sb.append(' ');
                    map[n++] = i;
                    lastSpace = true;
                }
                continue;
            }
            sb.append(m);
            map[n++] = i;
            lastSpace = false;
        }

        int len = sb.length();
        while (len > 0 && sb.charAt(len - 1) == ' ') len--;
        sb.setLength(len);

        if (mapOut != null) System.arraycopy(map, 0, mapOut, 0, Math.min(mapOut.length, len));
        return sb.toString();
    }

    /** كلمات البحث بعد التطبيع، من غير الفاضي. */
    public static String[] terms(String query) {
        String norm = normalize(query);
        if (norm.isEmpty()) return new String[0];
        String[] parts = norm.split(" ");
        int count = 0;
        for (String p : parts) if (!p.isEmpty()) count++;
        String[] out = new String[count];
        int j = 0;
        for (String p : parts) if (!p.isEmpty()) out[j++] = p;
        return out;
    }

    /**
     * تعبير MATCH آمن لـFTS4. الكلمات بتتفصل بمسافة، وده معناه AND في صيغة FTS4.
     * (كلمة AND المكتوبة صريحة مش بتشتغل على SQLite بتاع أندرويد — بتتعامل ككلمة بحث.)
     */
    public static String matchExpression(String[] terms) {
        StringBuilder sb = new StringBuilder();
        for (String t : terms) {
            String clean = t.replace("\"", "").replace("*", "").replace("-", "");
            if (clean.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append('"').append(clean).append('"');
        }
        return sb.toString();
    }
}
