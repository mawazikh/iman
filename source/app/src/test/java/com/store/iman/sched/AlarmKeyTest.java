package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

/** الهوية = نوع + صلاة + يوم. نفس الصلاة في يومين = حدثين مختلفين. */
public class AlarmKeyTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");

    @Test
    public void samePrayerOnTwoDaysAreTwoDifferentOccurrences() {
        AlarmKey today = AlarmKey.of(AlarmKind.ADHAN, 2, 20261218);
        AlarmKey tomorrow = AlarmKey.of(AlarmKind.ADHAN, 2, 20261219);
        assertNotEquals("نفس الصلاة بكرة مش نفس الحدث", today, tomorrow);
        assertNotEquals(today.id(), tomorrow.id());
        assertEquals("20261218", String.valueOf(today.day()));
        assertEquals("20261219", String.valueOf(tomorrow.day()));
    }

    @Test
    public void kindAndPrayerArePartOfTheIdentity() {
        AlarmKey adhan = AlarmKey.of(AlarmKind.ADHAN, 0, 20261218);
        AlarmKey iqama = AlarmKey.of(AlarmKind.IQAMA, 0, 20261218);
        AlarmKey other = AlarmKey.of(AlarmKind.ADHAN, 4, 20261218);
        assertNotEquals(adhan, iqama);
        assertNotEquals(adhan, other);
        java.util.HashSet<AlarmKey> set = new java.util.HashSet<AlarmKey>();
        set.add(adhan);
        set.add(iqama);
        set.add(other);
        assertEquals("٣ هويات مختلفة", 3, set.size());
    }

    @Test
    public void idRoundTrips() {
        AlarmKey key = AlarmKey.of(AlarmKind.SUHOOR, 0, 20261218);
        assertEquals(key, AlarmKey.parse(key.id()));
        assertNull(AlarmKey.parse("مش_هوية"));
        assertNull(AlarmKey.parse("adhan:0"));
        assertNull(AlarmKey.parse("nope:0:20261218"));
    }

    @Test
    public void dayFollowsTheLocalCalendar() {
        Calendar c = Calendar.getInstance(CAIRO);
        c.set(2026, Calendar.DECEMBER, 18, 23, 50, 0);
        long lateNight = c.getTimeInMillis();
        assertEquals(20261218, AlarmKey.dayOf(lateNight, CAIRO));

        // نفس اللحظة بتوقيت تاني = يوم مختلف
        TimeZone utc = TimeZone.getTimeZone("UTC");
        assertEquals("٢١:٥٠ UTC لسه ١٨", 20261218, AlarmKey.dayOf(lateNight, utc));

        c.add(Calendar.MINUTE, 20);   // بعد منتصف الليل
        assertEquals("يوم جديد = هوية جديدة", 20261219, AlarmKey.dayOf(c.getTimeInMillis(), CAIRO));
    }

    @Test
    public void equalityIsByValue() {
        AlarmKey a = AlarmKey.of(AlarmKind.ADHAN, 3, 20261218);
        AlarmKey b = AlarmKey.of(AlarmKind.ADHAN, 3, 20261218);
        assertTrue(a.equals(b));
        assertEquals(a.hashCode(), b.hashCode());
        assertFalse(a.equals(AlarmKey.of(AlarmKind.ADHAN, 3, 20261219)));
    }
}
