package com.store.iman;

import java.util.Calendar;

/**
 * آية اليوم: مراجع ثابتة مختارة، والنص بيتقرا من مصحف التطبيق نفسه
 * (Tanzil Uthmani v1.1، assets/quran/surahs.json) — مفيش أي نص مكتوب من الذاكرة.
 * التبديل بالتاريخ: نفس اليوم = نفس الآية على كل الأجهزة.
 */
public class DailyVerse {

    /** إجمالي آيات المصحف — بيتحسب من بيانات التطبيق نفسها وقت التحميل. */
    public static final int TOTAL_AYAHS = 6236;

    private DailyVerse() {
    }

    /** أقصى طول لآية كارت اليوم (من غير التشكيل) عشان تبان في سطر واحد. */
    public static final int CARD_MAX_CHARS = 45;

    /**
     * آية اليوم الموحّدة: نفس الاختيار في كارت الرئيسية وشاشة التفاصيل وإشعار الصبح.
     * آية قصيرة تدخل في سطر واحد بكارت الرئيسية — النص هو اللي بيتغيّر، مش الخط.
     */
    public static int[] today() {
        return todayFitting(CARD_MAX_CHARS);
    }

    /** آية اليوم بترتيب المصحف الأصلي، من غير اختيار القصير. */
    public static int[] todayFull() {
        return forMillis(System.currentTimeMillis());
    }

    /**
     * آية اليوم من المصحف كله (٦٢٣٦ آية) بالتاريخ: نفس اليوم = نفس الآية على كل الأجهزة،
     * وكل يوم آية مختلفة. الاختيار برقم ثابت مش عشوائي متغيّر، عشان يبقى قابل للتكرار.
     */
    public static int[] forMillis(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int key = c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR);
        return byIndex(Math.floorMod(key, TOTAL_AYAHS));
    }

    /**
     * آية اليوم لو نصها دخل في سطر واحد بكارت اليوم، وإلا أول آية قصيرة بعدها بنفس الترتيب.
     * النص هو اللي بيتغيّر، مش مقاس الخط — ومفيش قصّ لأي آية.
     */
    public static int[] todayFitting(int maxPlainChars) {
        return fittingForMillis(System.currentTimeMillis(), maxPlainChars);
    }

    /** نفس الاختيار لكن لتاريخ محدّد — للاختبار على أيام مختلفة. */
    public static int[] fittingForMillis(long millis, int maxPlainChars) {
        int[] t = forMillis(millis);
        QuranData data = QuranData.get();
        if (data == null || !data.isLoaded()) return t;
        int s = t[0], a = t[1];
        for (int i = 0; i < 1000; i++) {
            String body = text(s, a);
            if (body != null && plainLen(body) <= maxPlainChars) return new int[]{s, a};
            QuranData.Surah su = data.surah(s);
            if (su == null || su.count <= 0) return t;
            a++;
            if (a > su.count) {
                s++;
                a = 1;
                if (s > 114) {
                    s = 1;
                    a = 1;
                }
            }
        }
        return t;
    }

    /** طول النص من غير التشكيل وعلامات الوقف — أقرب لعرضه الفعلي على السطر. */
    static int plainLen(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;   // تشكيل
            if (c == 0x0670 || c == 0x0640) continue;    // ألف خنجرية / تطويل
            if (c >= 0x06D6 && c <= 0x06ED) continue;    // علامات وقف
            n++;
        }
        return n;
    }

    /** الآية رقم {@code index} (من ٠ لـ٦٢٣٥) بترتيب المصحف → {سورة، آية}. */
    public static int[] byIndex(int index) {
        QuranData data = QuranData.get();
        if (data != null && data.isLoaded()) {
            int left = index;
            for (int s = 1; s <= 114; s++) {
                QuranData.Surah su = data.surah(s);
                if (su == null || su.count <= 0) continue;
                if (left < su.count) return new int[]{s, left + 1};
                left -= su.count;
            }
        }
        // قبل ما بيانات المصحف تتحمّل: حساب ثابت من عدد الآيات المعروف لكل سورة
        int left = index;
        for (int s = 1; s <= 114; s++) {
            int count = AYAH_COUNTS[s - 1];
            if (left < count) return new int[]{s, left + 1};
            left -= count;
        }
        return new int[]{1, 1};
    }

    /** عدد آيات كل سورة — احتياطي لو بيانات المصحف لسه بتتحمّل. */
    private static final int[] AYAH_COUNTS = {
            7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110,
            98, 135, 112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182,
            88, 75, 85, 54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29,
            22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50,
            40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8,
            8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6
    };

    /** نص الآية من مصحف التطبيق، أو null لو البيانات لسه بتتحمّل. */
    public static String text(int surah, int ayah) {
        QuranData data = QuranData.get();
        if (data == null || !data.isLoaded()) return null;
        QuranData.Surah s = data.surah(surah);
        if (s == null || s.ayat == null || ayah < 1 || ayah > s.ayat.length) return null;
        return s.ayat[ayah - 1];
    }

    public static String surahName(int surah) {
        QuranData data = QuranData.get();
        if (data != null && data.isLoaded()) {
            QuranData.Surah s = data.surah(surah);
            if (s != null && s.name != null && s.name.trim().length() > 0) return s.name;
        }
        return "";
    }

    /** «سورة البقرة — آية ٢٥٥» */
    public static String label(int surah, int ayah) {
        String n = surahName(surah);
        // لو اسم السورة لسه ما اتحمّلش من المصحف: مفيش «سورة» مكرّرة ولا رقم لاتيني
        if (n.length() == 0) return "الآية " + Text.num(ayah);
        return "سورة " + n + " — آية " + Text.num(ayah);
    }
}
