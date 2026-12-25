package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * إذاعة القرآن: الواجهة اللي الشاشات بتكلّمها (تشغيل/إيقاف/الحالة).
 *
 * التشغيل نفسه بقى في {@link RadioService} — خدمة أمامية، عشان:
 * ١) الصوت يفضل شغال لما يخرج من التطبيق،
 * ٢) الشاشة تقفل والمعالج ماينامش (مفيش تهزيء)،
 * ٣) الإيقاف وقت الأذان يبقى فوري،
 * ٤) أول صوت يجي أسرع (الخدمة بتحل تحويل اللينك قبل ما تسلّمه للمشغّل).
 *
 * الحالة بتتظبط هنا فورًا عند الطلب، والخدمة بتأكّدها بعد كده (PLAYING/ERROR)،
 * فالشاشة بتستجيب للضغطة من غير ما تستنى الشبكة.
 */
public class Radio {

    public static final int IDLE = 0, LOADING = 1, PLAYING = 2, ERROR = 3;

    private static final String SP = "radio";
    private static final String K_STREAMS = "radio_streams";

    private static int state = IDLE;
    private static Runnable onChange;
    /** الراديو كان شغال لحظة التنبيه → يرجع بعد ما التنبيه يخلص. */
    private static boolean resumePending;
    /** سياق التطبيق: الإيقاف وقت التنبيه بييجي من غير Context، والخدمة محتاجة واحد. */
    private static Context appCtx;
    private static final Handler H = new Handler(Looper.getMainLooper());

    /** للرِندر بس: -1 = الحالة الحقيقية. */
    static int demoState = -1;

    public static int state() { return demoState >= 0 ? demoState : state; }
    static void setDemo(int s) { demoState = s; }
    static void setListener(Runnable r) { onChange = r; }

    static void setState(int s) {
        state = s;
        if (onChange != null) H.post(onChange);
    }

    /**
     * اللينك الافتراضي المبني في التطبيق. الشريط بيشتغل من أول تثبيت،
     * ولو version.json فيه radio.streams هو اللي يغلب ويستبدله.
     */
    static final String DEFAULT_STREAM = "https://stream.radiojar.com/8s5u5tpdtwzuv";

    /** اللينكات الاحتياطية بالترتيب: اللي في ملف التحديث، وإلا الافتراضي المبني. */
    static java.util.List<String> streams(Context c) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        try {
            String raw = c.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(K_STREAMS, "");
            if (raw != null && !raw.isEmpty()) {
                org.json.JSONArray a = new org.json.JSONArray(raw);
                for (int i = 0; i < a.length(); i++) {
                    String u = a.optString(i, "");
                    if (u != null && !u.trim().isEmpty()) out.add(u.trim());
                }
            }
        } catch (Throwable ignored) {
        }
        if (out.isEmpty()) out.add(DEFAULT_STREAM);   // مفيش مفتاح؟ الافتراضي يشتغل
        return out;
    }

    /** بيتنادى وقت قراءة version.json: {"radio":{"streams":["...","..."]}}. */
    static void absorb(org.json.JSONObject o, Context c) {
        if (c != null) appCtx = c.getApplicationContext();
        try {
            org.json.JSONObject r = o == null ? null : o.optJSONObject("radio");
            if (r == null) return;
            org.json.JSONArray a = r.optJSONArray("streams");
            if (a == null || a.length() == 0) return;
            c.getSharedPreferences(SP, Context.MODE_PRIVATE).edit()
                    .putString(K_STREAMS, a.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    static void toggle(Context c) {
        if (state == PLAYING || state == LOADING) stop(c);
        else start(c);
    }

    static void start(Context c) {
        if (c == null) return;
        appCtx = c.getApplicationContext();
        if (streams(c).isEmpty()) { setState(ERROR); return; }
        setState(LOADING);
        send(c, RadioService.ACTION_START);
    }

    /**
     * تجهيز مسبق: بيتنادى لما شريط الراديو يترسم — بنفتح الاتصال ونحضّر المشغّل،
     * فلما المستخدم يدوس الصوت يبدأ في أقل من ثانية (مفيش اتصال جديد ولا انتظار buffer).
     */
    static void prewarm(Context c) {
        if (c == null) return;
        appCtx = c.getApplicationContext();
        if (state == PLAYING || state == LOADING) return;
        send(c, RadioService.ACTION_PREPARE);
    }

    /** إيقاف: الحالة تتظبط فورًا (الشاشة ما تستناش الخدمة)، والخدمة تقفل نفسها. */
    static void stop(Context c) {
        resumePending = false;
        setState(IDLE);
        send(c, RadioService.ACTION_STOP);
    }

    /** نسخة من غير Context: الإيقاف جاي من مسار التنبيه. */
    static void stop() {
        stop(appCtx);
    }

    private static void send(Context c, String action) {
        Context ctx = c == null ? appCtx : c;
        if (ctx == null) return;
        Intent i = new Intent(ctx, RadioService.class).setAction(action);
        try {
            if (RadioService.ACTION_START.equals(action) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(i);
            } else {
                ctx.startService(i);
            }
        } catch (Throwable t) {
            // التطبيق في الخلفية والنظام رافض يشغّل خدمة؟ بنقفلها مباشرة.
            try {
                ctx.stopService(new Intent(ctx, RadioService.class));
            } catch (Throwable ignored) {
            }
            if (RadioService.ACTION_START.equals(action)) setState(ERROR);
        }
    }

    /**
     * الأذان والإقامة: الراديو يقف فورًا، ومش بيرجع لوحده أثناء التنبيه.
     * لو كان شغال لحظة التنبيه، بنفتكر إنه لازم يرجع بعد ما التنبيه يخلص.
     */
    static void stopForAlert() {
        boolean wasPlaying = (state == PLAYING || state == LOADING);
        setState(IDLE);
        send(null, RadioService.ACTION_STOP);
        resumePending = wasPlaying;
    }

    /**
     * التنبيه خلص (انتهى / اتلغى / المستخدم وقفه / فشل يشتغل):
     * الراديو يرجع بس لو كان شغال قبل التنبيه. البث مباشر، فالرجوع = اتصال جديد،
     * مفيش استكمال من مكان التوقف.
     */
    static void resumeAfterAlert(Context c) {
        if (!resumePending) return;
        resumePending = false;
        if (state == IDLE && c != null) start(c);
    }

    /** هل في رجوع مستني بعد التنبيه؟ (للتست والرِندرات) */
    static boolean resumePending() { return resumePending; }
}
