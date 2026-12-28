package com.store.iman;

import com.store.iman.sched.AlarmSync;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * مشغّل الصوت الوحيد للتطبيق: الأذان والإقامة وتلاوة الشروق.
 * خدمة أمامية بـMediaPlayer على مسار صوت المنبه، وبترجع لصوت قناة الإشعار لو فشلت.
 */
/**
 * الخدمة الوحيدة لمنبهات الصوت (أذان/إقامة/شروق/سحور) — على نمط Fossify Clock:
 * startForeground أول حاجة، قناة ساكتة عالية الأهمية (alert_v6)، والصوت من MediaPlayer
 * بـsetDataSource(context, uri). الخدمة القديمة (MediaPlaybackService) اتشالت خلاص.
 */
public class AlertService extends Service {

    public static final String ACTION_PLAY = "com.store.iman.PLAY_AUDIO";
    public static final String ACTION_STOP = "com.store.iman.STOP_AUDIO";
    /** بيتبعت لما الصوت يخلص لوحده، عشان شاشة الأذان تتقفل. */
    public static final String ACTION_FINISHED = "com.store.iman.PLAYBACK_FINISHED";

    private static final String EXTRA_KIND = "kind";
    private static final String EXTRA_PRAYER = "prayer";
    private static final String EXTRA_TIME = "time";
    private static final String EXTRA_ADHAN_ID = "adhan_id";
    private static final String EXTRA_FULLSCREEN = "fullscreen";
    /** رقم التشغيل — بيربط watchStart بالتشغيل اللي هو مستنيه بالظبط. */
    private static final String EXTRA_TOKEN = "start_token";
    /** مدة منع تشغيل المشغل بعد ما الاحتياطي المسموع يشتغل (صوتين مع بعض). */
    private static final long FALLBACK_GUARD_MS = 10L * 60L * 1000L;
    /** آخر مرة وصلنا فيها SCREEN_ON أثناء عمر الخدمة (٠ = ما وصلش). */
    private volatile long screenOnAt = 0L;
    /** أقصى انتظار لاستعداد المصدر قبل ما نفكّ للاحتياطي. */
    /** مفاتيح الأحداث اللي المشغّل شغّال عليها دلوقتي (ذاكرة بس). */
    private static final java.util.Set<String> PLAYING_KEYS =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    /** فيه صوت شغّال فعلًا لنفس الحدث دلوقتي؟ (الفحص بيسأل السؤال ده قبل أي إشعار فوات) */
    public static boolean isPlayingNow(String keyId) {
        return keyId != null && PLAYING_KEYS.contains(keyId);
    }

    /** مفتاح الحدث بنفس صيغة الليدجر (AlarmKey.id) من الحقول اللي الخدمة شايلاها. */
    String keyId() {
        try {
            return com.store.iman.sched.AlarmKey
                    .of(kindEnum(kind), prayer,
                            com.store.iman.sched.AlarmKey.dayOf(time, java.util.TimeZone.getDefault()))
                    .id();
        } catch (Throwable t) {
            return null;
        }
    }

    private static com.store.iman.sched.AlarmKind kindEnum(String k) {
        if (Notifications.KIND_IQAMA.equals(k)) return com.store.iman.sched.AlarmKind.IQAMA;
        if (Notifications.KIND_SUNRISE.equals(k)) return com.store.iman.sched.AlarmKind.SUNRISE;
        if (Notifications.KIND_SUHOOR.equals(k)) return com.store.iman.sched.AlarmKind.SUHOOR;
        return com.store.iman.sched.AlarmKind.ADHAN;
    }

    private final android.os.Handler renewer =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable renewTask = new Runnable() {
        @Override
        public void run() {
            if (finished || player == null) return;
            try {
                AlarmSync.renewAttempt(keyId());
            } catch (Throwable ignored) {
            }
            renewer.postDelayed(this, AlarmSync.RENEW_MS);
        }
    };

    private void startRenewal() {
        renewer.removeCallbacks(renewTask);
        renewer.postDelayed(renewTask, AlarmSync.RENEW_MS);
    }

    private void stopRenewal() {
        try {
            renewer.removeCallbacks(renewTask);
        } catch (Throwable ignored) {
        }
    }

    private static final long PREPARE_TIMEOUT_MS = 20_000L;
    /** مهلة شبكة الأمان = مهلة التحضير + هامش، مش ٥ ثواني. */
    private static final long START_TIMEOUT_MS = PREPARE_TIMEOUT_MS + 8_000L;

    private MediaPlayer player;
    /**
     * جلسة وسائط محلية على مسار المنبه: بيها زراير الصوت الفيزيائية بتتحكم في الأذان
     * وهو شغال حتى لو شاشة الأذان مش مفتوحة (أندرويد ١٠+ بيمنع فتح الشاشة في الخلفية).
     */
    private android.media.session.MediaSession session;
    /** زرار الباور (قفل الشاشة) = إيقاف الصوت، لكل الأنواع، حتى لو الشاشة مش مفتوحة. */
    private android.content.BroadcastReceiver screenOffReceiver;
    private boolean screenOffRegistered;
    private AudioManager audioManager;
    private PowerManager.WakeLock wakeLock;
    private boolean focusGranted;
    private volatile boolean finished;

    /** وقت ما الخدمة بدأت فعلًا (٠ = لسه). play() بيستناه قبل ما يقول «تم». */
    public static volatile long startedAt = 0;
    /** رقم التشغيل اللي الخدمة قامت عشانه — عشان watchStart ما يخلطش بين تنبيهين. */
    static volatile int startedToken = 0;
    /** وقت ما الصوت بدأ فعلًا (٠ = لسه). ده اللي watchStart بيستناه، مش قيام الخدمة. */
    static volatile long playbackStartedAt = 0;
    /** آخر تشغيل نزل له احتياطي مسموع — عشان watchStart مايكررش نفس الإشعار. */
    static volatile int fallbackToken = -1;
    /** بدائل أذان حقيقية لسه ما اتجربتش (بالترتيب) — الأذان مايتحولش لنغمة إشعار. */
    private final java.util.List<android.net.Uri> srcBackups = new java.util.ArrayList<android.net.Uri>();
    /**
     * سجل استلام متزايد: أعلى رقم تشغيل الخدمة استلمته. الحارس الخارجي بيقارن بيه
     * عشان ما ينزلش احتياطي لتنبيه الخدمة مسؤولاه أصلاً.
     */
    private static final Object START_LOCK = new Object();
    private static int latestAcceptedToken = 0;
    private static final java.util.concurrent.atomic.AtomicInteger TOKENS =
            new java.util.concurrent.atomic.AtomicInteger();
    /** رقم التنبيه الحالي: أي ثريد قديم بيتأكد إنه لسه صاحب التنبيه قبل ما يتصرف. */
    private final java.util.concurrent.atomic.AtomicInteger sessionSeq =
            new java.util.concurrent.atomic.AtomicInteger();
    private int mySession;
    /** الصوت بدأ فعلاً (مش مجرد إن المشغل اتعمل). */
    private volatile boolean playbackStarted;
    /** لو رفعنا صوت المنبه عشان التنبيه يبان، بنسجّل إنه كان صفر ونرجّعه في الآخر. */
    private boolean raisedAlarmVolume;
    /** المستوى الأصلي لصوت المنبه قبل ما نرفعه — بنرجّعه هو، مش صفر. */
    private int originalAlarmVolume = -1;
    /** المستوى اللي إحنا رفعناه — لو المستخدم غيّره بعد كده، مانلمسش اختياره. */
    private int raisedToVolume = -1;

    private String kind = Notifications.KIND_ADHAN;
    private int prayer = PrayerTimes.FAJR;
    private long time;
    private String adhanId;
    private boolean fullScreen = true;

    private final AudioManager.OnAudioFocusChangeListener focusListener =
            new AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int change) {
                    // إعلان من تطبيق تاني أو مكالمة واردة بياخدوا التركيز — والأذان مايقفش
                    // بسببهم: التركيز مش إذن بالإسكات، وفقدانه (دائم أو مؤقت) مش قرار المستخدم.
                    // الإيقاف لسه بيد المستخدم (زرار «إيقاف»، زرار الصوت، زرار الباور)
                    // أو نهاية الملف الطبيعية أو خطأ المشغل. بنسجّل السبب وبنكمل.
                    if (change == AudioManager.AUDIOFOCUS_LOSS) {
                        AlarmLog.note(AlertService.this,
                                "الصوت: تطبيق تاني خد التركيز نهائي (code=" + change + ") — الأذان مكمل");
                    } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                        AlarmLog.note(AlertService.this,
                                "الصوت: فقدان تركيز مؤقت (code=" + change + ") — بنكمل");
                    }
                }
            };

    /** للاختبارات: المشغل اللي اتفتح فعلًا. */
    MediaPlayer playerForTest() {
        return player;
    }

    public static boolean play(Context context, String kind, int prayer, long time, String adhanId) {
        return play(context, kind, prayer, time, adhanId, true);
    }

    /** fullScreen=false للمعاينة («جرّب الأذان»): مفيش شاشة ملغ الشاشة. */
    public static boolean play(Context context, String kind, int prayer, long time, String adhanId,
                               boolean fullScreen) {
        Intent intent = new Intent(context, AlertService.class)
                .setAction(ACTION_PLAY)
                .putExtra(EXTRA_KIND, kind)
                .putExtra(EXTRA_PRAYER, prayer)
                .putExtra(EXTRA_TIME, time)
                .putExtra(EXTRA_ADHAN_ID, adhanId)
                .putExtra(EXTRA_FULLSCREEN, fullScreen);
        final int token = TOKENS.incrementAndGet();
        try {
            startedAt = 0;
            startedToken = 0;
            playbackStartedAt = 0;
            intent.putExtra(EXTRA_TOKEN, token);
            AlarmLog.event(context, AlarmLog.alertId(kind, prayer, time),
                    AlarmLog.ST_REQUEST_SERVICE, fullScreen ? "" : "معاينة");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            // التأكيد: الخدمة لازم تقول إنها بدأت. لو ما بدأتش (النظام رفض تشغيل خدمة
            // أمامية من الخلفية، أو الشركة قتلت العملية) بنفكّ الحجز ونطلع إشعار مسموع.
            // الفحص في ثريد منفصل: onStartCommand للخدمة بيشتغل على نفس الـmain thread،
            // فلو استنينا هنا هنقفل الطريق على الخدمة نفسها وما تبدأش أبدًا.
            if (fullScreen) watchStart(context.getApplicationContext(), kind, prayer, time, adhanId, token);
            return true;
        } catch (Throwable t) {
            // الخدمة مش اشتغلت: منسيبش الصوت يضيع — إشعار مسموع بصوت القناة.
            AlarmLog.note(context, "تشغيل " + kind + " فشل (" + t.getClass().getSimpleName()
                    + ") — بنطلع إشعار مسموع");
            Notifications.fallbackAudible(context, kind, prayer, time, adhanId);
            return false;
        }
    }

    /** يوقف الصوت ويمسح الإشعار: زرار «إيقاف» في الشاشة/الإشعار، أو زرار الباور، أو زرار الصوت. */
    public static void stop(Context context) {
        Intent intent = new Intent(context, AlertService.class).setAction(ACTION_STOP);
        try {
            context.startService(intent);
        } catch (Throwable t) {
            // startService من الخلفية ممكن يترفض على أندرويد ٨+؛ وقتها بنوقف الخدمة
            // نفسها (onDestroy بينضّف المشغل والجلسة وقفل الشاشة والصوت).
            AlarmLog.note(context, "إيقاف الصوت: startService اترفض ("
                    + t.getClass().getSimpleName() + ") — بنوقف الخدمة مباشرة");
            try {
                context.stopService(new Intent(context, AlertService.class));
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * شبكة أمان: لو الصوت ما بدأش خالص (الخدمة ما قامتش أو التحضير وقف)، بنفكّ الحجز
     * ونطلع إشعار مسموع. المهلة متسقة مع مهلة التحضير: ٥ ثواني كانت بتطلع إشعار
     * مسموع والخدمة لسه بتحضّر، فالصوتين يشتغلوا مع بعض والحجز يتفكّ من غير داعي.
     * (الخدمة نفسها على نفس الـmain thread، فالانتظار هنا لازم يكون في ثريد تاني.)
     */
    private static void watchStart(final Context context, final String kind, final int prayer,
                                   final long time, final String adhanId, final int token) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long deadline = android.os.SystemClock.uptimeMillis() + START_TIMEOUT_MS;
                while (android.os.SystemClock.uptimeMillis() < deadline) {
                    // لازم يكون نفس التشغيل اللي إحنا مستنيينه، مش تشغيل قديم أو جديد.
                    if (playbackStartedAt > 0 && startedToken == token) return;
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (playbackStartedAt > 0 && startedToken == token) return;
                // الخدمة استلمت تشغيل بنفس الرقم أو أحدث؟ يبقى هي المسؤولة عن سلسلة
                // المصدر الأساسي والبديل والاحتياطي، والحارس الخارجي مالوش دعوة —
                // وإلا كان بينزّل إشعار مسموع والبديل لسه بيحضّر = صوتين.
                // (fallbackToken فحص إضافي ضد تكرار احتياطي نفس التنبيه.)
                synchronized (START_LOCK) {
                    if (latestAcceptedToken >= token || fallbackToken == token) return;
                    try {
                        AlarmLog.note(context, "تشغيل " + kind
                                + " — الصوت ما بدأش في " + (START_TIMEOUT_MS / 1000)
                                + " ثانية، بنفكّ الحجز ونطلع إشعار مسموع");
                        String key = Alerts.claimKey(kind, prayer);
                        if (key != null) Alerts.unclaimAlert(context, key);
                        Notifications.fallbackAudible(context, kind, prayer, time, adhanId);
                    } catch (Throwable ignored) {
                    }
                }
                // التنبيه فشل يشتغل خالص → الراديو يرجع على طول.
                try {
                    Radio.resumeAfterAlert(context);
                } catch (Throwable ignored) {
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            String stopKind = intent.getStringExtra(EXTRA_KIND);
            if (stopKind != null) kind = stopKind;
            AlarmLog.note(this, "الصوت: وقف من زرار «إيقاف»");
            finishPlayback();
            Notifications.cancel(this, kind);
            return START_NOT_STICKY;
        }
        if (intent == null || !ACTION_PLAY.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        // بنسجّل إن الخدمة قامت في أول سطر: شبكة الأمان (watchStart) بتستنى العلامة دي،
        // ولو اتأخرت لحد ما بعد startForeground كانت هتفتكر الخدمة ما قامتش.
        startedAt = android.os.SystemClock.uptimeMillis();
        startedToken = intent.getIntExtra(EXTRA_TOKEN, 0);
        synchronized (START_LOCK) {
            latestAcceptedToken = Math.max(latestAcceptedToken, startedToken);
        }
        mySession = sessionSeq.incrementAndGet();
        kind = intent.getStringExtra(EXTRA_KIND);
        if (kind == null) kind = Notifications.KIND_ADHAN;
        prayer = intent.getIntExtra(EXTRA_PRAYER, PrayerTimes.FAJR);
        time = intent.getLongExtra(EXTRA_TIME, System.currentTimeMillis());
        adhanId = intent.getStringExtra(EXTRA_ADHAN_ID);
        fullScreen = intent.getBooleanExtra(EXTRA_FULLSCREEN, true);

        // الخدمة تبقى أمامية الأول (زي Fossify)، وبعدها أي شغل تاني.
        try {
            // النوع متصرّح صريح على أندرويد ١٠+ (ومطلوب على ١٤) بدل ما نعتمد على المانيفست بس.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(Notifications.idFor(kind),
                        Notifications.build(this, kind, prayer, time, adhanId, true, fullScreen),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(Notifications.idFor(kind),
                        Notifications.build(this, kind, prayer, time, adhanId, true, fullScreen));
            }
        } catch (Throwable t) {
            // موت صامت هنا معناه أذان مختفي: بنطلع إشعار مسموع بدل ونسجّل السبب.
            AlarmLog.note(this, "الصوت: startForeground فشل (" + t.getClass().getSimpleName()
                    + ") — بنطلع إشعار مسموع");
            Notifications.fallbackAudible(this, kind, prayer, time, adhanId);
            stopSelf();
            return START_NOT_STICKY;
        }

        // أي استثناء بعد startForeground كان بيوقع الخدمة: كراش وأذان ساكت.
        // الشغل كله بقى في دالة، وأي استثناء فيها بيفكّ لإشعار مسموع بدل ما يقع.
        try {
            startAlertBody();
        } catch (Throwable t) {
            AlarmLog.note(this, "الصوت: استثناء بعد startForeground ("
                    + t.getClass().getSimpleName() + ") — بنطلع إشعار مسموع");
            try {
                finished = false;              // عشان fallbackToChannelSound ما يرجعش بدري
                fallbackToChannelSound();
            } catch (Throwable t2) {
                try {
                    Notifications.fallbackAudible(this, kind, prayer, time, adhanId);
                } catch (Throwable ignored) {
                }
                stopSelf();
            }
        }
        return START_NOT_STICKY;
    }

    /** كل الشغل بعد ما الخدمة بقت أمامية. أي استثناء هنا بيتمسك في onStartCommand. */
    private void startAlertBody() {
        // الخدمة قامت فعلًا: بنسجلها محاولة حيّة (مش دليل إن الصوت بدأ).
        try {
            AlarmSync.markServiceAlive(keyId());
            startRenewal();
        } catch (Throwable ignored) {
        }
        // منع صوتين مع بعض: لو الاحتياطي المسموع (صوت قناة الإشعار) اشتغل قبل شوية،
        // المشغل مايشتغلش. الصوت يطلع مرة واحدة بس، والاحتياطي بس لما الأساسي يفشل.
        long fbAt = new Prefs(this).getFallbackAt(kind, prayer);
        if (fullScreen && fbAt > 0L && System.currentTimeMillis() - fbAt < FALLBACK_GUARD_MS) {
            // الحارس ده كان بيقفل الخدمة، فبعد ما الاحتياطي يتسجل (شبكة الأمان) الخدمة
            // كانت بتقفل نفسها قبل الصوت — يعني سكوت. السكوت أسوأ من صوتين، فبنكمّل
            // ونشغّل الأذان، ونسجّل إن الاتنين اشتغلوا.
            AlarmLog.note(this, "الصوت: الاحتياطي المسموع اتسجل قبل كده — هنشغّل الأذان برضه (السكوت أسوأ)");
        }

        try {
            AudioManager amv = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (amv != null) {
                Notifications.setVolumeSuffix(Notifications.volumeLine(
                        amv.getStreamVolume(AudioManager.STREAM_ALARM),
                        amv.getStreamMaxVolume(AudioManager.STREAM_ALARM)));
            }
        } catch (Throwable ignored) {
        }
        AlarmLog.event(this, AlarmLog.alertId(kind, prayer, time), AlarmLog.ST_SERVICE_STARTED,
                "الخدمة الأمامية شغالة");
        logDelivery();
        maybeLaunchAlertScreen();
        startSession();
        registerScreenOff();

        // تنبيه جديد والمشغل القديم لسه شغّال: نقفله الأول، عشان مايبقاش صوتين مع بعض
        // ولا يتسرب MediaPlayer وتركيز الصوت من تنبيه قديم.
        if (player != null) {
            AlarmLog.note(this, "الصوت: تنبيه جديد جه والمشغل القديم لسه شغال — بنقفله الأول");
            releasePlayer();
        }
        finished = false;
        playbackStarted = false;
        // القفل بعد تنظيف القديم مش قبله: releasePlayer() بتحرر قفل الاستيقاظ، فلو خدناه
        // قبل التنظيف كان بيتحرر على طول والتنبيه الجديد يشتغل من غيره.
        acquireWakeLock();

        // المصدر من AlertSource (نفس الحل اللي التيستات بتقيسه): أساسي + بديل مضمّن.
        AlertSource.Resolved src = AlertSource.resolve(this, kind, prayer, adhanId);
        if (Notifications.KIND_ADHAN.equals(kind)) {
            // السجل لازم يقول المؤذن المطلوب والمصدر اللي هيشتغل — عشان المالك
            // يقدر يشوف بعينه إن اللي أذّن هو اللي اختاره.
            AlarmLog.note(this, "الصوت: المطلوب = " + AdhanReadiness.label(this, adhanId)
                    + " — المصدر = " + src.label);
        }
        srcFallback = src.fallback;
        srcBackups.clear();
        if (src.backups != null) srcBackups.addAll(src.backups);
        triedBundledFallback = false;
        int rawId = rawIdOf(src.primary);
        String localPath = rawId == 0 ? pathOf(src.primary) : null;
        logChannel(kind, adhanId, rawId, localPath);
        boolean playerStarted = startPlayer(src.primary);
        if (!playerStarted) {
            AlarmLog.note(this, "الصوت: المصدر الأساسي فشل (" + src.label
                    + " rawId=" + rawId + " path=" + (localPath == null ? "null" : "موجود")
                    + ") — بنجرّب البديل: "
                    + AdhanReadiness.label(this, AdhanCatalog.PREFERRED_DEFAULT_ID));
            triedBundledFallback = true;
            playerStarted = startNextBackup();
        }
        if (!playerStarted) {
            AlarmLog.note(this, "الصوت: المشغل فشل على المصدرين — إشعار القناة كآخر حل");
            fallbackToChannelSound();
        }
    }


    /** حالة الإشعارات وصلاحية ملء الشاشة — أول حاجة في كل تنبيه عشان التشخيص يبقى واضح. */
    private void logDelivery() {
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            boolean allowed = nm != null && nm.areNotificationsEnabled();
            boolean fsi = true;
            if (Build.VERSION.SDK_INT >= 34 && nm != null) {
                try {
                    fsi = nm.canUseFullScreenIntent();
                } catch (Throwable ignored) {
                }
            }
            AlarmLog.note(this, "التنبيه: إشعارات=" + (allowed ? "مسموحة" : "مرفوضة")
                    + " — ملء الشاشة=" + (fsi ? "مسموح" : "مرفوض")
                    + " — فيه شاشة للتطبيق=" + Foreground.isVisible());
        } catch (Throwable t) {
            AlarmLog.note(this, "التنبيه: تعذّر قراءة حالة الإشعارات — " + t.getClass().getSimpleName());
        }
    }

    /**
     * شاشة التنبيه: النظام بيفتحها لوحده لما الشاشة مقفولة. لو الصلاحية مرفوضة أو التطبيق
     * قدام المستخدم، بنفتحها إحنا — من غير ما نشيل قصد ملء الشاشة.
     */
    private void maybeLaunchAlertScreen() {
        if (!fullScreen) return;
        boolean fsi = true;
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                android.app.NotificationManager nm =
                        (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                fsi = nm == null || nm.canUseFullScreenIntent();
            }
        } catch (Throwable ignored) {
        }
        if (fsi && !Foreground.isVisible()) return;   // النظام هيفتحها بنفسه
        try {
            Intent i = AdhanAlertActivity.intent(this, kind, prayer, time);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            AlarmLog.note(this, "شاشة التنبيه: فتحناها من التطبيق (ملء الشاشة=" + fsi + ")");
        } catch (Throwable t) {
            AlarmLog.note(this, "شاشة التنبيه: تعذّر فتحها — " + t.getClass().getSimpleName());
        }
    }

    /** بيسجل حالة قناة الإشعار وصوتها — عشان نعرف لو الإشعار طالع ساكت. */
    private void logChannel(String kind, String adhanId, int rawId, String localPath) {
        try {
            // الإشعار وقت التشغيل بيطلع على قناة التنبيه (ساكتة، أهمية عالية)،
            // مش على قناة الأذان — ده اللي كان بيخلّي السجل يطبع أهمية غلط.
            String chId = Notifications.KIND_IQAMA.equals(kind)
                    ? Notifications.iqamaChannel(this)
                    : Notifications.CHANNEL_ALERT_V6;
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            android.app.NotificationChannel ch = nm == null ? null : nm.getNotificationChannel(chId);
            String state;
            if (ch == null) {
                state = "القناة " + chId + " مش موجودة";
            } else {
                state = "القناة " + chId + " أهمية " + ch.getImportance()
                        + " صوت " + (ch.getSound() == null ? "null" : ch.getSound().toString());
            }
            AlarmLog.note(this, "تشغيل " + kind + ": " + state + " — rawId=" + rawId
                    + " ملف=" + (localPath == null ? "null" : "موجود"));
        } catch (Throwable t) {
            AlarmLog.note(this, "تشغيل " + kind + ": فشل قراءة القناة — " + t.getClass().getSimpleName());
        }
    }

    /**
     * زرار الباور (قفل الشاشة) = إيقاف الصوت فورًا، لكل الأنواع، حتى لو الشاشة مش مفتوحة.
     * دوسة واحدة كفاية (قرار المستخدم) — مفيش عدّ دوسات ولا تفسير لدوسة مزدوجة.
     */
    private void registerScreenOff() {
        if (screenOffRegistered) return;
        try {
            screenOffReceiver = new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(Context context, android.content.Intent intent) {
                    if (intent == null) return;
                    String a = intent.getAction();
                    if (android.content.Intent.ACTION_SCREEN_ON.equals(a)) {
                        screenOnAt = android.os.SystemClock.elapsedRealtime();
                        return;
                    }
                    if (!android.content.Intent.ACTION_SCREEN_OFF.equals(a)) return;
                    // الشاشة طفت بمهلة الشاشة؟ يبقى الأذان مكمل — المستخدم مضايقش زرار الباور.
                    if (looksLikeScreenTimeout()) {
                        AlarmLog.note(AlertService.this,
                                "الصوت: الشاشة طفت بمهلة الشاشة مش بزرار الباور — الأذان مكمل");
                        return;
                    }
                    AlarmLog.note(AlertService.this,
                            "الصوت: وقف من زرار الباور (الشاشة اتقفلت)");
                    finishPlayback();
                    Notifications.cancel(AlertService.this, kind);
                }
            };
            android.content.IntentFilter f = new android.content.IntentFilter();
            f.addAction(android.content.Intent.ACTION_SCREEN_OFF);
            f.addAction(android.content.Intent.ACTION_SCREEN_ON);
            registerReceiver(screenOffReceiver, f);
            screenOffRegistered = true;
        } catch (Throwable t) {
            AlarmLog.note(this, "تعذّر تسجيل مستمع قفل الشاشة: " + t.getClass().getSimpleName());
        }
    }

    /**
     * تقدير: لو الشاشة اشتغلت أثناء التنبيه (مثلاً شاشة الأذان فوق القفل) ومر عليها
     * قدر مهلة الشاشة تقريبًا، يبقى ده انتهاء مهلة مش ضغطة باور. لو الشاشة كانت شغالة
     * من قبل التنبيه (screenOnAt = 0) بنعتبرها باور زي ما كان. تقدير مش يقين.
     */
    private boolean looksLikeScreenTimeout() {
        try {
            long since = screenOnAt == 0L ? 0L : android.os.SystemClock.elapsedRealtime() - screenOnAt;
            if (since == 0L) return false;
            int timeout = android.provider.Settings.System.getInt(getContentResolver(),
                    android.provider.Settings.System.SCREEN_OFF_TIMEOUT, 0);
            return timeout > 0 && since >= timeout - 1500L;
        } catch (Throwable t) {
            return false;
        }
    }

    private void unregisterScreenOff() {
        if (!screenOffRegistered) return;
        screenOnAt = 0L;
        try {
            unregisterReceiver(screenOffReceiver);
        } catch (Throwable ignored) {
        }
        screenOffRegistered = false;
        screenOffReceiver = null;
    }

    /**
     * جلسة وسائط للتنبيه من غير أي مسار صوت: setPlaybackToRemote معناها إن زراير الصوت
     * بتوصل لـonAdjustVolume بدل ما تعدّل مستوى أي مسار — فبتسكّت الأذان زي ما المستخدم طلب
     * ومستوى الجهاز مايتغيّرش، وكمان بتشتغل والشاشة مقفولة.
     */
    private void startSession() {
        try {
            if (session != null) return;
            session = new android.media.session.MediaSession(this, "iman-alert");
            session.setPlaybackToRemote(new android.media.VolumeProvider(
                    android.media.VolumeProvider.VOLUME_CONTROL_ABSOLUTE, 1, 1) {
                @Override
                public void onAdjustVolume(int direction) {
                    AlarmLog.note(AlertService.this,
                            "الصوت: وقف من زرار الصوت (direction=" + direction + ")");
                    finishPlayback();
                    Notifications.cancel(AlertService.this, kind);
                }

                @Override
                public void onSetVolumeTo(int volume) {
                    // مفيش تعديل لمستوى أي مسار من عندنا.
                }
            });
            session.setPlaybackState(new android.media.session.PlaybackState.Builder()
                    .setActions(android.media.session.PlaybackState.ACTION_STOP
                            | android.media.session.PlaybackState.ACTION_PLAY_PAUSE)
                    .setState(android.media.session.PlaybackState.STATE_PLAYING, 0, 1f)
                    .build());
            session.setActive(true);
            AlarmLog.note(this, "الصوت: جلسة الوسائط اشتغلت — زراير الصوت هتسكّت الأذان من غير ما تغيّر أي مستوى");
        } catch (Throwable t) {
            AlarmLog.note(this, "الصوت: تعذّر إنشاء جلسة الوسائط — " + t.getClass().getSimpleName());
        }
    }

    private void stopSession() {
        try {
            if (session == null) return;
            session.setActive(false);
            session.release();
            session = null;
        } catch (Throwable ignored) {
        }
    }

    /**
     * يفتح ملف res/raw على المشغل بالطريقة الصح: AssetFileDescriptor الأول (مضمونة)،
     * وبعدها Uri، وبعدها النص كآخر محاولة.
     */
    private void openBundledSource(MediaPlayer mp, int rawId) throws java.io.IOException {
        try {
            android.content.res.AssetFileDescriptor afd = getResources().openRawResourceFd(rawId);
            if (afd != null) {
                try {
                    mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                    AlarmLog.note(this, "الصوت: الملف المضمّن اتفتح (res/raw #" + rawId + ")");
                    return;
                } finally {
                    try {
                        afd.close();
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable t) {
            AlarmLog.note(this, "الصوت: فتح الملف المضمّن بالـfd فشل ("
                    + t.getClass().getSimpleName() + ") — بنجرّب الـUri");
        }
        android.net.Uri uri = android.net.Uri.parse("android.resource://" + getPackageName() + "/" + rawId);
        try {
            mp.setDataSource(this, uri);
            AlarmLog.note(this, "الصوت: الملف المضمّن اتفتح بالـUri");
            return;
        } catch (Throwable t) {
            AlarmLog.note(this, "الصوت: فتح الملف المضمّن بالـUri فشل ("
                    + t.getClass().getSimpleName() + ") — بنجرّب النص");
        }
        mp.setDataSource(uri.toString());
    }

    /** المصدر البديل المضمّن للتنبيه الحالي (بيتحدد في onStartCommand). */
    private android.net.Uri srcFallback;
    private boolean triedBundledFallback;

    /**
     * سلسلة الفشل الموحّدة: أساسي → بديل مضمّن (مرة واحدة) → إشعار القناة.
     * كل مسارات الفشل (onError، مدة صفر، استثناء، مهلة التحضير، حارس الصوت) بتيجي هنا،
     * عشان أذان محمّل تالف ما ينفعش يخلّي المستخدم يسمع إشعار بدل أذان مضمّن موجود.
     */
    private synchronized void retryBundledOrChannelSound() {
        if (finished) return;
        if (mySession != sessionSeq.get()) return;
        if (!triedBundledFallback) {
            triedBundledFallback = true;
            releasePlayer();
            finished = false;
            if (startNextBackup()) return;
        }
        fallbackToChannelSound();
    }

    /**
     * بيجرّب البدائل المضمّنة واحد ورا التاني لحد ما واحد يشتغل، ويسجّل ويبلّغ
     * إن اللي أذّن مش اللي المستخدم اختاره. الصوت لازم يطلع أذان دايمًا.
     */
    private boolean startNextBackup() {
        while (!srcBackups.isEmpty()) {
            android.net.Uri next = srcBackups.remove(0);
            if (next == null) continue;
            AlarmLog.note(this, "الصوت: بنجرّب بديل — المطلوب: "
                    + AdhanReadiness.label(this, adhanId) + "، اللي بيشتغل: "
                    + AdhanReadiness.label(this, AdhanCatalog.PREFERRED_DEFAULT_ID));
            if (startPlayer(next)) {
                try {
                    Notifications.showSilentNote(this, "أذّن بديل",
                            "أذّن " + AdhanReadiness.label(this, AdhanCatalog.PREFERRED_DEFAULT_ID)
                                    + " بدل " + AdhanReadiness.label(this, adhanId)
                                    + " لأن صوت اللي اخترته مش جاهز على الجهاز.");
                } catch (Throwable ignored) {
                }
                return true;
            }
        }
        return false;
    }

    private boolean startPlayer(android.net.Uri primary) {
        if (primary == null) return false;
        // القفل هنا كمان: المحاولة التانية بتيجي بعد ما الأولى فشلت وحرّرت القفل.
        acquireWakeLock();
        final int rawId = rawIdOf(primary);
        final String localPath = pathOf(primary);
        try {
            audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                int result = audioManager.requestAudioFocus(focusListener,
                        AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
                focusGranted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
                int vol = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
                int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                AlarmLog.note(this, "الصوت: مستوى المنبه " + vol + "/" + max
                        + " — audio focus " + (focusGranted ? "ممنوح" : "مرفوض (هنشغّل برضه)"));
                if (vol == 0) {
                    // الحارس القديم كان بيرفع الصوت. من غير كده الأذان والإقامة بيسكتوا سوا
                    // من غير ما المستخدم يعرف. بنرفعه للتنبيه بس ونرجّعه زي ما كان بعده.
                    int target = Math.max(1, Math.round(max * 0.6f));
                    try {
                        originalAlarmVolume = vol;
                        raisedToVolume = target;
                        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, target, 0);
                        raisedAlarmVolume = true;
                        AlarmLog.note(this, "الصوت: صوت المنبه كان صفر — رفعناه لـ" + target + "/" + max
                                + " عشان التنبيه يتسمع، وهنرجّعه زي ما كان بعده");
                    } catch (Throwable t) {
                        AlarmLog.note(this, "الصوت: صوت المنبه صفر وتعذّر رفعه — "
                                + t.getClass().getSimpleName());
                    }
                }
                // مفيش focus ≠ نسكت: الأذان أهم من أدب التركيز.
            }
            player = new MediaPlayer();
            AlarmLog.event(this, AlarmLog.alertId(kind, prayer, time), AlarmLog.ST_PLAYER_CREATED, "");
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setVolume(1f, 1f);
            final boolean streaming = localPath != null && localPath.startsWith("http");
            AlarmLog.note(this, "الصوت: المصدر = "
                    + (localPath == null ? "ملف مضمّن (res/raw)" : (streaming ? "بث" : "ملف محمّل"))
                    + " — المطلوب: " + AdhanReadiness.label(this, adhanId));
            if (rawId != 0) {
                // ملف مضمّن: لازم نفتحه كـAssetFileDescriptor (أو Uri)، مش كنص مسار.
                // `setDataSource("android.resource://...")` بتتعبّر مسار ملف على أجهزة كتير،
                // وبترمي استثناء — وده اللي كان بيسكّت الإقامة (ملفها دايمًا من res/raw)
                // بينما الأذان كان بيلاقي ملف محمّل/بث فيشتغل.
                openBundledSource(player, rawId);
            } else if (localPath != null) {
                player.setDataSource(localPath);
            } else {
                player.setDataSource(this, primary);
            }
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    AlarmLog.note(AlertService.this, "الصوت: الملف خلص لآخره");
                    AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                            AlarmLog.ST_DONE, "الملف خلص");
                    finishPlayback();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    AlarmLog.note(AlertService.this,
                            "الصوت: خطأ في المشغل (what=" + what + " extra=" + extra + ")");
                    AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                            AlarmLog.ST_ERROR, "المشغل what=" + what + " extra=" + extra);
                    retryBundledOrChannelSound();
                    return true;
                }
            });
            // مسار واحد لكل المصادر: prepareAsync + حارس مهلة. مفيش prepare متزامن على
            // المين ثريد، والسجل بيسجّل «استعد» بعد الاستعداد الحقيقي مش قبله.
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    try {
                        int dur = -1;
                        try {
                            dur = mp.getDuration();
                        } catch (Throwable ignored) {
                        }
                        AlarmLog.note(AlertService.this, "الصوت: المصدر استعد — مدة " + dur
                                + "ms (" + (streaming ? "بث" : "ملف") + ")");
                        AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                                AlarmLog.ST_PLAYER_PREPARED, streaming ? "بث" : "ملف");
                        if (dur == 0) {
                            AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                                    AlarmLog.ST_ERROR, "مدة الملف صفر");
                            retryBundledOrChannelSound();
                            return;
                        }
                        AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                                AlarmLog.ST_PLAY_REQUESTED, streaming ? "بث" : "");
                        mp.start();
                        playbackStarted = true;
                        PLAYING_KEYS.add(keyId());
                        playbackStartedAt = android.os.SystemClock.uptimeMillis();
                        AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                                AlarmLog.ST_PLAYING, "بدأ — مش دليل إن حد سمعه");
                        // سجل المنبهات بيتكتب هنا بالظبط: الصوت اشتغل فعلًا.
                        // المعاينة («جرّب الأذان») مش تنبيه صلاة، فمابتتسجلش.
                        if (fullScreen) {
                            AlarmLog.recordPlayed(AlertService.this, kind, prayer, time,
                                    AlarmLog.VIA_PLAYER);
                        }
                        watchPlayback();
                    } catch (Throwable t) {
                        // بلع الاستثناء هنا معناه سكوت من غير أثر: بنسجّل ونفكّ للاحتياطي.
                        AlarmLog.note(AlertService.this, "الصوت: التشغيل فشل ("
                                + t.getClass().getSimpleName() + ") — هنفكّ للاحتياطي");
                        AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                                AlarmLog.ST_ERROR, "فشل التشغيل: " + t.getClass().getSimpleName());
                        retryBundledOrChannelSound();
                    }
                }
            });
            // الحارس بيغطي كل المصادر دلوقتي (بث وملف): لو onPrepared/onError مجواش،
            // بنفكّ للاحتياطي بدل سكوت بلا نهاية.
            prepareWatchdog(player);
            player.prepareAsync();
            return true;
        } catch (Throwable t) {
            AlarmLog.note(this, "الصوت: تشغيل المصدر فشل (" + t.getClass().getSimpleName()
                    + ") — بنحرر المشغل قبل ما نرجّع فشل");
            releasePlayer();
            return false;
        }
    }

    /** id المورد لو الـUri مضمّن (android.resource://pkg/id)، وإلا ٠. */
    private static int rawIdOf(android.net.Uri uri) {
        if (uri == null) return 0;
        try {
            if ("android.resource".equals(uri.getScheme())) {
                return Integer.parseInt(uri.getLastPathSegment());
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /** مسار ملف أو رابط بث لو الـUri مش مضمّن، وإلا null. */
    private static String pathOf(android.net.Uri uri) {
        if (uri == null) return null;
        String scheme = uri.getScheme();
        if ("android.resource".equals(scheme) || "content".equals(scheme)) return null;
        if ("file".equals(scheme)) return uri.getPath();
        return uri.toString();
    }

    /**
     * مهلة مستقلة للبث: prepareAsync ممكن ما ترجّعش لا onPrepared ولا onError (شبكة مقطوعة
     * في نص الطلب). من غير المهلة دي الصوت بيسكت للأبد ومفيش احتياطي بيشتغل.
     */
    private void prepareWatchdog(final MediaPlayer p) {
        final int my = mySession;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long deadline = android.os.SystemClock.uptimeMillis() + PREPARE_TIMEOUT_MS;
                while (android.os.SystemClock.uptimeMillis() < deadline) {
                    try {
                        Thread.sleep(250);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (my != sessionSeq.get()) { releaseQuietly(p); return; }
                    if (finished || player != p) return;
                    if (playbackStarted) return;
                }
                if (finished || player != p || my != sessionSeq.get() || playbackStarted) return;
                AlarmLog.note(AlertService.this, "الصوت: البث ما استعدش في "
                        + (PREPARE_TIMEOUT_MS / 1000) + " ثانية — بنفكّ للاحتياطي");
                AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                        AlarmLog.ST_ERROR, "المصدر ما استعدش في الوقت");
                retryBundledOrChannelSound();
            }
        }, "alert-prepare-watch");
        t.setDaemon(true);
        t.start();
    }

    /**
     * حارس الصوت: بعد التشغيل بشوية، لو المشغل لسه على الصفر أو واقف، يبقى الصوت مخرجش
     * فعلًا — بنسجّل وبنطلع صوت القناة. (نجاح startPlayer مش دليل إن حد سمع.)
     */
    private void watchPlayback() {
        final MediaPlayer p = player;
        if (p == null) return;
        final int my = mySession;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                // مهلة متدرجة: بنسأل كل نص ثانية لحد ٨ ثواني، وبننجح أول ما الموضع يتحرك.
                // (isPlaying() لوحدها مش دليل إن الصوت وصل.)
                for (int i = 0; i < 16; i++) {
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (my != sessionSeq.get()) { releaseQuietly(p); return; }
                    if (finished || player != p) return;
                    try {
                        if (p.getCurrentPosition() > 0) return;
                    } catch (Throwable ignored) {
                    }
                }
                if (finished || player != p || my != sessionSeq.get()) return;
                try {
                    int pos = p.getCurrentPosition();
                    if (pos > 0) return;
                    AlarmLog.note(AlertService.this,
                            "الصوت: المشغل لسه على الصفر بعد ٨ ثواني — بنفكّ للاحتياطي");
                    AlarmLog.event(AlertService.this, AlarmLog.alertId(kind, prayer, time),
                            AlarmLog.ST_ERROR, "المشغل ساكت بعد ٨ث (pos=" + pos + ")");
                } catch (Throwable t) {
                    AlarmLog.note(AlertService.this, "الصوت: فحص المشغل فشل ("
                            + t.getClass().getSimpleName() + ")");
                }
                retryBundledOrChannelSound();
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /** المسار الاحتياطي: إشعار بصوت القناة بدل الصوت اللي مشتغلش. */
    private synchronized void fallbackToChannelSound() {
        if (finished) return;
        if (mySession != sessionSeq.get()) {
            // تنبيه أحدث بدأ: موارده هو اللي في الحقول، فمانلمسهاش. المشغل القديم
            // اتحرر وقت بدء الجديد، وقفل الشاشة/الصوت بيترجعوا في onDestroy.
            AlarmLog.note(this, "الصوت: احتياطي من تنبيه قديم — اتجاهل (تنبيه أحدث شغال)");
            return;
        }
        finished = true;
        AlarmLog.event(this, AlarmLog.alertId(kind, prayer, time), AlarmLog.ST_STOPPED,
                "المشغل فشل → إشعار مسموع بالقناة");
        releasePlayer();
        restoreAlarmVolume();
        stopSession();
        unregisterScreenOff();
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        fallbackToken = startedToken;
        Notifications.fallbackAudible(this, kind, prayer, time, adhanId);
        // العلامة بترجع عشان المحاولة الجاية (المنبه/الـGuard) تشتغل تاني.
        // بنفكّ الحجز بـclearAlert (remove) في الحالتين: كتابة boolean تحت نفس المفتاح
        // كانت بتخلي claimAlert يقراه getLong ويرمي ClassCastException فيلغي الحجز.
        String key = Alerts.claimKey(kind, prayer);
        if (key != null) Alerts.unclaimAlert(this, key);
        if (Notifications.KIND_ADHAN.equals(kind)) {
            try {
                new Prefs(this).clearPrayerFired(Alerts.dayKey(), prayer);
            } catch (Throwable ignored) {
            }
        }
        stopSelf();
    }

    private synchronized void finishPlayback() {
        if (finished) return;
        if (mySession != sessionSeq.get()) {
            AlarmLog.note(this, "الصوت: إيقاف من تنبيه قديم — اتجاهل (تنبيه أحدث شغال)");
            return;
        }
        finished = true;
        try {
            stopRenewal();
            PLAYING_KEYS.remove(keyId());
            AlarmSync.clearAttempt(keyId());
        } catch (Throwable ignored) {
        }
        AlarmLog.event(this, AlarmLog.alertId(kind, prayer, time), AlarmLog.ST_STOPPED,
                "إيقاف (زرار/شاشة/باور)");
        releasePlayer();
        stopSession();
        unregisterScreenOff();
        restoreAlarmVolume();
        // بنبلّغ شاشة الأذان لو مفتوحة عشان تتقفل لوحدها.
        try {
            sendBroadcast(new Intent(ACTION_FINISHED).setPackage(getPackageName()));
        } catch (Throwable ignored) {
        }
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        // التنبيه خلص (بأي طريق): لو الراديو كان شغال قبله يرجع، ولو كان واقف يفضل واقف.
        try {
            Radio.resumeAfterAlert(this);
        } catch (Throwable ignored) {
        }
        stopSelf();
    }

    /**
     * يرجّع صوت المنبه زي ما كان. بتتنادى من كل مسارات الخروج (إيقاف، فشل، تدمير الخدمة)،
     * مش من مسار واحد بس — اللي كان بيحصل إن الخدمة تموت والصوت يفضل مرفوع.
     */
    private void restoreAlarmVolume() {
        if (!raisedAlarmVolume || audioManager == null) return;
        try {
            int now = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
            if (now == raisedToVolume) {
                // المستوى لسه هو اللي إحنا حاطينه → نرجّع الأصلي.
                int back = originalAlarmVolume < 0 ? 0 : originalAlarmVolume;
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, back, 0);
                AlarmLog.note(this, "الصوت: رجّعنا صوت المنبه زي ما كان (" + back + ")");
            } else {
                // المستخدم غيّر الصوت بنفسه أثناء الأذان → مانلمسش اختياره.
                AlarmLog.note(this, "الصوت: المستخدم غيّر مستوى المنبه لـ" + now
                        + " — سايبينه زي ما هو");
            }
        } catch (Throwable ignored) {
        }
        raisedAlarmVolume = false;
        originalAlarmVolume = -1;
        raisedToVolume = -1;
    }

    /** تحرير مشغل قديم من ثريد قديم من غير ما نلمس حالة التنبيه الحالي. */
    private static void releaseQuietly(MediaPlayer p) {
        if (p == null) return;
        try {
            p.reset();
        } catch (Throwable ignored) {
        }
        try {
            p.release();
        } catch (Throwable ignored) {
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                player.stop();
            } catch (Throwable ignored) {
            }
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
        if (audioManager != null && focusGranted) {
            try {
                audioManager.abandonAudioFocus(focusListener);
            } catch (Throwable ignored) {
            }
            focusGranted = false;
        }
        releaseWakeLock();
    }

    private void acquireWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) return;
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm == null) return;
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ommati:playback");
            wakeLock.setReferenceCounted(false);
            // سقف كبير بالقصد: القفل بيترجع بنفسه في كل مسارات الوقف، والسقف ده
            // بس شبكة أمان لو الخدمة اتقتلت من غير onDestroy. ١٠ دقايق كانت أقل من
            // أذان طويل + إقامة بعده.
            wakeLock.acquire(20 * 60 * 1000L);
        } catch (Throwable ignored) {
        }
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            try {
                wakeLock.release();
            } catch (Throwable ignored) {
            }
        }
        wakeLock = null;
    }

    @Override
    public void onDestroy() {
        try {
            stopRenewal();
            PLAYING_KEYS.remove(keyId());
            AlarmSync.clearAttempt(keyId());
        } catch (Throwable ignored) {
        }
        releasePlayer();
        stopSession();
        unregisterScreenOff();
        restoreAlarmVolume();
        super.onDestroy();
    }
}
