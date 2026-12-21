package com.store.iman.sched;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * هوية الحدث (occurrence): النوع + الصلاة + اليوم.
 * نفس الصلاة في يومين مختلفين = حدثين مختلفين، وكل واحد له حالته.
 */
public final class AlarmKey {

    /** صلاة غير مرتبطة (زي سحور أو إشعار يومي). */
    public static final int PRAYER_NONE = -1;

    private final AlarmKind kind;
    private final int prayer;
    private final int day; // yyyymmdd في التوقيت المحلي

    private AlarmKey(AlarmKind kind, int prayer, int day) {
        if (kind == null) throw new IllegalArgumentException("kind");
        this.kind = kind;
        this.prayer = prayer;
        this.day = day;
    }

    public static AlarmKey of(AlarmKind kind, int prayer, int day) {
        return new AlarmKey(kind, prayer, day);
    }

    /** رقم اليوم المحلي (yymmdd) للحظة معينة في توقيت معين. */
    public static int dayOf(long millis, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) * 10000
                + (c.get(Calendar.MONTH) + 1) * 100
                + c.get(Calendar.DAY_OF_MONTH);
    }

    public AlarmKind kind() {
        return kind;
    }

    public int prayer() {
        return prayer;
    }

    public int day() {
        return day;
    }

    public AlarmKey withDay(int newDay) {
        return new AlarmKey(kind, prayer, newDay);
    }

    /** صيغة التخزين: kind:prayer:day */
    public String id() {
        return kind.code() + ":" + prayer + ":" + day;
    }

    public static AlarmKey parse(String id) {
        if (id == null) return null;
        String[] p = id.split(":");
        if (p.length != 3) return null;
        AlarmKind kind = AlarmKind.fromCode(p[0]);
        if (kind == null) return null;
        try {
            return new AlarmKey(kind, Integer.parseInt(p[1]), Integer.parseInt(p[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AlarmKey)) return false;
        AlarmKey other = (AlarmKey) o;
        return prayer == other.prayer && day == other.day && kind == other.kind;
    }

    @Override
    public int hashCode() {
        int h = kind.hashCode();
        h = 31 * h + prayer;
        h = 31 * h + day;
        return h;
    }

    @Override
    public String toString() {
        return id();
    }
}
