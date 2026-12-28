package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.store.iman.PrayerTimes;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * نوافذ الاستيقاظ: لكل تنبيه نافذة ١٠ دقايق قبل / ٥ بعد، والنوافذ المتقاربة بتتدمج.
 * الفحص بيقيس كام نافذة في اليوم ومجموع وقتها.
 */
public class PrayerWindowTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");
    private static final int DAY = 20261218;

    static long at(int day, int h, int m) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.clear();
        c.set(day / 10000, day / 100 % 100 - 1, day % 100, h, m, 0);
        return c.getTimeInMillis();
    }

    private static final class Times implements DayTimes {
        final long[] t = new long[]{
                PrayerWindowTest.at(DAY, 5, 0), PrayerWindowTest.at(DAY, 6, 30),
                PrayerWindowTest.at(DAY, 12, 0), PrayerWindowTest.at(DAY, 15, 30),
                PrayerWindowTest.at(DAY, 18, 0), PrayerWindowTest.at(DAY, 19, 30)};

        @Override
        public boolean valid() {
            return true;
        }

        @Override
        public long at(int prayer) {
            return t[prayer];
        }
    }

    private static final class Days implements DayProvider {
        @Override
        public DayTimes day(int offset, TimeZone tz) {
            return offset == 0 ? new Times() : null;
        }
    }

    private static final class Toggles implements AlarmPrefs {
        @Override
        public boolean adhanEnabled(int p) {
            return true;
        }

        @Override
        public boolean iqamaEnabled(int p) {
            return true;
        }

        @Override
        public int iqamaMinutes(int p) {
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
            return false;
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

    private static List<AlarmRequest> plan() {
        long now = at(DAY, 0, 1);
        long until = at(DAY, 23, 59);
        List<AlarmRequest> all = new AlarmPlanner(new Days(), new Toggles()).plan(now, until, CAIRO);
        List<AlarmRequest> windows = new ArrayList<AlarmRequest>();
        for (AlarmRequest r : all) {
            if (r.key().kind() == AlarmKind.WINDOW) windows.add(r);
        }
        return windows;
    }

    @Test
    public void windowsCoverTheDayWithoutOverlap() {
        List<AlarmRequest> w = plan();
        assertTrue("فيه نوافذ", w.size() > 0);
        long totalMin = 0;
        for (int i = 0; i < w.size(); i++) {
            AlarmRequest r = w.get(i);
            long minutes = (r.meta() - r.atMillis()) / 60000L;
            totalMin += minutes;
            assertTrue("النافذة بين ١٥ و٦٠ دقيقة: " + minutes, minutes >= 15 && minutes <= 60);
            if (i > 0) {
                AlarmRequest prev = w.get(i - 1);
                assertTrue("النوافذ مش متداخلة", r.atMillis() > prev.meta());
                long gap = (r.atMillis() - prev.meta()) / 60000L;
                assertTrue("مفيش نافذتين بينهم أقل من ١٥ دقيقة (فيه " + gap + ")", gap >= 15);
            }
        }
        System.out.println("WINDOWS count=" + w.size() + " totalMin=" + totalMin
                + " of " + (24 * 60) + "min");
    }

    @Test
    public void fajrAndMorningAdhkarAndDailyAreMerged() {
        // الفجر ٥:٠٠ (+ أذكار الصباح بعده بـ٢٠) وآية اليوم ٨:٠٠ — لازم يبقوا نوافذ قليلة
        // مش واحدة لكل تنبيه.
        List<AlarmRequest> all = new AlarmPlanner(new Days(), new Toggles())
                .plan(at(DAY, 0, 1), at(DAY, 12, 0), CAIRO);
        int alerts = 0;
        int windows = 0;
        for (AlarmRequest r : all) {
            if (r.key().kind() == AlarmKind.WINDOW) windows++;
            else if (r.key().kind() != AlarmKind.PREFLIGHT && r.key().kind() != AlarmKind.SOUND_CHECK
                    && r.key().kind() != AlarmKind.WINDOW_END) alerts++;
        }
        assertTrue("نوافذ أقل من التنبيهات", windows < alerts);
        System.out.println("MORNING alerts=" + alerts + " windows=" + windows);
    }
}
