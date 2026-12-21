package com.store.iman.sched;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** السجل بيتخزن نص ويرجع زي ما هو، والسطور الخربانة بتتخطى. */
public class LedgerCodecTest {

    @Test
    public void roundTripsEveryField() {
        MemoryLedger ledger = new MemoryLedger();
        ledger.put(new AlarmEntry(AlarmKey.of(AlarmKind.ADHAN, 0, 20261218),
                AlarmState.FIRED, 1_800_000_000_000L, 7, 1_800_000_030_000L, "تأخير 3ث"));
        ledger.put(new AlarmEntry(AlarmKey.of(AlarmKind.IQAMA, 4, 20261218),
                AlarmState.MISSED, 1_800_000_100_000L, 7, 1_800_000_400_000L, "فات ومضربش"));

        String blob = LedgerCodec.encode(ledger.entries());
        List<AlarmEntry> back = LedgerCodec.decode(blob);

        assertEquals(2, back.size());
        AlarmEntry first = back.get(0);
        assertEquals(AlarmKey.of(AlarmKind.ADHAN, 0, 20261218), first.key());
        assertEquals(AlarmState.FIRED, first.state());
        assertEquals(1_800_000_000_000L, first.scheduledAt());
        assertEquals(7, first.generation());
        assertEquals("تأخير 3ث", first.note());
    }

    @Test
    public void brokenLinesAreSkipped() {
        String blob = "adhan:0:20261218|FIRED|1|2|3|\n"
                + "سطر خربان\n"
                + "iqama:1:20261218|NOT_A_STATE|1|2|3|\n"
                + "iqama:1:20261218|SCHEDULED|1|2|3|";
        List<AlarmEntry> back = LedgerCodec.decode(blob);
        assertEquals(2, back.size());
        assertEquals(AlarmState.FIRED, back.get(0).state());
        assertEquals(AlarmState.SCHEDULED, back.get(1).state());
    }

    @Test
    public void pipesInNoteDoNotBreakTheLine() {
        MemoryLedger ledger = new MemoryLedger();
        ledger.put(new AlarmEntry(AlarmKey.of(AlarmKind.ADHAN, 2, 20261218),
                AlarmState.MISSED, 5L, 1, 6L, "a|b\nc"));
        List<AlarmEntry> back = LedgerCodec.decode(LedgerCodec.encode(ledger.entries()));
        assertEquals(1, back.size());
        assertTrue("النص محافظ عليه من غير ما يكسر السطر", back.get(0).note().indexOf('|') < 0);
        assertTrue(back.get(0).note().contains("a"));
        assertTrue(back.get(0).note().contains("c"));
    }

    @Test
    public void emptyBlobGivesEmptyLedger() {
        assertEquals(0, LedgerCodec.decode(null).size());
        assertEquals(0, LedgerCodec.decode("").size());
    }
}
