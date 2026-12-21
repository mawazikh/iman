package com.store.iman.sched;

import java.util.ArrayList;
import java.util.List;

/**
 * تخزين السجل كنص: سطر لكل حدث.
 * الشكل: id|state|scheduledAt|generation|updatedAt|note
 */
public final class LedgerCodec {

    private LedgerCodec() {
    }

    public static String encode(List<AlarmEntry> entries) {
        StringBuilder sb = new StringBuilder();
        for (AlarmEntry e : entries) {
            if (e == null || e.key() == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.key().id()).append('|')
                    .append(e.state().name()).append('|')
                    .append(e.scheduledAt()).append('|')
                    .append(e.generation()).append('|')
                    .append(e.updatedAt()).append('|')
                    .append(clean(e.note()));
        }
        return sb.toString();
    }

    public static List<AlarmEntry> decode(String blob) {
        List<AlarmEntry> out = new ArrayList<AlarmEntry>();
        if (blob == null || blob.isEmpty()) return out;
        String[] lines = blob.split("\n");
        for (String line : lines) {
            if (line == null || line.isEmpty()) continue;
            String[] p = line.split("\\|", -1);
            if (p.length < 5) continue;
            AlarmKey key = AlarmKey.parse(p[0]);
            if (key == null) continue;
            AlarmState state;
            try {
                state = AlarmState.valueOf(p[1]);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            long scheduledAt, updatedAt;
            int generation;
            try {
                scheduledAt = Long.parseLong(p[2]);
                generation = Integer.parseInt(p[3]);
                updatedAt = Long.parseLong(p[4]);
            } catch (NumberFormatException ex) {
                continue;
            }
            String note = p.length > 5 ? p[5] : "";
            out.add(new AlarmEntry(key, state, scheduledAt, generation, updatedAt, note));
        }
        return out;
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('|', '/').replace('\n', ' ').replace('\r', ' ');
    }
}
