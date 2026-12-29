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
        /** محاولة تانية لسه جارية لنفس الحدث — الحسم برّه القفل. */
        PENDING_ATTEMPT,
        /** فات (تأخير > ٦٠ ثانية) — ميتضربش. */
        MISSED,
        /** الحدث ده اتحسم قبل كده (ضرب أو فات أو اتلغى) — مفيش تشغيل تاني أبدًا. */
        IGNORED_DUPLICATE,
        /** وصل قبل موعده: يتعاد تسليحه، ومفيش استهلاك للحدث. */
        IGNORED_EARLY,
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
        /**
         * الأحداث اللي اتحولت لـMISSED في الإعادة دي (مش اللي كانت MISSED من قبل).
         * المستدعي بيبلّغ عنها بإشعار مسموع فيه «تشغيل الآن» — الفوات ما يعديش في سكوت.
         */
        public final List<AlarmRequest> justMissed;

        public final boolean heartbeatOk;

        Report(Reason reason, int generation, int planned, int scheduled, int cancelled, int missed,
               int skipped, int failed, List<AlarmRequest> justMissed, boolean heartbeatOk) {
            this.heartbeatOk = heartbeatOk;
            this.reason = reason;
            this.generation = generation;
            this.planned = planned;
            this.scheduled = scheduled;
            this.cancelled = cancelled;
            this.missed = missed;
            this.skipped = skipped;
            this.failed = failed;
            this.justMissed = justMissed;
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

            List<AlarmRequest> justMissed = new ArrayList<AlarmRequest>();
            int cancelled = 0;
            int scheduled = 0;
            int missed = 0;
            int skipped = 0;
            int failed = 0;

            // ١) اللي كان متسجل ومش في الخطة الجديدة
            for (AlarmEntry entry : ledger.entries()) {
                // STARTED معناها «اتقرر يضرب» مش «ضرب». لو عدّت نافذة النوع من غير
                // تأكيد إن الصوت بدأ (FIRED)، يبقى التنبيه فات — لازم يتحسم هنا،
                // وإلا المدخل يفضل STARTED للأبد: الفرع التاني بيغطيه ١٠ دقايق بس،
                // وبعدها ماكانش فيه أي حاجة بتحسمه ولا إشعار بيطلع.
                if (entry.state() == AlarmState.STARTED
                        && settlesToMissed(entry.key().kind(), entry.scheduledAt(), now)) {
                    gateway.cancel(entry.key());
                    ledger.put(entry.withState(AlarmState.MISSED, entry.scheduledAt(), generation, now,
                            "بدأ ومفيش تأكيد إن الصوت اشتغل"));
                    justMissed.add(new AlarmRequest(entry.key(), entry.scheduledAt(), 0L));
                    missed++;
                    continue;
                }
                if (entry.state() != AlarmState.SCHEDULED) continue;
                if (wanted.containsKey(entry.key().id())) continue;
                // منبه النظام يتلغي في الحالتين: مش هنضربه تاني.
                gateway.cancel(entry.key());
                if (entry.scheduledAt() <= now - AlarmPolicy.TOLERANCE_MS) {
                    // وقته عدّى ومش في الخطة = تنبيه ما ضربش، مش «المستخدم قفله».
                    // كان بيتسجل CANCELED فكان يختفي من التشخيص كأنه قرار من المستخدم.
                    ledger.put(entry.withState(AlarmState.MISSED, entry.scheduledAt(), generation, now,
                            "فات ومش في الخطة"));
                    justMissed.add(new AlarmRequest(entry.key(), entry.scheduledAt(), 0L));
                    missed++;
                } else {
                    // لسه جاي ومش في الخطة = المستخدم قفل النوع ده فعلًا.
                    ledger.put(entry.withState(AlarmState.CANCELED, entry.scheduledAt(), generation, now,
                            "مش في الخطة"));
                    cancelled++;
                }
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
                        && AlarmPolicy.decide(request.key().kind(), request.atMillis(), now)
                        == AlarmPolicy.Decision.FIRE) {
                    skipped++;
                    continue;
                }
                // نفس دالة القرار اللي بتستخدم لحظة الوصول: نافذة النوع من AlarmPolicy،
                // مفيش قاعدة ٦٠ ثانية ثابتة هنا وفين النوع هناك.
                if (AlarmPolicy.decide(request.key().kind(), request.atMillis(), now)
                        == AlarmPolicy.Decision.MISS) {
                    // منبه النظام يتلغي فورًا: لو النظام سلّمه بعد كده يبقى تكرار ميت،
                    // مش حدث بيوصل لحالة MISSED ويتسجّل IGNORED_DUPLICATE في صمت.
                    gateway.cancel(request.key());
                    ledger.put(new AlarmEntry(request.key(), AlarmState.MISSED, request.atMillis(),
                            generation, now, "فات ومضربش"));
                    justMissed.add(request);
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
                    skipped, failed, justMissed, heartbeatOk);
        }
    }

    // ------------------------------------------------------------------
    // سجل المحاولات الحيّة — في الذاكرة بس، بيموت مع العملية.
    // مفتاحه AlarmKey.id()، وقيمته {expiresAt, serviceAlive}.
    // الغرض: نعرف نفرّق «محاولة لسه بتجهّز/بتشغّل» من «العملية ماتت قبل ما تشتغل».
    // ------------------------------------------------------------------
    private static final java.util.Map<String, long[]> LIVE =
            new java.util.concurrent.ConcurrentHashMap<String, long[]>();

    /** مهلة تسليم الحدث من الريسيفر للخدمة. */
    public static final long HANDOFF_MS = 10_000L;
    /** كل قد إيه الخدمة بتجدد — لازم يبقى أصغر بكتير من عمر المدخل. */
    public static final long RENEW_MS = 10_000L;
    /**
     * عمر المدخل من آخر تجديد. ٤.٥× فترة التجديد: يعني ٣ تجديدات متتالية ممكن
     * تتأخر والمدخل لسه حيّ. والاحتياطي عند +٣٠ ثانية، فأول تسجيل (من
     * markServiceAlive عند T+0) بيفضل حيّ لحد T+45 حتى لو مفيش ولا تجديد.
     */
    public static final long ATTEMPT_TTL_MS = 45_000L;

    private static long nowMs() { return System.currentTimeMillis(); }

    /** المحاولة اتبدأت (من جوه dispatch، تحت نفس القفل). */
    public static void markAttempt(String keyId) {
        if (keyId == null) return;
        LIVE.put(keyId, new long[]{nowMs() + HANDOFF_MS, 0L});
    }

    /** الخدمة قامت فعلًا — مش دليل إن الصوت بدأ. */
    public static void markServiceAlive(String keyId) {
        if (keyId == null) return;
        LIVE.put(keyId, new long[]{nowMs() + ATTEMPT_TTL_MS, 1L});
    }

    /** تجديد من الخدمة طول ما هي حيّة/بتشغّل. */
    public static void renewAttempt(String keyId) {
        if (keyId == null) return;
        long[] cur = LIVE.get(keyId);
        LIVE.put(keyId, new long[]{nowMs() + ATTEMPT_TTL_MS, cur == null ? 1L : cur[1]});
    }

    public static void clearAttempt(String keyId) {
        if (keyId != null) LIVE.remove(keyId);
    }

    /** فيه محاولة حيّة (لسه في المهلة)؟ المدخلات المنتهية بتتشال وترجّع false. */
    public static boolean isAttemptLive(String keyId) {
        if (keyId == null) return false;
        long[] cur = LIVE.get(keyId);
        if (cur == null) return false;
        if (cur[0] <= nowMs()) { LIVE.remove(keyId); return false; }
        return true;
    }

    /** الخدمة قامت فعلًا لنفس المحاولة؟ */
    public static boolean isServiceAlive(String keyId) {
        if (!isAttemptLive(keyId)) return false;
        long[] cur = LIVE.get(keyId);
        return cur != null && cur[1] == 1L;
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
                if (entry.state() != AlarmState.SCHEDULED) {
                    // STARTED معناها «اتقرر يضرب» مش «ضرب». لو مفيش محاولة حيّة في
                    // الذاكرة يبقى العملية ماتت قبل الصوت → لازم يتعافى، مش يتجاهل.
                    boolean recoverable = entry.state() == AlarmState.STARTED
                            && !isAttemptLive(key.id());
                    if (!recoverable) {
                        if (entry.state() == AlarmState.STARTED) return Outcome.PENDING_ATTEMPT;
                        return Outcome.IGNORED_DUPLICATE;
                    }
                }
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
            // وصل بدري أكتر من ١٠ ثواني (أكتر من اهتزاز الساعة): إعادة تسليح،
            // ومفيش استهلاك للحدث. أقل من كده بيتعامل كأنه في وقته.
            if (scheduledAt > 0L && AlarmPolicy.delayMs(scheduledAt, now) < -10_000L) {
                return Outcome.IGNORED_EARLY;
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
                markAttempt(key.id());     // نفس القفل: مفيش فجوة لحد ما الخدمة تقوم
                return Outcome.FIRED;
            }
            ledger.put(new AlarmEntry(key, AlarmState.MISSED, scheduledAt, generation, now,
                    "تأخير " + (AlarmPolicy.delayMs(scheduledAt, now) / 1000) + "ث"));
            // منبه النظام يتلغي فورًا: الحدث ده اتحسم «فات»، فأي تسليم تاني ليه يبقى
            // تكرار ميت بيتسجل IGNORED_DUPLICATE — وده اللي كان بيخلي الصلاة تختفي من غير أثر.
            cancelArmedQuietly(key);
            ledger.flush();
            return Outcome.MISSED;
        }
    }

    /** إلغاء منبه النظام لهوية حدث من غير ما فشل الإلغاء يوقف الحسم. */
    /** إلغاء منبه من النظام بهدوء (لو النظام رفض، مفيش استثناء بيطلع). */
    public void cancelArmed(AlarmKey key) {
        cancelArmedQuietly(key);
    }

    private void cancelArmedQuietly(AlarmKey key) {
        try {
            gateway.cancel(key);
        } catch (Throwable ignored) {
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

    /** أنواع ليها صوت: STARTED ليها معناها إن التنبيه كان المفروض يتسمع. */
    private static boolean playsSound(AlarmKind k) {
        return k == AlarmKind.ADHAN || k == AlarmKind.IQAMA
                || k == AlarmKind.SUNRISE || k == AlarmKind.SUHOOR;
    }

    /** عدّت نافذة النوع ولسه مفيش تأكيد تشغيل؟ (بس للأنواع المسموعة) */
    private static boolean settlesToMissed(AlarmKind k, long scheduledAt, long now) {
        if (!playsSound(k) || scheduledAt <= 0L) return false;
        return now - scheduledAt > AlarmPolicy.latePlayWindowMs(k);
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
