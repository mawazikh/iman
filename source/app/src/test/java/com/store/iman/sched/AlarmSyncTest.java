package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * قلب المعمارية: سجل دائم لكل حدث، مسار واحد للجدولة، وسياسة تأخير ٦٠ ثانية.
 */
public class AlarmSyncTest {

    private static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");
    private static final int DAY1 = 20261218;
    private static final int DAY2 = 20261219;

    /** ساعة بتتحكم فيها من التيست. */
    private static final class FakeClock implements AlarmSync.Clock {
        long now;

        FakeClock(long now) {
            this.now = now;
        }

        @Override
        public long now() {
            return now;
        }
    }

    /** بوابة بتحفظ اللي اتحط واللي اتلغى بدل ما تلمس AlarmManager. */
    private static final class FakeGateway implements AlarmSync.Gateway {
        final List<AlarmRequest> scheduled = new ArrayList<AlarmRequest>();
        final List<AlarmKey> cancelled = new ArrayList<AlarmKey>();
        final List<String> scheduledWithGeneration = new ArrayList<String>();
        long heartbeat;
        boolean heartbeatOk = true;

        /** لو true، البوابة بترفض التسجيل زي ما النظام بيعمل. */
        boolean refuse;

        @Override
        public boolean schedule(AlarmRequest request, int generation) {
            if (refuse) return false;
            scheduled.add(request);
            scheduledWithGeneration.add(request.key().id() + "#" + generation);
            return true;
        }

        @Override
        public void cancel(AlarmKey key) {
            cancelled.add(key);
        }

        @Override
        public boolean scheduleHeartbeat(long atMillis) {
            heartbeat = atMillis;
            return heartbeatOk;
        }

        List<String> ids() {
            List<String> out = new ArrayList<String>();
            for (AlarmRequest r : scheduled) out.add(r.key().id());
            return out;
        }

        void reset() {
            scheduled.clear();
            cancelled.clear();
            scheduledWithGeneration.clear();
        }
    }

    /** خطة بسيطة نتحكم فيها: كل حدث له هوية ووقت. */
    private static final class FakePlanner implements AlarmSync.Planner {
        final List<AlarmRequest> requests = new ArrayList<AlarmRequest>();
        /** true = المواقيت مش محسوبة (البلانر الحقيقي بيرجّع null). */
        boolean cantCompute;

        @Override
        public List<AlarmRequest> plan(long now, long until, TimeZone tz) {
            if (cantCompute) return null;
            List<AlarmRequest> out = new ArrayList<AlarmRequest>();
            for (AlarmRequest r : requests) {
                if (r.atMillis() < until) out.add(r);
            }
            return out;
        }
    }

    private MemoryLedger ledger;
    private FakeGateway gateway;
    private FakePlanner planner;
    private FakeClock clock;
    private AlarmSync sync;

    private static long at(int hhmm, int day) {
        java.util.Calendar c = java.util.Calendar.getInstance(CAIRO);
        c.set(day / 10000, (day / 100) % 100 - 1, day % 100, hhmm / 100, hhmm % 100, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Before
    public void setUp() {
        ledger = new MemoryLedger();
        gateway = new FakeGateway();
        planner = new FakePlanner();
        clock = new FakeClock(at(800, DAY1));   // ٨ الصبح
        sync = new AlarmSync(ledger, planner, gateway, clock);
    }

    @Test
    public void rebuildSchedulesEveryPlannedOccurrence() {
        planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1), at(1200, DAY1)));
        planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.IQAMA, 2, DAY1), at(1215, DAY1)));

        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.START, CAIRO);

        assertEquals(2, report.scheduled);
        assertEquals(2, gateway.scheduled.size());
        assertEquals(AlarmState.SCHEDULED, ledger.get(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1)).state());
        assertEquals(AlarmState.SCHEDULED, ledger.get(AlarmKey.of(AlarmKind.IQAMA, 2, DAY1)).state());
        assertTrue("منبه منتصف الليل بيتحط في كل إعادة بناء", gateway.heartbeat > clock.now);
    }

    @Test
    public void samePrayerOnTwoDaysIsTwoOccurrences() {
        planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.ADHAN, 0, DAY1), at(500, DAY1)));
        planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.ADHAN, 0, DAY2), at(500, DAY2)));
        clock.now = at(400, DAY1);

        sync.rebuild(AlarmSync.Reason.BOOT, CAIRO);

        assertEquals("حدثين مختلفين", 2, gateway.scheduled.size());
        assertNotNull(ledger.get(AlarmKey.of(AlarmKind.ADHAN, 0, DAY1)));
        assertNotNull(ledger.get(AlarmKey.of(AlarmKind.ADHAN, 0, DAY2)));

        // فجر النهاردة ضرب — فجر بكرة لسه متسجل ومستني
        AlarmKey firedKey = AlarmKey.of(AlarmKind.ADHAN, 0, DAY1);
        AlarmSync.Outcome first = sync.dispatch(firedKey, at(500, DAY1), 1, at(500, DAY1));
        assertEquals(AlarmSync.Outcome.FIRED, first);
        // الصوت بدأ فعلًا → دلوقتي FIRED. قبل كده STARTED.
        sync.confirmPlayed(firedKey, at(500, DAY1));
        assertEquals(AlarmState.SCHEDULED, ledger.get(AlarmKey.of(AlarmKind.ADHAN, 0, DAY2)).state());
    }

    @Test
    public void duplicateDeliveryNeverPlaysTwice() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        assertEquals(AlarmSync.Outcome.FIRED, sync.dispatch(key, scheduled, 1, scheduled + 2_000L));
        // محاولة أولى لسه حيّة (مش FIRED): الوصول التاني «محاولة جارية» مش «مكرر»،
        // لأن STARTED ممكن تكون عملية ماتت قبل الصوت — ووقتها لازم يتعافى.
        assertEquals("تاني مرة = محاولة جارية", AlarmSync.Outcome.PENDING_ATTEMPT,
                sync.dispatch(key, scheduled, 1, scheduled + 3_000L));
        assertEquals("تالت مرة كمان = محاولة جارية", AlarmSync.Outcome.PENDING_ATTEMPT,
                sync.dispatch(key, scheduled, 1, scheduled + 60_000L));
        assertEquals("وصل بس الصوت لسه ماابدأش", AlarmState.STARTED, ledger.get(key).state());
        sync.confirmPlayed(key, scheduled + 2_000L);
        assertEquals(AlarmState.FIRED, ledger.get(key).state());
    }

    @Test
    public void lateWithinToleranceFires() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        assertEquals(AlarmSync.Outcome.FIRED, sync.dispatch(key, scheduled, 1, scheduled + 60_000L));
    }

    @Test
    public void lateBeyondToleranceIsMissedAndNeverPlays() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        assertEquals(AlarmSync.Outcome.MISSED, sync.dispatch(key, scheduled, 1, scheduled + 61_000L));
        assertEquals(AlarmState.MISSED, ledger.get(key).state());
        assertEquals("لو وصل تاني بعد الفوات ميتضربش", AlarmSync.Outcome.IGNORED_DUPLICATE,
                sync.dispatch(key, scheduled, 1, scheduled + 120_000L));
    }

    @Test
    public void missedOccurrenceIsNotScheduledAgain() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        sync.dispatch(key, scheduled, 1, scheduled + 61_000L);

        gateway.reset();
        clock.now = at(1230, DAY1);
        sync.rebuild(AlarmSync.Reason.KEEPER, CAIRO);

        assertFalse("الحدث الفايت مايتجدولش تاني", gateway.ids().contains(key.id()));
        assertEquals(AlarmState.MISSED, ledger.get(key).state());
    }

    @Test
    public void staleIntentFromAnOldPlanIsIgnored() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        // منبه قديم بنفس الهوية لكن بوقت مختلف = مش هو المتسجل دلوقتي
        assertEquals(AlarmSync.Outcome.IGNORED_STALE,
                sync.dispatch(key, scheduled + 3_600_000L, 1, scheduled + 3_600_000L));
        assertEquals("حالته ما اتغيرتش", AlarmState.SCHEDULED, ledger.get(key).state());
    }

    @Test
    public void rebuildAfterRestartSchedulesOnlyWhatIsStillPending() {
        AlarmKey fired = AlarmKey.of(AlarmKind.ADHAN, 0, DAY1);
        AlarmKey upcoming = AlarmKey.of(AlarmKind.ADHAN, 3, DAY1);
        planner.requests.add(new AlarmRequest(fired, at(500, DAY1)));
        planner.requests.add(new AlarmRequest(upcoming, at(1600, DAY1)));
        clock.now = at(400, DAY1);
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        assertEquals(AlarmSync.Outcome.FIRED, sync.dispatch(fired, at(500, DAY1), 1, at(500, DAY1)));
        sync.confirmPlayed(fired, at(500, DAY1));   // الصوت بدأ فعلًا

        // «الريستارت»: عملية جديدة، نفس السجل، بوابة جديدة
        FakeGateway afterBoot = new FakeGateway();
        AlarmSync restarted = new AlarmSync(ledger, planner, afterBoot, clock);
        clock.now = at(1000, DAY1);
        AlarmSync.Report report = restarted.rebuild(AlarmSync.Reason.BOOT, CAIRO);

        assertEquals("اللي ضرب مايتجدولش", 1, report.scheduled);
        assertEquals(1, afterBoot.scheduled.size());
        assertEquals(upcoming, afterBoot.scheduled.get(0).key());
        assertEquals(1, report.skipped);
        assertEquals(AlarmState.FIRED, ledger.get(fired).state());
        assertEquals(AlarmState.SCHEDULED, ledger.get(upcoming).state());
    }

    @Test
    public void rebuildDoesNotRescheduleWhatAlreadyFired() {
        AlarmKey key = AlarmKey.of(AlarmKind.IQAMA, 4, DAY1);
        long scheduled = at(1900, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        sync.dispatch(key, scheduled, 1, scheduled);
        sync.confirmPlayed(key, scheduled);

        gateway.reset();
        clock.now = scheduled + 60_000L;
        sync.rebuild(AlarmSync.Reason.AFTER_ALERT, CAIRO);
        assertFalse(gateway.ids().contains(key.id()));
    }

    @Test
    public void cancelledWhenTheSettingTurnsOffAndBackOn() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 3, DAY1);
        planner.requests.add(new AlarmRequest(key, at(1600, DAY1)));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        assertEquals(AlarmState.SCHEDULED, ledger.get(key).state());

        // المستخدم قفل أذان العصر
        planner.requests.clear();
        clock.now = at(1000, DAY1);
        AlarmSync.Report off = sync.rebuild(AlarmSync.Reason.SETTINGS_CHANGED, CAIRO);
        assertEquals(1, off.cancelled);
        assertEquals(key, gateway.cancelled.get(0));
        assertEquals(AlarmState.CANCELED, ledger.get(key).state());

        // رجّعها تاني
        gateway.reset();
        planner.requests.add(new AlarmRequest(key, at(1600, DAY1)));
        AlarmSync.Report on = sync.rebuild(AlarmSync.Reason.SETTINGS_CHANGED, CAIRO);
        assertEquals(1, on.scheduled);
        assertEquals(AlarmState.SCHEDULED, ledger.get(key).state());
    }

    @Test
    public void occurrenceThatAlreadyPassedIsRecordedAsMissedOnRebuild() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 0, DAY1);
        planner.requests.add(new AlarmRequest(key, at(500, DAY1)));
        clock.now = at(1400, DAY1);   // التطبيق فتح بعد الفجر بكتير

        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.START, CAIRO);

        assertEquals(1, report.missed);
        assertEquals(0, report.scheduled);
        assertEquals(AlarmState.MISSED, ledger.get(key).state());
    }

    @Test
    public void twoConcurrentRebuildsNeverScheduleTheSameOccurrenceTwicePerGeneration() throws Exception {
        for (int p = 0; p < 5; p++) {
            planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.ADHAN, p, DAY1), at(1200 + p * 60, DAY1)));
        }
        final CountDownLatch start = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(2);
        Runnable job = new Runnable() {
            @Override
            public void run() {
                try {
                    start.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                }
                sync.rebuild(AlarmSync.Reason.BOOT, CAIRO);
                done.countDown();
            }
        };
        new Thread(job).start();
        new Thread(job).start();
        start.countDown();
        assertTrue("الاتنين خلصوا", done.await(10, TimeUnit.SECONDS));

        Set<String> unique = new HashSet<String>(gateway.scheduledWithGeneration);
        assertEquals("مفيش نفس الحدث مرتين في نفس الجيل",
                gateway.scheduledWithGeneration.size(), unique.size());
        assertEquals(10, gateway.scheduled.size());   // ٥ أحداث × إعادتين
    }

    @Test
    public void generationIncreasesOnEveryRebuild() {
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        int first = ledger.generation();
        sync.rebuild(AlarmSync.Reason.MIDNIGHT, CAIRO);
        assertEquals(first + 1, ledger.generation());
    }

    @Test
    public void pendingOnlyReturnsFutureScheduledEntries() {
        AlarmKey past = AlarmKey.of(AlarmKind.ADHAN, 0, DAY1);
        AlarmKey future = AlarmKey.of(AlarmKind.ADHAN, 3, DAY1);
        planner.requests.add(new AlarmRequest(past, at(500, DAY1)));
        planner.requests.add(new AlarmRequest(future, at(1600, DAY1)));
        clock.now = at(400, DAY1);
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        List<AlarmEntry> pending = sync.pending(at(1000, DAY1));
        assertEquals(1, pending.size());
        assertEquals(future, pending.get(0).key());
        assertNull(ledger.get(AlarmKey.of(AlarmKind.ADHAN, 5, DAY2)));
    }

    /** «قرص» مشترك بين كائنين للسجل — عشان نتأكد إن كل عملية بتقرا من جديد جوه القفل. */
    private static final class Disk {
        final java.util.Map<String, AlarmEntry> rows = new java.util.LinkedHashMap<String, AlarmEntry>();
        int generation;
    }

    private static final class DiskLedger implements AlarmLedger {
        private final Disk disk;
        private final java.util.Map<String, AlarmEntry> cache = new java.util.LinkedHashMap<String, AlarmEntry>();
        private int generation;

        DiskLedger(Disk disk) {
            this.disk = disk;
            reload();
        }

        @Override
        public void reload() {
            cache.clear();
            cache.putAll(disk.rows);
            generation = disk.generation;
        }

        @Override
        public void flush() {
            disk.rows.clear();
            disk.rows.putAll(cache);
            disk.generation = generation;
        }

        @Override
        public AlarmEntry get(AlarmKey key) {
            return key == null ? null : cache.get(key.id());
        }

        @Override
        public void put(AlarmEntry entry) {
            cache.put(entry.key().id(), entry);
        }

        @Override
        public java.util.List<AlarmEntry> entries() {
            return new ArrayList<AlarmEntry>(cache.values());
        }

        @Override
        public int generation() {
            return generation;
        }

        @Override
        public void setGeneration(int generation) {
            this.generation = generation;
        }

        @Override
        public void pruneBefore(int day) {
            java.util.List<String> drop = new ArrayList<String>();
            for (java.util.Map.Entry<String, AlarmEntry> e : cache.entrySet()) {
                if (e.getValue().key().day() < day) drop.add(e.getKey());
            }
            for (String k : drop) cache.remove(k);
        }

        @Override
        public void clear() {
            cache.clear();
            generation = 0;
            flush();
        }
    }

    @Test
    public void aSecondSyncInstanceNeverUndoesWhatAnotherOneRecorded() {
        Disk disk = new Disk();
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));

        // نسختين من نفس السجل زي ما بيحصل لما التطبيق يفتح أكتر من مسار
        AlarmSync first = new AlarmSync(new DiskLedger(disk), planner, gateway, clock);
        AlarmSync second = new AlarmSync(new DiskLedger(disk), planner, gateway, clock);
        clock.now = at(1000, DAY1);
        second.rebuild(AlarmSync.Reason.START, CAIRO);   // النسخة التانية بنت خطة

        assertEquals(AlarmSync.Outcome.FIRED,
                first.dispatch(key, scheduled, 1, scheduled + 1_000L));
        first.confirmPlayed(key, scheduled + 1_000L);

        gateway.reset();
        clock.now = scheduled + 2_000L;
        second.rebuild(AlarmSync.Reason.AFTER_ALERT, CAIRO);

        assertFalse("الحدث اللي ضرب مايتجدولش تاني من نسخة قديمة",
                gateway.ids().contains(key.id()));
        assertEquals(AlarmState.FIRED, first.ledger().get(key).state());
    }

    /** النظام رفض تسجيل المنبه: السجل لازم يقول SCHEDULE_FAILED، مش SCHEDULED. */
    @Test
    public void refusedScheduleIsRecordedAsFailedNotScheduled() {
        planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1), at(1200, DAY1)));
        gateway.refuse = true;

        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.START, CAIRO);

        assertEquals("مفيش جدولة ناجحة", 0, report.scheduled);
        assertEquals("فشل واحد", 1, report.failed);
        assertEquals(AlarmState.SCHEDULE_FAILED,
                ledger.get(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1)).state());
        assertTrue("السجل بيقول فشل في الملخص", report.summary().contains("فشل"));

        gateway.refuse = false;
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        assertEquals(AlarmState.SCHEDULED,
                ledger.get(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1)).state());
    }

    /** فرق مللي ثانية بين وقت المنبه والسجل مش «جدولة قديمة» — كان بيسكّت التنبيه. */
    @Test
    public void millisecondDriftIsNotTreatedAsStale() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        AlarmSync.Outcome out = sync.dispatch(key, scheduled + 400L, 1, scheduled + 500L);
        assertEquals("فرق ٤٠٠ مللي مش stale", AlarmSync.Outcome.FIRED, out);
    }

    /** وصول مبكر جدًا (دقيقة قبل الوقت) ميتقبلش. */
    @Test
    public void earlyArrivalBeyondToleranceIsRejected() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        AlarmSync.Outcome out = sync.dispatch(key, scheduled, 1, scheduled - 10 * 60_000L);
        // مبكر ١٠ دقايق: إعادة تسليح بدل الاستهلاك — الحدث مايتلغيش.
        assertEquals("مبكر ١٠ دقايق = إعادة تسليح", AlarmSync.Outcome.IGNORED_EARLY, out);
        assertEquals("الحدث لسه SCHEDULED", AlarmState.SCHEDULED, ledger.get(key).state());
    }

    /** وصول مبكر بثواني (جيتّر عادي) لسه يضرب. */
    @Test
    public void slightEarlyArrivalStillFires() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        AlarmSync.Outcome out = sync.dispatch(key, scheduled, 1, scheduled - 3_000L);
        assertEquals("مبكر ٣ ثواني = FIRED", AlarmSync.Outcome.FIRED, out);
    }
    /**
     * خطة فاضية (مواقيت مش محسوبة أو موقع ناقص) ممنوع تلغي الجدولة الموجودة:
     * ده كان بيوقّف كل منبهات باقي اليوم بعد أول تنبيه.
     */
    @Test
    public void emptyPlanCancelsNothing() {
        planner.requests.add(new AlarmRequest(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1), at(1200, DAY1)));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        assertEquals(1, gateway.scheduled.size());
        gateway.reset();

        planner.cantCompute = true;      // المواقيت بقت مش محسوبة
        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.AFTER_ALERT, CAIRO);

        assertEquals("مفيش إلغاء لما الخطة مش محسوبة", 0, gateway.cancelled.size());
        assertEquals("مفيش جدولة جديدة", 0, gateway.scheduled.size());
        assertEquals("الخطة اتسجلت فاضية", 0, report.planned);
        assertEquals("المنبه القديم لسه متسجل في السجل", AlarmState.SCHEDULED,
                ledger.get(AlarmKey.of(AlarmKind.ADHAN, 2, DAY1)).state());
    }

    /**
     * نفس دالة القرار في المكانين: نافذة النوع من AlarmPolicy مش ٦٠ ثانية ثابتة.
     * إقامة متأخرة ٥ دقايق لسه جوه نافذتها (١٠ دقايق) → تتعاد تسليحها، مش تتسجل فاتت.
     */
    @Test
    public void rebuildUsesTheKindWindowNotAFlatSixtySeconds() {
        AlarmKey key = AlarmKey.of(AlarmKind.IQAMA, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        clock.now = scheduled + 5L * 60_000L;

        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.BOOT, CAIRO);

        assertEquals("جوه نافذة الإقامة — يتعاد تسليحه", 1, report.scheduled);
        assertEquals(0, report.missed);
        assertEquals(AlarmState.SCHEDULED, ledger.get(key).state());
    }

    /**
     * الأذان برضه بنافذته (٦٠ ثانية): متأخر ٥ دقايق = فات، ومنبه النظام يتلغي فورًا
     * والحدث يتبلّغ عنه في التقرير عشان يطلع له إشعار مسموع.
     */
    @Test
    public void missedOnRebuildCancelsTheSystemAlarmAndIsReported() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 2, DAY1);
        long scheduled = at(1200, DAY1);
        planner.requests.add(new AlarmRequest(key, scheduled));
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        gateway.reset();

        clock.now = scheduled + 5L * 60_000L;
        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.KEEPER, CAIRO);

        assertEquals(AlarmState.MISSED, ledger.get(key).state());
        assertTrue("منبه النظام يتلغي لما الحدث يبقى فات", gateway.cancelled.contains(key));
        assertEquals("الحدث الفايت بيتبلّغ عنه", 1, report.justMissed.size());
        assertEquals(key, report.justMissed.get(0).key());
    }

    /**
     * حدث SCHEDULED وقته عدّى ومش في الخطة: ده مش «المستخدم قفله» — ده تنبيه ما ضربش.
     * كان بيتسجل CANCELED فكان يختفي من التشخيص.
     */
    @Test
    public void pastScheduledEventMissingFromPlanIsMissedNotCancelled() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 0, DAY1);
        planner.requests.add(new AlarmRequest(key, at(500, DAY1)));
        clock.now = at(400, DAY1);
        sync.rebuild(AlarmSync.Reason.START, CAIRO);
        assertEquals(AlarmState.SCHEDULED, ledger.get(key).state());

        planner.requests.clear();
        clock.now = at(1400, DAY1);
        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.SETTINGS_CHANGED, CAIRO);

        assertEquals("فات، مش اتلغى", AlarmState.MISSED, ledger.get(key).state());
        assertEquals(0, report.cancelled);
        assertEquals(1, report.missed);
        assertEquals(1, report.justMissed.size());
    }

    /** حدث لسه جاي ومش في الخطة = المستخدم قفله فعلًا → CANCELED زي ما هو. */
    @Test
    public void futureScheduledEventMissingFromPlanStaysCancelled() {
        AlarmKey key = AlarmKey.of(AlarmKind.ADHAN, 3, DAY1);
        planner.requests.add(new AlarmRequest(key, at(1600, DAY1)));
        clock.now = at(1000, DAY1);
        sync.rebuild(AlarmSync.Reason.START, CAIRO);

        planner.requests.clear();
        AlarmSync.Report report = sync.rebuild(AlarmSync.Reason.SETTINGS_CHANGED, CAIRO);

        assertEquals(AlarmState.CANCELED, ledger.get(key).state());
        assertEquals(1, report.cancelled);
        assertEquals(0, report.justMissed.size());
    }
}
