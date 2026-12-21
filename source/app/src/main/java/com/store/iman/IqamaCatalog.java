package com.store.iman;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * أصوات الإقامة القصيرة: «قد قامت الصلاة» مرتين بس، مش الإقامة الكاملة.
 * كل مدخل لمؤذن مختلف، والملف في res/raw. المدخل اللي ملفه مش موجود مش بيتعرض.
 */
public class IqamaCatalog {

    /** الصوت الافتراضي لو المستخدم ما اختارش. */
    public static final String DEFAULT_ID = "mishary";

    public static class Sound {
        public final String id;
        public final String label;
        /** اسم الملف في res/raw، وأول اسم احتياطي لو الملف الأساسي مش موجود. */
        public final String rawName;
        public final String fallbackRawName;

        Sound(String id, String label, String rawName, String fallbackRawName) {
            this.id = id;
            this.label = label;
            this.rawName = rawName;
            this.fallbackRawName = fallbackRawName;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** الأصوات الخمسة القصيرة: «قد قامت الصلاة» مرتين، متطبّعة على نفس الجهارة. */
    private static final Sound[] ALL = {
            new Sound("mishary", "مشاري العفاسي", "iqama_short_alafasy", "iqama_short_esam"),
            new Sound("hadrawi", "فاروق حضراوي · مكة", "iqama_short_hadrawi", "iqama_short_esam"),
            new Sound("abbas", "ماجد عباس · مكة", "iqama_short_abbas", "iqama_short_esam"),
            new Sound("basnawi", "أحمد بسنوي · مكة", "iqama_short_basnawi", "iqama_short_esam"),
            new Sound("esam", "عصام علي خان · مكة", "iqama_short_esam", null),
    };

    /** الأصوات اللي ملفها موجود فعلًا في التطبيق. */
    public static List<Sound> all(Context context) {
        List<Sound> out = new ArrayList<Sound>();
        for (Sound s : ALL) {
            if (rawId(context, s.id) != 0) out.add(s);
        }
        return out;
    }

    public static Sound find(Context context, String id) {
        for (Sound s : ALL) {
            if (s.id.equals(id)) return s;
        }
        return null;
    }

    /** معرّف الملف في res/raw للصوت ده، أو صفر لو مش موجود. */
    public static int rawId(Context context, String id) {
        Sound s = find(context, id);
        if (s == null) return 0;
        int res = context.getResources().getIdentifier(s.rawName, "raw", context.getPackageName());
        if (res == 0 && s.fallbackRawName != null) {
            res = context.getResources().getIdentifier(s.fallbackRawName, "raw", context.getPackageName());
        }
        return res;
    }

    /** اسم الملف اللي هيتشغّل فعلًا، عشان قناة الإشعار تتبني على الصوت الصح. */
    public static String rawNameFor(Context context, String id) {
        Sound s = find(context, id);
        if (s == null) return "iqama_short_esam";
        if (context.getResources().getIdentifier(s.rawName, "raw", context.getPackageName()) != 0) {
            return s.rawName;
        }
        if (s.fallbackRawName != null
                && context.getResources().getIdentifier(s.fallbackRawName, "raw", context.getPackageName()) != 0) {
            return s.fallbackRawName;
        }
        return "iqama_short_esam";
    }

    /** اسم المؤذن اللي بيتعرض للمستخدم، أو «إقامة عامة» لو الاختيار مش معروف. */
    public static String label(Context context, String id) {
        Sound s = find(context, id);
        return s == null ? "إقامة عامة" : s.label;
    }
}
