package com.store.iman.sched;

import com.store.iman.PrayerTimes;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * بيحوّل علامات التفعيل + مواقيت الأيام لِقائمة أحداث مطلوب جدولتها.
 * لكل حدث هوية (نوع + صلاة + يوم) — نفس الصلاة بكرة حدث تاني خالص.
 */
public final class AlarmPlanner implements AlarmSync.Planner {

    /** قدّام كام يوم بنسجّل: أسبوع كامل قدام — السجل دايمًا فيه الأسبوع الجاي. */
    public static final int HORIZON_DAYS = 7;

    /** الفحص اللي قبل التنبيه بكام دقيقة: بيتأكد إن التنبيه الجاي متسجل فعلًا. */
    public static final int PREFLIGHT_MIN = 5;
    /** التنبيه اللي قبل الأذان بكام دقيقة (الأول). */
    public static final int PRE_ADHAN_MIN = 5;
    /** التنبيه التاني الأقرب للأذان. */
    public static final int PRE_ADHAN_NEAR_MIN = 2;
    /** فحص صوت الأذان قبل الوقت: عشرين دقيقة كفاية ينزّل ملف ١–٢ ميجا. */
    public static final int SOUND_CHECK_MIN = 20;

    /** حدود نافذة الصلاة: ١٠ دقايق قبل الوقت و٥ دقايق بعده. */
    public static final int WINDOW_BEFORE_MIN = 10;
    public static final int WINDOW_AFTER_MIN = 5;

    /** نوافذ بينها أقل من كده بتتدمج في نافذة واحدة. */
    public static final int MERGE_GAP_MIN = 15;

    /** ساعة تنبيه المناسبة في الليلة اللي قبلها (٢٠ = ٨ مساءً). */
    public static final int OCCASION_HOUR = 20;

    /** أذكار الصلاة بعد الإقامة بكام دقيقة. */
    public static final int PRAYER_ADHKAR_AFTER_IQAMA_MIN = 10;
    /** أذكار الصلاة بعد الأذان بكام دقيقة لو تنبيه الإقامة مقفول للصلاة دي. */
    public static final int PRAYER_ADHKAR_AFTER_ADHAN_MIN = 30;

    private final DayProvider days;
    private final AlarmPrefs prefs;
    /** أقدم وقت يتحط في الخطة: الفايت بأكتر من نافذة «متأخر بس مسموع» مالوش لزمة. */
    private long from = 0L;

    public AlarmPlanner(DayProvider days, AlarmPrefs prefs) {
        this.days = days;
        this.prefs = prefs;
    }

    @Override
    public List<AlarmRequest> plan(long now, long until, TimeZone tz) {
        this.from = now - AlarmPolicy.AUDIBLE_GRACE_MS;
        List<AlarmRequest> out = new ArrayList<AlarmRequest>();
        Calendar cal = Calendar.getInstance(tz);
        cal.setTimeInMillis(now);
        boolean anyValidDay = false;
        for (int d = 0; d < HORIZON_DAYS; d++) {
            int day = dayOf(cal);
            DayTimes times = days.day(d, tz);
            if (times != null && times.valid()) {
                anyValidDay = true;
                int before = out.size();
                addDay(out, times, day, until, tz);
                addWindows(out, before, day, until);
            }
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        // مفيش يوم واحد بمواقيت صالحة = مش قادرين نحسب. null معناها «متلمسش الجدولة»،
        // أما قائمة فاضية فمعناها «مفيش حاجة مطلوبة» (المستخدم قفل كل حاجة) — ودي بتلغي عادي.
        return anyValidDay ? out : null;
    }

    /** كل أحداث يوم واحد. */
    private void addDay(List<AlarmRequest> out, DayTimes times, int day, long until, TimeZone tz) {
        for (int p = 0; p < 6; p++) {
            if (p == PrayerTimes.SUNRISE) continue;
            long at = times.at(p);
            if (at <= 0L) continue;
            if (prefs.adhanEnabled(p)) {
                add(out, AlarmKind.ADHAN, p, day, at, 0L, until);
                // تنبيه تحضيري قبل الأذان: أول إيقاظ بعد سكون طويل يبقى هو ده.
                add(out, AlarmKind.PRE_ADHAN, p, day, at - PRE_ADHAN_MIN * 60_000L, 0L, until);
                add(out, AlarmKind.PRE_ADHAN_2, p, day, at - PRE_ADHAN_NEAR_MIN * 60_000L, 0L, until);
            }
            if (prefs.iqamaEnabled(p)) {
                long iqama = at + prefs.iqamaMinutes(p) * 60_000L;
                add(out, AlarmKind.IQAMA, p, day, iqama, 0L, until);
            }
        }
        long sunrise = times.at(PrayerTimes.SUNRISE);
        if (prefs.sunriseEnabled() && sunrise > 0L) {
            add(out, AlarmKind.SUNRISE, PrayerTimes.SUNRISE, day, sunrise, 0L, until);
            addPreflight(out, PrayerTimes.SUNRISE, day, sunrise, until);
        }
        // فحص قبل كل صلاة بـ٥ دقايق: بيتأكد إن التنبيه الجاي متسجل، ولو مش متسجل
        // بيعيد تسليحه قبل وقته بدل ما الصلاة تفوت. الحساب على أول تنبيه مفعّل للصلاة.
        for (int p = 0; p < 6; p++) {
            if (p == PrayerTimes.SUNRISE) continue;
            long at = times.at(p);
            if (at <= 0L) continue;
            if (prefs.adhanEnabled(p)) {
                addPreflight(out, p, day, at, until);
                addSoundCheck(out, p, day, at, until);
            } else if (prefs.iqamaEnabled(p)) {
                addPreflight(out, p, day, at + prefs.iqamaMinutes(p) * 60_000L, until);
            }
        }
        if (prefs.suhoorEnabled()) {
            long fajr = times.at(PrayerTimes.FAJR);
            if (fajr > 0L) {
                long suhoor = fajr - prefs.suhoorMinutes() * 60_000L;
                add(out, AlarmKind.SUHOOR, PrayerTimes.FAJR, day, suhoor, fajr, until);
            }
        }
        if (prefs.fastingEnabled()) {
            add(out, AlarmKind.FASTING, AlarmKey.PRAYER_NONE, day,
                    atHour(day, prefs.fastingHour(), tz), 0L, until);
        }
        if (prefs.adhkarEnabled()) {
            // أذكار الصباح بعد الفجر، وأذكار المساء بعد العصر — مربوطين بالمواقيت مش بساعة ثابتة.
            long fajr = times.at(PrayerTimes.FAJR);
            if (fajr > 0L) {
                add(out, AlarmKind.ADHKAR, PrayerTimes.FAJR, day,
                        fajr + prefs.adhkarMinutes() * 60_000L, 0L, until);
            }
            long asr = times.at(PrayerTimes.ASR);
            if (asr > 0L) {
                add(out, AlarmKind.ADHKAR, PrayerTimes.ASR, day,
                        asr + prefs.adhkarMinutes() * 60_000L, 0L, until);
            }
        }
        // أذكار بعد كل صلاة: الإقامة + ١٠ دقايق لو تنبيه الإقامة شغال، وإلا الأذان + ٣٠ دقيقة.
        for (int p = 0; p < 6; p++) {
            if (p == PrayerTimes.SUNRISE) continue;
            long at = times.at(p);
            if (at <= 0L) continue;
            long when;
            if (prefs.iqamaEnabled(p)) {
                when = at + prefs.iqamaMinutes(p) * 60_000L + PRAYER_ADHKAR_AFTER_IQAMA_MIN * 60_000L;
            } else {
                when = at + PRAYER_ADHKAR_AFTER_ADHAN_MIN * 60_000L;
            }
            add(out, AlarmKind.PRAYER_ADHKAR, p, day, when, 0L, until);
        }
        // المناسبة الإسلامية: تنبيه الساعة ٨ مساءً في الليلة اللي قبل يوم المناسبة.
        long occAt = atHour(day, OCCASION_HOUR, tz);
        if (occAt > 0L && com.store.iman.Occasions.nameAt(occAt + 86400000L) != null) {
            add(out, AlarmKind.OCCASION, AlarmKey.PRAYER_NONE, day, occAt, 0L, until);
        }
        if (prefs.dailyEnabled()) {
            add(out, AlarmKind.DAILY, AlarmKey.PRAYER_NONE, day,
                    atHour(day, prefs.dailyHour(), tz), 0L, until);
        }
    }

    /** فحص ساكت قبل التنبيه بـPREFLIGHT_MIN دقيقة. */
    private void addPreflight(List<AlarmRequest> out, int prayer, int day, long alertAt, long until) {
        if (alertAt <= 0L) return;
        add(out, AlarmKind.PREFLIGHT, prayer, day, alertAt - PREFLIGHT_MIN * 60_000L, 0L, until);
    }

    /** فحص صوت الأذان قبل الوقت بعشرين دقيقة (منفصل تمامًا عن فحص الجدولة). */
    private void addSoundCheck(List<AlarmRequest> out, int prayer, int day, long alertAt, long until) {
        if (alertAt <= 0L) return;
        add(out, AlarmKind.SOUND_CHECK, prayer, day,
                alertAt - SOUND_CHECK_MIN * 60_000L, 0L, until);
    }

    /**
     * نوافذ الاستيقاظ: لكل تنبيه نافذة تبدأ قبله ١٠ دقايق وتقف بعده ٥ دقايق،
     * والنوافذ اللي بينها أقل من MERGE_GAP_MIN بتتدمج في نافذة واحدة.
     * كده التطبيق بيصحى في اللحظات الحرجة بس — مش طول اليوم.
     */
    private void addWindows(List<AlarmRequest> out, int fromIdx, int day, long until) {
        List<Long> times = new ArrayList<Long>();
        for (int i = fromIdx; i < out.size(); i++) {
            AlarmRequest r = out.get(i);
            AlarmKind k = r.key().kind();
            if (k == AlarmKind.PREFLIGHT || k == AlarmKind.SOUND_CHECK
                    || k == AlarmKind.WINDOW || k == AlarmKind.WINDOW_END
                    || k == AlarmKind.PRE_ADHAN || k == AlarmKind.PRE_ADHAN_2) continue;
            times.add(r.atMillis());
        }
        if (times.isEmpty()) return;
        java.util.Collections.sort(times);
        List<long[]> windows = new ArrayList<long[]>();
        for (long t : times) {
            long start = t - WINDOW_BEFORE_MIN * 60_000L;
            long end = t + WINDOW_AFTER_MIN * 60_000L;
            if (!windows.isEmpty()) {
                long[] last = windows.get(windows.size() - 1);
                if (start <= last[1] + MERGE_GAP_MIN * 60_000L) {
                    if (end > last[1]) last[1] = end;
                    continue;
                }
            }
            windows.add(new long[]{start, end});
        }
        for (int i = 0; i < windows.size(); i++) {
            long[] w = windows.get(i);
            add(out, AlarmKind.WINDOW, i, day, w[0], w[1], until);
            add(out, AlarmKind.WINDOW_END, i, day, w[1], 0L, until);
        }
    }

    private void add(List<AlarmRequest> out, AlarmKind kind, int prayer, int day,
                     long at, long meta, long until) {
        if (at <= 0L || at >= until || at < from) return;
        AlarmKey key = AlarmKey.of(kind, prayer, day);
        // نفس الهوية متتكرّرش في نفس الخطة (لو اليوم اتحسب مرتين، أو نافذة اتحسبت
        // في لفة تانية) — أول واحدة هي اللي بتتحط.
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).key().id().equals(key.id())) return;
        }
        out.add(new AlarmRequest(key, at, meta));
    }

    /** يوم (yymmdd) من يوم عدّاد، معاد بناؤه في نفس التوقيت. */
    static int dayOf(Calendar cal) {
        return cal.get(Calendar.YEAR) * 10000
                + (cal.get(Calendar.MONTH) + 1) * 100
                + cal.get(Calendar.DAY_OF_MONTH);
    }

    /** الساعة المطلوبة في يوم معين. */
    static long atHour(int day, int hour, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.set(Calendar.YEAR, day / 10000);
        c.set(Calendar.MONTH, (day / 100) % 100 - 1);
        c.set(Calendar.DAY_OF_MONTH, day % 100);
        c.set(Calendar.HOUR_OF_DAY, Math.max(0, Math.min(23, hour)));
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
