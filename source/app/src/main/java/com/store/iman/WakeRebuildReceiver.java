package com.store.iman;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.store.iman.sched.AlarmSync;

/**
 * الشاشة اتفتحت واتفك قفلها (USER_PRESENT).
 *
 * ليه ده موجود: سجل ٢٦ ديسمبر على جهاز المالك بيّن إن منبه منتصف الليل — وهو
 * setAlarmClock ومسجّل «alarmClock ✓» — ضرب **٦:٥٩ ص** بدل ١٢:٠٠ ص، أي إن النظام
 * أجّل المنبهات ٧ ساعات في النوم العميق. الجدولة نفسها كانت سليمة؛ اللي وقع هو
 * اللحظة اللي اليوم الجديد بيتبنى فيها.
 *
 * فبدل ما نستنى منبه تاني ممكن يتأجل، أول ما التليفون يصحى (المستخدم يفتح الشاشة)
 * بنعيد بناء الجدولة فورًا: اليوم اللي بعده بيتسلّح من جديد، والفوائت بتتسجل بصدق.
 * مفيش إشعار ومفيش خدمة دائمة — ثانية واحدة عند فتح الشاشة، وبفاصل ٥ دقايق على الأقل.
 */
public class WakeRebuildReceiver extends BroadcastReceiver {

    private static final String FILE = "iman_wake_rebuild";
    private static final String KEY_LAST = "last_ms";
    /** أقل فاصل بين إعادتين: فتح الشاشة بيتكرر كتير، وإعادة البناء رخيصة بس مش مجانية. */
    private static final long MIN_GAP_MS = 5L * 60_000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_USER_PRESENT.equals(action)) return;
        Context app = context.getApplicationContext();
        try {
            SharedPreferences sp = app.getSharedPreferences(FILE, Context.MODE_PRIVATE);
            long now = System.currentTimeMillis();
            long last = sp.getLong(KEY_LAST, 0L);
            if (last > 0L && now - last < MIN_GAP_MS) return;
            sp.edit().putLong(KEY_LAST, now).apply();

            boolean overdue = overdueAlert(app, now);
            AlarmLog.note(app, "فتح الشاشة: إعادة بناء الجدولة"
                    + (overdue ? " — فيه تنبيه فات وهو مقفول" : " — فحص بعد النوم"));
            PrayerScheduler.rescheduleAll(app, AlarmSync.Reason.WAKE);
        } catch (Throwable t) {
            AlarmLog.note(app, "فتح الشاشة: إعادة البناء فشلت (" + t.getClass().getSimpleName() + ")");
        }
    }

    /** فيه تنبيه وقته عدّى ولسه مسجّل إنه جاي؟ (يعني النظام أجّله) */
    static boolean overdueAlert(Context c, long now) {
        try {
            for (com.store.iman.sched.AlarmEntry e : Alarms.sync(c).pending(now)) {
                if (e.scheduledAt() < now) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
