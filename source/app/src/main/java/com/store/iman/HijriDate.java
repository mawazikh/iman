package com.store.iman;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.TimeZone;

/** التقويم الهجري — أم القرى على أندرويد ٧+، وحساب جدولي احتياطي على ما قبله. */
public class HijriDate {

    public static final String[] MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    public static final String[] WEEKDAYS = {
            "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"
    };

    public static final String[] WEEKDAYS_SHORT = {"س", "ح", "ن", "ث", "ر", "خ", "ج"};

    private static final long DAY = 86400000L;

    /** فرق بالأيام يعدّله المستخدم لو الرؤية خالفت الحساب (+١ = التاريخ متقدّم يوم). */
    private static volatile int sOffsetDays = 0;

    public static void setOffsetDays(int days) {
        sOffsetDays = days;
    }

    public static int offsetDays() {
        return sOffsetDays;
    }

    /** يقرأ الفرق من الإعدادات (فرق الدولة + فروق المصدر الرسمي) ويطبّقه على كل حسابات التقويم. */
    public static void applyOffset(Prefs prefs) {
        if (prefs == null) {
            sOffsetDays = 0;
            return;
        }
        int base = prefs.getHijriOffset();
        int delta = 0;
        if (prefs.isHijriOnline()) {
            // آخر فرق ناجح من المصدر بيفضل مطبّق كل يوم حتى لو النت قطع، ومش بيرجع صفر.
            delta = prefs.getHijriLastDelta();
            if (todayKey().equals(prefs.getHijriSyncDate())) delta = prefs.getHijriSyncDelta();
        }
        sOffsetDays = base + delta;
    }

    /** مفتاح اليوم الميلادي بصيغة yyyy-MM-dd (للمقارنة مع نتيجة المصدر الرسمي). */
    public static String todayKey() {
        Calendar c = Calendar.getInstance();
        return key(c.getTimeInMillis());
    }

    public static String key(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        String m = String.valueOf(c.get(Calendar.MONTH) + 1);
        String d = String.valueOf(c.get(Calendar.DAY_OF_MONTH));
        return c.get(Calendar.YEAR) + "-" + (m.length() < 2 ? "0" + m : m) + "-" + (d.length() < 2 ? "0" + d : d);
    }

    /** فرق الأيام بين تاريخين هجريين (يستخدمه التحقق من المصدر الرسمي). */
    public static int dayDiff(int[] a, int[] b) {
        long ma = hijriToMillis(a[0], a[1], a[2]);
        long mb = hijriToMillis(b[0], b[1], b[2]);
        return (int) Math.round((ma - mb) / (double) DAY);
    }

    /** يقرأ الفرق من الإعدادات ويحمّل جدول السنة الرسمي من res/raw مرة واحدة. */
    public static void init(Context context) {
        if (context != null) {
            applyOffset(new Prefs(context));
            loadTable(context);
        }
    }

    // ---------------- جدول الدليل الفلكي الرسمي ----------------

    private static volatile long[] sStart = null;
    private static volatile int[] sDays = null;
    private static volatile int sYear = 0;

    private static synchronized void loadTable(Context context) {
        if (sStart != null) return;
        try {
            java.io.InputStream in = context.getResources().openRawResource(R.raw.hijri_1448);
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();

            JSONObject root = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            int year = root.getInt("hijri_year");
            JSONArray months = root.getJSONArray("months");
            long[] starts = new long[12];
            int[] days = new int[12];
            for (int i = 0; i < 12 && i < months.length(); i++) {
                JSONObject m = months.getJSONObject(i);
                starts[i] = isoToMillis(m.getString("start"));
                days[i] = m.getInt("days");
            }
            sYear = year;
            sDays = days;
            sStart = starts;
        } catch (Throwable ignored) {
            // لو الجدول مش مقروء نرجع لحساب أم القرى
            sStart = null;
        }
    }

    private static long isoToMillis(String iso) {
        int y = Integer.parseInt(iso.substring(0, 4));
        int m = Integer.parseInt(iso.substring(5, 7));
        int d = Integer.parseInt(iso.substring(8, 10));
        Calendar cal = Calendar.getInstance();
        cal.clear();
        cal.set(y, m - 1, d, 0, 0, 0);
        return cal.getTimeInMillis();
    }

    /** تاريخ هجري من الجدول الرسمي، أو null لو التاريخ برّه السنة اللي في الجدول. */
    private static int[] tableParts(long millis) {
        long[] starts = sStart;
        int[] days = sDays;
        if (starts == null || days == null) return null;
        long day = startOfDay(millis);
        long end = starts[11] + (long) days[11] * DAY;
        if (day < starts[0] || day >= end) return null;
        for (int i = 11; i >= 0; i--) {
            if (day >= starts[i]) {
                int d = (int) Math.round((day - starts[i]) / (double) DAY) + 1;
                return new int[]{sYear, i + 1, d};
            }
        }
        return null;
    }

    private static long startOfDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /** @return {سنة، شهر 1-12، يوم} */
    public static int[] parts(long millis) {
        long shifted = millis + sOffsetDays * DAY;
        int[] fromTable = tableParts(shifted);
        return fromTable != null ? fromTable : rawParts(shifted);
    }

    private static int[] rawParts(long millis) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                return ummAlQura(millis);
            } catch (Throwable ignored) {
                // نرجع للحساب الجدولي لو ICU غير متاح
            }
        }
        return tabular(millis);
    }

    /** "الخميس ٢٩ جمادى الآخرة ١٤٤٨ هـ" */
    public static String format(long millis) {
        int[] p = parts(millis);
        return WEEKDAYS[weekday(millis)] + " " + Text.num(p[2]) + " " + MONTHS[p[1] - 1] + " " + Text.num(p[0]) + " هـ";
    }

    /** موضع اليوم في شبكة الأسبوع اللي بتبدأ بالسبت (زي صف أسماء الأيام WEEKDAYS_SHORT): 0 = السبت. */
    public static int weekStartOffset(long millis) {
        return (weekday(millis) + 1) % 7;
    }

    /** 0 = الأحد */
    public static int weekday(long millis) {
        Calendar g = Calendar.getInstance();
        g.setTimeInMillis(millis);
        int wd = g.get(Calendar.DAY_OF_WEEK) - 1;
        return (wd < 0 || wd > 6) ? 0 : wd;
    }

    /** أول يوم في الشهر الهجري (منتصف الليل المحلي). */
    public static long startOfMonth(int hYear, int hMonth) {
        return hijriToMillis(hYear, hMonth, 1);
    }

    /** عدد أيام الشهر الهجري. */
    public static int daysInMonth(int hYear, int hMonth) {
        int[] days = sDays;
        if (days != null && hYear == sYear && hMonth >= 1 && hMonth <= 12) return days[hMonth - 1];
        long start = hijriToMillis(hYear, hMonth, 1);
        long next = (hMonth == 12) ? hijriToMillis(hYear + 1, 1, 1) : hijriToMillis(hYear, hMonth + 1, 1);
        long diff = Math.round((next - start) / 86400000.0);
        if (diff < 29 || diff > 30) diff = 30;
        return (int) diff;
    }

    /** تحويل تاريخ هجري إلى مللي ثانية (منتصف الليل المحلي). */
    public static long hijriToMillis(int hYear, int hMonth, int hDay) {
        long[] starts = sStart;
        long raw;
        if (starts != null && hYear == sYear && hMonth >= 1 && hMonth <= 12) {
            raw = starts[hMonth - 1] + (long) (hDay - 1) * DAY;
        } else {
            raw = rawHijriToMillis(hYear, hMonth, hDay);
        }
        return raw - sOffsetDays * DAY;
    }

    private static long rawHijriToMillis(int hYear, int hMonth, int hDay) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                android.icu.util.IslamicCalendar cal =
                        new android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getDefault());
                cal.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
                cal.clear();
                cal.set(hYear, hMonth - 1, hDay);
                return cal.getTimeInMillis();
            } catch (Throwable ignored) {
                // fallback
            }
        }
        long jd = tabularToJulian(hYear, hMonth, hDay);
        int[] g = julianToGregorian(jd);
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(g[0], g[1] - 1, g[2], 0, 0, 0);
        return c.getTimeInMillis();
    }

    private static int[] ummAlQura(long millis) {
        android.icu.util.IslamicCalendar cal =
                new android.icu.util.IslamicCalendar(android.icu.util.TimeZone.getDefault());
        cal.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        cal.setTimeInMillis(millis);
        return new int[]{
                cal.get(android.icu.util.IslamicCalendar.YEAR),
                cal.get(android.icu.util.IslamicCalendar.MONTH) + 1,
                cal.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH)
        };
    }

    // ---------------- الحساب الجدولي (احتياطي) ----------------

    private static int[] tabular(long millis) {
        Calendar g = Calendar.getInstance();
        g.setTimeInMillis(millis);
        long jd = gregorianToJD(g.get(Calendar.YEAR), g.get(Calendar.MONTH) + 1, g.get(Calendar.DAY_OF_MONTH));
        long l = jd - 1948440 + 10632;
        long n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        long j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29;
        long m = (24 * l) / 709;
        long d = l - (709 * m) / 24;
        long y = 30 * n + j - 30;
        return new int[]{(int) y, (int) m, (int) d};
    }

    private static long tabularToJulian(int y, int m, int d) {
        return (long) ((11.0 * y + 3) / 30.0) + 354L * y + 30L * m - (long) ((m - 1) / 2.0) + d + 1948440 - 385;
    }

    private static long gregorianToJD(int year, int month, int day) {
        long a = (14 - month) / 12;
        long y = year + 4800 - a;
        long m = month + 12 * a - 3;
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045;
    }

    private static int[] julianToGregorian(long jd) {
        long a = jd + 32044;
        long b = (4 * a + 3) / 146097;
        long c = a - (146097 * b) / 4;
        long d = (4 * c + 3) / 1461;
        long e = c - (1461 * d) / 4;
        long m = (5 * e + 2) / 153;
        int day = (int) (e - (153 * m + 2) / 5 + 1);
        int month = (int) (m + 3 - 12 * (m / 10));
        int year = (int) (100 * b + d - 4800 + m / 10);
        return new int[]{year, month, day};
    }

    /** أول أيام الشهر الهجري في السنة الهجرية (للمناسبات). */
    public static long eventMillis(int hYear, int hMonth, int hDay) {
        return hijriToMillis(hYear, hMonth, hDay);
    }

    public static String monthLabel(int hYear, int hMonth) {
        return MONTHS[hMonth - 1] + " " + Text.num(hYear);
    }

    public static String gregorianShort(long millis) {
        Calendar c = Calendar.getInstance(TimeZone.getDefault());
        c.setTimeInMillis(millis);
        String[] months = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        return Text.num(c.get(Calendar.DAY_OF_MONTH)) + " " + months[c.get(Calendar.MONTH)] + " " + Text.num(c.get(Calendar.YEAR));
    }

    public static String gregorianMonthRange(long startMillis, int days) {
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(startMillis);
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(startMillis + (long) (days - 1) * 86400000L);
        String[] months = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        String first = months[a.get(Calendar.MONTH)] + " " + Text.num(a.get(Calendar.YEAR));
        String last = months[b.get(Calendar.MONTH)] + " " + Text.num(b.get(Calendar.YEAR));
        return first.equals(last) ? first : first + " – " + last;
    }
}
