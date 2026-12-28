package com.store.iman;

import android.content.Context;
import android.content.Intent;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKey;
import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmPlanner;
import com.store.iman.sched.AlarmState;
import com.store.iman.sched.AlarmSync;

import java.util.TimeZone;

/**
 * الواجهة الوحيدة للجدولة في التطبيق.
 *
 * rebuild: إعادة بناء من السجل — بتتنادى بعد الريستارت، التحديث، تغيير الوقت أو
 * التوقيت أو الموقع أو الإذن أو الإعدادات، ومنتصف الليل، وبعد كل تنبيه.
 *
 * accept: بوابة التنبيه الواصل — بتحسم هل يضرب أو فات أو يتجاهل، قبل أي صوت.
 */
public final class Alarms {

    private Alarms() {
    }

    /** نسخة جديدة كل نداء: الحالة نفسها عايشة في السجل على القرص. */
    /**
     * ساعة قابلة للحقن للتيستات بس: من غيرها التيستات بتقارن وقت حقيقي بمواقيت محسوبة
     * ليوم تاني، فما بتقدرش تختبر مسار التنبيه فعلًا. في الإنتاج بتفضل null دايمًا.
     */
    static volatile AlarmSync.Clock clockForTests;

    /** الساعة اللي الحسم بيمشي عليها: ساعة النظام في الإنتاج، والمحقونة في التيستات. */
    static long nowForClock() {
        AlarmSync.Clock c = clockForTests;
        return c == null ? System.currentTimeMillis() : c.now();
    }

    static AlarmSync sync(Context context) {
        Context app = context.getApplicationContext();
        Prefs prefs = new Prefs(app);
        AlarmSync.Clock clock = clockForTests;
        return new AlarmSync(
                new PrefsAlarmLedger(app),
                new AlarmPlanner(new AndroidDays(prefs), new AndroidAlarmPrefs(prefs)),
                new AndroidAlarmGateway(app),
                clock == null ? AlarmSync.SYSTEM_CLOCK : clock);
    }

    /**
     * كل حدث اتحول لـMISSED في الإعادة دي: إشعار مسموع فيه «تشغيل الآن».
     * قبل كده كان الفوات بيسجل في الليدجر وخلاص، فالصلاة كانت تختفي في سكوت.
     */
    private static void notifyMissed(Context app, AlarmSync.Report report) {
        if (report == null || report.justMissed == null) return;
        for (com.store.iman.sched.AlarmRequest r : report.justMissed) {
            try {
                com.store.iman.sched.AlarmKind k = r.key().kind();
                if (k != com.store.iman.sched.AlarmKind.ADHAN
                        && k != com.store.iman.sched.AlarmKind.IQAMA
                        && k != com.store.iman.sched.AlarmKind.SUNRISE
                        && k != com.store.iman.sched.AlarmKind.SUHOOR) continue;
                if (AlertService.isPlayingNow(r.key().id())) {
                    AlarmLog.note(app, "فات بس الصوت شغّال — مفيش إشعار فوات: " + r.key().id());
                    continue;
                }
                int prayer = r.key().prayer();
                AlarmLog.note(app, "فات وما ضربش: " + r.key().id() + " — إشعار مسموع + تشغيل الآن");
                Notifications.showMissed(app, AlertReceiver.kindName(k), prayer, r.atMillis(),
                        new Prefs(app).getAdhanId(prayer));
            } catch (Throwable t) {
                AlarmLog.note(app, "إشعار الفوات فشل: " + t.getClass().getSimpleName());
            }
        }
    }

    public static AlarmSync.Report rebuild(Context context, AlarmSync.Reason reason) {
        Context app = context.getApplicationContext();
        AlarmSync.Report report;
        try {
            TimesWidgetProvider.refresh(app);
        } catch (Throwable ignored) {
        }
        // سطر البداية: بيثبت إن إعادة البناء اتنادت فعلًا، وبأي سبب، وبأي حالة صلاحية.
        // من غيره، سجل فاضي معناه «ما اتناداتش» أو «اتنادت ورمت» — والاتنين مش يتفرقوا.
        AlarmLog.note(app, "sync بدأ — " + reason.label()
                + " — exact=" + AndroidAlarmGateway.exactAlarmsAllowed(app));
        AlarmMigration.clearLegacyOnce(app);
        boolean migrated = AlarmMigration.migrateToUnifiedReceiverOnce(app);
        try {
            report = sync(app).rebuild(reason, TimeZone.getDefault());
        } catch (Throwable t) {
            AlarmLog.note(app, "إعادة بناء الجدولة فشلت (" + reason.label() + "): "
                    + t.getClass().getSimpleName());
            return null;
        }
        if (report.planned == 0) {
            AlarmLog.note(app, "إعادة بناء: الخطة فاضية — مفيش مواقيت صالحة (الموقع ناقص أو الحساب فشل)، "
                    + "فمفيش إلغاء ولا جدولة جديدة (" + reason.label() + ")");
            return report;
        }
        AlarmLog.note(app, "إعادة بناء الجدولة — " + report.summary());
        if (!report.heartbeatOk) {
            AlarmLog.note(app, "إعادة بناء: منبه منتصف الليل مااتسجلش — اليوم اللي بعده مش هيتجدول");
        }
        AlarmLog.event(app, null, AlarmLog.ST_SYSTEM, report.summary());
        if (migrated) AlarmLog.note(app, "ترحيل v122: إعادة بناء الجدولة خلصت");
        logPrayerAdhkar(app);
        PrayerScheduler.afterRebuild(app, new Prefs(app), report);
        notifyMissed(app, report);
        return report;
    }

    /** سطر في السجل بعدد تنبيهات أذكار الصلاة اللي مجدولة فعلاً على الجهاز. */
    private static void logPrayerAdhkar(Context app) {
        try {
            int n = 0;
            for (AlarmEntry e : sync(app).ledger().entries()) {
                if (e.key().kind() == AlarmKind.PRAYER_ADHKAR
                        && e.state() == AlarmState.SCHEDULED) n++;
            }
            AlarmLog.note(app, "أذكار الصلاة: " + n + " تنبيه في الجدولة");
        } catch (Throwable t) {
            AlarmLog.note(app, "عدّ تنبيهات أذكار الصلاة فشل: " + t.getClass().getSimpleName());
        }
    }

    /**
     * التنبيه وصل. بيرجع true لو لازم يضرب، وfalse لو فات أو اتكرر أو مش من الجدولة الحالية.
     * القرار بيتحفظ في السجل قبل الرجوع، فمفيش تشغيل مكرر لنفس الحدث أبدًا.
     */
    /** لو التأخير لحد ١٠ دقايق، الصوت بيطلع متأخر بدل ما يضيع خالص. الرقم في AlarmPolicy. */
    static final long LATE_AUDIBLE_MS = com.store.iman.sched.AlarmPolicy.AUDIBLE_GRACE_MS;

    /**
     * حد «ضرب في وقته»: ٥ ثواني. أي تأخير لحد دقيقة بيتسجل «ضرب متأخر» بتأخيره،
     * وأكتر من دقيقة التنبيه المسموع ما بيتشغّلش خالص — بيتسجل «فات» ويطلع إشعار واضح.
     */
    static final long ON_TIME_MS = 5L;

    /** حالة الحدث من الليدجر (null لو مش موجود). */
    private static AlarmState stateOf(Context app, AlarmKey key) {
        try {
            AlarmEntry e = sync(app).ledger().get(key);
            return e == null ? null : e.state();
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean accept(Context context, Intent intent, AlarmKind kind) {
        return accept(context, intent, kind, false);
    }

    /**
     * بوابة التذكيرات الصامتة (الأذكار وآية اليوم): نفس الحسم، بس التأخير ما بيلغيهاش —
     * التذكير اللي فاته وقته بيتنفّذ متأخر لحد نافذة AlarmPolicy.REMINDER_GRACE_MS.
     */
    public static boolean acceptReminder(Context context, Intent intent, AlarmKind kind) {
        return accept(context, intent, kind, true);
    }

    private static boolean accept(Context context, Intent intent, AlarmKind kind, boolean reminder) {
        Context app = context.getApplicationContext();
        long now = nowForClock();
        int prayer = intent == null ? PrayerTimes.FAJR
                : intent.getIntExtra(PrayerScheduler.EXTRA_PRAYER, PrayerTimes.FAJR);
        long at = intent == null ? now : intent.getLongExtra(PrayerScheduler.EXTRA_TIME, 0L);
        if (at <= 0L) {
            at = intent == null ? now : intent.getLongExtra(PrayerScheduler.EXTRA_FAJR, now);
        }
        int generation = intent == null ? 0 : intent.getIntExtra(AndroidAlarmGateway.EXTRA_GENERATION, 0);
        String id = intent == null ? null : intent.getStringExtra(AndroidAlarmGateway.EXTRA_KEY);
        AlarmKey key = id == null ? null : AlarmKey.parse(id);
        if (key == null) {
            key = AlarmKey.of(kind, prayer, AlarmKey.dayOf(at, TimeZone.getDefault()));
        }
        AlarmSync.Outcome outcome;
        try {
            outcome = sync(app).dispatch(key, at, generation, now);
        } catch (Throwable t) {
            // لو الحسم نفسه فشل: مفيش داعي نمنع الأذان — السكوت أسوأ من التكرار.
            AlarmLog.note(app, "حسم التنبيه فشل (" + t.getClass().getSimpleName() + ") — بنكمّل ونشغّل");
            return true;
        }
        long delay = (now - at) / 1000L;
        switch (outcome) {
            case FIRED: {
                // الحالة هنا معناها «مفيش محاولة حيّة» — يا إما حدث جديد، يا إما محاولة
                // ماتت قبل الصوت (STARTED + مفيش LIVE). في الحالة التانية الحجز الخمس
                // دقايق لسه مكتوب من المحاولة الميتة، وdeliverAlert هيترفض بيه → سكوت.
                // بنفكّه هنا؛ deliverAlert بياخده تاني فورًا في نفس الثريد.
                try {
                    String ck = Alerts.claimKey(kindName(kind), prayer);
                    if (ck != null) Alerts.unclaimAlertQuiet(app, ck);
                } catch (Throwable ignored) {
                }
                // «وصل» مش «ضرب»: السجل مايقولش FIRED غير لما الصوت يبدأ فعلًا
                // (confirmPlayed). الحالة دلوقتي STARTED.
                // لو التأخير عدّى اهتزاز الساعة (١٠ ثواني) بنقولها صريحة:
                // «متأخر Xث — اتشغّل بصوت» — مش «تنبيه فشل» طالما الصوت طلع.
                long lateMs = now - at;
                boolean late = lateMs > com.store.iman.sched.AlarmPolicy.LATE_PLAY_MS;
                String line = late
                        ? "متأخر " + (lateMs / 1000L) + "ث — اتشغّل بصوت"
                        : "تأخير " + delay + "ث";
                if (late) {
                    AlarmLog.note(app, "متأخر " + (lateMs / 1000L) + "ث — اتشغّل بصوت: " + key.id());
                }
                AlarmLog.event(app, AlarmLog.alertId(kindName(kind), prayer, at),
                        AlarmLog.ST_STARTED, "الحدث " + key.id() + " — " + line);
                return true;
            }
            case MISSED:
                // الصوت شغّال دلوقتي؟ يبقى مش «فات» — مفيش إشعار فوات فوق أذان مسموع.
                if (AlertService.isPlayingNow(key.id())) {
                    AlarmLog.note(app, "فات مسجّل بس الصوت شغّال — مفيش إشعار فوات: " + key.id());
                    return false;
                }
                // المنبه خلص «فات»: بيتلغي من النظام فورًا عشان مايفضلش معلّق
                // ويفتح في وقت غلط بعد كده.
                cancelSystem(app, key);
                if (reminder) {
                    // تذكير صامت: التأخير ما بيلغيهوش، بيمدّد تنفيذه بس.
                    if (now - at <= com.store.iman.sched.AlarmPolicy.REMINDER_GRACE_MS) {
                        AlarmLog.note(app, "تذكير متأخر: " + key.id() + " — تأخير " + delay
                                + "ث، بيتنفّذ متأخر");
                        AlarmLog.event(app, AlarmLog.alertId(kindName(kind), prayer, at),
                                AlarmLog.ST_RECEIVED, "تأخير " + delay + "ث — تنفّذ متأخر");
                        return true;
                    }
                    AlarmLog.note(app, "تذكير فات بكتير: " + key.id() + " — تأخير " + delay
                            + "ث، مسجّل بس من غير إشعار");
                    AlarmLog.event(app, AlarmLog.alertId(kindName(kind), prayer, at),
                            AlarmLog.ST_MISSED, "تأخير " + delay + "ث — أكتر من نافذة التذكير");
                    return false;
                }
                AlarmLog.note(app, "النظام مسمّعش: " + key.id() + " — تأخير " + delay
                        + "ث أكتر من نافذة النوع ("
                        + (com.store.iman.sched.AlarmPolicy.latePlayWindowMs(kind) / 1000L)
                        + "ث)، فمفيش تشغيل");
                AlarmLog.event(app, AlarmLog.alertId(kindName(kind), prayer, at),
                        AlarmLog.ST_MISSED, "النظام مسمّعش — تأخير " + delay + "ث، والمسموح "
                                + (com.store.iman.sched.AlarmPolicy.latePlayWindowMs(kind) / 1000L) + "ث");
                // السكوت المطلق ممنوع: الصلاة ما تختفيش من غير أثر. الهدف صفر تأخير؛
                // الـ١٠ ثواني شبكة أمان لاهتزاز ساعة الجهاز بس. أي تأخير أكبر = التنبيه فشل،
                // وبيظهر إشعار بيقول كده — مش تأخير مقبول.
                try {
                    // وصل بدري: التأخير سالب، و`<= نافذة التأخير` بتتحقق دايمًا — فكان
                    // صوت بيطلع قبل وقته. الصوت في وقت غلط فشل مش إنقاذ.
                    if (delay < 0) {
                        AlarmLog.note(app, "وصل بدري " + (-delay) + "ث — مفيش تشغيل قبل الوقت");
                    } else if (delay * 1000L <= com.store.iman.sched.AlarmPolicy.latePlayWindowMs(kind)) {
                        AlarmLog.note(app, "فات متأخر " + delay + "ث — بنشغّل الصوت متأخر");
                        Notifications.fallbackAudible(app, kindName(kind), prayer, at, id);
                    } else {
                        AlarmLog.note(app, "تنبيه فشل: تأخر " + delay + "ث — إشعار مسموع بتشغيل الآن");
                        Notifications.showMissed(app, kindName(kind), prayer, at, id);
                    }
                } catch (Throwable t) {
                    AlarmLog.note(app, "إشعار الفوات فشل: " + t.getClass().getSimpleName());
                }
                return false;
            case PENDING_ATTEMPT: {
                // محاولة تانية جارية لنفس الحدث. «الخدمة قامت» مش دليل إن الصوت بدأ،
                // فبنراقب لحد ما الصوت يبدأ أو المحاولة تفشل. كله برّه أي قفل.
                long hardStop = at + com.store.iman.sched.AlarmPolicy.latePlayWindowMs(kind);
                long lastResort = hardStop - 5_000L;
                String keyId = key.id();
                Prefs p = new Prefs(app);
                while (System.currentTimeMillis() < lastResort) {
                    if (AlertService.isPlayingNow(keyId)) {
                        AlarmLog.note(app, "محاولة تانية جارية والصوت بدأ — مفيش تشغيل مزدوج: " + keyId);
                        return false;
                    }
                    AlarmState st = stateOf(app, key);
                    if (st == AlarmState.FIRED) return false;
                    if (st == AlarmState.DELIVERY_FAILED || st == AlarmState.MISSED) break;
                    if (!AlarmSync.isAttemptLive(keyId)) break;
                    try {
                        Thread.sleep(1000L);
                    } catch (InterruptedException ie) {
                        return false;
                    }
                }
                if (System.currentTimeMillis() > hardStop) return false;
                if (AlertService.isPlayingNow(keyId)) return false;
                // صوت القناة لسه نازل من شوية؟ تشغيل الأذان فوقه = صوتين مع بعض.
                try {
                    long fb = p.getFallbackAt(kindName(kind), prayer);
                    if (fb > 0L && System.currentTimeMillis() - fb < 30_000L) {
                        AlarmLog.note(app, "صوت القناة لسه شغّال — مفيش أذان فوقه: " + keyId);
                        return false;
                    }
                } catch (Throwable ignored) {
                }
                // المحاولة الأولى ميتة: لازم نفكّ حجزها، وإلا deliverAlert هيترفض
                // بحجز الخمس دقايق ويفضل سكوت.
                String claimKey = Alerts.claimKey(kindName(kind), prayer);
                if (claimKey != null) Alerts.unclaimAlert(app, claimKey);
                AlarmLog.note(app, "المحاولة الأولى مأدّتش لصوت — الاحتياطي بيشغّل: " + keyId);
                AlarmSync.clearAttempt(keyId);
                return true;      // الريسيفر بيكمّل بـdeliverAlert وبياخد الحجز
            }
            case IGNORED_EARLY: {
                // وصل بدري: إعادة تسليح على الوقت الصح، ومفيش استهلاك للحدث.
                try {
                    long now2 = System.currentTimeMillis();
                    long target = at > now2 ? at : now2 + 1000L;
                    new AndroidAlarmGateway(app).schedule(
                            new com.store.iman.sched.AlarmRequest(key, target, 0L), generation);
                    AlarmLog.note(app, "وصل بدري " + ((now2 - at) / 1000L)
                            + "ث — أعيد التسليح: " + key.id());
                } catch (Throwable t) {
                    AlarmLog.note(app, "إعادة التسليح فشلت: " + t.getClass().getSimpleName());
                }
                return false;
            }
            case IGNORED_STALE:
                AlarmLog.note(app, "منبه من جدولة قديمة (" + key.id() + ") — اتجاهل");
                return false;
            case IGNORED_DUPLICATE:
                AlarmLog.note(app, "الحدث " + key.id() + " اتحسم قبل كده — تجاهلنا التكرار");
                return false;
            default:
                return false;
        }
    }

    /**
     * الصوت مخرجش من المشغل. السجل كان بيفضل FIRED (يعني «خلصت») والصلاة تختفي،
     * فبنعلّمها DELIVERY_FAILED عشان تبان في السجل كفشل تسليم مش كنجاح.
     */
    public static void deliveryFailed(Context context, String kind, int prayer, long at) {
        try {
            Context app = context.getApplicationContext();
            AlarmKind k = AlarmKind.ADHAN;
            if (Notifications.KIND_IQAMA.equals(kind)) k = AlarmKind.IQAMA;
            else if (Notifications.KIND_SUNRISE.equals(kind)) k = AlarmKind.SUNRISE;
            else if (Notifications.KIND_SUHOOR.equals(kind)) k = AlarmKind.SUHOOR;
            AlarmKey key = AlarmKey.of(k, prayer, AlarmKey.dayOf(at, TimeZone.getDefault()));
            AlarmSync sync = sync(app);
            AlarmEntry entry = sync.ledger().get(key);
            if (entry != null && entry.state() == AlarmState.FIRED) {
                sync.ledger().put(new AlarmEntry(key, AlarmState.DELIVERY_FAILED, entry.scheduledAt(),
                        entry.generation(), System.currentTimeMillis(), "المنبه وصل والصوت مخرجش"));
                sync.ledger().flush();
            }
            AlarmLog.event(app, AlarmLog.alertId(kind, prayer, at), AlarmLog.ST_MISSED,
                    "فشل تسليم الصوت — اتسجل DELIVERY_FAILED");
        } catch (Throwable t) {
            AlarmLog.note(context, "تسجيل فشل التسليم فشل (" + t.getClass().getSimpleName() + ")");
        }
    }

    /** بيلغي منبه من نظام أندرويد نفسه. الفشل مايوقفش أي حاجة — بيتسجل وخلاص. */
    private static void cancelSystem(Context app, AlarmKey key) {
        try {
            sync(app).cancelArmed(key);
        } catch (Throwable t) {
            AlarmLog.note(app, "إلغاء المنبه من النظام فشل (" + t.getClass().getSimpleName() + ")");
        }
    }

    /** بعد أي تنبيه: إعادة بناء الجدولة من السجل. */
    public static void afterAlert(Context context) {
        rebuild(context, AlarmSync.Reason.AFTER_ALERT);
    }

    /**
     * تعليم حدث إنه اتنفّذ من غير ما يعدّي على بوابة الصوت (زي الفحص قبل الصلاة):
     * من غير كده إعادة البناء اللي بعده كانت هتحسبه «فات ومضربش».
     */
    static void markHandled(Context context, String keyId) {
        try {
            AlarmKey key = AlarmKey.parse(keyId);
            if (key == null) return;
            Context app = context.getApplicationContext();
            AlarmSync sync = sync(app);
            AlarmEntry entry = sync.ledger().get(key);
            if (entry == null) return;
            sync.ledger().put(new AlarmEntry(key, AlarmState.FIRED, entry.scheduledAt(),
                    entry.generation(), System.currentTimeMillis(), "فحص قبل الصلاة"));
            sync.ledger().flush();
        } catch (Throwable t) {
            AlarmLog.note(context, "تعليم حدث الفحص فشل: " + t.getClass().getSimpleName());
        }
    }

    /** نوع الإشعار النصي → نوع المنبه في السجل. */
    private static AlarmKind kindFrom(String kind) {
        if (Notifications.KIND_IQAMA.equals(kind)) return AlarmKind.IQAMA;
        if (Notifications.KIND_SUNRISE.equals(kind)) return AlarmKind.SUNRISE;
        if (Notifications.KIND_SUHOOR.equals(kind)) return AlarmKind.SUHOOR;
        if (Notifications.KIND_ADHKAR.equals(kind)) return AlarmKind.ADHKAR;
        if (Notifications.KIND_PRAYER_ADHKAR.equals(kind)) return AlarmKind.PRAYER_ADHKAR;
        if (Notifications.KIND_ADHAN.equals(kind)) return AlarmKind.ADHAN;
        return null;
    }

    /**
     * الصوت بدأ فعلًا (من المشغل أو من الاحتياطي المسموع): دلوقتي بس السجل يقدر يقول FIRED.
     * قبل كده الحالة STARTED — لو العملية ماتت في النص تفضل STARTED وما تتقالش «خلصت».
     */
    static void confirmPlayed(Context context, String kind, int prayer, long at) {
        try {
            AlarmKind k = kindFrom(kind);
            if (k == null) return;
            Context app = context.getApplicationContext();
            AlarmKey key = AlarmKey.of(k, prayer, AlarmKey.dayOf(at, TimeZone.getDefault()));
            long now = System.currentTimeMillis();
            if (sync(app).confirmPlayed(key, now)) {
                long delay = (now - at) / 1000L;
                AlarmLog.event(app, AlarmLog.alertId(kind, prayer, at),
                        delay <= ON_TIME_MS ? AlarmLog.ST_FIRED_ON_TIME : AlarmLog.ST_FIRED_LATE,
                        delay <= ON_TIME_MS ? "في وقته" : "تأخير " + delay + "ث");
            }
        } catch (Throwable t) {
            AlarmLog.note(context, "تأكيد بدء الصوت فشل: " + t.getClass().getSimpleName());
        }
    }

    private static String kindName(AlarmKind kind) {
        if (kind == AlarmKind.ADHAN) return Notifications.KIND_ADHAN;
        if (kind == AlarmKind.IQAMA) return Notifications.KIND_IQAMA;
        if (kind == AlarmKind.SUNRISE) return Notifications.KIND_SUNRISE;
        if (kind == AlarmKind.SUHOOR) return Notifications.KIND_SUHOOR;
        if (kind == AlarmKind.ADHKAR) return Notifications.KIND_ADHKAR;
        if (kind == AlarmKind.PRAYER_ADHKAR) return Notifications.KIND_PRAYER_ADHKAR;
        return kind.code();
    }
}
