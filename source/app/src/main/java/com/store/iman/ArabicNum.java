package com.store.iman;

/** أرقام عربية-هندية (٠١٢٣٤٥٦٧٨٩) — التطبيق كله بيعرض أرقامه كده. */
public class ArabicNum {

    private static final char[] DIGITS =
            {'\u0660', '\u0661', '\u0662', '\u0663', '\u0664',
             '\u0665', '\u0666', '\u0667', '\u0668', '\u0669'};

    private ArabicNum() {
    }

    public static String of(int n) {
        String s = String.valueOf(Math.abs(n));
        StringBuilder sb = new StringBuilder(s.length() + 1);
        if (n < 0) sb.append('-');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? DIGITS[c - '0'] : c);
        }
        return sb.toString();
    }
}
