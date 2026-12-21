package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * أزمنة تشغيل السورة على الجهاز نفسه: لحظة الأمر، لحظة فتح الملف، لحظة onPrepared،
 * ولحظة أول تقدّم فعلي في الوضع (يعني الصوت اشتغل). الأرقام دي هي الحقيقة اللي
 * بنقيس بيها «السورة بتاخد وقت على ما تشتغل»، مش أرقام من بيئة تيست وهمية.
 */
public class PlayTiming {

    public static final int CMD = 0;
    public static final int OPEN = 1;
    public static final int OPENED = 2;
    public static final int PREPARED = 3;
    public static final int PLAYING = 4;
    /** لحظة دوسة الإصبع في الشاشة — عشان نعرف الوقت الضايع قبل ما الأمر يوصل للخدمة. */
    public static final int TAP = 5;

    private static final String STORE = "islami_play_timing";
    private static final String KEY = "last";
    private static final long[] marks = new long[6];

    /** الدوسة نفسها: بتتسجّل في الشاشة قبل ما الأمر يتبعت. */
    public static void tap() {
        marks[TAP] = SystemClock.elapsedRealtime();
    }

    /** تشغيل جديد: بنصفّر الطوابع، بس نسيب الدوسة لو كانت لسه قريبة (خلال ٥ ثواني). */
    public static void begin() {
        long tap = marks[TAP];
        long now = SystemClock.elapsedRealtime();
        for (int i = 0; i < marks.length; i++) marks[i] = 0;
        if (tap > 0 && now - tap <= 5000) marks[TAP] = tap;
        marks[CMD] = now;
    }

    /** أول مرة بس لكل طابع في التشغيل الواحد (الطابور بيفتح كذا آية ورا بعض). */
    public static void mark(int phase) {
        if (phase < 0 || phase >= marks.length) return;
        if (marks[phase] == 0) marks[phase] = SystemClock.elapsedRealtime();
    }

    /** بيتنادى لما الصوت يبدأ فعلاً: بيحسب الفروق ويسجّلها. */
    public static void save(Context context) {
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < marks.length; i++) {
                if (i > 0) sb.append('|');
                sb.append(marks[i]);
            }
            context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                    .edit().putString(KEY, sb.toString()).apply();
            android.util.Log.i("QuranTiming", summary(context));
        } catch (Throwable ignored) {
        }
    }

    /** «الأمر → فتح الملف ١٨ms، فتح → جاهز ٤٢٠ms، جاهز → صوت ٩٠ms، الإجمالي ٥٢٨ms». */
    public static String summary(Context context) {
        long[] m = read(context);
        if (m == null || m[CMD] == 0) return null;
        StringBuilder sb = new StringBuilder();
        if (m[TAP] > 0 && m[CMD] > 0 && m[CMD] >= m[TAP]) {
            sb.append("دوسة → أمر ").append(m[CMD] - m[TAP]).append("ms، ");
        }
        String[] names = {"أمر → فتح الملف", "فتح → ملف اتفتح", "ملف اتفتح → جاهز", "جاهز → أول صوت"};
        for (int i = 1; i <= PLAYING; i++) {
            if (m[i] == 0 || m[i - 1] == 0) break;
            if (sb.length() > 0) sb.append("، ");
            sb.append(names[i - 1]).append(' ').append(m[i] - m[i - 1]).append("ms");
        }
        if (sb.length() == 0) return null;
        long total = 0;
        for (int i = 1; i <= PLAYING; i++) if (m[i] != 0) total = m[i] - m[CMD];
        return "آخر تشغيل: " + sb + "، الإجمالي " + total + "ms";
    }

    private static long[] read(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            String s = sp.getString(KEY, null);
            if (s == null || s.trim().isEmpty()) return null;
            String[] p = s.split("\\|");
            long[] m = new long[6];
            for (int i = 0; i < 6 && i < p.length; i++) m[i] = Long.parseLong(p[i]);
            return m;
        } catch (Throwable t) {
            return null;
        }
    }
}
