package com.store.iman.sched;

/** تنبيه مطلوب جدولته: الهوية + وقته + معلومة إضافية (وقت الفجر للسحور مثلًا). */
public final class AlarmRequest {

    private final AlarmKey key;
    private final long atMillis;
    private final long meta;

    public AlarmRequest(AlarmKey key, long atMillis) {
        this(key, atMillis, 0L);
    }

    public AlarmRequest(AlarmKey key, long atMillis, long meta) {
        if (key == null) throw new IllegalArgumentException("key");
        this.key = key;
        this.atMillis = atMillis;
        this.meta = meta;
    }

    public AlarmKey key() {
        return key;
    }

    public long atMillis() {
        return atMillis;
    }

    public long meta() {
        return meta;
    }

    @Override
    public String toString() {
        return key.id() + "@" + atMillis;
    }
}
