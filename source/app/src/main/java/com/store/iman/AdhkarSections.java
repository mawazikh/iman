package com.store.iman;

import java.util.Calendar;

/** أقسام شاشة الأذكار الستة: الأسماء والأيقونات والأبواب ومفاتيح العدّاد. */
public final class AdhkarSections {

    public static final int TAB_MORNING = 0;
    public static final int TAB_EVENING = 1;
    public static final int TAB_PRAYER = 2;
    public static final int TAB_WAKE = 3;
    public static final int TAB_SLEEP = 4;
    public static final int TAB_MULK = 5;
    public static final int TAB_KURSI = 6;
    public static final int COUNT = 7;

    public static final String[] LABELS = {
            "الصباح", "المساء", "الصلاة", "الاستيقاظ", "النوم", "سورة الملك", "آية الكرسي"
    };
    public static final String[] TITLES = {
            "أذكار الصباح", "أذكار المساء", "أذكار بعد الصلاة", "أذكار الاستيقاظ",
            "أذكار النوم", "سورة الملك", "آية الكرسي"
    };
    /** اختيار المستخدم من شيت الاقتراحات: ٢ / ٢ / ١ / ١ / ٢ / ٣. */
    public static final int[] ICONS = {
            R.drawable.ic_sec_1_2_sun, R.drawable.ic_sec_2_2_crescent, R.drawable.ic_sec_3_1_mosque,
            R.drawable.ic_sec_4_1_bed, R.drawable.ic_sec_4_3_sleep,
            R.drawable.ic_sec_5_2_book, R.drawable.ic_sec_6_3_book_page
    };
    public static final int[][] CHAPTERS = {
            {27}, {28}, {23, 25, 43}, {1}, {29}
    };

    /**
     * أذكار مكانها الصح مش في الأقسام الستة الحالية:
     * ٢٠:١ و٢٠:٢ دعاء بين السجدتين (مش بعد السلام)، و٢٧:٢٢ موضعه بعد صلاة الفجر.
     * بنشيلهم من القسم الغلط لحد ما يبقى لهم قسم.
     */
    public static boolean skip(int tab, Hisn.Dhikr d) {
        String k = d.fadlKey == null ? "" : d.fadlKey;
        // ٢٧:٢٢ دعاء بعد صلاة الفجر، مش من أذكار الصباح
        return tab == TAB_MORNING && k.startsWith("27:22");
    }

    private AdhkarSections() {
    }

    public static boolean isQuran(int tab) {
        return tab == TAB_MULK || tab == TAB_KURSI;
    }

    public static String key(int chapterNumber, int index, String token) {
        return "h" + chapterNumber + "|" + index + "|" + token;
    }

    public static String token(Prefs prefs, int tab) {
        if (tab == TAB_PRAYER) return prayerToken(prefs);
        return dateKey(System.currentTimeMillis());
    }

    public static String dateKey(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH);
    }

    /** بيتصفّر مع كل صلاة: المفتاح من آخر صلاة عدّت فعلًا. */
    public static String prayerToken(Prefs prefs) {
        long now = System.currentTimeMillis();
        int[] order = {0, 2, 3, 4, 5};
        String[] names = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
        String name = null;
        long best = Long.MIN_VALUE;
        try {
            PrayerTimes pt = PrayerTimes.compute(Calendar.getInstance(), prefs.getLat(), prefs.getLon());
            if (pt.isValid()) {
                for (int i = 0; i < order.length; i++) {
                    long at = pt.timeMillis[order[i]];
                    if (at <= now && at > best) {
                        best = at;
                        name = names[i];
                    }
                }
            }
        } catch (Throwable ignored) {
            // نرجع لمفتاح يومي
        }
        if (name == null) return dateKey(now - 86400000L) + "-isha";
        return dateKey(now) + "-" + name;
    }

    /** يصفّر كل عدادات الأذكار (كل الأقسام وكل المفاتيح). */
    public static void resetAll(Prefs prefs) {
        try {
            for (Hisn.Chapter c : Hisn.chapters()) {
                for (int i = 0; i < c.adhkar.size(); i++) {
                    for (int t = 0; t < COUNT; t++) {
                        prefs.resetAdhkar(key(c.number, i, token(prefs, t)));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
