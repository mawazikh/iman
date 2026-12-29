package com.store.iman;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;

import java.util.List;

/**
 * شبكة أمان للمنبهات عبر JobScheduler (من أندرويد نفسه، بدون مكتبات):
 * كل نص ساعة بتراجع إن منبهات اليوم المفروضة من العلامات لسه متسجلة على النظام،
 * ولو فيه ناقص بتحطه تاني فورًا وتسجّل السبب. setPersisted(true) بتخليها تفضل بعد الريستارت.
 *
 * خفيفة بالقصد: في الحالة العادية مابتلمسش الجدولة خالص (فحص وجود بس، مفيش إلغاء ولا
 * إعادة تسجيل ولا شبكة ولا واجهة)، والتصليح بيحصل بس لما يكون فيه ناقص فعلًا.
 */
public class AlarmKeeperService extends JobService {

    /** معرّف ثابت للمهمة، عشان ميتسجلش أكتر من واحدة. */
    public static final int JOB_ID = 4711;

    /** كل نص ساعة (أقل مدة مسموحة في JobScheduler هي ١٥ دقيقة). */
    private static final long EVERY = 30L * 60L * 1000L;
    /** هامش ٥ دقايق: النظام يجمّع التشغيل بدل ما يصحّي الجهاز في نفس اللحظة كل مرة. */
    private static final long FLEX = 5L * 60L * 1000L;
    /** أقل أفق مقبول: لو أبعد منبه مسلّح أقرب من كده، الخطة اتقصّرت ولازم تتبني من جديد. */
    private static final long MIN_HORIZON_MS = 5L * 24L * 60L * 60L * 1000L;

    @Override
    public boolean onStartJob(JobParameters params) {
        try {
            // تسليح مضمون قبل الفجر: لو أقرب منبه هو أذان الفجر وقرب خلال ساعتين،
            // بنتأكد من النظام نفسه (getNextAlarmClock) — لأن الـPendingIntent بيفضل
            // موجود حتى بعد ما النظام يرمي المنبه، وده اللي سكّت فجر ٢٦ ديسمبر.
            int missedTotal = 0;
            // الفحص الدوري بيبص على الليدجر: أي حدث عدّى نافذته من غير تنفيذ بيتحسم
            // MISSED هنا (وإشعاره بيطلع من notifyMissed جوه rebuild)، والحدث اللي
            // اتسجل MISSED مرة مش بيتسجل تاني لأن حالته بقت MISSED.
            long now = System.currentTimeMillis();
            Prefs prefs0 = new Prefs(this);
            long lastRun = prefs0.keeperLastRun();
            String fajrGap = fajrArmingGap(this);
            if (fajrGap != null) {
                AlarmLog.note(this, "تسليح قبل الفجر: " + fajrGap + " — بنعيد الجدولة");
                missedTotal += missedCount(com.store.iman.Alarms.rebuild(this,
                        com.store.iman.sched.AlarmSync.Reason.KEEPER));
            }
            List<String> missing = PrayerScheduler.audit(this);
            // الأفق: الحارس كان بيسأل «المنبهات اللي في السجل لسه موجودة؟» وخلاص.
            // فلو الخطة اتقصّرت (منبه منتصف الليل ضاع يومين) ماكانش بيسأل «فاضل كام يوم مسلّح؟».
            boolean horizonShort = horizonShort(this);
            if (missing.isEmpty() && !horizonShort) {
                AlarmLog.note(this, "AlarmKeeper: كل المنبهات موجودة والأفق ممتد — مفيش لمس للجدولة");
            } else {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < missing.size(); i++) {
                    if (i > 0) sb.append(" · ");
                    sb.append(missing.get(i));
                }
                if (missing.isEmpty()) sb.append("الأفق اتقصّر — الخطة مش ممتدة لآخر الأسبوع");
                AlarmLog.note(this, "AlarmKeeper: ناقص " + missing.size() + " منبه (" + sb + ") — بنعيد الجدولة"
                        + " · " + Notifications.scheduleRiskReason(this));
                missedTotal += missedCount(com.store.iman.Alarms.rebuild(this,
                        com.store.iman.sched.AlarmSync.Reason.KEEPER));
                // إعادة فحص بعد البناء: التنبيه ما يتنفخش على «نفس الحالة اتشافرت مرتين»،
                // ولا على إعادة بناء نجحت. الحلقة بتتحسب بس لما البناء يفشل في الإصلاح.
                java.util.List<String> after = PrayerScheduler.audit(this);
                if (after.isEmpty()) {
                    AlarmLog.note(this, "AlarmKeeper: إعادة البناء صلّحت النقص");
                } else {
                    Prefs prefs = new Prefs(this);
                    int gaps = prefs.bumpScheduleGap();
                    AlarmLog.note(this, "AlarmKeeper: إعادة البناء ما نفعتش — لسه ناقص "
                            + after.size() + " (حلقة " + gaps + ")");
                    if (gaps >= 2 && !prefs.isScheduleGapNotified()) {
                        prefs.markScheduleGapNotified();
                        Notifications.showScheduleDropping(this, after);
                        AlarmLog.note(this, "AlarmKeeper: حلقتين فاشلتين النهاردة — بلّغنا المستخدم");
                    }
                }
            }
            // تقرير الفحص الدوري: كام منبه فايت، وهل الفحص نفسه اتأخر.
            if (missedTotal > 0) {
                AlarmLog.note(this, "فحص دوري: " + missedTotal + " منبه فايت");
            } else {
                AlarmLog.note(this, "فحص دوري: مفيش فوايت");
            }
            if (lastRun > 0L) {
                long gapMin = (now - lastRun) / 60_000L;
                if (gapMin > 60L) {
                    AlarmLog.note(this, "الفحص الدوري اتأخر " + gapMin + "د");
                }
            }
            prefs0.setKeeperLastRun(now);
        } catch (Throwable t) {
            AlarmLog.note(this, "AlarmKeeper فشل: " + t.getClass().getSimpleName());
        }
        jobFinished(params, false);
        return false;
    }

    /** عدد الأحداث اللي اتحولت MISSED في إعادة البناء دي (مفيش تكرار: الحالة بتتغير). */
    private static int missedCount(com.store.iman.sched.AlarmSync.Report report) {
        try {
            return report == null || report.justMissed == null ? 0 : report.justMissed.size();
        } catch (Throwable t) {
            return 0;
        }
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        // لو النظام وقفها: خلّيه يعيدها، مش هنخسر الجدولة.
        return true;
    }

    /**
     * فحص الفجر: أقرب منبه هو أذان الفجر وباقي له ≤ ساعتين ومش مسلّح عند النظام؟
     * بيرجّع سبب مختصر للوج، أو null لو كله تمام.
     */
    static String fajrArmingGap(Context context) {
        try {
            long now = System.currentTimeMillis();
            com.store.iman.sched.AlarmEntry nearest = null;
            for (com.store.iman.sched.AlarmEntry e : Alarms.sync(context).pending(now)) {
                if (nearest == null || e.scheduledAt() < nearest.scheduledAt()) nearest = e;
            }
            if (nearest == null) return null;
            boolean isFajr = nearest.key().prayer() == PrayerTimes.FAJR;
            long untilMs = nearest.scheduledAt() - now;
            if (!isFajr || untilMs <= 0L || untilMs > 2L * 60L * 60L * 1000L) return null;
            if (AndroidAlarmGateway.alarmClockArmedAt(context, nearest.scheduledAt())) return null;
            return "منبه الفجر بعد " + (untilMs / 60000L) + " دقيقة ومش مسلّح عند النظام";
        } catch (Throwable t) {
            return null;
        }
    }

    /** أبعد منبه مسلّح أقرب من ٥ أيام؟ (يعني الخطة مش متجددة زي المفروض) */
    static boolean horizonShort(Context context) {
        try {
            long now = System.currentTimeMillis();
            long furthest = 0L;
            for (com.store.iman.sched.AlarmEntry e : Alarms.sync(context).pending(now)) {
                if (e.scheduledAt() > furthest) furthest = e.scheduledAt();
            }
            return furthest < now + MIN_HORIZON_MS;
        } catch (Throwable t) {
            return false;
        }
    }

    /** بيسجّل المهمة الدورية لو مش مجدولة بالمدى الجديد. نداء متكرر آمن. */
    public static void ensure(Context context) {
        try {
            Context c = context.getApplicationContext();
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) {
                if (j.getId() != JOB_ID) continue;
                // مهمة قديمة كل ٦ ساعات (أو بلا هامش) بتتشال وتتحط بالمدى الجديد.
                boolean samePeriod = Build.VERSION.SDK_INT < Build.VERSION_CODES.N
                        || j.getIntervalMillis() == EVERY;
                if (samePeriod) return;
                js.cancel(JOB_ID);
                break;
            }
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, AlarmKeeperService.class))
                    .setPeriodic(EVERY, FLEX)
                    .setPersisted(true)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
                    .build();
            js.schedule(job);
        } catch (Throwable t) {
            AlarmLog.note(context, "AlarmKeeper مش اتجدول: " + t.getClass().getSimpleName());
        }
    }
}
