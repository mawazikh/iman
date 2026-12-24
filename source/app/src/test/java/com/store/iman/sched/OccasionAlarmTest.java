package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.store.iman.HijriDate;
import com.store.iman.Occasions;
import com.store.iman.PrayerTimes;

import org.junit.Test;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** تنبيه المناسبة: ٨ مساءً في الليلة اللي قبل يوم المناسبة، ومفيش تنبيه في أي ليلة تانية. */
public class OccasionAlarmTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");

    /** يوم واحد بس بمواقيت ثابتة، عشان الخطة تبقى محددة. */
    private static final class OneDay implements DayProvider {
        final long base;

        OneDay(long base) {
            this.base = base;
        }

        @Override
        public DayTimes day(int dayOffset, TimeZone tz) {
            if (dayOffset != 0) return null;
            Calendar c = Calendar.getInstance(tz);
            c.setTimeInMillis(base);
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            final long start = c.getTimeInMillis();
            return new DayTimes() {
                @Override
                public boolean valid() {
                    return true;
                }

                @Override
                public long at(int prayer) {
                    int hour = prayer == PrayerTimes.FAJR ? 5 : (prayer == PrayerTimes.SUNRISE ? 6
                            : (prayer == PrayerTimes.DHUHR ? 12 : (prayer == PrayerTimes.ASR ? 15
                            : (prayer == PrayerTimes.MAGHRIB ? 18 : 19))));
                    return start + hour * 3600000L;
                }
            };
        }
    }

    private static final class Off implements AlarmPrefs {
        @Override public boolean adhanEnabled(int prayer) { return false; }
        @Override public boolean iqamaEnabled(int prayer) { return false; }
        @Override public int iqamaMinutes(int prayer) { return 0; }
        @Override public boolean sunriseEnabled() { return false; }
        @Override public boolean suhoorEnabled() { return false; }
        @Override public int suhoorMinutes() { return 0; }
        @Override public boolean fastingEnabled() { return false; }
        @Override public int fastingHour() { return 20; }
        @Override public boolean adhkarEnabled() { return false; }
        @Override public int adhkarMinutes() { return 0; }
        @Override public boolean dailyEnabled() { return false; }
        @Override public int dailyHour() { return 7; }
    }

    private static int count(List<AlarmRequest> plan, AlarmKind kind) {
        int n = 0;
        for (AlarmRequest r : plan) if (r.key().kind() == kind) n++;
        return n;
    }

    private static AlarmRequest find(List<AlarmRequest> plan, AlarmKind kind) {
        for (AlarmRequest r : plan) if (r.key().kind() == kind) return r;
        return null;
    }

    @Test
    public void eightPmTheEveningBeforeEidFitr() {
        long eid = HijriDate.eventMillis(1448, 10, 1);
        long evening = eid - 86400000L;
        assertEquals("عيد الفطر", Occasions.nameAt(eid));

        AlarmPlanner planner = new AlarmPlanner(new OneDay(evening), new Off());
        List<AlarmRequest> plan = planner.plan(evening, evening + 8L * 86400000L, CAIRO);
        assertNotNull(plan);
        assertEquals(1, count(plan, AlarmKind.OCCASION));

        AlarmRequest r = find(plan, AlarmKind.OCCASION);
        Calendar c = Calendar.getInstance(CAIRO);
        c.setTimeInMillis(r.atMillis());
        System.out.println("OCC|at=" + r.atMillis() + "|hour=" + c.get(Calendar.HOUR_OF_DAY)
                + "|day=" + c.get(Calendar.DAY_OF_MONTH) + "/" + (c.get(Calendar.MONTH) + 1)
                + "|eidDay=" + c.get(Calendar.DAY_OF_MONTH));
        assertEquals("الساعة ٨ مساءً", 20, c.get(Calendar.HOUR_OF_DAY));
        // التنبيه في اليوم اللي قبل العيد بالظبط
        Calendar eidCal = Calendar.getInstance(CAIRO);
        eidCal.setTimeInMillis(eid);
        Calendar eveningCal = Calendar.getInstance(CAIRO);
        eveningCal.setTimeInMillis(r.atMillis());
        eveningCal.add(Calendar.DAY_OF_YEAR, 1);
        assertEquals("يوم التنبيه = يوم العيد ناقص يوم",
                eidCal.get(Calendar.DAY_OF_YEAR), eveningCal.get(Calendar.DAY_OF_YEAR));
    }

    @Test
    public void noOccasionOnAnOrdinaryNight() {
        // ٢ من ربيع الآخر ١٤٤٨ مش مناسبة، ولا اليوم اللي بعده
        long ordinary = HijriDate.eventMillis(1448, 4, 2);
        AlarmPlanner planner = new AlarmPlanner(new OneDay(ordinary), new Off());
        List<AlarmRequest> plan = planner.plan(ordinary, ordinary + 3L * 86400000L, CAIRO);
        assertNotNull(plan);
        assertEquals(0, count(plan, AlarmKind.OCCASION));
    }
}
