package com.store.iman;

/** أرقام عربية-هندية (٠١٢٣٤٥٦٧٨٩) — التطبيق كله بيعرض أرقامه كده. */
public class ArabicNum {

    private static final char[] DIGITS =
            {'\u0660', '\u0661', '\u0662', '\u0663', '\u0664',
             '\u0665', '\u0666', '\u0667', '\u0668', '\u0669'};

    private ArabicNum() {
    }

    /** رقم بكسر عشري واحد: ٣٫١ — وبيشيل «٫٠» لو الرقم صحيح. */
    public static String of(double v) {
        String s = String.format(java.util.Locale.US, "%.1f", v);
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') sb.append(DIGITS[c - '0']);
            else if (c == '.') sb.append('\u066B');
            else sb.append(c);
        }
        return sb.toString();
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
