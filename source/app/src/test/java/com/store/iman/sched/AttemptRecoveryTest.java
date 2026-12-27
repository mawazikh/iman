package com.store.iman.sched;

import com.store.iman.PrayerTimes;

import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

/**
 * استرداد المحاولات: STARTED مش «ضرب»، والفرق بين محاولة حيّة وعملية ماتت.
 * الحالات الأربعة اللي طلبها المالك.
 */
public class AttemptRecoveryTest {

    private static final long T = 1_800_000_000_000L;
    private static final TimeZone TZ = TimeZone.getTimeZone("Africa/Cairo");

    private MemoryLedger ledger;
    private AlarmSync sync;
    private AlarmKey key;

    private static final AlarmSync.Gateway GATEWAY = new AlarmSync.Gateway() {
        @Override
        public boolean schedule(AlarmRequest request, int generation) {
            return true;
        }

        @Override
        public void cancel(AlarmKey key) {
        }

        @Override
        public boolean scheduleHeartbeat(long atMillis) {
            return true;
        }
    };

    @Before
    public void setUp() {
        ledger = new MemoryLedger();
        sync = new AlarmSync(ledger, new AlarmSync.Planner() {
            @Override
            public List<AlarmRequest> plan(long now, long until, TimeZone tz) {
                return new java.util.ArrayList<AlarmRequest>();
            }
        }, GATEWAY, new AlarmSync.Clock() {
            @Override
            public long now() {
                return T;
            }
        });
        key = AlarmKey.of(AlarmKind.ADHAN, PrayerTimes.FAJR, AlarmKey.dayOf(T, TZ));
        ledger.put(new AlarmEntry(key, AlarmState.SCHEDULED, T, 1, T, ""));
        AlarmSync.clearAttempt(key.id());
    }

    @Test
    public void firstDeliveryStartsAndSecondIsPendingNotDuplicate() {
        assertEquals("أول وصول = يضرب", AlarmSync.Outcome.FIRED, sync.dispatch(key, T, 1, T + 1_000L));
        assertEquals("الحالة STARTED مش FIRED", AlarmState.STARTED, ledger.get(key).state());
        assertEquals("تاني وصول والمحاولة حيّة = محاولة جارية",
                AlarmSync.Outcome.PENDING_ATTEMPT, sync.dispatch(key, T, 1, T + 30_000L));
    }

    @Test
    public void deadAttemptIsRecoveredAt30Seconds() {
        assertEquals(AlarmSync.Outcome.FIRED, sync.dispatch(key, T, 1, T + 1_000L));
        // العملية ماتت قبل الصوت: الذاكرة بتتفرّغ لوحدها
        AlarmSync.clearAttempt(key.id());
        assertEquals("STARTED + مفيش مشغّل حيّ = يتعافى ويضرب",
                AlarmSync.Outcome.FIRED, sync.dispatch(key, T, 1, T + 30_000L));
    }

    @Test
    public void deadAttemptBecomesMissedAfterWindow() {
        assertEquals(AlarmSync.Outcome.FIRED, sync.dispatch(key, T, 1, T + 1_000L));
        AlarmSync.clearAttempt(key.id());
        assertEquals("بعد ٩٠ ثانية = فات، والفحص بينشر إشعار",
                AlarmSync.Outcome.MISSED, sync.dispatch(key, T, 1, T + 90_000L));
    }

    @Test
    public void playedEventIsNeverRepeated() {
        ledger.put(new AlarmEntry(key, AlarmState.FIRED, T, 1, T, ""));
        assertEquals("FIRED = مفيش تكرار أبدًا",
                AlarmSync.Outcome.IGNORED_DUPLICATE, sync.dispatch(key, T, 1, T + 30_000L));
    }

    @Test
    public void earlyArrivalIsReArmedNotConsumed() {
        assertEquals("بدري دقيقة = إعادة تسليح",
                AlarmSync.Outcome.IGNORED_EARLY, sync.dispatch(key, T, 1, T - 60_000L));
        assertEquals("الحدث لسه SCHEDULED — مااتستهلكش",
                AlarmState.SCHEDULED, ledger.get(key).state());
        assertEquals("وبعدها يضرب عادي",
                AlarmSync.Outcome.FIRED, sync.dispatch(key, T, 1, T + 500L));
    }
}
