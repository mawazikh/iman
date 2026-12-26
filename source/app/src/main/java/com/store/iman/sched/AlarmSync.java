package com.store.iman.sched;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * المسار الوحيد اللي بيلمس المنبهات.
 *
 * - إعادة البناء: بتقرا السجل + الخطة، بتلغي اللي مش في الخطة، وبتسجّل اللي لسه جاي.
 *   كل النداءات متزامنة على قفل واحد، فمستحيل اتنين يجدولوا في نفس اللحظة.
 * - الوصول: بيحسم مصير الحدث مرة واحدة (ضرب / فات / تجاهل) حسب سياسة الـ٦٠ ثانية.
 *
 * مفيش أي كود في التطبيق بيسجل منبه بره الكلاس ده.
 */
public final class AlarmSync {

    /** سبب إعادة البناء — بيتسجل في السجل عشان تعرف مين اللي أعاد الجدولة. */
    public enum Reason {
        START("تشغيل التطبيق"),
        BOOT("ريستارت"),
        UPDATE("تحديث التطبيق"),
        TIME_CHANGED("تغيير الوقت"),
        TIMEZONE_CHANGED("تغيير التوقيت"),
        DATE_CHANGED("يوم جديد"),
        LOCATION_CHANGED("تغيير الموقع"),
        PERMISSION_CHANGED("تغيير الإذن"),
        SETTINGS_CHANGED("تغيير الإعدادات"),
        MIDNIGHT("منتصف الليل"),
        AFTER_ALERT("بعد تنبيه"),
        KEEPER("المراجعة الدورية"),
        WAKE("فتح الشاشة"),
        MANUAL("يدوي");

        private final String label;

        Reason(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** نتيجة وصول المنبه للتطبيق. */
    public enum Outcome {
        /** في وقته (تأخير ≤ ٦٠ ثانية) — لازم يضرب. */
        FIRED,
        /** فات (تأخير > ٦٠ ثانية) — ميتضربش. */
        MISSED,
        /** الحدث ده اتحسم قبل كده (ضرب أو فات أو اتلغى) — مفيش تشغيل تاني أبدًا. */
        IGNORED_DUPLICATE,
        /** منبه من جدولة قديمة — مش هو اللي متسجل دلوقتي. */
        IGNORED_STALE,
        /** مفيش هوية صالحة. */
        IGNORED_UNKNOWN
    }

    public interface Clock {
        long now();
    }

    public interface Planner {
        List<AlarmRequest> plan(long now, long until, TimeZone tz);
    }

    /** اللي بيلمس AlarmManager فعلًا. */
    public interface Gateway {
        /** بيرجع false لو النظام رفض تسجيل المنبه — السجل لازم يقول ده. */
        boolean schedule(AlarmRequest request, int generation);

        void cancel(AlarmKey key);

        /** منبه منتصف الليل اللي بيعيد بناء اليوم الجديد — بيرجع false لو النظام رفضه. */
        boolean scheduleHeartbeat(long atMillis);
    }

    public static final Clock SYSTEM_CLOCK = new Clock() {
        @Override
        public long now() {
            return System.currentTimeMillis();
        }
    };

    /** قفل واحد لكل عمليات الجدولة في العملية. */
    private static final Object LOCK = new Object();

    /** السجل بيفضل ٧ أيام، والباقي بيتشال. */
    private static final int KEEP_DAYS = 7;

    private final AlarmLedger ledger;
    private final Planner planner;
    private final Gateway gateway;
    private final Clock clock;

    public AlarmSync(AlarmLedger ledger, Planner planner, Gateway gateway, Clock clock) {
        this.ledger = ledger;
        this.planner = planner;
        this.gateway = gateway;
        this.clock = clock == null ? SYSTEM_CLOCK : clock;
    }

    /** نتيجة إعادة بناء: أرقام للسجل والتقرير. */
    public static final class Report {
        public final Reason reason;
        public final int generation;
        public final int planned;
        public final int scheduled;
        public final int cancelled;
        public final int missed;
        public final int skipped;
        /** منبهات الخطة اللي النظام رفض تسجيلها. */
        public final int failed;
        /** منبهات كانت متسجلة وفاتت في نافذة «متأخر بس مسموع» — بتتبلّغ بصوت متأخر. */
        public final List<AlarmRequest> lateMissed;

        public final boolean heartbeatOk;

        Report(Reason reason, int generation, int planned, int scheduled, int cancelled, int missed,
               int skipped, int failed, List<AlarmRequest> lateMissed, boolean heartbeatOk) {
            this.heartbeatOk = heartbeatOk;
            this.reason = reason;
            this.generation = generation;
            this.planned = planned;
            this.scheduled = scheduled;
            this.cancelled = cancelled;
            this.missed = missed;
            this.skipped = skipped;
            this.failed = failed;
            this.lateMissed = lateMissed;
        }

        public String summary() {
            return reason.label() + ": اتجدول " + scheduled + " · اتلغى " + cancelled
                    + " · فات " + missed + " · فشل " + failed + " · اتخطى " + skipped
                    + " (جيل " + generation + ")";
        }
    }

    /**
     * إعادة بناء كاملة من السجل:
     * ١) كل حدث متسجل ومش في الخطة الجديدة بيتلغى.
     * ٢) كل حدث في الخطة لسه جاي ومحصلوش ضرب/فوات بيتسجل من جديد.
     * ٣) كل حدث في الخطة فات ومضربش بيتسجل MISSED (ومايتجدولش).
     */
    public Report rebuild(Reason reason, TimeZone tz) {
        synchronized (LOCK) {
            ledger.reload();
            long now = clock.now();
            TimeZone zone = tz == null ? TimeZone.getDefault() : tz;
            int generation = ledger.generation() + 1;
            ledger.setGeneration(generation);

            List<AlarmRequest> planned = planner.plan(now, now + AlarmPlanner.HORIZON_DAYS * 86_400_000L, zone);
            if (planned == null) {
                // خطة فاضية = المواقيت مش محسوبة أو الموقع ناقص. ممنوع نلغي الجدولة الموجودة
                // عشانها: الإلغاء بيتعمل بس لما الخطة تبقى صالحة وغير فاضية. الليدجر زي ما هو.
                return new Report(reason, generation, 0, 0, 0, 0, 0, 0,
                        new ArrayList<AlarmRequest>(), false);
            }
            Map<String, AlarmRequest> wanted = new LinkedHashMap<String, AlarmRequest>();
            for (AlarmRequest r : planned) wanted.put(r.key().id(), r);

            List<AlarmRequest> lateMissed = new ArrayList<AlarmRequest>();
            int cancelled = 0;
            int scheduled = 0;
            int missed = 0;
            int skipped = 0;
            int failed = 0;

            // ١) اللي كان متسجل ومش في الخطة الجديدة (اتقفل من الإعدادات، اتغيّر اليوم، إلخ)
            for (AlarmEntry entry : ledger.entries()) {
                if (entry.state() != AlarmState.SCHEDULED) continue;
                if (wanted.containsKey(entry.key().id())) continue;
                gateway.cancel(entry.key());
                ledger.put(entry.withState(AlarmState.CANCELED, entry.scheduledAt(), generation, now, "مش في الخطة"));
                cancelled++;
            }

            // ٢) الخطة: جدولة اللي جاي، وتسجيل اللي فات
            for (AlarmRequest request : planned) {
                AlarmEntry entry = ledger.get(request.key());
                if (entry != null && (entry.state() == AlarmState.FIRED || entry.state() == AlarmState.MISSED)) {
                    skipped++;   // اتحسم خلاص — عمره ما يتكرر
                    continue;
                }
                // STARTED ولسه في نافذة الضرب = التنبيه في الطريق (الصوت بيتشغّل دلوقتي).
                // إعادة تسليحه هنا كانت هتخليه يضرب تاني — بنسيبه زي ما هو.
                if (entry != null && entry.state() == AlarmState.STARTED
                        && AlarmPolicy.decide(request.atMillis(), now) == AlarmPolicy.Decision.FIRE) {
                    skipped++;
                    continue;
                }
                if (AlarmPolicy.decide(request.atMillis(), now) == AlarmPolicy.Decision.MISS) {
                    // كان متسجل ومجاش (ريستارت / قتل عملية) وفي نافذة المتأخر المسموع → نبّلغ عنه.
                    // STARTED كمان: التنبيه وصل واتقرر يضرب والصوت ماابدأش — مش «خلص».
                    if (entry != null && (entry.state() == AlarmState.SCHEDULED
                            || entry.state() == AlarmState.STARTED)
                            && AlarmPolicy.delayMs(request.atMillis(), now)
                            <= AlarmPolicy.latePlayWindowMs(request.key().kind())) {
                        lateMissed.add(request);
                    }
                    ledger.put(new AlarmEntry(request.key(), AlarmState.MISSED, request.atMillis(),
                            generation, now, "فات ومضربش"));
                    missed++;
                    continue;
                }
                if (gateway.schedule(request, generation)) {
                    ledger.put(new AlarmEntry(request.key(), AlarmState.SCHEDULED, request.atMillis(),
                            generation, now, ""));
                    scheduled++;
                } else {
                    // النظام رفض التسجيل: مفيش منبه على الجهاز، فالسجل مايقولش SCHEDULED.
                    ledger.put(new AlarmEntry(request.key(), AlarmState.SCHEDULE_FAILED,
                            request.atMillis(), generation, now, "النظام رفض تسجيل المنبه"));
                    failed++;
                }
            }

            boolean heartbeatOk = gateway.scheduleHeartbeat(nextMidnight(now, zone));
            ledger.pruneBefore(dayBefore(now, zone, KEEP_DAYS));
            ledger.flush();

            return new Report(reason, generation, planned.size(), scheduled, cancelled, missed,
                    skipped, failed, lateMissed, heartbeatOk);
        }
    }

    /**
     * المنبه وصل. الحسم هنا مرة واحدة، والقرار محفوظ قبل ما أي صوت يشتغل،
     * فلو نفس المنبه وصل تاني عمره ما يضرب مرتين.
     */
    public Outcome dispatch(AlarmKey key, long scheduledAt, int generation, long now) {
        synchronized (LOCK) {
            if (key == null) return Outcome.IGNORED_UNKNOWN;
            ledger.reload();
            AlarmEntry entry = ledger.get(key);
            if (entry != null) {
                if (entry.state() != AlarmState.SCHEDULED) return Outcome.IGNORED_DUPLICATE;
                // مقارنة بالمللي كانت بترمي IGNORED_STALE على فرق مللي ثانية واحد بعد أي
                // إعادة جدولة، والحدث يختفي في صمت. سماحية ٦٠ ثانية هي نفس سماحية الضرب.
                if (Math.abs(entry.scheduledAt() - scheduledAt) > AlarmPolicy.TOLERANCE_MS) {
                    // بنسجّله في الليدجر بدل ما يختفي في صمت.
                    ledger.put(entry.withState(entry.state(), entry.scheduledAt(), generation, now,
                            "منبه من جدولة قديمة (فرق "
                                    + ((scheduledAt - entry.scheduledAt()) / 1000) + "ث)"));
                    ledger.flush();
                    return Outcome.IGNORED_STALE;
                }
            }
            if (AlarmPolicy.tooEarly(scheduledAt, now)) {
                // وصل قبل وقته بفارق كبير: مش هنشغّل أذان في وقت غلط.
                ledger.put(new AlarmEntry(key, AlarmState.MISSED, scheduledAt, generation, now,
                        "وصل بدري " + (-AlarmPolicy.delayMs(scheduledAt, now) / 1000) + "ث"));
                ledger.flush();
                return Outcome.MISSED;
            }
            if (AlarmPolicy.decide(key.kind(), scheduledAt, now) == AlarmPolicy.Decision.FIRE) {
                // مش FIRED: الصوت لسه ماابدأش. FIRED بيتكتب بعد ما الصوت يبدأ فعلًا
                // (Alarms.confirmPlayed). لو العملية اتقتلت في النص، السجل يقول STARTED
                // وإعادة البناء بتتعامل معاها كمرشحة للتشغيل مش كأنها خلصت.
                ledger.put(new AlarmEntry(key, AlarmState.STARTED, scheduledAt, generation, now,
                        "تأخير " + (AlarmPolicy.delayMs(scheduledAt, now) / 1000) + "ث"));
                ledger.flush();
                return Outcome.FIRED;
            }
            ledger.put(new AlarmEntry(key, AlarmState.MISSED, scheduledAt, generation, now,
                    "تأخير " + (AlarmPolicy.delayMs(scheduledAt, now) / 1000) + "ث"));
            ledger.flush();
            return Outcome.MISSED;
        }
    }

    /** الأحداث اللي المفروض تكون متسجلة دلوقتي — للمراجعة الدورية. */    public List<AlarmEntry> pending(long now) {
        List<AlarmEntry> out = new ArrayList<AlarmEntry>();
        for (AlarmEntry e : ledger.entries()) {
            // SCHEDULE_FAILED كمان: منبه النظام رفضه لازم يتحسب ناقص ويتصلّح، مش يختفي من الفحص
            if ((e.state() == AlarmState.SCHEDULED || e.state() == AlarmState.SCHEDULE_FAILED)
                    && e.scheduledAt() > now) out.add(e);
        }
        return out;
    }

    /**
     * الصوت بدأ فعلًا — دلوقتي بس السجل يقدر يقول FIRED.
     * dispatch بيكتب STARTED قبل التشغيل، ولو ده مااتناداش يبقى العملية ماتت في النص.
     */
    public boolean confirmPlayed(AlarmKey key, long now) {
        synchronized (LOCK) {
            if (key == null) return false;
            ledger.reload();
            AlarmEntry entry = ledger.get(key);
            if (entry == null) return false;
            if (entry.state() == AlarmState.FIRED) return true;
            ledger.put(new AlarmEntry(key, AlarmState.FIRED, entry.scheduledAt(),
                    entry.generation(), now, entry.note()));
            ledger.flush();
            return true;
        }
    }

    public AlarmLedger ledger() {
        return ledger;
    }

    /** منتصف ليل اليوم الجاي (بعد ٥ ثواني عشان نضمن إن اليوم اتغيّر). */
    static long nextMidnight(long now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 5);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** أول يوم بنحتفظ بيه في السجل. */
    static int dayBefore(long now, TimeZone tz, int days) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.add(Calendar.DAY_OF_YEAR, -days);
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }
}
