package com.store.iman.sched;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** سياسة التأخير: ≤ ٦٠ ثانية يضرب، > ٦٠ ثانية ميتضربش. */
public class AlarmPolicyTest {

    private static final long AT = 1_800_000_000_000L;

    @Test
    public void onTimeFires() {
        assertEquals(AlarmPolicy.Decision.FIRE, AlarmPolicy.decide(AT, AT));
    }

    @Test
    public void earlyFires() {
        assertEquals("المنبه اللي بيوصل بدري يضرب", AlarmPolicy.Decision.FIRE,
                AlarmPolicy.decide(AT, AT - 5_000L));
    }

    @Test
    public void fiftyNineSecondsFires() {
        assertEquals(AlarmPolicy.Decision.FIRE, AlarmPolicy.decide(AT, AT + 59_000L));
    }

    @Test
    public void exactlySixtySecondsFires() {
        assertEquals("الحد نفسه داخل السماحية", AlarmPolicy.Decision.FIRE,
                AlarmPolicy.decide(AT, AT + 60_000L));
    }

    @Test
    public void sixtyOneSecondsIsMissed() {
        assertEquals(AlarmPolicy.Decision.MISS, AlarmPolicy.decide(AT, AT + 60_001L));
    }

    @Test
    public void minutesLateIsMissed() {
        assertEquals(AlarmPolicy.Decision.MISS, AlarmPolicy.decide(AT, AT + 5 * 60_000L));
    }

    @Test
    public void unknownTimeIsMissed() {
        assertEquals(AlarmPolicy.Decision.MISS, AlarmPolicy.decide(0L, AT));
    }

    @Test
    public void delayIsReported() {
        assertEquals(90_000L, AlarmPolicy.delayMs(AT, AT + 90_000L));
        assertEquals(-1_000L, AlarmPolicy.delayMs(AT, AT - 1_000L));
    }
}
