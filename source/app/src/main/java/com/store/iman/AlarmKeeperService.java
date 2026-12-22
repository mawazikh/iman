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

    @Override
    public boolean onStartJob(JobParameters params) {
        try {
            List<String> missing = PrayerScheduler.audit(this);
            if (missing.isEmpty()) {
                AlarmLog.note(this, "AlarmKeeper: كل المنبهات موجودة — مفيش لمس للجدولة");
            } else {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < missing.size(); i++) {
                    if (i > 0) sb.append(" · ");
                    sb.append(missing.get(i));
                }
                AlarmLog.note(this, "AlarmKeeper: ناقص " + missing.size() + " منبه (" + sb + ") — بنعيد الجدولة"
                        + " · " + Notifications.scheduleRiskReason(this));
                PrayerScheduler.rescheduleAll(this, com.store.iman.sched.AlarmSync.Reason.KEEPER);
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
        } catch (Throwable t) {
            AlarmLog.note(this, "AlarmKeeper فشل: " + t.getClass().getSimpleName());
        }
        jobFinished(params, false);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        // لو النظام وقفها: خلّيه يعيدها، مش هنخسر الجدولة.
        return true;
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
