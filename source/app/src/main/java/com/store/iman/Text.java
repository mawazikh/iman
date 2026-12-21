package com.store.iman;

import java.util.Calendar;
import java.util.TimeZone;

/** أدوات نص عربي: أرقام عربية-هندية وتنسيق الوقت. */
public class Text {

    private static final char[] AR_DIGITS = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};

    /** يحوّل الأرقام اللاتينية داخل النص إلى أرقام عربية-هندية. */
    public static String ar(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                sb.append(AR_DIGITS[c - '0']);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String num(int n) {
        return ar(String.valueOf(n));
    }

    /** "٥:١٢ ص" */
    public static String time(long millis, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(millis + 30000L);
        int hour = c.get(Calendar.HOUR);
        int minute = c.get(Calendar.MINUTE);
        if (hour == 0) hour = 12;
        String suffix = c.get(Calendar.AM_PM) == Calendar.AM ? "ص" : "م";
        return num(hour) + ":" + ar(two(minute)) + " " + suffix;
    }

    /** الساعة الحالية "١٠:٥٨ م" من غير تقريب للدقيقة اللي بعدها. */
    public static String clock(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int hour = c.get(Calendar.HOUR);
        int minute = c.get(Calendar.MINUTE);
        if (hour == 0) hour = 12;
        String suffix = c.get(Calendar.AM_PM) == Calendar.AM ? "ص" : "م";
        return num(hour) + ":" + ar(two(minute)) + " " + suffix;
    }

    /** "١ ساعة و٢٣ دقيقة" */
    public static String duration(long millis) {
        long totalMinutes = Math.max(0, millis) / 60000L;
        long h = totalMinutes / 60;
        long m = totalMinutes % 60;
        StringBuilder sb = new StringBuilder();
        if (h > 0) {
            sb.append(num((int) h)).append(h == 1 ? " ساعة" : (h == 2 ? " ساعتان" : (h <= 10 ? " ساعات" : " ساعة")));
        }
        if (m > 0 || h == 0) {
            if (sb.length() > 0) sb.append(" و");
            sb.append(num((int) m)).append(m == 1 ? " دقيقة" : (m == 2 ? " دقيقتان" : (m <= 10 ? " دقائق" : " دقيقة")));
        }
        return sb.toString();
    }


    /** يحوّل الأرقام العربية-الهندية إلى لاتينية (لقراءة إدخال المستخدم). */
    public static String plain(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int idx = -1;
            for (int k = 0; k < AR_DIGITS.length; k++) {
                if (AR_DIGITS[k] == c) { idx = k; break; }
            }
            if (idx >= 0) {
                sb.append((char) ('0' + idx));
            } else if (c == '\u066B' || c == '\u060C' || c == ',') {
                sb.append('.');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** مدة بعيدة: "٢٥ يوم" لو أكتر من يومين، وإلا "٣ ساعات و٢٠ دقيقة". */
    public static String span(long millis) {
        long days = (Math.max(0, millis) + 86399999L) / 86400000L;
        if (days >= 2) {
            return num((int) days) + " يوم";
        }
        return duration(millis);
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }
}
