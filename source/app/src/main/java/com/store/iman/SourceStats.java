package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * عدّاد المحاولات والنجاح لكل مصدر صوت (الأساسي والبدائل) عشان نعرف مين بيسقط.
 * العدّ في الذاكرة (رخيص، بيتنادى مع كل آية)، والتفريغ للقرص عند إيقاف التشغيل.
 */
public class SourceStats {

    /** اسم المصدر الأساسي في العدّاد. */
    public static final String PRIMARY = "الأساسي";

    private static final String STORE = "quran_source_stats";

    private static final Map<String, long[]> mem = new LinkedHashMap<String, long[]>();

    private static long[] row(String source) {
        String key = source == null || source.length() == 0 ? "غير معروف" : source;
        long[] v = mem.get(key);
        if (v == null) {
            v = new long[2];
            mem.put(key, v);
        }
        return v;
    }

    /** محاولة تشغيل من المصدر ده. */
    public static synchronized void attempt(String source) {
        row(source)[0]++;
    }

    /** تشغيل نجح فعلًا (الصوت بدأ) من المصدر ده. */
    public static synchronized void ok(String source) {
        row(source)[1]++;
    }

    /** {المحاولات، النجاح} لمصدر واحد. */
    public static synchronized long[] get(String source) {
        long[] v = mem.get(source == null || source.length() == 0 ? "غير معروف" : source);
        return v == null ? new long[]{0, 0} : new long[]{v[0], v[1]};
    }

    /** كل المصادر اللي اتجرّبت في الجلسة دي. */
    public static synchronized Map<String, long[]> all() {
        return new LinkedHashMap<String, long[]>(mem);
    }

    /** نص مختصر: «المصدر: نجاح/محاولات». */
    public static synchronized String summary() {
        if (mem.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, long[]> e : mem.entrySet()) {
            if (b.length() > 0) b.append(" · ");
            b.append(e.getKey()).append(" ").append(e.getValue()[1]).append('/').append(e.getValue()[0]);
        }
        return b.toString();
    }

    /** فيه مصدر أساسي فشل في الجلسة دي؟ */
    public static synchronized boolean hadFailover() {
        for (Map.Entry<String, long[]> e : mem.entrySet()) {
            if (!PRIMARY.equals(e.getKey()) && e.getValue()[0] > 0) return true;
        }
        return false;
    }

    /** يحفظ عدّادات الجلسة على القرص (بيتجمع مع اللي محفوظ قبل كده). */
    public static synchronized void flush(Context c) {
        if (c == null || mem.isEmpty()) return;
        try {
            SharedPreferences p = c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            SharedPreferences.Editor e = p.edit();
            for (Map.Entry<String, long[]> en : mem.entrySet()) {
                long[] old = read(p, en.getKey());
                e.putString("k_" + en.getKey(),
                        (old[0] + en.getValue()[0]) + "," + (old[1] + en.getValue()[1]));
            }
            e.apply();
            mem.clear();
        } catch (Throwable ignored) {
        }
    }

    private static long[] read(SharedPreferences p, String source) {
        try {
            String v = p.getString("k_" + source, "");
            if (v == null || v.indexOf(',') < 0) return new long[]{0, 0};
            String[] parts = v.split(",");
            return new long[]{Long.parseLong(parts[0]), Long.parseLong(parts[1])};
        } catch (Throwable t) {
            return new long[]{0, 0};
        }
    }

    /** للمقارنة في التستات: تصفير الذاكرة. */
    static synchronized void resetForTest() {
        mem.clear();
    }
}
