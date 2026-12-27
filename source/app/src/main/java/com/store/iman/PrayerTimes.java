package com.store.iman;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * حساب مواقيت الصلاة محليًا على الجهاز.
 * الطريقة: الهيئة المصرية العامة للمساحة (Egyptian General Authority of Survey)
 *   الفجر 19.5°، العشاء 17.5°، العصر: ظل المثل (الشافعي)
 * الخوارزمية: حساب موقع الشمس (انحراف الشمس ومعادلة الزمن) ثم زوايا الغروب/الشروق.
 * لا تحتاج إنترنت ولا مكتبات خارجية.
 */
public class PrayerTimes {

    public static final int FAJR = 0;
    public static final int SUNRISE = 1;
    public static final int DHUHR = 2;
    public static final int ASR = 3;
    public static final int MAGHRIB = 4;
    public static final int ISHA = 5;

    public static final String[] NAMES = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};

    private static final double HORIZON_ANGLE = 0.833;

    /** طريقة حساب: زوايا الفجر والعشاء، أو دقائق ثابتة بعد المغرب، ومعامل ظل العصر. */
    public static class Method {
        public final String id;
        public final String name;
        public final double fajrAngle;
        public final double ishaAngle;
        public final int ishaMinutes;

        public Method(String id, String name, double fajrAngle, double ishaAngle, int ishaMinutes) {
            this.id = id;
            this.name = name;
            this.fajrAngle = fajrAngle;
            this.ishaAngle = ishaAngle;
            this.ishaMinutes = ishaMinutes;
        }
    }

    public static final Method[] METHODS = {
            new Method("egypt", "الهيئة المصرية العامة للمساحة", 19.5, 17.5, 0),
            new Method("umm_al_qura", "أم القرى (مكة المكرمة)", 18.5, 0, 90),
            new Method("mwl", "رابطة العالم الإسلامي", 18.0, 17.0, 0),
            new Method("isna", "الجمعية الإسلامية بأمريكا الشمالية (ISNA)", 15.0, 15.0, 0),
            new Method("karachi", "جامعة العلوم الإسلامية، كراتشي", 18.0, 18.0, 0),
            new Method("dubai", "دبي", 18.2, 18.2, 0),
            new Method("kuwait", "الكويت", 18.0, 17.5, 0),
            new Method("qatar", "قطر", 18.0, 0, 90),
            new Method("singapore", "سنغافورة", 20.0, 18.0, 0),
            new Method("turkey", "تركيا (ديانت)", 18.0, 17.0, 0),
            new Method("angle18", "زاوية ١٨ درجة", 18.0, 18.0, 0),
    };

    public static Method method(String id) {
        for (Method m : METHODS) {
            if (m.id.equals(id)) return m;
        }
        return METHODS[0];
    }

    /** الطريقة الافتراضية حسب البلد. */
    public static String defaultMethodFor(String iso) {
        if (iso == null) return "egypt";
        switch (iso) {
            case "EG": return "egypt";
            case "SA": return "umm_al_qura";
            case "AE": return "dubai";
            case "KW": return "kuwait";
            case "QA": return "qatar";
            case "SG": return "singapore";
            case "TR": return "turkey";
            case "PK": case "IN": case "BD": case "AF": return "karachi";
            case "US": case "CA": return "isna";
            default: return "mwl";
        }
    }

    /** أوقات الصلوات بالمللي ثانية (Unix epoch). */
    public final long[] timeMillis = new long[6];
    /** أوقات الصلوات بالساعات المحلية (للdebug والاختبار). */
    public final double[] timeHours = new double[6];

    public final long dayStartMillis;
    public final double latitude;
    public final double longitude;
    public final TimeZone timeZone;
    public Method method = METHODS[0];
    public boolean hanafiAsr = false;

    private PrayerTimes(long dayStartMillis, double latitude, double longitude, TimeZone timeZone) {
        this.dayStartMillis = dayStartMillis;
        this.latitude = latitude;
        this.longitude = longitude;
        this.timeZone = timeZone;
    }

    /**
     * يحسب مواقيت يوم كامل.
     *
     * @param day يوم داخل الشهر المطلوب (يُستخدم التاريخ والتوقيت الزمني منه)
     * @param lat خط العرض
     * @param lon خط الطول
     */
    public static PrayerTimes compute(Calendar day, double lat, double lon) {
        return compute(day, lat, lon, METHODS[0], false);
    }

    public static PrayerTimes compute(Calendar day, double lat, double lon, Method method, boolean hanafiAsr) {
        TimeZone tz = day.getTimeZone();

        // التاريخ المدني من اليوم نفسه — مش من منتصف الليل المُطبَّع (ممكن يقفز ليوم تاني).
        int y = day.get(Calendar.YEAR);
        int m = day.get(Calendar.MONTH) + 1;
        int d = day.get(Calendar.DAY_OF_MONTH);

        Calendar start = (Calendar) day.clone();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        long dayStart = start.getTimeInMillis();

        // مرتكز مطلق: منتصف ليل UTC للتاريخ المدني. مالوش علاقة بـDST ولا بالمنطقة.
        // كل وقت بيتحسب من هنا، والتحويل للمحلي بيحصل في لحظة الصلاة نفسها.
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        u.clear();
        u.set(y, m - 1, d, 0, 0, 0);
        long utcMidnight = u.getTimeInMillis();

        double jd = julian(y, m, d) - lon / (15.0 * 24.0);

        double[] t = {5.0, 6.0, 12.0, 13.0, 18.0, 18.0};
        for (int i = 0; i < 2; i++) {
            t = computeTimes(t, jd, lat, method, hanafiAsr);
        }

        PrayerTimes pt = new PrayerTimes(dayStart, lat, lon, tz);
        pt.method = method;
        pt.hanafiAsr = hanafiAsr;
        for (int i = 0; i < 6; i++) {
            if (Double.isNaN(t[i])) {
                // مش محسوب: ٠ علامة صريحة، مش منتصف ليل. الصلاة دي بس هي اللي تتشال.
                pt.timeHours[i] = Double.NaN;
                pt.timeMillis[i] = 0L;
                continue;
            }
            double solarUtc = t[i] - lon / 15.0;
            pt.timeMillis[i] = utcMidnight + Math.round(solarUtc * 3600000.0);
            pt.timeHours[i] = (pt.timeMillis[i] + tz.getOffset(pt.timeMillis[i]) - utcMidnight)
                    / 3600000.0;
        }
        return pt;
    }

    /** هل الوقت محسوب بنجاح (خطوط العرض القصوى قد تفشل). */
    public boolean isValid() {
        for (int i = 0; i < 6; i++) {
            if (Double.isNaN(timeHours[i])) return false;
        }
        return true;
    }

    /** صلاحية صلاة واحدة — عشان NaN في الفجر مايشيلش الظهر والعصر والمغرب. */
    public boolean isValid(int prayer) {
        if (prayer < 0 || prayer >= 6) return false;
        return !Double.isNaN(timeHours[prayer]) && timeMillis[prayer] > 0L;
    }

    /** فيه صلاة واحدة على الأقل محسوبة؟ (اليوم ميتشالش كله عشان صلاة ناقصة) */
    public boolean hasAnyValid() {
        for (int i = 0; i < 6; i++) {
            if (isValid(i)) return true;
        }
        return false;
    }

    public String formatted(int index) {
        // صلاة مش محسوبة: شرطة، مش ٠٠:٠٠ (منتصف الليل وقت صلاة مش حقيقي).
        if (!isValid(index)) return "—";
        return Text.time(timeMillis[index], timeZone);
    }

    // ------------------------------------------------------------------
    // الحساب الفلكي
    // ------------------------------------------------------------------

    private static double[] computeTimes(double[] prev, double jd, double lat, Method m, boolean hanafi) {
        double[] p = new double[6];
        for (int i = 0; i < 6; i++) {
            p[i] = prev[i] / 24.0;
        }
        double[] r = new double[6];
        r[FAJR] = sunAngleTime(m.fajrAngle, p[FAJR], jd, lat, true);
        r[SUNRISE] = sunAngleTime(HORIZON_ANGLE, p[SUNRISE], jd, lat, true);
        r[DHUHR] = midDay(p[DHUHR], jd);
        r[ASR] = asrTime(p[ASR], jd, lat, hanafi ? 2.0 : 1.0);
        r[MAGHRIB] = sunAngleTime(HORIZON_ANGLE, p[MAGHRIB], jd, lat, false);
        if (m.ishaMinutes > 0) {
            double maghrib = r[MAGHRIB];
            r[ISHA] = maghrib + m.ishaMinutes / 60.0;
        } else {
            r[ISHA] = sunAngleTime(m.ishaAngle, p[ISHA], jd, lat, false);
        }
        return r;
    }

    /** منتصف النهار الشمسي بالساعات. */
    private static double midDay(double time, double jd) {
        double[] sun = sunPosition(jd + time);
        return fixHour(12.0 - sun[1]);
    }

    /** الوقت الذي تصل فيه الشمس زاوية معينة (سالب = قبل الظهر). */
    private static double sunAngleTime(double angle, double time, double jd, double lat, boolean beforeNoon) {
        double decl = sunPosition(jd + time)[0];
        double noon = midDay(time, jd);
        double latRad = Math.toRadians(lat);
        double declRad = Math.toRadians(decl);
        double cosH = (-Math.sin(Math.toRadians(angle)) - Math.sin(latRad) * Math.sin(declRad))
                / (Math.cos(latRad) * Math.cos(declRad));
        if (cosH > 1.0 || cosH < -1.0) {
            return Double.NaN;
        }
        double hours = Math.toDegrees(Math.acos(cosH)) / 15.0;
        return noon + (beforeNoon ? -hours : hours);
    }

    /** وقت العصر بمعامل الظل 1 (مذهب الشافعي). */
    private static double asrTime(double time, double jd, double lat, double shadowFactor) {
        double decl = sunPosition(jd + time)[0];
        double angle = -Math.toDegrees(Math.atan(1.0 / (shadowFactor + Math.tan(Math.toRadians(Math.abs(lat - decl))))));
        return sunAngleTime(angle, time, jd, lat, false);
    }

    /**
     * موقع الشمس عند لحظة جوليان معينة.
     *
     * @return {ميل الشمس بالدرجات، معادلة الزمن بالساعات}
     */
    private static double[] sunPosition(double jd) {
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * Math.sin(Math.toRadians(g)) + 0.020 * Math.sin(Math.toRadians(2 * g)));
        double e = 23.439 - 0.00000036 * d;
        double lRad = Math.toRadians(l);
        double eRad = Math.toRadians(e);
        double ra = Math.toDegrees(Math.atan2(Math.cos(eRad) * Math.sin(lRad), Math.cos(lRad))) / 15.0;
        ra = fixHour(ra);
        double decl = Math.toDegrees(Math.asin(Math.sin(eRad) * Math.sin(lRad)));
        double eqt = q / 15.0 - ra;
        return new double[]{decl, eqt};
    }

    private static double fixAngle(double a) {
        return a - 360.0 * Math.floor(a / 360.0);
    }

    private static double fixHour(double h) {
        return h - 24.0 * Math.floor(h / 24.0);
    }

    /** رقم اليوم اليولياني عند منتصف ليل التاريخ الميلادي. */
    private static double julian(int year, int month, int day) {
        int y = year;
        int m = month;
        if (m <= 2) {
            y -= 1;
            m += 12;
        }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + b - 1524.5;
    }
}
