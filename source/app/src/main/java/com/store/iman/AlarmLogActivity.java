package com.store.iman;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * «سجل المنبهات»: كل أذان أو إقامة اتنادى، الأحدث الأول.
 * لكل تنبيه: الصلاة، ووقته، وهل المنبه وصل، وهل الإشعارات كانت مسموحة ساعتها.
 * كلام عادي للمستخدم — مفيش أكواد ولا أسماء ملفات.
 */
public class AlarmLogActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "سجل المنبهات";
    }

    @Override
    protected void build(LinearLayout body) {
        // الخطة قبل أي حاجة: دي اللي بتقول إيه المتسلّح فعلًا دلوقتي. من غيرها
        // السجل كان بيورّي اللي ضرب بس، ومنبه ضاع كان بيدوب في السكوت.
        body.addView(planCard());

        List<AlarmLog.Entry> list = AlarmLog.entries(this);

        if (list.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.note(this, "لسه مفيش تنبيهات مسجّلة. أول أذان أو إقامة هيظهر هنا."));
            body.addView(empty);
        } else {
            for (AlarmLog.Entry e : list) {
                body.addView(row(e));
            }
        }

        // ملاحظات التشخيص: سبب ضياع الجدولة نفسه (نقص منبهات، صلاحية مقفولة، تحسين بطارية).
        // قبل كده كانت بتتكتب في ملف بس، فالمستخدم ماكانش يقدر يشوف السبب.
        List<String[]> notes = AlarmLog.notesWithTime(this);
        if (!notes.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "ملاحظات التشخيص", 15.5f, Ui.TEXT, true));
            card.addView(Ui.note(this, "أحدث ٣٠ ملاحظة — دي اللي بتقول سبب ضياع الجدولة."));
            card.addView(Ui.note(this, Notifications.scheduleRiskReason(this)));
            card.addView(Ui.note(this, "الصلاحية: منبهات دقيقة=" + AndroidAlarmGateway.exactAlarmsAllowed(this)
                    + " · استثناء البطارية=" + batteryExempt()));
            for (String[] n : notes) {
                TextView t = Ui.text(this, (n[0].isEmpty() ? "" : n[0] + " — ") + n[1],
                        13f, Ui.MUTED, false);
                t.setPadding(0, Ui.dp(this, 6), 0, 0);
                card.addView(t);
            }
            body.addView(card);
        }

        // أزمنة آخر تشغيل قرآن على الجهاز نفسه (مش بتظهر غير لما يكون فيه تشغيل اتسجّل).
        String timing = PlayTiming.summary(this);
        if (timing != null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.text(this, "سرعة تشغيل السورة", 15.5f, Ui.TEXT, true));
            card.addView(Ui.note(this, timing));
            body.addView(card);
        }
    }

    /** «الخطة المسلّحة»: سطر لكل منبه مسلّح بوقته، مجمّع باليوم، وسطر آخر إعادة بناء بعددها. */
    private LinearLayout planCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "الخطة المسلّحة", 15.5f, Ui.TEXT, true));
        String last = AlarmLog.lastRebuild(this);
        card.addView(Ui.note(this, last == null ? "لسه مفيش إعادة بناء مسجّلة." : last));
        List<String[]> rows = AlarmLog.planRows(this);
        if (rows.isEmpty()) {
            card.addView(Ui.note(this, "مفيش أي منبه مسلّح دلوقتي — دي مشكلة في حد ذاتها."));
            return card;
        }
        for (String[] r : rows) {
            boolean head = "day".equals(r[0]);
            TextView t = Ui.text(this, r[1], head ? 14f : 13f, head ? Ui.PRIMARY : Ui.MUTED, head);
            t.setPadding(0, Ui.dp(this, head ? 10 : 4), 0, 0);
            card.addView(t);
        }
        return card;
    }

    /** مستثنى من تحسين البطارية؟ (نفس الفحص اللي في الإشعار). */
    private boolean batteryExempt() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private LinearLayout row(AlarmLog.Entry e) {
        LinearLayout card = Ui.card(this);

        TextView head = Ui.text(this, nameOf(e), 15.5f, Ui.TEXT, true);
        card.addView(head);

        TextView when = Ui.text(this, dayTime(e.at), 13f, Ui.MUTED, false);
        when.setPadding(0, dp(4), 0, 0);
        card.addView(when);

        int state = AlarmLog.delivery(this, e.kind, e.prayer, e.at);
        TextView fired = Ui.text(this, firedLabel(state), 13.5f,
                state == 2 ? Ui.PRIMARY : Ui.MUTED, false);
        fired.setPadding(0, dp(6), 0, 0);
        card.addView(fired);

        TextView notif = Ui.text(this, notifLabel(e.notif), 13f, Ui.MUTED, false);
        notif.setPadding(0, dp(4), 0, 0);
        card.addView(notif);

        return card;
    }

    private String nameOf(AlarmLog.Entry e) {
        int p = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, e.prayer));
        if (Notifications.KIND_IQAMA.equals(e.kind)) return "إقامة " + PrayerTimes.NAMES[p];
        if (Notifications.KIND_SUNRISE.equals(e.kind)) return "الشروق";
        if (Notifications.KIND_SUHOOR.equals(e.kind)) return "السحور";
        if ("fasting".equals(e.kind)) return "تذكير الصيام";
        if ("pre_adhan".equals(e.kind) || "pre_adhan_2".equals(e.kind))
            return "اقتربت صلاة " + PrayerTimes.NAMES[p];
        if ("occasion".equals(e.kind)) return "مناسبة إسلامية";
        if ("daily".equals(e.kind)) return "آية اليوم";
        if (Notifications.KIND_ADHKAR.equals(e.kind))
            return e.prayer == PrayerTimes.ASR ? "أذكار المساء" : "أذكار الصباح";
        if (Notifications.KIND_PRAYER_ADHKAR.equals(e.kind)) return "أذكار بعد " + PrayerTimes.NAMES[p];
        if (Notifications.KIND_ADHAN.equals(e.kind)) return "أذان " + PrayerTimes.NAMES[p];
        return "تنبيه " + PrayerTimes.NAMES[p];
    }

    private String dayTime(long at) {
        SimpleDateFormat f = new SimpleDateFormat("EEEE d MMM · h:mm a", new Locale("ar", "EG"));
        return f.format(new Date(at));
    }

    private String firedLabel(int state) {
        if (state == 2) return "اشتغل";
        if (state == 1) return "المنبه وصل بس الصوت ماشتغلش";
        if (state == 3) return "فات — التنبيه عدّى من غير تنفيذ";
        return "اتظبط ومجاش";
    }

    private String notifLabel(int notif) {
        if (notif == 1) return "الإشعارات وقتها: مسموحة";
        if (notif == 0) return "الإشعارات وقتها: مقفولة";
        return "الإشعارات وقتها: مش مسجّلة";
    }
}
