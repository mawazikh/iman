package com.store.iman.sched;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** سجل في الذاكرة — للتيستات ولأول تشغيل قبل ما يتخزن حاجة. */
public final class MemoryLedger implements AlarmLedger {

    private final Map<String, AlarmEntry> map = new LinkedHashMap<String, AlarmEntry>();
    private int generation;

    @Override
    public AlarmEntry get(AlarmKey key) {
        return key == null ? null : map.get(key.id());
    }

    @Override
    public void put(AlarmEntry entry) {
        if (entry == null || entry.key() == null) return;
        map.put(entry.key().id(), entry);
    }

    @Override
    public List<AlarmEntry> entries() {
        return new ArrayList<AlarmEntry>(map.values());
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
        List<String> drop = new ArrayList<String>();
        for (Map.Entry<String, AlarmEntry> e : map.entrySet()) {
            if (e.getValue().key().day() < day) drop.add(e.getKey());
        }
        for (String k : drop) map.remove(k);
    }

    @Override
    public void clear() {
        map.clear();
        generation = 0;
    }

    @Override
    public void reload() {
        // في الذاكرة مفيش حاجة تتقرا من جديد
    }

    @Override
    public void flush() {
        // في الذاكرة مفيش حاجة تتثبت
    }

    public int size() {
        return map.size();
    }
}
