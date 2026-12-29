package com.store.iman.sched;

/**
 * سياسة التأخير النهائية (قرار المستخدم):
 * تأخير ≤ ٦٠ ثانية → التنبيه يضرب. تأخير > ٦٠ ثانية → ميتضربش خالص ويتسجل MISSED.
 * الـ٦٠ ثانية سماحية مش هدف: الأصل إن المنبه دقيق ويضرب في وقته.
 */
public final class AlarmPolicy {

    /** السماحية: ٦٠ ثانية بالظبط. */
    public static final long TOLERANCE_MS = 60_000L;

    /**
     * نافذة «متأخر بس مسموع»: تأخير لحد ١٠ دقايق → الصوت يطلع متأخر بدل ما يضيع،
     * وأكتر من كده → إشعار ساكت بس. الرقم ده كان عايش في Alarms كـLATE_AUDIBLE_MS
     * والاتنين مكانهم هنا عشان السياسة تبقى في ملف واحد مش رقمين متفرقين.
     */
    public static final long AUDIBLE_GRACE_MS = 10L * 60L * 1000L;

    /**
     * نافذة التشغيل المتأخر للتنبيهات المسموعة: ١٠ ثواني.
     * دي مش تأخير مسموح — دي اهتزاز ساعة الجهاز بس، عشان تأخير مللي ثانية ما يقتلش الصوت.
     * أي تأخير أكتر من ١٠ ثواني عيب في التطبيق، وبيتعامل معاه كفشل واضح في التنبيه
     * (إشعار بيقول إن التنبيه فشل) — الهدف صفر تأخير.
     */
    public static final long LATE_PLAY_MS = 10_000L;

    /**
     * نافذة الأذان المسموع الحقيقية: ١٠ دقايق.
     * قرار المالك بعد ما الفجر ضاع: «مفيش حاجة اسمها ميأذنش أصلاً». الأذان اللي
     * يوصل متأخر (Doze، مدير طاقة، ريستارت) بيتشغّل صوت ويتكتب «متأخر Xث» —
     * السكوت ممنوع. الـ١٠ ثواني فضلت علامة «في وقته بالظبط» في السجل مش بوابة سكوت.
     */
    public static final long ADHAN_LATE_MS = 10L * 60_000L;

    /** نافذة الأذان المسموع: ٦٠ ثانية من الموعد الأصلي — بعدها مفيش صوت خالص. */
    public static final long ADHAN_WINDOW_MS = 60_000L;

    /** نافذة التشغيل المتأخر لنوع التنبيه: دقيقة للمسموع، ١٠ دقايق للتذكيرات. */
    public static long latePlayWindowMs(AlarmKind kind) {
        if (kind == null) return LATE_PLAY_MS;
        switch (kind) {
            case ADHAN:
                // قرار المالك (٢٩ ديسمبر): الأذان مسموع لحد ١٠ دقايق زي الإقامة —
                // أول منبه بعد سكون طويل بيتأخر من النظام مش من التطبيق، والسكوت أسوأ.
                return ADHAN_LATE_MS;
            case IQAMA:
            case SUNRISE:
            case SUHOOR:
                // الإقامة والشروق والسحور: بيتشغّلوا متأخر لحد ١٠ دقايق.
                return ADHAN_LATE_MS;
            default:
                return AUDIBLE_GRACE_MS;
        }
    }

    /**
     * نفس قرار decide لكن بنافذة النوع: الأذان ليه ١٠ دقايق، وغيره ٦٠ ثانية.
     * دي اللي بتستخدم في لحظة وصول التنبيه، عشان تأخير ٣٠ ثانية ما يبقاش سكوت.
     */
    public static Decision decide(AlarmKind kind, long scheduledAt, long now) {
        if (scheduledAt <= 0L) return Decision.MISS;
        long window = Math.max(TOLERANCE_MS, latePlayWindowMs(kind));
        return delayMs(scheduledAt, now) <= window ? Decision.FIRE : Decision.MISS;
    }

    /**
     * الوصول المبكر المسموح وقت الضرب: ٥ دقايق.
     * (المنبه مش المفروض يوصل بدري، لكن ساعة الجهاز ممكن تفرق شوية.)
     */
    public static final long EARLY_TOLERANCE_MS = 5L * 60_000L;

    /**
     * نافذة التذكيرات الصامتة (أذكار الصباح والمساء، آية اليوم، أذكار الصلاة):
     * دي مش أذان — التأخير ما بيلغيهاش. التذكير بيتنفّذ متأخر لحد ساعتين،
     * وبعد كده بيتسجل في السجل بس من غير إشعار.
     */
    public static final long REMINDER_GRACE_MS = 2L * 60L * 60L * 1000L;

    public enum Decision {
        /** يضرب. */
        FIRE,
        /** فات — ميتضربش. */
        MISS
    }

    private AlarmPolicy() {
    }

    /** التأخير بالمللي (سالب = المنبه وصل بدري). */
    public static long delayMs(long scheduledAt, long now) {
        return now - scheduledAt;
    }

    /** هل المنبه وصل قبل وقته بفارق يستاهل يترفض؟ (وقت الضرب بس، مش إعادة البناء) */
    public static boolean tooEarly(long scheduledAt, long now) {
        return scheduledAt > 0L && delayMs(scheduledAt, now) < -EARLY_TOLERANCE_MS;
    }

    public static Decision decide(long scheduledAt, long now) {
        if (scheduledAt <= 0L) return Decision.MISS;
        // السماحية هنا للتأخير بس. الفحص ده بيتنادى كمان على منبهات لسه جاية في إعادة
        // البناء، فأي حد للمبكر هنا كان هيعدّي كل المنبهات الجاية على إنها «فاتت».
        return delayMs(scheduledAt, now) <= TOLERANCE_MS ? Decision.FIRE : Decision.MISS;
    }
}
