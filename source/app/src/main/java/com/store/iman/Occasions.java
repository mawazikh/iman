package com.store.iman;

/**
 * المناسبات الإسلامية: التاريخ الهجري واسم المناسبة.
 * مصدر واحد لشاشة المناسبات ولتنبيه الليلة اللي قبل المناسبة — عشان ما يتفرّقوش.
 */
public final class Occasions {

    /** [الشهر الهجري، اليوم] */
    public static final int[][] DATES = {
            {1, 1}, {1, 10}, {3, 12}, {7, 27}, {9, 1}, {9, 27}, {10, 1}, {12, 9}, {12, 10}
    };

    /** [اليوم، الشهر بالحروف، اسم المناسبة] */
    public static final String[][] EVENTS = {
            {"١", "محرم", "رأس السنة الهجرية"},
            {"١٠", "محرم", "يوم عاشوراء"},
            {"١٢", "ربيع الأول", "المولد النبوي"},
            {"٢٧", "رجب", "الإسراء والمعراج"},
            {"١", "رمضان", "أول رمضان"},
            {"٢٧", "رمضان", "ليلة القدر (تُتحرّى في العشر الأواخر)"},
            {"١", "شوال", "عيد الفطر"},
            {"٩", "ذو الحجة", "يوم عرفة"},
            {"١٠", "ذو الحجة", "عيد الأضحى"}
    };

    private Occasions() {
    }

    /** اسم المناسبة بالتاريخ الهجري، أو null لو اليوم مش مناسبة. */
    public static String nameOf(int hijriMonth, int hijriDay) {
        for (int i = 0; i < DATES.length; i++) {
            if (DATES[i][0] == hijriMonth && DATES[i][1] == hijriDay) return EVENTS[i][2];
        }
        return null;
    }

    /** اسم المناسبة في لحظة معيّنة، أو null. */
    public static String nameAt(long millis) {
        int[] p = HijriDate.parts(millis);
        return nameOf(p[1], p[2]);
    }
}
