package com.store.iman.sched;

/** نوع التنبيه: كل نوع له هوية مستقلة في السجل. */
public enum AlarmKind {
    ADHAN("adhan"),
    IQAMA("iqama"),
    SUNRISE("sunrise"),
    SUHOOR("suhoor"),
    FASTING("fasting"),
    DAILY("daily"),
    /** أذكار الصباح والمساء — مربوطين بمواقيت الصلاة. */
    ADHKAR("adhkar");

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
