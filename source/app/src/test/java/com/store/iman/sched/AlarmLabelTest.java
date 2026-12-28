package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.store.iman.AndroidAlarmGateway;
import com.store.iman.PrayerTimes;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

/**
 * سجل المنبهات: كل نوع منبه لازم يطلع باسمه.
 *
 * الباج اللي المستخدم شافه: «آية وحديث اليوم» كانت بتظهر ٨ مرات في اليوم، لأن أي نوع
 * مش مذكور في label() كان بيرجع الاسم الافتراضي ده — يعني أذكار الصباح والمساء وأذكار
 * الصلوات كلهم كانوا بيتلبّسوا اسم الآية والحديث، والآية نفسها كانت بتضيع وسطهم.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AlarmLabelTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");
    private static final int DAY = 20261225;

    private static long at(int day, int h, int m) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.set(Calendar.YEAR, day / 10000);
        c.set(Calendar.MONTH, (day / 100) % 100 - 1);
        c.set(Calendar.DAY_OF_MONTH, day % 100);
        c.set(Calendar.HOUR_OF_DAY, h);
        c.set(Calendar.MINUTE, m);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static final class FixedTimes implements DayTimes {
        private final long[] times = new long[]{
                AlarmLabelTest.at(DAY, 5, 45), AlarmLabelTest.at(DAY, 7, 0),
                AlarmLabelTest.at(DAY, 12, 0), AlarmLabelTest.at(DAY, 15, 10),
                AlarmLabelTest.at(DAY, 17, 38), AlarmLabelTest.at(DAY, 19, 2)};

        @Override
        public boolean valid() {
            return true;
        }

        @Override
        public long at(int prayer) {
            return times[prayer];
        }
    }

    private static final class OneDay implements DayProvider {
        @Override
        public DayTimes day(int dayOffset, TimeZone tz) {
            return dayOffset == 0 ? new FixedTimes() : null;
        }
    }

    private static final class AllOn implements AlarmPrefs {
        @Override
        public boolean adhanEnabled(int prayer) {
            return true;
        }

        @Override
        public boolean iqamaEnabled(int prayer) {
            return true;
        }

        @Override
        public int iqamaMinutes(int prayer) {
            return 15;
        }

        @Override
        public boolean sunriseEnabled() {
            return true;
        }

        @Override
        public boolean suhoorEnabled() {
            return true;
        }

        @Override
        public int suhoorMinutes() {
            return 90;
        }

        @Override
        public boolean fastingEnabled() {
            return true;
        }

        @Override
        public int fastingHour() {
            return 21;
        }

        @Override
        public boolean adhkarEnabled() {
            return true;
        }

        @Override
        public int adhkarMinutes() {
            return 20;
        }

        @Override
        public boolean dailyEnabled() {
            return true;
        }

        @Override
        public int dailyHour() {
            return 8;
        }
    }

    @Test
    public void dailyAyahAppearsExactlyOnceAndEveryKindHasItsOwnName() {
        AlarmPlanner planner = new AlarmPlanner(new OneDay(), new AllOn());
        long now = at(DAY, 0, 5);
        List<AlarmRequest> plan = planner.plan(now, now + 3L * 24 * 3600 * 1000, CAIRO);

        int daily = 0;
        long dailyAt = 0;
        List<String> labels = new ArrayList<String>();
        Set<String> distinct = new HashSet<String>();
        for (AlarmRequest r : plan) {
            String label = AndroidAlarmGateway.label(r.key(), r.atMillis());
            labels.add(label);
            distinct.add(label);
            if ("آية وحديث اليوم".equals(label)) {
                daily++;
                dailyAt = r.atMillis();
            }
        }

        // الآية والحديث: منبه واحد بس في اليوم، الساعة ٨ الصبح.
        assertEquals("آية وحديث اليوم لازم تظهر مرة واحدة في اليوم — ظهرت " + daily
                + " مرة: " + labels, 1, daily);
        Calendar c = Calendar.getInstance(CAIRO);
        c.setTimeInMillis(dailyAt);
        assertEquals("ساعة آية وحديث اليوم", 8, c.get(Calendar.HOUR_OF_DAY));
        assertEquals("دقيقة آية وحديث اليوم", 0, c.get(Calendar.MINUTE));

        // ومفيش نوعين بيتشاركوا نفس الاسم في السجل.
        assertEquals("أسماء منبهات مكرّرة: " + labels, labels.size(), distinct.size());
        assertTrue("أذكار الصباح مش في السجل", distinct.contains("أذكار الصباح"));
        assertTrue("أذكار المساء مش في السجل", distinct.contains("أذكار المساء"));
        assertTrue("أذكار بعد الفجر مش في السجل", distinct.contains("أذكار بعد الفجر"));
        assertTrue("تذكير الصيام مش في السجل", distinct.contains("تذكير الصيام"));
        assertTrue("السحور مش في السجل", distinct.contains("السحور"));
    }

    @Test
    public void prayerAdhkarIsNamedAfterItsPrayer() {
        for (int p = 0; p < 6; p++) {
            if (p == PrayerTimes.SUNRISE) continue;
            String label = AndroidAlarmGateway.label(AlarmKey.of(AlarmKind.PRAYER_ADHKAR, p, DAY));
            assertEquals("أذكار بعد " + PrayerTimes.NAMES[p], label);
        }
    }
}
