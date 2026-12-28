package com.store.iman.sched;

/** نوع التنبيه: كل نوع له هوية مستقلة في السجل. */
public enum AlarmKind {
    ADHAN("adhan"),
    IQAMA("iqama"),
    SUNRISE("sunrise"),
    SUHOOR("suhoor"),
    FASTING("fasting"),
    DAILY("daily"),
    /** مناسبة إسلامية: تنبيه الساعة ٨ مساءً في الليلة اللي قبل المناسبة. */
    OCCASION("occasion"),
    /** أذكار الصباح والمساء — مربوطين بمواقيت الصلاة. */
    ADHKAR("adhkar"),
    /** أذكار بعد كل صلاة: بعد الإقامة ١٠ دقايق، أو بعد الأذان ٣٠ دقيقة لو مفيش إقامة. */
    PRAYER_ADHKAR("prayer_adhkar"),
    /**
     * فحص قبل التنبيه بخمس دقايق: منبه ساكت بيتأكد إن التنبيه الجاي متسجل فعلًا
     * عند النظام، ولو مش متسجل بيعيد تسليحه في اللحظة. مفيش صوت ومفيش إشعار.
     */
    PREFLIGHT("preflight"),
    /**
     * فحص صوت الأذان قبل الوقت بعشرين دقيقة: لو المؤذن المختار مش جاهز،
     * التنزيل يبدأ والمالك ياخد إشعار باسم المؤذن والسبب قبل ما الوقت يدخل.
     * مالوش علاقة بفحص الجدولة (PREFLIGHT) — ده بيتكلم عن الصوت بس.
     */
    SOUND_CHECK("sound_check"),
    /**
     * نافذة الصلاة: بيقوم خدمة أمامية (foreground) قبل الوقت بعشر دقايق ويقفلها
     * بعده بخمس دقايق — عشان النظام ميبقاش حر يقتل التطبيق في اللحظة الحرجة.
     */
    WINDOW("window"),
    /** نهاية النافذة: بتقفل الخدمة الأمامية. */
    WINDOW_END("window_end");

    private final String code;

    AlarmKind(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static AlarmKind fromCode(String code) {
        for (AlarmKind k : values()) {
            if (k.code.equals(code)) return k;
        }
        return null;
    }
}
