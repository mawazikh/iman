package com.store.iman;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * إذاعة القرآن: التشغيل نفسه بقى في خدمة أمامية.
 *
 * قبل كده كان مشغّل ساكن جوه العملية بتاعة الشاشة، وكان فيه تلات مشاكل حقيقية:
 * ١) أول صوت كان بيتأخر: لينك الراديو بيرد ٣٠٢ على سيرفر تاني بتوكن ٥ ثواني،
 *    والـMediaPlayer كان بيعمل الرحلة دي بنفسه (اتصال + هيدرز + اتصال تاني) قبل
 *    ما يبدأ. هنا بنحل التحويل بنفسنا على خيط لوحده ونسلّم المشغّل اللينك النهائي.
 * ٢) الصوت كان بيتهزّ لما الشاشة تقفل: مفيش wake lock، والمعالج بينام.
 * ٣) كان بيقف لما يخرج من التطبيق: مفيش خدمة أمامية، فالنظام كان بيقتل العملية.
 *
 * كل ده في خدمة واحدة، والحالة لسه بتتقرأ من {@link Radio} عشان الشاشات ما تتغيرش.
 */
public class RadioService extends Service {

    static final String ACTION_START = "com.store.iman.RADIO_START";
    static final String ACTION_STOP = "com.store.iman.RADIO_STOP";
    /** تجهيز مسبق: نفتح الاتصال ونحضّر المشغّل قبل ما المستخدم يدوس، عشان أول صوت يبقى فوري. */
    static final String ACTION_PREPARE = "com.store.iman.RADIO_PREPARE";

    private static final int NOTIF_ID = 2211;   // كان 2201 = نفس رقم تنزيل الأذان
    private static final String CHANNEL = "radio_live";
    /** مهلة حل التحويل: لو السيرفر اتأخر نسلّم المشغّل اللينك الأصلي زي الأول. */
    private static final int RESOLVE_TIMEOUT_MS = 1500;
    /** إعادة اتصال بنفس اللينك قبل ما نعدّي للاحتياطي. */
    private static final int RETRY_DELAY_MS = 200;
    /**
     * فاصل «مفيش صوت بيتقدم» قبل ما نعتبر الاتصال ميت.
     * كان ٢ ثانية: أي تهزيء قصير على شبكة موبايل كان بيتعامل كقطع ويعيد الاتصال كامل —
     * وده كان بيخلي الصوت يقطع أكتر ما كان بيستنى. ٨ ثواني: التهزيء القصير بيتعالج
     * كتحميل، والاتصال يتعيد بس لو الصوت وقف فعلًا.
     */
    private static final int STALL_MS = 8000;
    /** كل قد إيه بنبص «الصوت بيتقدم ولا واقف». */
    private static final int PROGRESS_CHECK_MS = 2000;
    /** فترات إعادة المحاولة التدريجية: ١ث · ٢ث · ٤ث · ٨ث — وبعدها نعدّي للّينك اللي بعده. */
    private static final int[] BACKOFF_MS = {1000, 2000, 4000, 8000};
    /**
     * صلاحية اللينك المحلول. كان ٤ ثواني (افتراض إن توكن radiojar ٥ ثواني)،
     * فالضغطة كانت بتحل التحويل (٣٠٢) من أول وجديد كل مرة — وده اللي كان بيأخر
     * أول صوت. القياس على السيرفر: اللينك النهائي بيرجّع 200 بعد ٦٠ ثانية من
     * التحويل، فدقيقتين صلاحية آمنة؛ وأي فشل تشغيل بيلغي الكاش ويحل من جديد.
     */
    private static final long RESOLVED_TTL_MS = 120_000L;

    private MediaPlayer mp;
    private java.util.List<String> queue;
    private int idx;
    /** محاولات إعادة الاتصال بنفس اللينك (بث مباشر بيقطع لحظة، مش لازم يعدّي للاحتياطي فورًا). */
    private int retries;
    private boolean pausedByFocus;
    private long startedAt;
    /** مشغّل متحضّر ومستني ضغطة المستخدم. */
    private boolean prepared;
    /** تجهيز مسبق شغال دلوقتي (حل تحويل + prepareAsync) — الضغطة تستناه مش تكرره. */
    private boolean preparing;
    private String resolvedUrl;
    private int resolvedIdx = -1;
    private long resolvedAt;
    private boolean autoStart = true;
    /** اتسمع صوت فعلًا في اللينك الحالي؟ (لو لأ، الفشل = اللينك مش الشبكة) */
    private boolean playedOnce;
    /** آخر موضع صوت اتقدم، وامتى — بيفرّق «بيحمّل شوية» من «الاتصال مات». */
    private long lastPos = -1L;
    private long lastPosAt;

    /**
     * حارس التقدّم: بيبص كل ثانيتين إن موضع الصوت بيتحرك. الصوت اللي واقف ٨ ثواني
     * = الاتصال ميت ونعيده؛ اللي بيتقدم (أو البيانات بتوصل) = بنستنى ومبنلمسش حاجة.
     */
    private final Runnable progressCheck = new Runnable() {
        @Override public void run() {
            if (mp == null) return;
            if (Radio.state() != Radio.PLAYING && Radio.state() != Radio.LOADING) return;
            long now = android.os.SystemClock.elapsedRealtime();
            int pos = -1;
            try {
                pos = mp.getCurrentPosition();
            } catch (Throwable ignored) {
            }
            if (pos > lastPos) {
                lastPos = pos;
                lastPosAt = now;
            } else if (lastPosAt > 0L && now - lastPosAt >= STALL_MS) {
                note("الراديو: الصوت واقف من " + (now - lastPosAt) + "ms — بنعيد الاتصال");
                reconnect();
                return;
            }
            main.postDelayed(this, PROGRESS_CHECK_MS);
        }
    };

    private PowerManager.WakeLock wake;
    /** قفل الواي فاي: بيمنع الراديو يقطع لما الشاشة تقفل على شبكة البيت. */
    private android.net.wifi.WifiManager.WifiLock wifiLock;
    /** مراقب الشبكة: لما الاتصال يرجع بنعيد المحاولة لوحدنا. */
    private android.net.ConnectivityManager.NetworkCallback netCallback;
    private android.media.AudioFocusRequest focusRequest;
    private boolean focusHeld;

    private final Handler main = new Handler(Looper.getMainLooper());
    /** رقم الجلسة: أي رد متأخر من خيط حل التحويل بيتشال لو الجلسة اتغيرت. */
    private int gen;

    /** حل تحويل اللينك — مفصولة عشان التست يقدر يستبدلها. */
    interface Resolver {
        String resolve(String url);
    }

    /** التنفيذ الحقيقي: اتصال واحد بيتبع التحويل ويرجّع اللينك النهائي. */
    static Resolver resolver = new Resolver() {
        @Override
        public String resolve(String raw) {
            try {
                java.net.HttpURLConnection c =
                        (java.net.HttpURLConnection) new java.net.URL(raw).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(RESOLVE_TIMEOUT_MS);
                c.setReadTimeout(RESOLVE_TIMEOUT_MS);
                c.setRequestProperty("Icy-MetaData", "0");
                c.connect();
                String out = c.getURL() == null ? raw : c.getURL().toString();
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
                return out;
            } catch (Throwable t) {
                return raw;
            }
        }
    };

    // ===== دورة الحياة =====

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        // من أندرويد ٨: startForegroundService لازم يتبعه startForeground خلال ٥ ثواني.
        // بنرفع الإشعار قبل أي حاجة، حتى لو الأمر «إيقاف».
        foreground();
        if (ACTION_STOP.equals(action)) {
            stopAll();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_PREPARE.equals(action)) {
            prepareAhead();
            return START_NOT_STICKY;
        }
        // فيه مشغّل متحضّر؟ التشغيل فوري من غير أي اتصال جديد.
        if (prepared && mp != null) {
            try {
                startedAt = android.os.SystemClock.elapsedRealtime();
                acquireWake();
                mp.start();
                requestFocus();
                prepared = false;
                Radio.setState(Radio.PLAYING);
                note("الراديو: أول صوت بعد " + (android.os.SystemClock.elapsedRealtime() - startedAt) + "ms (متحضّر)");
                return START_NOT_STICKY;
            } catch (Throwable ignored) {
                prepared = false;
            }
        }
        if (Radio.state() == Radio.PLAYING && mp != null) return START_NOT_STICKY;
        // تجهيز مسبق شغال؟ منبدأش رحلة ٣٠٢ تانية: بنعلّم إننا عايزين صوت أول ما
        // يجهز (onPrepared بيقرا autoStart)، فالضغطة بتركب على نفس الاتصال.
        if (preparing) {
            autoStart = true;
            Radio.setState(Radio.LOADING);
            note("الراديو: الضغطة جت والتجهيز المسبق شغال — بنستنى نفس الاتصال");
            return START_NOT_STICKY;
        }
        startRadio();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        stopAll();
        super.onDestroy();
    }

    /** المستخدم شال التطبيق من الحديثة: الإذاعة بتكمّل (هو طلب كده صريح). */
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (mp != null || Radio.state() == Radio.PLAYING) return;
        stopAll();
        stopSelf();
    }

    // ===== التشغيل =====

    /** تجهيز مسبق: نحل التحويل ونحضّر المشغّل من غير ما نبدأ صوت. */
    private void prepareAhead() {
        if (prepared && mp != null) return;
        if (Radio.state() == Radio.PLAYING || Radio.state() == Radio.LOADING) return;
        if (queue == null || queue.isEmpty()) queue = Radio.streams(this);
        if (queue == null || queue.isEmpty()) return;
        idx = 0;
        autoStart = false;
        openCurrent();
    }

    private void startRadio() {
        queue = Radio.streams(this);
        idx = 0;
        retries = 0;
        playedOnce = false;
        pausedByFocus = false;
        autoStart = true;
        if (queue == null || queue.isEmpty()) {
            Radio.setState(Radio.ERROR);
            stopAll();
            stopSelf();
            return;
        }
        startedAt = android.os.SystemClock.elapsedRealtime();
        acquireWake();
        // تسجيل مراقب الشبكة بياخد وقت على الجهاز، فبيتعمل بعد ما الصوت يبدأ
        // مساره — الضغطة نفسها لازم تفضل فورية.
        main.post(new Runnable() {
            @Override public void run() { startNetworkWatch(); }
        });
        openCurrent();
    }

    /**
     * بيفتح اللينك الحالي: الأول بيحل التحويل (٣٠٢) على خيط لوحده، وبعدين بيسلّم
     * الـMediaPlayer اللينك النهائي. لو الحل فشل أو اتأخر، بنكمّل باللينك الأصلي.
     */
    private void openCurrent() {
        if (queue == null || idx >= queue.size()) {
            Radio.setState(Radio.ERROR);
            stopAll();
            stopSelf();
            return;
        }
        final String raw = queue.get(idx);
        final int g = ++gen;
        // لينك اتحل من أقل من ٤ ثواني (نفس المصدر)؟ بنستخدمه على طول بدل رحلة ٣٠٢ تانية.
        if (resolvedIdx == idx && resolvedUrl != null
                && android.os.SystemClock.elapsedRealtime() - resolvedAt < RESOLVED_TTL_MS) {
            note("الراديو: لينك محلول جاهز — مفيش رحلة ٣٠٢ (عمره "
                    + (android.os.SystemClock.elapsedRealtime() - resolvedAt) + "ms)");
            play(resolvedUrl);
            return;
        }
        Radio.setState(Radio.LOADING);
        preparing = true;
        final long resolveStart = android.os.SystemClock.elapsedRealtime();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                final String u = resolver.resolve(raw);
                resolvedUrl = u;
                resolvedIdx = idx;
                resolvedAt = android.os.SystemClock.elapsedRealtime();
                note("الراديو: التحويل اتحل في "
                        + (resolvedAt - resolveStart) + "ms" + (autoStart ? "" : " (تجهيز مسبق)"));
                preparing = false;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g != gen) return;
                        play(u);
                    }
                });
            }
        }, "radio-resolve");
        t.setDaemon(true);
        t.start();
    }

    private void play(String url) {
        main.removeCallbacks(progressCheck);
        releasePlayer();
        try {
            MediaPlayer p = new MediaPlayer();
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            // المعالج يفضل صاحي طول ما البث شغال — ده اللي بيمنع التهزيء لما الشاشة تقفل.
            try {
                p.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            } catch (Throwable ignored) {
            }
            p.setDataSource(url);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer player) {
                    main.removeCallbacks(progressCheck);
                    if (!autoStart) {
                        // متحضّر ومستني الضغطة: مفيش صوت، والاتصال مفتوح والـbuffer جاهز.
                        prepared = true;
                        Radio.setState(Radio.IDLE);
                        note("الراديو: المشغّل اتجهّز مسبقًا");
                        return;
                    }
                    try {
                        player.start();
                    } catch (Throwable t) {
                        reconnect();
                        return;
                    }
                    retries = 0;
                    prepared = false;
                    playedOnce = true;
                    lastPos = -1L;
                    lastPosAt = android.os.SystemClock.elapsedRealtime();
                    main.removeCallbacks(progressCheck);
                    main.postDelayed(progressCheck, PROGRESS_CHECK_MS);
                    Radio.setState(Radio.PLAYING);
                    requestFocus();
                    long ms = android.os.SystemClock.elapsedRealtime() - startedAt;
                    note("الراديو: أول صوت بعد " + ms + "ms");
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer player, int what, int extra) {
                    note("الراديو: خطأ " + what + "/" + extra + " — بنحل اللينك من جديد");
                    resolvedAt = 0L;   // الكاش ممكن يكون توكنه انتهى
                    reconnect();
                    return true;
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer player) {
                    // بث مباشر خلص = الاتصال اتقطع. بنوصل تاني بدل ما نقف.
                    note("الراديو: البث قفل — بنعيد الاتصال");
                    reconnect();
                }
            });
            p.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override
                public boolean onInfo(MediaPlayer player, int what, int extra) {
                    // التهزيء بيبان هنا؛ بنسجّله عشان يبقى في دليل في سجل التطبيق.
                    // مفيش قطع هنا: حارس التقدّم هو اللي بيقرر بعد STALL_MS.
                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                        note("الراديو: بيحمّل (تهزيء) — بنستنى " + (STALL_MS / 1000) + "ث قبل أي إعادة اتصال");
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                        note("الراديو: رجع يشتغل");
                    }
                    return false;
                }
            });
            // بيانات بتوصل = مش قطع، حتى لو الصوت لسه متأخر شوية.
            p.setOnBufferingUpdateListener(new MediaPlayer.OnBufferingUpdateListener() {
                @Override
                public void onBufferingUpdate(MediaPlayer player, int percent) {
                    if (percent >= 0) lastPosAt = android.os.SystemClock.elapsedRealtime();
                }
            });
            mp = p;
            p.prepareAsync();
        } catch (Throwable t) {
            reconnect();
        }
    }

    /**
     * إعادة اتصال بقواعد متفرّقة حسب السبب:
     * - مفيش شبكة = backoff تدريجي (١/٢/٤/٨ث) على نفس اللينك، ومفيش تبديل للبديل.
     * - فيه شبكة واللينك ما نطقش أبدًا = اللينك ساقط → تبديل فوري لللي بعده.
     * - كان شغال وبعدين قطع = backoff على نفس اللينك، وبعد ما المحاولات تخلص نبدّل.
     */
    private void reconnect() {
        main.removeCallbacks(progressCheck);
        releasePlayer();
        prepared = false;
        autoStart = true;
        Radio.setState(Radio.LOADING);

        boolean linkDead = !playedOnce && hasNetwork();
        if (linkDead) {
            note("الراديو: اللينك ما اشتغلش من أول مرة وفيه شبكة — بنعدّي للّينك اللي بعده");
            nextStream();
            return;
        }
        if (retries >= BACKOFF_MS.length) {
            retries = 0;
            note("الراديو: " + BACKOFF_MS.length + " محاولات فشلت — بنعدّي للّينك اللي بعده");
            nextStream();
            return;
        }
        int delay = BACKOFF_MS[retries];
        retries++;
        note("الراديو: إعادة محاولة " + retries + "/" + BACKOFF_MS.length + " بعد " + delay + "ms"
                + (hasNetwork() ? "" : " (مفيش شبكة — بنستنى)"));
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                openCurrent();
            }
        }, delay);
    }

    /** اللينك اللي بعده في القايمة، أو فشل واضح لو مفيش بديل. */
    private void nextStream() {
        retries = 0;
        playedOnce = false;
        idx++;
        if (queue == null || idx >= queue.size()) {
            Radio.setState(Radio.ERROR);
            stopAll();
            stopSelf();
            return;
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                openCurrent();
            }
        }, RETRY_DELAY_MS);
    }

    /**
     * لما الشبكة ترجع: بنعيد طلب تركيز الصوت (مكالمة أو أذان كانوا واخدينه) وبنعيد
     * فتح اللينك لوحدنا — من غير ما المستخدم يدوس أي حاجة.
     */
    private void startNetworkWatch() {
        if (netCallback != null) return;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            netCallback = new android.net.ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(android.net.Network network) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            int st = Radio.state();
                            if (st == Radio.PLAYING || prepared) {
                                if (!focusHeld) requestFocus();
                                return;
                            }
                            if (st != Radio.LOADING) return;
                            note("الراديو: الشبكة رجعت — بنعيد الفتح لوحدنا");
                            requestFocus();
                            openCurrent();
                        }
                    });
                }
            };
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(netCallback);
            } else {
                cm.registerNetworkCallback(new android.net.NetworkRequest.Builder()
                        .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build(), netCallback);
            }
        } catch (Throwable ignored) {
            netCallback = null;
        }
    }

    private void stopNetworkWatch() {
        if (netCallback == null) return;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) cm.unregisterNetworkCallback(netCallback);
        } catch (Throwable ignored) {
        }
        netCallback = null;
    }

    /** فيه شبكة متصلة دلوقتي؟ (الفشل هنا مايعتبرش «مفيش شبكة») */
    private boolean hasNetwork() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            android.net.Network n = cm.getActiveNetwork();
            return n != null;
        } catch (Throwable t) {
            return true;
        }
    }

    private void releasePlayer() {
        final MediaPlayer p = mp;
        mp = null;
        if (p == null) return;
        try {
            if (p.isPlaying()) p.stop();
        } catch (Throwable ignored) {
        }
        try {
            p.release();
        } catch (Throwable ignored) {
        }
    }

    /** وقف نهائي: المشغّل والـwake lock والتركيز والإشعار. */
    private void stopAll() {
        gen++;
        main.removeCallbacks(progressCheck);
        playedOnce = false;
        retries = 0;
        prepared = false;
        releasePlayer();
        stopNetworkWatch();
        abandonFocus();
        releaseWake();
        Radio.setState(Radio.IDLE);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE);
            else stopForeground(true);
        } catch (Throwable ignored) {
        }
    }

    // ===== الإشعار (الخدمة الأمامية) =====

    private void foreground() {
        try {
            createChannel();
            startForeground(NOTIF_ID, buildNotification());
        } catch (Throwable ignored) {
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL) != null) return;
        // أهمية منخفضة: إشعار تشغيل دايم، مش تنبيه. من غير صوت ولا اهتزاز.
        NotificationChannel ch = new NotificationChannel(CHANNEL, "إذاعة القرآن",
                NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("شريط تشغيل إذاعة القرآن الكريم");
        ch.setSound(null, null);
        ch.enableVibration(false);
        nm.createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, RadioService.class).setAction(ACTION_STOP), flags);
        PendingIntent open = PendingIntent.getActivity(this, 2,
                new Intent(this, MainActivity.class), flags);
        int st = Radio.state();
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("إذاعة القرآن الكريم")
                .setContentText(st == Radio.LOADING ? "بيحمّل…" : "مباشر")
                .setContentIntent(open)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_delete, "إيقاف", stop).build())
                .build();
    }

    // ===== wake lock وتركيز الصوت =====

    private void acquireWake() {
        if (wake != null) return;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "iman:radio");
            wake.setReferenceCounted(false);
            wake.acquire(4 * 60 * 60 * 1000L);   // سقف أمان ٤ ساعات، البث بيفتح ويقفل
        } catch (Throwable ignored) {
        }
        try {
            android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
                    getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                wifiLock = wm.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                        "iman:radio-wifi");
                wifiLock.setReferenceCounted(false);
                wifiLock.acquire();
            }
        } catch (Throwable ignored) {
        }
    }

    private void releaseWake() {
        try {
            if (wake != null && wake.isHeld()) wake.release();
        } catch (Throwable ignored) {
        }
        wake = null;
        try {
            if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        } catch (Throwable ignored) {
        }
        wifiLock = null;
    }

    private final android.media.AudioManager.OnAudioFocusChangeListener focusListener =
            new android.media.AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int change) {
                    if (change == android.media.AudioManager.AUDIOFOCUS_LOSS) {
                        // حد تاني خد الصوت (مكالمة/مشغل): الإذاعة تقف.
                        pausedByFocus = false;
                        stopAll();
                        stopSelf();
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        if (Radio.state() == Radio.PLAYING || Radio.state() == Radio.LOADING) {
                            pausedByFocus = true;
                            releasePlayer();
                            Radio.setState(Radio.IDLE);
                        }
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                        setVolume(0.2f);
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_GAIN) {
                        setVolume(1f);
                        if (pausedByFocus) {
                            pausedByFocus = false;
                            openCurrent();
                        }
                    }
                }
            };

    private void setVolume(float v) {
        if (mp == null) return;
        try {
            mp.setVolume(v, v);
        } catch (Throwable ignored) {
        }
    }

    private void requestFocus() {
        if (focusHeld) return;
        try {
            android.media.AudioManager am =
                    (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest = new android.media.AudioFocusRequest.Builder(
                        android.media.AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build())
                        .setOnAudioFocusChangeListener(focusListener)
                        .build();
                am.requestAudioFocus(focusRequest);
            } else {
                am.requestAudioFocus(focusListener, android.media.AudioManager.STREAM_MUSIC,
                        android.media.AudioManager.AUDIOFOCUS_GAIN);
            }
            focusHeld = true;
        } catch (Throwable ignored) {
        }
    }

    private void abandonFocus() {
        if (!focusHeld) return;
        try {
            android.media.AudioManager am =
                    (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                    am.abandonAudioFocusRequest(focusRequest);
                } else {
                    am.abandonAudioFocus(focusListener);
                }
            }
        } catch (Throwable ignored) {
        }
        focusHeld = false;
    }

    private void note(String s) {
        try {
            AlarmLog.note(this, s);
        } catch (Throwable ignored) {
        }
    }
}
