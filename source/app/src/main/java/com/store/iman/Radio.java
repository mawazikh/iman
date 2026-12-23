package com.store.iman;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

/**
 * إذاعة القرآن: مشغل بسيط على ستريم الميديا (مش Alarm).
 * بيتوقف أول ما أذان أو إقامة يشتغل، وميرجعش لوحده بعدها.
 * اللينكات بتيجي من ملف التحديث ({"radio":{"streams":[...]}}) — مش هاردكود.
 */
public class Radio {

    public static final int IDLE = 0, LOADING = 1, PLAYING = 2, ERROR = 3;

    private static final String SP = "radio";
    private static final String K_STREAMS = "radio_streams";

    private static MediaPlayer mp;
    private static int state = IDLE;
    private static java.util.List<String> queue = new java.util.ArrayList<String>();
    private static int idx = 0;
    private static Runnable onChange;
    /** الراديو كان شغال لحظة التنبيه → يرجع بعد ما التنبيه يخلص. */
    private static boolean resumePending;
    private static final Handler H = new Handler(Looper.getMainLooper());

    /** للرِندر بس: -1 = الحالة الحقيقية. */
    static int demoState = -1;

    public static int state() { return demoState >= 0 ? demoState : state; }
    static void setDemo(int s) { demoState = s; }
    static void setListener(Runnable r) { onChange = r; }

    private static void setState(int s) {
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
        if (state == PLAYING || state == LOADING) stop();
        else start(c);
    }

    static void start(Context c) {
        stopPlayer();
        queue = streams(c);
        idx = 0;
        if (queue.isEmpty()) { setState(ERROR); return; }
        open(c);
    }

    static void stop() {
        resumePending = false;
        stopPlayer();
        setState(IDLE);
    }

    /**
     * الأذان والإقامة: الراديو يقف فورًا، ومش بيرجع لوحده أثناء التنبيه.
     * لو كان شغال لحظة التنبيه، بنفتكر إنه لازم يرجع بعد ما التنبيه يخلص.
     */
    static void stopForAlert() {
        boolean wasPlaying = (state == PLAYING || state == LOADING);
        stopPlayer();
        setState(IDLE);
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

    /** طابع الوقت: من أول طلب تشغيل لحد أول صوت فعلي — قياس بس، من غير أي تغيير في السلوك. */
    private static long timingT0 = 0;

    private static void open(final Context c) {
        if (idx >= queue.size()) { setState(ERROR); return; }
        setState(LOADING);
        try {
            if (timingT0 == 0) timingT0 = android.os.SystemClock.elapsedRealtime();
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            p.setDataSource(queue.get(idx));
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer player) {
                    try {
                        player.start();
                        setState(PLAYING);
                        if (timingT0 != 0) {
                            AlarmLog.note(c, "الراديو: أول صوت بعد "
                                    + (android.os.SystemClock.elapsedRealtime() - timingT0) + "ms");
                            timingT0 = 0;
                        }
                    } catch (Throwable t) {
                        idx++;
                        open(c);
                    }
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer player, int what, int extra) {
                    stopPlayer();
                    idx++;
                    open(c);
                    return true;
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer player) { stop(); }
            });
            mp = p;
            p.prepareAsync();
        } catch (Throwable t) {
            stopPlayer();
            idx++;
            open(c);
        }
    }

    private static void stopPlayer() {
        try {
            if (mp != null) {
                if (mp.isPlaying()) mp.stop();
                mp.release();
            }
        } catch (Throwable ignored) {
        }
        mp = null;
    }
}
