package com.store.iman;

import android.app.AlarmManager;
import android.content.Context;

import com.store.iman.sched.AlarmEntry;
import com.store.iman.sched.AlarmKey;
import com.store.iman.sched.AlarmState;
import com.store.iman.sched.AlarmSync;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * واجهة الجدولة. مفيش أي كود هنا بيلمس AlarmManager:
 * كل النداءات بتروح للمسار الواحد في {@link Alarms}، والجدولة بقت
 * مبنية على سجل دائم لكل حدث (نوع + صلاة + يوم).
 */
public class PrayerScheduler {

    public static final String ACTION_ADHAN = "com.store.iman.ADHAN";
    public static final String ACTION_IQAMA = "com.store.iman.IQAMA";
    public static final String ACTION_SUHOOR = "com.store.iman.SUHOOR";
    public static final String ACTION_SUNRISE = "com.store.iman.SUNRISE";
    public static final String ACTION_REFRESH = "com.store.iman.REFRESH";
    public static final String ACTION_FASTING = "com.store.iman.FASTING";
    public static final String ACTION_OCCASION = "com.store.iman.OCCASION";
    public static final String ACTION_ADHKAR = "com.store.iman.ADHKAR";
    public static final String ACTION_PRAYER_ADHKAR = "com.store.iman.PRAYER_ADHKAR";
    /** فحص ساكت قبل التنبيه: بيتأكد إن التنبيه الجاي متسجل، وبعيد التسليح لو مش متسجل. */
    public static final String ACTION_PREFLIGHT = "com.store.iman.PREFLIGHT";
    /** فحص صوت الأذان قبل الوقت بعشرين دقيقة. */
    public static final String ACTION_SOUND_CHECK = "com.store.iman.SOUND_CHECK";
    public static final String ACTION_PRE_ADHAN = "com.store.iman.PRE_ADHAN";
    public static final String ACTION_PRE_ADHAN_2 = "com.store.iman.PRE_ADHAN_2";
    public static final String ACTION_WINDOW = "com.store.iman.WINDOW";
    public static final String ACTION_WINDOW_END = "com.store.iman.WINDOW_END";
    /** بعد الأذان بكام دقيقة يطلع تذكير الأذكار. */
    public static final int ADHKAR_MINUTES = 20;
    /** منتصف الليل: بداية يوم جديد — إعادة بناء اليوم كله من السجل. */
    public static final String ACTION_MIDNIGHT = "com.store.iman.MIDNIGHT";

    public static final String EXTRA_PRAYER = "prayer";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_ADHAN_ID = "adhan_id";
    public static final String EXTRA_FAJR = "fajr";

    public static final int CODE_MIDNIGHT = AndroidAlarmGateway.CODE_MIDNIGHT;

    /**
     * خطة اليوم: كل تنبيه لسه جاي من دلوقتي، مبني على علامات التفعيل بس.
     * دالة نقية (مفيش منبهات ولا سياق) عشان تتختبر على يوم كامل بمواعيد وهمية.
     * كل عنصر: {النوع 0=أذان 1=إقامة 2=شروق 3=سحور 4=أذكار، الصلاة، الوقت}
     */
    static java.util.List<long[]> plan(Prefs prefs, PrayerTimes pt, long now) {
        java.util.List<long[]> out = new java.util.ArrayList<long[]>();
        if (pt == null || !pt.hasAnyValid()) return out;
        for (int i = 0; i < 6; i++) {
            if (i == PrayerTimes.SUNRISE) continue;
            long at = pt.timeMillis[i];
            if (prefs.isAdhanEnabled(i) && at > now) out.add(new long[]{0, i, at});
            long iq = at + prefs.getIqamaMinutes(i) * 60000L;
            if (prefs.isIqamaEnabled(i) && iq > now) out.add(new long[]{1, i, iq});
        }
        if (prefs.isSunriseAlertEnabled() && pt.timeMillis[PrayerTimes.SUNRISE] > now) {
            out.add(new long[]{2, PrayerTimes.SUNRISE, pt.timeMillis[PrayerTimes.SUNRISE]});
        }
        if (suhoorActive(prefs)) {
            long su = pt.timeMillis[PrayerTimes.FAJR] - prefs.getSuhoorMinutes() * 60000L;
            if (su > now) out.add(new long[]{3, PrayerTimes.FAJR, su});
        }
        // أذكار الصباح بعد الفجر والمساء بعد العصر — مربوطين بالمواقيت مش بساعة ثابتة.
        long morning = pt.timeMillis[PrayerTimes.FAJR] + ADHKAR_MINUTES * 60000L;
        if (morning > now) out.add(new long[]{4, PrayerTimes.FAJR, morning});
        long evening = pt.timeMillis[PrayerTimes.ASR] + ADHKAR_MINUTES * 60000L;
        if (evening > now) out.add(new long[]{4, PrayerTimes.ASR, evening});
        return out;
    }

    /** إعادة بناء كاملة من السجل. */
    public static void rescheduleAll(Context context) {
        Alarms.rebuild(context, AlarmSync.Reason.SETTINGS_CHANGED);
    }

    /** نفس الحاجة بسبب معروف، عشان السجل يقول مين اللي أعاد الجدولة. */
    public static void rescheduleAll(Context context, AlarmSync.Reason reason) {
        Alarms.rebuild(context, reason == null ? AlarmSync.Reason.MANUAL : reason);
    }

    /** فحص وجود منبه واحد على النظام — بيتحقن في التستات عشان الفحص يبقى قابل للقياس. */
    public interface AlarmProbe {
        boolean exists(int code, Class<?> receiver, String action, AlarmKey key);

        /**
         * المنبه الأقرب مسلّح فعلًا عند النظام في الوقت ده؟ (مش مجرد وجود PendingIntent)
         * الافتراضي «مسلّح» عشان الفحوص القديمة اللي مش بتختبر النقطة دي تفضل زي ما هي.
         */
        default boolean armedAt(long at) {
            return true;
        }

        /** الوقت اللي منبه منتصف الليل متسلّح عليه (0 = مااتسجلش). */
        long heartbeatArmedAt();

        /** صلاحية المنبهات الدقيقة شغالة؟ (سحبها بيمسح منبهات setAlarmClock). */
        boolean exactAlarmsAllowed();
    }

    public static java.util.List<String> audit(Context context) {
        return auditWith(context, new AlarmProbe() {
            @Override
            public boolean exists(int code, Class<?> receiver, String action, AlarmKey key) {
                return AndroidAlarmGateway.exists(context, key, code, receiver, action);
            }

            @Override
            public boolean armedAt(long at) {
                return AndroidAlarmGateway.alarmClockArmedAt(context, at);
            }

            @Override
            public long heartbeatArmedAt() {
                return AndroidAlarmGateway.heartbeatArmedAt(context);
            }

            @Override
            public boolean exactAlarmsAllowed() {
                return AndroidAlarmGateway.exactAlarmsAllowed(context);
            }
        });
    }

    /**
     * مراجعة الجدولة: كل حدث متسجل ولسه جاي المفروض يكون له منبه على النظام.
     * اللي مالوش وجود = ناقص، والحارس بيرجّعه بإعادة بناء.
     */
    static java.util.List<String> auditWith(Context context, AlarmProbe probe) {
        java.util.List<String> missing = new java.util.ArrayList<String>();
        try {
            Context c = context.getApplicationContext();
            long now = System.currentTimeMillis();
            AlarmSync sync = Alarms.sync(c);
            java.util.List<AlarmEntry> pending = sync.pending(now);
            for (AlarmEntry entry : pending) {
                AlarmKey key = entry.key();
                if (!probe.exists(AndroidAlarmGateway.codeFor(key),
                        AndroidAlarmGateway.receiverFor(key.kind()),
                        AndroidAlarmGateway.actionFor(key.kind()), key)) {
                    missing.add(label(key));
                }
            }
            // سجل من غير أي منبه جاي = اليوم كله مش متجدول (ده اللي بيحصل لما منبه منتصف
            // الليل يضيع): الفحص القديم كان بيلاقي القائمة فاضية فيقول «كله تمام».
            if (pending.isEmpty() && anyAlertEnabled(c)) {
                missing.add("مفيش أي منبه جاي في السجل — لازم إعادة بناء");
            }
            // الأفق: بنشتكي بس لو مفيش ولا منبه جاي بعد دلوقتي. «الأسبوع مش كامل» بيحصل
            // بمجرد مرور الوقت وده مش عطل — وكان بيفجّر تنبيه من غير أي منبه ضايع.
            if (!pending.isEmpty() && anyAlertEnabled(c)) {
                long furthest = 0L;
                for (AlarmEntry e : pending) {
                    if (e.scheduledAt() > furthest) furthest = e.scheduledAt();
                }
                if (furthest <= now) {
                    missing.add("مفيش أي منبه جاي بعد دلوقتي");
                }
            }
            // أقرب منبه: بنتأكد من النظام نفسه (getNextAlarmClock) مش من وجود الـPendingIntent.
            // النظام بيسيب الـPendingIntent ويرمي المنبه — فالفحص القديم كان بيقول «تمام»
            // والفجر مش مسلّح (ده اللي ضيّع فجر ٢٦ ديسمبر).
            if (!pending.isEmpty()) {
                AlarmEntry nearest = null;
                for (AlarmEntry e : pending) {
                    if (nearest == null || e.scheduledAt() < nearest.scheduledAt()) nearest = e;
                }
                if (nearest != null) {
                    // منبه منتصف الليل (النبضة) بيتسجل alarm-clock بس **مش في السجل** — بيتخزن في
                    // الـprefs. فلو هو أقرب منبه عند النظام، مقارنة وقت أقرب حدث في السجل بيه
                    // بتطلع «مش مسلّح» وهو مسلّح (إنذار كداب كل يوم بعد العصر).
                    // في الحالة دي بس بنتحقق من وجود الـPendingIntent نفسه.
                    long heartbeat = probe.heartbeatArmedAt();
                    boolean heartbeatIsNext = heartbeat > 0 && probe.armedAt(heartbeat);
                    boolean armed = heartbeatIsNext
                            ? probe.exists(AndroidAlarmGateway.codeFor(nearest.key()),
                                    AndroidAlarmGateway.receiverFor(nearest.key().kind()),
                                    AndroidAlarmGateway.actionFor(nearest.key().kind()), nearest.key())
                            : probe.armedAt(nearest.scheduledAt());
                    if (!armed) {
                        missing.add("المنبه الأقرب مش مسلّح عند النظام: " + label(nearest.key()));
                    }
                }
            }
            // سحب صلاحية المنبهات الدقيقة بيمسح منبهات setAlarmClock من غير ما يتبعت
            // broadcast — السجل بيفضل يقول «متسجل» والمنبهات ماسحة. لازم تبان ناقصة.
            if (!probe.exactAlarmsAllowed()) {
                missing.add("صلاحية المنبهات الدقيقة مقفولة");
            }
            // منبه منتصف الليل هو اللي بيعيد بناء اليوم الجديد. بنقيسه بالوقت المسجّل
            // مش بوجود الـPendingIntent (اللي بيفضل موجود حتى لو المنبه نفسه اتشال).
            long armed = probe.heartbeatArmedAt();
            // فترة سماح ١٥ دقيقة: على حدود منتصف الليل النبضة بتبان «فاتت» قبل ما تتعاد،
            // وده كان بيعمل إنذار كداب كل يوم.
            if (armed <= 0) {
                missing.add("منبه منتصف الليل مش متسجل");
            } else if (armed < now - 15L * 60L * 1000L) {
                missing.add("جدولة اليوم الجديد (منتصف الليل) متأخرة");
            }
        } catch (Throwable t) {
            AlarmLog.note(context, "مراجعة الجدولة فشلت: " + t.getClass().getSimpleName());
        }
        return missing;
    }

    /** فيه أي تنبيه مفعّل؟ عشان ما نطلبش إعادة بناء لمستخدم قافل كل حاجة بنفسه. */
    static boolean anyAlertEnabled(Context c) {
        try {
            com.store.iman.sched.AlarmPrefs ap =
                    new AndroidAlarmPrefs(new Prefs(c.getApplicationContext()));
            for (int i = 0; i < 6; i++) {
                if (ap.adhanEnabled(i) || ap.iqamaEnabled(i)) return true;
            }
            return ap.sunriseEnabled() || ap.suhoorEnabled() || ap.adhkarEnabled()
                    || ap.dailyEnabled() || ap.fastingEnabled();
        } catch (Throwable t) {
            return true;
        }
    }

    /** إلغاء كل المنبهات المتسجلة (بيستخدمه التصليح والتستات). */
    public static void cancelAll(Context c, AlarmManager am) {
        try {
            Context app = c.getApplicationContext();
            AndroidAlarmGateway gateway = new AndroidAlarmGateway(app);
            for (AlarmEntry entry : new PrefsAlarmLedger(app).entries()) {
                if (entry.state() == AlarmState.SCHEDULED) gateway.cancel(entry.key());
            }
        } catch (Throwable t) {
            AlarmLog.note(c, "إلغاء المنبهات فشل: " + t.getClass().getSimpleName());
        }
    }

    static String label(AlarmKey key) {
        int idx = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, key.prayer()));
        switch (key.kind()) {
            case ADHAN:
                return "أذان " + PrayerTimes.NAMES[idx];
            case IQAMA:
                return "إقامة " + PrayerTimes.NAMES[idx];
            case SUNRISE:
                return "الشروق";
            case SUHOOR:
                return "السحور";
            case FASTING:
                return "تذكير الصيام";
            default:
                return "آية وحديث اليوم";
        }
    }

    /** السحور: رغبة المستخدم بره رمضان، وتلقائي جوه رمضان إلا لو قفله بنفسه. */
    static boolean suhoorActive(Prefs prefs) {
        try {
            return prefs.suhoorEffective();
        } catch (Throwable t) {
            return prefs.isSuhoorEnabled();
        }
    }

    /** بصمة مواعيد اليوم: لو اتغيرت (لوكيشن/توقيت/طريقة حساب) بنسجلها في السجل بس. */
    static String fingerprint(PrayerTimes pt) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            if (i > 0) sb.append(',');
            sb.append(pt.timeMillis[i]);
        }
        return sb.toString();
    }

    /**
     * بصمة المواعيد بتتحدّث في الخلفية دايماً، لكن مفيش إشعار بيطلع للمستخدم.
     * (كان بيطلع إشعار «اتغيّرت مواعيد الصلاة» — اتشال بقرار المستخدم في 3.89.)
     */
    static void notifyIfTimesChanged(Context c, Prefs prefs, PrayerTimes pt) {
        if (pt == null) return;
        String fp = fingerprint(pt);
        String old = prefs.getTimesFingerprint();
        prefs.setTimesFingerprint(fp);
        if (old == null || old.isEmpty() || old.equals(fp)) return;
        AlarmLog.note(c, "المواعيد اتغيرت — الجدولة اتحدّثت في الخلفية (من غير إشعار)");
    }

    /**
     * بعد كل إعادة بناء: تسجيل بصمة المواعيد، ولو الخطة كان فيها أحداث
     * وولا واحد اتسجل، يبقى النظام رافض المنبهات — بنبلّغ المستخدم مرة واحدة.
     */
    static void afterRebuild(Context c, Prefs prefs, AlarmSync.Report report) {
        try {
            PrayerTimes today = PrayerTimes.compute(Calendar.getInstance(TimeZone.getDefault()),
                    prefs.getLat(), prefs.getLon(), PrayerTimes.method(prefs.getPrayerMethod()),
                    prefs.isHanafiAsr());
            notifyIfTimesChanged(c, prefs, today);
        } catch (Throwable ignored) {
        }
        if (report == null) return;
        if (report.planned > 0 && report.scheduled == 0 && report.missed == 0) {
            AlarmLog.note(c, "الجدولة طلعت صفر منبه — بنبلّغ المستخدم");
            try {
                Notifications.showAlarmBlocked(c);
            } catch (Throwable ignored) {
            }
        }
    }
}
