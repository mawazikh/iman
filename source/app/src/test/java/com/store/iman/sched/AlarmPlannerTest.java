package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.store.iman.PrayerTimes;

import org.junit.Test;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** الخطة: كل يوم له أحداثه بهوية يومه، ومبنية على العلامات بس. */
public class AlarmPlannerTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");
    private static final int DAY1 = 20261218;
    private static final int DAY2 = 20261219;
    private static final int DAY3 = 20261220;

    /** مواقيت ثابتة: ٥:٠٠ فجر، ٦:٣٠ شروق، ١٢:٠٠ ظهر، ١٥:٣٠ عصر، ١٨:٠٠ مغرب، ١٩:٣٠ عشاء. */
    private static final class FixedTimes implements DayTimes {
        final long[] times;

        FixedTimes(int day) {
            times = new long[]{
                    AlarmPlannerTest.at(day, 5, 0), AlarmPlannerTest.at(day, 6, 30),
                    AlarmPlannerTest.at(day, 12, 0), AlarmPlannerTest.at(day, 15, 30),
                    AlarmPlannerTest.at(day, 18, 0), AlarmPlannerTest.at(day, 19, 30)};
        }

        @Override
        public boolean valid() {
            return true;
        }

        @Override
        public long at(int prayer) {
            return times[prayer];
        }
    }

    private static final class FixedDays implements DayProvider {
        @Override
        public DayTimes day(int dayOffset, TimeZone tz) {
            // تلات أيام بس: الحساب بيرجع نفس مواقيت DAY3 لأي يوم بعده، وده كان بيكرّر
            // أحداث اليوم التالت في الخطة ويخلي الأعداد مش حقيقية.
            if (dayOffset > 2) return null;
            int day = dayOffset == 0 ? DAY1 : (dayOffset == 1 ? DAY2 : DAY3);
            return new FixedTimes(day);
        }
    }

    private static final class Toggles implements AlarmPrefs {
        boolean adhan = true;
        boolean iqama = true;
        boolean sunrise = true;
        boolean suhoor;
        boolean fasting;
        boolean daily = true;
        boolean adhkar = true;
        int iqamaMinutes = 15;

        @Override
        public boolean adhanEnabled(int prayer) {
            return adhan;
        }

        @Override
        public boolean iqamaEnabled(int prayer) {
            return iqama;
        }

        @Override
        public int iqamaMinutes(int prayer) {
            return iqamaMinutes;
        }

        @Override
        public boolean sunriseEnabled() {
            return sunrise;
        }

        @Override
        public boolean suhoorEnabled() {
            return suhoor;
        }

        @Override
        public int suhoorMinutes() {
            return 90;
        }

        @Override
        public boolean fastingEnabled() {
            return fasting;
        }

        @Override
        public int fastingHour() {
            return 21;
        }

        @Override
        public boolean adhkarEnabled() {
            return adhkar;
        }

        @Override
        public int adhkarMinutes() {
            return 20;
        }

        @Override
        public boolean dailyEnabled() {
            return daily;
        }

        @Override
        public int dailyHour() {
            return 8;
        }
    }

    static long at(int day, int hour, int minute) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.set(day / 10000, (day / 100) % 100 - 1, day % 100, hour, minute, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static long morning(int day) {
        return at(day, 1, 0);
    }

    private static int count(List<AlarmRequest> plan, AlarmKind kind) {
        int n = 0;
        for (AlarmRequest r : plan) if (r.key().kind() == kind) n++;
        return n;
    }

    private static AlarmRequest find(List<AlarmRequest> plan, AlarmKind kind, int prayer, int day) {
        for (AlarmRequest r : plan) {
            if (r.key().kind() == kind && r.key().prayer() == prayer && r.key().day() == day) return r;
        }
        return null;
    }

    @Test
    public void everyDayHasItsOwnOccurrences() {
        Toggles toggles = new Toggles();
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 3 * 86_400_000L, CAIRO);

        assertEquals("٥ أذان × ٣ أيام", 15, count(plan, AlarmKind.ADHAN));
        assertEquals("٥ إقامة × ٣ أيام", 15, count(plan, AlarmKind.IQAMA));
        assertEquals("شروق كل يوم", 3, count(plan, AlarmKind.SUNRISE));
        assertEquals("إشعار يومي كل يوم", 3, count(plan, AlarmKind.DAILY));
        assertEquals("السحور مقفول", 0, count(plan, AlarmKind.SUHOOR));
        assertEquals("تذكير الصيام مقفول", 0, count(plan, AlarmKind.FASTING));

        AlarmRequest dhuhrToday = find(plan, AlarmKind.ADHAN, PrayerTimes.DHUHR, DAY1);
        AlarmRequest dhuhrTomorrow = find(plan, AlarmKind.ADHAN, PrayerTimes.DHUHR, DAY2);
        assertTrue("الظهر النهاردة", dhuhrToday != null);
        assertTrue("الظهر بكرة حدث تاني", dhuhrTomorrow != null);
        assertFalse("هويتين مختلفتين", dhuhrToday.key().equals(dhuhrTomorrow.key()));
        assertEquals(at(DAY1, 12, 0), dhuhrToday.atMillis());
        assertEquals(at(DAY2, 12, 0), dhuhrTomorrow.atMillis());
    }

    @Test
    public void iqamaIsPrayerPlusItsMinutes() {
        Toggles toggles = new Toggles();
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 86_400_000L, CAIRO);

        AlarmRequest iqama = find(plan, AlarmKind.IQAMA, PrayerTimes.MAGHRIB, DAY1);
        assertEquals(at(DAY1, 18, 15), iqama.atMillis());
    }

    @Test
    public void suhoorCarriesFajrAsMeta() {
        Toggles toggles = new Toggles();
        toggles.suhoor = true;
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 86_400_000L, CAIRO);
        AlarmRequest suhoor = find(plan, AlarmKind.SUHOOR, PrayerTimes.FAJR, DAY1);
        assertTrue(suhoor != null);
        assertEquals("قبل الفجر بـ٩٠ دقيقة", at(DAY1, 3, 30), suhoor.atMillis());
        assertEquals("وقت الفجر محفوظ", at(DAY1, 5, 0), suhoor.meta());
    }

    @Test
    public void togglesDecideWhatIsPlanned() {
        Toggles toggles = new Toggles();
        toggles.adhan = false;
        toggles.iqama = false;
        toggles.sunrise = false;
        toggles.daily = false;
        toggles.adhkar = false;
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 86_400_000L, CAIRO);
        // كل الأصوات مقفولة. أذكار بعد كل صلاة مش مربوطة بمفتاح الأذكار (الصباح/المساء)،
        // فهي بتفضل متجدولة — بنتأكد إن مفيش ولا تنبيه صوتي ولا فحص في الخطة.
        assertEquals("أذان مقفول", 0, count(plan, AlarmKind.ADHAN));
        assertEquals("إقامة مقفولة", 0, count(plan, AlarmKind.IQAMA));
        assertEquals("شروق مقفول", 0, count(plan, AlarmKind.SUNRISE));
        assertEquals("يومي مقفول", 0, count(plan, AlarmKind.DAILY));
        assertEquals("فحص مقفول مع التنبيه", 0, count(plan, AlarmKind.PREFLIGHT));
    }

    @Test
    public void preflightSitsFiveMinutesBeforeEveryPrayer() {
        Toggles toggles = new Toggles();
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 86_400_000L, CAIRO);
        AlarmRequest fajr = find(plan, AlarmKind.PREFLIGHT, PrayerTimes.FAJR, DAY1);
        AlarmRequest isha = find(plan, AlarmKind.PREFLIGHT, PrayerTimes.ISHA, DAY1);
        assertTrue("فحص الفجر", fajr != null);
        assertTrue("فحص العشاء", isha != null);
        assertEquals("قبل الفجر بـ٥ دقايق", at(DAY1, 4, 55), fajr.atMillis());
        assertEquals("قبل العشاء بـ٥ دقايق", at(DAY1, 19, 25), isha.atMillis());
        assertTrue("فحص الشروق", find(plan, AlarmKind.PREFLIGHT, PrayerTimes.SUNRISE, DAY1) != null);
    }

    @Test
    public void soundCheckSitsTwentyMinutesBeforeEveryAdhan() {
        Toggles toggles = new Toggles();
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 86_400_000L, CAIRO);
        AlarmRequest fajr = find(plan, AlarmKind.SOUND_CHECK, PrayerTimes.FAJR, DAY1);
        AlarmRequest isha = find(plan, AlarmKind.SOUND_CHECK, PrayerTimes.ISHA, DAY1);
        assertTrue("فحص صوت الفجر", fajr != null);
        assertTrue("فحص صوت العشاء", isha != null);
        assertEquals("قبل الفجر بعشرين دقيقة", at(DAY1, 4, 40), fajr.atMillis());
        assertEquals("قبل العشاء بعشرين دقيقة", at(DAY1, 19, 10), isha.atMillis());
        // وفحص الجدولة فضل زي ما هو: خمس دقايق.
        assertEquals("قبل الفجر بـ٥ دقايق", at(DAY1, 4, 55),
                find(plan, AlarmKind.PREFLIGHT, PrayerTimes.FAJR, DAY1).atMillis());
    }

    @Test
    public void nothingIsPlannedBeyondTheHorizon() {
        Toggles toggles = new Toggles();
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, at(DAY1, 13, 0), CAIRO);
        for (AlarmRequest r : plan) {
            assertTrue("مفيش حدث بعد آخر الخطة: " + r, r.atMillis() < at(DAY1, 13, 0));
        }
    }

    @Test
    public void fastingAndDailyUseTheirHours() {
        Toggles toggles = new Toggles();
        toggles.fasting = true;
        AlarmPlanner planner = new AlarmPlanner(new FixedDays(), toggles);
        long now = morning(DAY1);

        List<AlarmRequest> plan = planner.plan(now, now + 86_400_000L, CAIRO);
        AlarmRequest fasting = find(plan, AlarmKind.FASTING, AlarmKey.PRAYER_NONE, DAY1);
        AlarmRequest daily = find(plan, AlarmKind.DAILY, AlarmKey.PRAYER_NONE, DAY1);
        assertEquals(at(DAY1, 21, 0), fasting.atMillis());
        assertEquals(at(DAY1, 8, 0), daily.atMillis());
    }
}
