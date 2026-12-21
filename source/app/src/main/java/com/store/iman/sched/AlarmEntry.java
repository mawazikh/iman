package com.store.iman.sched;

/** سطر في السجل: الحدث + حالته + وقت جدولته + الجيل اللي جدوله. */
public final class AlarmEntry {

    private final AlarmKey key;
    private final AlarmState state;
    private final long scheduledAt;
    private final int generation;
    private final long updatedAt;
    private final String note;

    public AlarmEntry(AlarmKey key, AlarmState state, long scheduledAt, int generation, long updatedAt, String note) {
        this.key = key;
        this.state = state;
        this.scheduledAt = scheduledAt;
        this.generation = generation;
        this.updatedAt = updatedAt;
        this.note = note == null ? "" : note;
    }

    public AlarmEntry withState(AlarmState newState, long newScheduledAt, int newGeneration, long now, String newNote) {
        return new AlarmEntry(key, newState, newScheduledAt, newGeneration, now, newNote);
    }

    public AlarmKey key() {
        return key;
    }

    public AlarmState state() {
        return state;
    }

    public long scheduledAt() {
        return scheduledAt;
    }

    public int generation() {
        return generation;
    }

    public long updatedAt() {
        return updatedAt;
    }

    public String note() {
        return note;
    }

    public boolean isOpen() {
        return state == AlarmState.SCHEDULED;
    }
}
