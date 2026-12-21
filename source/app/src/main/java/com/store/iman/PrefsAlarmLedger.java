package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKey;
import com.store.iman.sched.AlarmLedger;
import com.store.iman.sched.LedgerCodec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * السجل الدائم: ملف SharedPreferences مستقل عن باقي الإعدادات.
 * كل حدث بيتكتب بحالته (اتجدول / ضرب / فات) قبل ما أي صوت يشتغل،
 * فلو العملية اتقتلت في النص، الحدث مايتكررش لما التطبيق يقوم تاني.
 */
public final class PrefsAlarmLedger implements AlarmLedger {

    private static final String STORE = "alarm_ledger";
    private static final String KEY_ENTRIES = "entries";
    private static final String KEY_GENERATION = "generation";

    private final SharedPreferences sp;
    private final Map<String, AlarmEntry> entries = new LinkedHashMap<String, AlarmEntry>();
    private int generation;
    private boolean dirty;

    public PrefsAlarmLedger(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(STORE, Context.MODE_PRIVATE);
        reload();
    }

    /** إعادة القراءة من الملف — بتتنادى جوه قفل الجدولة قبل أي عملية. */
    @Override
    public void reload() {
        entries.clear();
        for (AlarmEntry entry : LedgerCodec.decode(sp.getString(KEY_ENTRIES, ""))) {
            entries.put(entry.key().id(), entry);
        }
        generation = sp.getInt(KEY_GENERATION, 0);
        dirty = false;
    }

    @Override
    public AlarmEntry get(AlarmKey key) {
        return key == null ? null : entries.get(key.id());
    }

    @Override
    public void put(AlarmEntry entry) {
        if (entry == null || entry.key() == null) return;
        entries.put(entry.key().id(), entry);
        dirty = true;
    }

    @Override
    public List<AlarmEntry> entries() {
        return new ArrayList<AlarmEntry>(entries.values());
    }

    @Override
    public int generation() {
        return generation;
    }

    @Override
    public void setGeneration(int generation) {
        if (this.generation == generation) return;
        this.generation = generation;
        dirty = true;
    }

    @Override
    public void pruneBefore(int day) {
        List<String> drop = new ArrayList<String>();
        for (Map.Entry<String, AlarmEntry> e : entries.entrySet()) {
            if (e.getValue().key().day() < day) drop.add(e.getKey());
        }
        for (String key : drop) {
            entries.remove(key);
            dirty = true;
        }
    }

    @Override
    public void clear() {
        entries.clear();
        generation = 0;
        dirty = true;
        flush();
    }

    /** تثبيت فوري: commit مش apply، عشان الحالة تبقى على القرص قبل تشغيل الصوت. */
    @Override
    public void flush() {
        if (!dirty) return;
        dirty = false;
        sp.edit()
                .putString(KEY_ENTRIES, LedgerCodec.encode(entries()))
                .putInt(KEY_GENERATION, generation)
                .commit();
    }
}
