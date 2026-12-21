package com.store.iman.sched;

import java.util.List;

/** السجل الدائم لكل حدث. التنفيذ الحقيقي بيتخزن في SharedPreferences. */
public interface AlarmLedger {

    AlarmEntry get(AlarmKey key);

    void put(AlarmEntry entry);

    List<AlarmEntry> entries();

    /** جيل الجدولة الحالي — بيزيد مع كل إعادة بناء. */
    int generation();

    void setGeneration(int generation);

    /** مسح السجلات الأقدم من يوم معين. */
    void pruneBefore(int day);

    void clear();

    /** تثبيت التغييرات على القرص (المسار اللي بيتخزن فورًا بيستدعيها لوحده). */
    void flush();

    /** إعادة القراءة من القرص — بتتنادى جوه القفل قبل أي عملية. */
    void reload();
}
