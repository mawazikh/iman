package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * قائمة التشغيل المحفوظة: السور اللي المستخدم ضافها، بترتيب الإضافة،
 * وبتفضل موجودة بعد ما يقفل التطبيق ويفتحه تاني. مفيش تكرار: نفس السورة مرة واحدة.
 */
public class Playlist {

    private static final String STORE = "islami_playlist";
    private static final String KEY = "surahs";

    private Playlist() {
    }

    /** السور بالترتيب. فاضية لو المستخدم لسه مضافش حاجة. */
    public static int[] list(Context c) {
        List<Integer> out = new ArrayList<Integer>();
        try {
            SharedPreferences sp = c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
            for (String s : sp.getString(KEY, "").split(",")) {
                if (s == null || s.trim().isEmpty()) continue;
                int n;
                try {
                    n = Integer.parseInt(s.trim());
                } catch (Throwable t) {
                    continue;
                }
                if (n >= 1 && n <= 114 && !out.contains(n)) out.add(n);
            }
        } catch (Throwable ignored) {
        }
        int[] v = new int[out.size()];
        for (int i = 0; i < v.length; i++) v[i] = out.get(i);
        return v;
    }

    public static boolean has(Context c, int surah) {
        for (int n : list(c)) if (n == surah) return true;
        return false;
    }

    /** بيضيف لآخر القائمة. بيرجّع false لو السورة موجودة أصلًا (مفيش تكرار). */
    public static boolean add(Context c, int surah) {
        if (surah < 1 || surah > 114 || has(c, surah)) return false;
        int[] cur = list(c);
        int[] next = java.util.Arrays.copyOf(cur, cur.length + 1);
        next[next.length - 1] = surah;
        save(c, next);
        return true;
    }

    /** بيشيل السورة فورًا. */
    public static void remove(Context c, int surah) {
        int[] cur = list(c);
        int[] next = new int[cur.length];
        int k = 0;
        for (int n : cur) if (n != surah) next[k++] = n;
        if (k == next.length) return;
        save(c, java.util.Arrays.copyOf(next, k));
    }

    public static void save(Context c, int[] surahs) {
        try {
            StringBuilder sb = new StringBuilder();
            for (int n : surahs) {
                if (n < 1 || n > 114) continue;
                if (sb.length() > 0) sb.append(',');
                sb.append(n);
            }
            // commit() مش apply(): الإضافة لازم تكون على القرص قبل ما الدالة ترجّع،
            // عشان السورة تفضل موجودة حتى لو التطبيق اتقفل في نفس اللحظة،
            // وأي فحص بعد الدوسة (زي تيست البيلد) يلاقيها. النص صغير جدًا.
            c.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                    .edit().putString(KEY, sb.toString()).commit();
        } catch (Throwable ignored) {
        }
    }
}
