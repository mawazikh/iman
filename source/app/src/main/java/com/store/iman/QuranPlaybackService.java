package com.store.iman;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** مشغل التلاوة الكاملة: خدمة أمامية بتكمل في الخلفية ومن شاشة القفل. */
public class QuranPlaybackService extends Service {

    public static final String ACTION_PLAY = "com.store.iman.QURAN_PLAY";
    public static final String ACTION_TOGGLE = "com.store.iman.QURAN_TOGGLE";
    public static final String ACTION_NEXT = "com.store.iman.QURAN_NEXT";
    public static final String ACTION_PREV = "com.store.iman.QURAN_PREV";
    public static final String ACTION_STOP = "com.store.iman.QURAN_STOP";
    /** تقديم/تأخير جوه الملف (ms موجبة أو سالبة). */
    public static final String ACTION_SEEK = "com.store.iman.QURAN_SEEK";
    public static final String ACTION_SEEK_TO = "com.store.iman.QURAN_SEEK_TO";
    public static final String EXTRA_SEEK_MS = "seek_ms";
    /** استبدال طابور التشغيل (إضافة/حذف سور) من غير ما نبدأ من الأول. */
    public static final String ACTION_SET_QUEUE = "com.store.iman.QURAN_SET_QUEUE";
    /** تغيير القارئ وإحنا شغالين: نفس السورة/الآية ونفس الثانية، من غير شاشة تانية. */
    public static final String ACTION_SET_RECITER = "com.store.iman.QURAN_SET_RECITER";

    static final String EXTRA_SURAH = "surah";
    /** حدود الصفحة المعروضة: التشغيل يقف عند آخر آية فيها (٠ = من غير حد). */
    /** قارئ الجلسة (بيتبعت من المصحف = قارئ القراءة). فاضي = قارئ الاستماع. */
    static final String EXTRA_RECITER = "reciter";
    static final String EXTRA_END_SURAH = "end_surah";
    static final String EXTRA_END_AYAH = "end_ayah";
    /** true = ملف السورة الكاملة (استماع لسورة). false = طابور آيات (جزء أو مصحف). */
    private static final String EXTRA_FULL_FILES = "full_files";
    static final String EXTRA_AYAH = "ayah";
    private static final int NOTIF_ID = 2101;
    /** طابور الاستماع: أرقام سور بالترتيب (سورة كاملة أو سور جزء). */
    private static final String EXTRA_PLAYLIST = "playlist";

    // حالة مشتركة مع الواجهة
    public static volatile boolean active;
    public static volatile boolean playing;
    public static volatile int surahNo = 1;
    public static volatile int ayahNo = 1;
    public static volatile String reciterName = "";
    /** معرّف القارئ اللي بيتلا دلوقتي فعلاً (مش المختار في الإعدادات). */
    public static volatile String reciterId = "";
    public static volatile String surahName = "";
    /** مصدر الصوت اللي شغّال فعلاً: ملف سورة كاملة أو آية بآية. */
    public static volatile String sourceLabel = "";
    /** القارئ الحالي ملفه ملف سورة كاملة (مش آية بآية). */
    public static volatile boolean singleFile;
    /** طابور الاستماع الحالي (null = تشغيل سورة واحدة زي المصحف). */
    public static volatile int[] playlist;
    /** مكاننا في طابور الاستماع. */
    public static volatile int playlistPos;
    public static volatile int positionMs;
    public static volatile int durationMs;

    private MediaPlayer player;
    private MediaPlayer next;
    /** مشغّل الآية الجاية جاهز فعلاً (onPrepared وصل) — مينفعش يتشغّل قبل كده. */
    private boolean nextPrepared;
    private MediaSession session;
    private int sessionFlags;
    private final Handler ticker = new Handler(Looper.getMainLooper());

    private final List<String> urls = new ArrayList<String>();
    private int index;
    private int firstAyah = 1;
    /** إعادة محاولة لنفس الآية مرة واحدة قبل ما نعدّيها. */
    private int retries;
    /** آخر آية في الصفحة المعروضة — التشغيل بيسيب الصفحة وبيقف عندها. */
    private int endSurah, endAyah;
    /** الاستماع لسورة = ملف سورة كاملة؛ الجزء/المصحف = طابور آيات. */
    private boolean fullFiles;
    /** قارئ الجلسة اللي جاي من الشاشة اللي شغّلت (فاضي = قارئ الاستماع). */
    private String sessionReciter;
    /** عدد العناصر المضافة قبل الآيات في الطابور (ملف البسملة). */
    private int prepend;
    /**
     * رقم الآية لكل عنصر في الطابور (٠ = ملف البسملة المنفصلة، مش آية).
     * بدل حساب ayahNo = firstAyah + index - prepend بالطرح، اللي كان بيطلع الشاشة
     * آية قبل أو بعد اللي بتتلا لو prepend ما طابقش الطابور فعليًا.
     */
    private int[] urlAyah = new int[0];
    /** بناء urlAyah أثناء تجهيز الطابور. */
    private final java.util.List<Integer> ayahMap = new java.util.ArrayList<Integer>();
    /** الثانية اللي نرجع لها بعد ما المشغّل يجهز (تبديل القارئ) — ٠ = مفيش. */
    private int pendingSeekMs;
    /** حاولنا نجيب بديل البسملة (001001) للسورة دي؟ */
    private boolean basmalaFallbackTried;
    /** رقم المصدر المستخدم لكل عنصر في الطابور: 0 = الأساسي، 1.. = البدائل بالترتيب. */
    private final java.util.Map<Integer, Integer> srcIdx = new java.util.HashMap<Integer, Integer>();
    /** اسم المصدر البديل لكل عنصر (للسجل والعدّاد). */
    private final java.util.Map<Integer, String> srcLabel = new java.util.HashMap<Integer, String>();
    /** المشغّل الحالي بدأ صوت فعلًا؟ (بيستخدم في فحص «الصوت مش بيبدأ»). */
    private boolean prepared;
    /** أقصى مدة نستنى فيها الصوت يبدأ قبل ما نعتبرها فشل ونحوّل للبديل. */
    static final int PREPARE_TIMEOUT_MS = 20000;
    /** القارئ ده مصدره بيعمل تحويل (302) ولازم نمشي التحويل قبل التشغيل. */
    private boolean followRedirect;
    /**
     * مصادر بطيئة (archive.org) بترد ٣٠٢ لكل ملف، فرحلة التحويل بتتكرر مع كل آية.
     * بنحل التحويل مرة واحدة في الجلسة دي ونعيد كتابة كل روابط السورة على العقدة
     * النهائية — من غير ما نحفظ الأساس (العقدة بتتغيّر، وأساس قديم = 404).
     */
    private boolean resolvePerSession;
    /** الوضع الحالي: آية بآية من المصحف (له حد صفحة) ولا استماع مستمر. */
    private boolean readingMode;
    /** معرّف القارئ الحالي — مفتاح كاش أساس التحويل. */
    private String curReciterId = "";
    private static final String NET_PREFS = "quran_net";
    /**
     * إصدار كاش أساس التحويل. ٢ = كاشش الأساس القديم (base_*) اتشال: archive.org بيدّي
     * عقدة مؤقتة اسمعا بيتغير، فالأساس المحفوظ ممكن يبقى عقدة ميتة ويخلّي الصوت صفر للأبد.
     */
    private static final String NET_CACHE_VERSION_KEY = "net_cache_v2";
    /** أساس المصدر بعد ما اتحوّل، عشان نعيد كتابة باقي الروابط مرة واحدة. */
    private String resolvedBase;
    /** شغّال دلوقتي بنحل تحويل؟ (عشان ما نكررش الطلبات) */
    private boolean resolving;
    /** خلصت التلاوة كلها (١١٤:٦). مش معناها خلصت السورة — التكميل بيكمل للسورة اللي بعدها. */
    private boolean completed;

    /**
     * أول آية بعد نهاية سورة: {السورة اللي بعدها، ١}، أو null لو دي آخر سورة في المصحف.
     * دالة نقية من غير أي حالة عشان تتختبر لوحدها.
     */
    /**
     * قرار التقدّم للآية اللي بعدها: نرقّي المشغّل المجهّز ولا نبني واحد جديد؟
     * مشغّل لسه ما استعدّش (أو فشل تحميله) مينفعش يترقّى — تشغيله بيرمي استثناء
     * ويسيب الطابور واقف: صوت ساكت وتظليل واقف على آية مش شغالة.
     */
    static boolean canPromote(boolean hasPrefetch, boolean prepared) {
        return hasPrefetch && prepared;
    }

    public static int[] nextStart(int surah) {
        if (surah < 1 || surah >= 114) return null;
        return new int[]{surah + 1, 1};
    }

    public static void play(Context c, int surah, int ayah) {
        play(c, surah, ayah, 0, 0);
    }

    /**
     * الوضع بيتحدد من الشاشة اللي المستخدم فيها، مش باختيار:
     * من المصحف بنبعت آخر آية في الصفحة (endA > 0) → طابور آيات عشان التظليل يشتغل مع الصوت.
     * من شاشة الاستماع مفيش حد للصفحة (٠/٠) → ملف السورة الكاملة من الكاتالوج المزدوج.
     */
    static boolean wantsSurahFile(QuranData.Reciter rec, int endS, int endA,
                                  boolean fullFiles, boolean hasSurahFile) {
        if (rec == null) return false;
        if (endS > 0 || endA > 0) return false;   // المصحف: طابور آيات + تظليل
        if (!fullFiles) return false;             // الجزء: بيبدأ وينتهي في نص سورة
        return hasSurahFile;
    }

    /** يشغّل من آية لآية، ويقف عند آخر آية في الصفحة المعروضة (٠/٠ = للسورة كلها). */
    public static void play(Context c, int surah, int ayah, int endS, int endA) {
        play(c, surah, ayah, endS, endA, null);
    }

    /** نفس اللي فوق + قارئ مخصوص للجلسة دي (المصحف بيبعت قارئ القراءة). */
    public static void play(Context c, int surah, int ayah, int endS, int endA, String reciterId) {
        Intent i = new Intent(c, QuranPlaybackService.class)
                .putExtra(EXTRA_RECITER, reciterId == null ? "" : reciterId)
                .setAction(ACTION_PLAY)
                .putExtra(EXTRA_SURAH, surah)
                .putExtra(EXTRA_AYAH, ayah)
                .putExtra(EXTRA_END_SURAH, endS)
                .putExtra(EXTRA_END_AYAH, endA);
        start(c, i);
    }

    /** نتيجة خطوة التقدّم بعد ما تخلص آية. */
    static final int STEP_ADVANCE = 0;   // الآية اللي بعدها في نفس الطابور
    static final int STEP_CHAIN = 1;     // السورة اللي بعدها (لسه في نفس الصفحة)
    static final int STEP_STOP = 2;      // وقفة: آخر آية في الصفحة أو آخر المصحف

    /**
     * قرار التقدّم كله في دالة نقية واحدة، عشان يختبر على خريطة الصفحات كاملة
     * بدل ما يتكرر منطق في مكانين.
     */
    static int stepKind(int index, int urlsSize, int surah, int ayah,
                        int endS, int endA, boolean chain) {
        if (index + 1 < urlsSize) return STEP_ADVANCE;
        if (chain && !reachedPageEnd(endS, endA, surah, ayah)) return STEP_CHAIN;
        return STEP_STOP;
    }

    /** هل وصلنا آخر آية في الصفحة المعروضة؟ (دالة نقية للاختبار) */
    static boolean reachedPageEnd(int endS, int endA, int surah, int ayah) {
        return endS > 0 && endA > 0 && surah == endS && ayah >= endA;
    }

    /**
     * يشغّل طابور استماع: سور كاملة بالترتيب من الموضع {@code pos}.
     * التلاوة بتكمّل للي بعدها لحد آخر الطابور وبعدها تقف (مش بتلف على ١١٤).
     */
    public static void playPlaylist(Context c, int[] surahs, int pos, String reciterId) {
        playPlaylist(c, surahs, pos, reciterId, 1);
    }

    /**
     * نفس اللي فوق + أول آية تتشغّل في نقطة البداية.
     * الجزء اللي بيبدأ في نص سورة بيتشغّل من آيته بالظبط لو القارئ آية-بآية.
     */
    public static void playPlaylist(Context c, int[] surahs, int pos, String reciterId, int startAyah) {
        playPlaylist(c, surahs, pos, reciterId, startAyah, false);
    }

    /**
     * نفس اللي فوق + {@code fullFiles}: true يعني كل سورة تتشغّل كملف واحد (استماع لسورة)،
     * false يعني طابور آيات (الجزء اللي بيبدأ في نص سورة، أو التشغيل من المصحف).
     */
    public static void playPlaylist(Context c, int[] surahs, int pos, String reciterId,
                                    int startAyah, boolean fullFiles) {
        if (surahs == null || surahs.length == 0) return;
        Intent i = new Intent(c, QuranPlaybackService.class)
                .setAction(ACTION_PLAY)
                .putExtra(EXTRA_PLAYLIST, surahs)
                .putExtra(EXTRA_SURAH, surahs[Math.max(0, Math.min(pos, surahs.length - 1))])
                .putExtra(EXTRA_AYAH, Math.max(1, startAyah))
                .putExtra(EXTRA_END_SURAH, 0)
                .putExtra(EXTRA_END_AYAH, 0)
                .putExtra(EXTRA_FULL_FILES, fullFiles)
                .putExtra(EXTRA_RECITER, reciterId == null ? "" : reciterId);
        start(c, i);
    }

    /** الموضع اللي بعده في الطابور، أو -1 لو خلص. دالة نقية للاختبار. */
    static int playlistNext(int[] pl, int pos) {
        if (pl == null || pos + 1 >= pl.length) return -1;
        return pos + 1;
    }

    /** الموضع اللي قبله، أو -1 لو إحنا في الأول. دالة نقية للاختبار. */
    static int playlistPrev(int[] pl, int pos) {
        if (pl == null || pos <= 0) return -1;
        return pos - 1;
    }

    public static void toggle(Context c) {
        start(c, new Intent(c, QuranPlaybackService.class).setAction(ACTION_TOGGLE));
    }

    public static void next(Context c) {
        start(c, new Intent(c, QuranPlaybackService.class).setAction(ACTION_NEXT));
    }

    public static void previous(Context c) {
        start(c, new Intent(c, QuranPlaybackService.class).setAction(ACTION_PREV));
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, QuranPlaybackService.class));
    }

    /** يستبدل الطابور (بعد إضافة أو حذف سورة) ويفضل واقف على نفس السورة. */
    public static void setQueue(Context c, int[] queue) {
        // الحالة المحلية بتتحدّث فورًا: الشاشة اللي بتعرض الطابور لازم تشوف التغيير
        // من غير ما تستنى الخدمة تصحى وتستقبل الأمر.
        playlist = queue;
        // المكان بيتحدد من السورة اللي بتتلا دلوقتي مش صفر دايمًا: شاشة قائمة
        // التشغيل بتقرا playlistPos على طول بعد النداء، فكانت بتعلّم أول سورة
        // إنها «بتتلا دلوقتي» وهي مش هي.
        int pos = 0;
        if (queue != null) {
            for (int k = 0; k < queue.length; k++) if (queue[k] == surahNo) pos = k;
        }
        playlistPos = pos;
        start(c, new Intent(c, QuranPlaybackService.class).setAction(ACTION_SET_QUEUE)
                .putExtra(EXTRA_PLAYLIST, queue));
    }

    /** يروح لموضع مطلق جوه الملف الحالي (سحب شريط التقدّم). */
    public static void seekTo(Context c, int ms) {
        start(c, new Intent(c, QuranPlaybackService.class).setAction(ACTION_SEEK_TO)
                .putExtra(EXTRA_SEEK_MS, Math.max(0, ms)));
    }

    /** تقديم/تأخير جوه الملف الحالي. deltaMs سالبة = تأخير. */
    /**
     * يبدّل القارئ من غير ما يفتح شاشة تانية: نفس السورة/الآية، ونفس الثانية في ملف
     * السورة الكاملة. الشاشة اللي فتحت اختيار القارئ بتناديها وخلاص.
     */
    public static void setReciter(Context c, String reciterId) {
        start(c, new Intent(c, QuranPlaybackService.class)
                .setAction(ACTION_SET_RECITER)
                .putExtra(EXTRA_RECITER, reciterId == null ? "" : reciterId));
    }

    public static void seekBy(Context c, int deltaMs) {
        start(c, new Intent(c, QuranPlaybackService.class).setAction(ACTION_SEEK)
                .putExtra(EXTRA_SEEK_MS, deltaMs));
    }

    private static void start(Context c, Intent i) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable ignored) {
        }
    }

    /** للاختبارات بس: نشوف الـMediaSession اللي جوه الخدمة وأعلامها. */
    MediaSession sessionForTest() {
        return session;
    }

    int sessionFlagsForTest() {
        return sessionFlags;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Notifications.ensureChannels(this, AdhanCatalog.DEFAULT_ID);
        session = new MediaSession(this, "ommati-quran");
        session.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                resume();
                publish();
            }

            @Override
            public void onPause() {
                pause();
                publish();
            }

            @Override
            public void onSkipToNext() {
                changeSurah(1);
            }

            @Override
            public void onSkipToPrevious() {
                changeSurah(-1);
            }
        });
        // من غير الأعلام دي أزرار السماعة (play/pause من الهيدفون) مش بتوصل للخدمة.
        sessionFlags = MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS;
        session.setFlags(sessionFlags);
        session.setActive(true);
        ticker.post(new Runnable() {
            @Override
            public void run() {
                if (playing) publish();
                ticker.postDelayed(this, 1000L);
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        // من أندرويد ٨: أي startForegroundService لازم يتبعه startForeground خلال ٥ ثواني،
        // وإلا النظام بيقتل الخدمة. أي أمر (تشغيل/إيقاف/تقديم/تغيير طابور) بيعدّي من هنا،
        // فبنرفع الإشعار الأول قبل ما ننفّذ أي حاجة.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                startForeground(NOTIF_ID, buildNotification());
            } catch (Throwable ignored) {
            }
        }
        if (ACTION_STOP.equals(action)) {
            // تحرير فوري: «إنهاء» لازم تنهي الصوت حتى لو onDestroy اتأخر.
            releasePlayers();
            active = false;
            playing = false;
            abandonFocus();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_TOGGLE.equals(action)) {
            if (playing) pause();
            else resume();
            publish();
            return START_NOT_STICKY;
        }
        if (ACTION_NEXT.equals(action)) {
            changeSurah(1);
            return START_NOT_STICKY;
        }
        if (ACTION_PREV.equals(action)) {
            changeSurah(-1);
            return START_NOT_STICKY;
        }
        if (ACTION_SET_QUEUE.equals(action)) {
            int[] q = intent == null ? null : intent.getIntArrayExtra(EXTRA_PLAYLIST);
            playlist = q;
            playlistPos = 0;
            if (q != null) {
                for (int k = 0; k < q.length; k++) if (q[k] == surahNo) playlistPos = k;
            }
            publish();
            return START_NOT_STICKY;
        }
        if (ACTION_SEEK.equals(action)) {
            seekBy(intent == null ? 0 : intent.getIntExtra(EXTRA_SEEK_MS, 0));
            return START_NOT_STICKY;
        }
        if (ACTION_SET_RECITER.equals(action)) {
            switchReciter(intent == null ? "" : intent.getStringExtra(EXTRA_RECITER));
            return START_NOT_STICKY;
        }
        if (ACTION_SEEK_TO.equals(action)) {
            int to = intent == null ? 0 : intent.getIntExtra(EXTRA_SEEK_MS, 0);
            if (player != null) {
                try {
                    player.seekTo(Math.max(0, Math.min(to, duration())));
                    publish();
                } catch (Throwable ignored) {
                }
            }
            return START_NOT_STICKY;
        }
        int surah = intent == null ? surahNo : intent.getIntExtra(EXTRA_SURAH, surahNo);
        int ayah = intent == null ? 1 : intent.getIntExtra(EXTRA_AYAH, 1);
        endSurah = intent == null ? 0 : intent.getIntExtra(EXTRA_END_SURAH, 0);
        endAyah = intent == null ? 0 : intent.getIntExtra(EXTRA_END_AYAH, 0);
        // المصحف بيبعت آخر آية في الصفحة، والاستماع بيبعت ٠/٠ — ده اللي بيفرّق الوضعين.
        readingMode = endSurah > 0 || endAyah > 0;
        fullFiles = intent != null && intent.getBooleanExtra(EXTRA_FULL_FILES, false);
        // أي تشغيل جديد بيحدد قارئه: فاضي = قارئ الاستماع (زي ما كان).
        if (intent != null && intent.hasExtra(EXTRA_PLAYLIST)) {
            int[] pl = intent.getIntArrayExtra(EXTRA_PLAYLIST);
            playlist = pl;
            playlistPos = 0;
            if (pl != null) {
                for (int k = 0; k < pl.length; k++) if (pl[k] == surah) playlistPos = k;
            }
        } else if (intent != null && ACTION_PLAY.equals(action)) {
            // تشغيل سورة واحدة من المصحف بيصفّر طابور الاستماع.
            playlist = null;
            playlistPos = 0;
        }
        String rid = intent == null ? null : intent.getStringExtra(EXTRA_RECITER);
        sessionReciter = rid == null ? "" : rid;
        pendingSeekMs = 0;
        PlayTiming.begin();
        startSurah(surah, Math.max(1, ayah));
        return START_NOT_STICKY;
    }

    /**
     * تبديل القارئ في نفس المكان. مش بنعيد الشاشة ولا بنفتح واحدة تانية: بنعيد
     * تحميل نفس السورة/الآية بالقارئ الجديد، وبعد ما يجهز بنرجع لنفس الثانية
     * (في ملف السورة الكاملة؛ في وضع الآية بنبدأ الآية الحالية من أولها).
     */
    private void switchReciter(String rid) {
        if (!active) return;
        String want = rid == null ? "" : rid;
        if (want.equals(reciterId)) return;
        int at = positionMs;
        if (at <= 0 && player != null) {
            try {
                at = player.getCurrentPosition();
            } catch (Throwable ignored) {
            }
        }
        pendingSeekMs = Math.max(0, at);
        sessionReciter = want;
        startSurah(surahNo, Math.max(1, ayahNo));
    }

    /** تقديم/تأخير جوه الملف الحالي بمقدار ms (سالب = تأخير). */
    private void seekBy(int deltaMs) {
        if (player == null || deltaMs == 0) return;
        try {
            int dur = durationMs > 0 ? durationMs : player.getDuration();
            int to = player.getCurrentPosition() + deltaMs;
            if (to < 0) to = 0;
            if (dur > 0 && to > dur) to = dur;
            player.seekTo(to);
            positionMs = to;
            publish();
        } catch (Throwable ignored) {
        }
    }

    private void changeSurah(int delta) {
        if (playlist != null) {
            int np = delta > 0 ? playlistNext(playlist, playlistPos) : playlistPrev(playlist, playlistPos);
            if (np < 0) return;  // آخر/أول الطابور: مفيش لف
            playlistPos = np;
            startSurah(playlist[np], 1);
            return;
        }
        int n = surahNo + delta;
        if (n < 1) n = 114;
        if (n > 114) n = 1;
        startSurah(n, 1);
    }

    private void startSurah(final int surah, final int ayah) {
        final QuranData data = QuranData.get();
        if (!data.isLoaded()) {
            // البيانات لسه بتتحمّل: بنستنى ونكمّل بدل ما نطلع من غير تشغيل (كان ده
            // سبب «دوست على سورة ومفيش حاجة حصلت»).
            QuranData.preload(this, new QuranData.Ready() {
                @Override
                public void onReady(boolean ok) {
                    if (!ok) return;
                    ticker.post(new Runnable() {
                        @Override
                        public void run() {
                            startSurah(surah, ayah);
                        }
                    });
                }
            });
            return;
        }
        QuranData.Surah s = data.surah(surah);
        QuranData.Reciter rec = data.reciter(sessionReciter != null && sessionReciter.length() > 0
                ? sessionReciter : new Prefs(this).getQuranPlayerReciter());
        if (s == null || rec == null) {
            stopSelf();
            return;
        }
        urls.clear();
        ayahMap.clear();
        srcIdx.clear();
        srcLabel.clear();
        prepared = false;
        prepend = 0;
        basmalaFallbackTried = false;
        followRedirect = rec.followRedirect;
        // archive.org: تحويل لكل آية. نحله مرة في الجلسة (مش بنحفظه).
        resolvePerSession = !rec.followRedirect && rec.base != null
                && rec.base.contains("archive.org");
        resolvedBase = null;
        resolving = false;
        // الكاتالوج المزدوج: نفس القارئ عنده نسختين. الوضع المختار بيحدد الطابور.
        boolean wantSurah = wantsSurahFile(rec, endSurah, endAyah, fullFiles, data.hasSurahFile(rec));
        singleFile = !rec.isAyahMode() || wantSurah;
        reciterId = rec.id;
        sourceLabel = singleFile ? "سورة كاملة" : "آية بآية";
        // في السجل: أنهي مصدر اشتغل للسورة دي ومع أي قارئ.
        try {
            AlarmLog.note(this, "استماع: " + s.name + " — " + sourceLabel + " — " + rec.name);
        } catch (Throwable ignored) {
        }
        if (singleFile) {
            // قراء السورة الكاملة: بعض ملفات السور مفيهاش بسملة، فبنشغّل مقطع البسملة
            // بتاع القارئ نفسه قبلها (لو المصدر عنده واحد).
            // ملف السورة الكاملة فيه البسملة جواه (متحقق بالسماع والتفريغ على المصادر
            // الأربعة)، فمش بنحط بسملة تانية قبله عشان ما تتكررش.
            if (ayah <= 1 && !wantSurah) {
                String b = data.basmalaUrl(rec, surah);
                if (b != null) {
                    urls.add(b);
                    ayahMap.add(0);
                    prepend = 1;
                }
            }
            String local = QuranDownloads.localPath(this, rec, surah, 1);
            // في وضع السورة الكاملة بنستخدم مصدر السورة (مش ملف الآية ١).
            String u = wantSurah ? data.surahFileUrl(rec, surah)
                    : (local != null ? local : data.audioUrl(rec, surah, 1));
            if (u != null) {
                urls.add(u);
                ayahMap.add(1);
            }
        } else {
            // بسملة منفصلة (بعض المصادر بتحطها في ملف لوحدها): تتشغّل قبل الآية ١.
            if (ayah <= 1) {
                String b = data.basmalaUrl(rec, surah);
                if (b != null) {
                    urls.add(b);
                    ayahMap.add(0);
                    prepend = 1;
                }
            }
            // لو في حد للصفحة: الطابور بيقف عند آخر آية فيها، مش عند آخر السورة.
            int lastAyah = s.count;
            if (endSurah == surah && endAyah > 0) lastAyah = Math.min(lastAyah, endAyah);
            for (int a = ayah; a <= lastAyah; a++) {
                String local = QuranDownloads.localPath(this, rec, surah, a);
                String u = local != null ? local : data.audioUrl(rec, surah, a);
                if (u == null) {
                    // مفيش لا ملف محمّل ولا رابط ستريم: بنقطع الطابور هنا، بس بصوت مسموع في اللوج.
                    android.util.Log.w("QuranPlayback", "مفيش صوت للآية " + surah + ":" + a);
                    break;
                }
                urls.add(u);
                ayahMap.add(a);
            }
        }
        urlAyah = new int[ayahMap.size()];
        for (int i = 0; i < urlAyah.length; i++) urlAyah[i] = ayahMap.get(i);
        if (urls.isEmpty()) {
            stopSelf();
            return;
        }
        surahNo = surah;
        surahName = s.name;
        reciterName = rec.name;
        firstAyah = ayah;
        index = 0;
        completed = false;
        active = true;
        timingSaved = false;
        this.headers = rec.headers;
        curReciterId = rec.id == null ? "" : rec.id;
        purgeLegacyNetCache();
        // أساس التحويل بيتحفظ لكل قارئ بعد أول مرة: archive.org بيرد ٣٠٢ بياخد
        // ٢٫٥–٣٫٨ ثانية (مقاس)، فبدل ما نستناه مع كل سورة بنستخدم المحفوظ على طول.
        //
        // قيد مهم: الكاش يخص **روابط الأيات اللي جاية من base القارئ** بس. وضع السورة
        // الكاملة بيروح لمصدر تاني (mp3quran/way2quran)، وكان الكاش بيستبدل أساسه
        // بأساس archive.org فتطلع روابط 404 والقارئ يسكت في الوضعين.
        if (rec.followRedirect && !urls.isEmpty()) {
            String oldBase = baseOf(urls.get(0));
            if (sameHost(oldBase, rec.base)) {
                String cached = getSharedPreferences(NET_PREFS, MODE_PRIVATE)
                        .getString("base_" + curReciterId, "");
                if (cached != null && cached.length() > 0) {
                    if (oldBase.length() > 0 && !cached.equals(oldBase)) rewriteBase(urls, oldBase, cached);
                    resolvedBase = cached;
                }
            }
        }
        releasePlayers();
        startCurrent();
        startForeground(NOTIF_ID, buildNotification());
    }

    private java.util.Map<String, String> headers;

    /** فشل متتالي من غير أي صوت: بعد ٣ بنوقف ونقول للمستخدم بدل ما نقلب آيات وسور. */
    private int consecutiveFailures;
    /** آخر سورة/آية اتجرّبت، عشان «إعادة المحاولة» تشتغل من نفس المكان. */
    private int lastFailSurah, lastFailAyah;

    /**
     * مسحة واحدة لأساسات التحويل المحفوظة قبل 4.22: العقدة المحفوظة ممكن تكون ماتت،
     * والأساس الميت كان بيتعاد كتابته على كل روابط السورة → صوت صفر بدون أي سبب ظاهر.
     */
    private void purgeLegacyNetCache() {
        try {
            purgeLegacyNetCache(getSharedPreferences(NET_PREFS, MODE_PRIVATE));
        } catch (Throwable ignored) {
        }
    }

    /** المنطق نفسه مفصول عشان يتقاس في تست من غير تشغيل الخدمة. */
    static void purgeLegacyNetCache(android.content.SharedPreferences sp) {
        if (sp == null) return;
        if (sp.getBoolean(NET_CACHE_VERSION_KEY, false)) return;
        android.content.SharedPreferences.Editor e = sp.edit();
        for (String k : sp.getAll().keySet()) {
            if (k != null && k.startsWith("base_")) e.remove(k);
        }
        e.putBoolean(NET_CACHE_VERSION_KEY, true).apply();
        android.util.Log.w("QuranPlayback", "كاش أساس التحويل القديم اتشال (net_cache_v2)");
    }

    /** كل المشغّلات الحيّة في الخدمة. أي واحد فيهم بيتقفل بـkill، والسجل ده هو اللي بيتقاس في التست. */
    private static final java.util.List<MediaPlayer> live =
            java.util.Collections.synchronizedList(new java.util.ArrayList<MediaPlayer>());

    /** عدد المشغّلات الحيّة (المجهّز مسبقًا داخل فيهم). */
    static int livePlayersForTest() {
        return live.size();
    }

    /** المشغّلات المركّبة (اللي ممكن تشتغل): لازم يبقى واحد بالكتير في أي لحظة. */
    private static final java.util.List<MediaPlayer> attached =
            java.util.Collections.synchronizedList(new java.util.ArrayList<MediaPlayer>());

    static int attachedPlayersForTest() {
        return attached.size();
    }

    /** عدد المشغّلات اللي بتشتغل فعلاً دلوقتي: ده اللي لازم يفضل ١ أو صفر، مش أكتر. */
    static int playingPlayersForTest() {
        int n = 0;
        for (MediaPlayer p : new java.util.ArrayList<MediaPlayer>(attached)) {
            try {
                if (p.isPlaying()) n++;
            } catch (Throwable ignored) { }
        }
        return n;
    }

    /** يقفل مشغّل ويشيله من السجل. مشغّل مش مقفول = صوت قديم شغال مع الصوت الجديد. */
    private static void kill(MediaPlayer p) {
        if (p == null) return;
        live.remove(p);
        attached.remove(p);
        try { p.stop(); } catch (Throwable ignored) { }
        try { p.release(); } catch (Throwable ignored) { }
    }

    /** للتستات بس: روابط نفشّل تحميلها عمدًا عشان نتأكد إن البديل بيشتغل فعلًا. */
    static final java.util.Set<String> FAIL_URLS_FOR_TEST =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** للتستات بس: الطابور اللي الخدمة بتبنيه دلوقتي (أساسي أو بعد التحويل لبديل). */
    java.util.List<String> urlsForTest() {
        return urls;
    }

    /** للتستات بس: رقم المصدر المستخدم للعنصر idx (0 = الأساسي). */
    int sourceIndexOfForTest(int idx) {
        Integer v = srcIdx.get(idx);
        return v == null ? 0 : v;
    }

    private MediaPlayer create(String url) throws Exception {
        if (FAIL_URLS_FOR_TEST.contains(url)) {
            throw new java.io.IOException("محاكاة فشل المصدر الأساسي (اختبار)");
        }
        MediaPlayer mp = new MediaPlayer();
        try {
        live.add(mp);
        mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build());
        if (url.startsWith("asset:")) {
            android.content.res.AssetFileDescriptor afd =
                    getAssets().openFd(url.substring("asset:".length()));
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
        } else if (url.startsWith("/")) {
            mp.setDataSource(url);
        } else if (headers != null && !headers.isEmpty()) {
            mp.setDataSource(this, android.net.Uri.parse(url), headers);
        } else {
            mp.setDataSource(url);
        }
        } catch (Throwable t) {
            // فشل التحضير: المشغّل ده بيتقفل فورًا. قبل كده كان بيفضل في السجل من غير
            // release فبيتجمّع مع كل محاولة (المصادر البطيئة زي archive.org).
            kill(mp);
            if (t instanceof Exception) throw (Exception) t;
            throw new RuntimeException(t);
        }
        return mp;
    }

    /**
     * بعض المصادر (زي archive.org) بترجّع ٣٠٢ لسيرفر تاني، وبعض مشغّلات أندرويد
     * مش بتتابع التحويل فالصوت مبيشتغلش. بنحل التحويل مرة واحدة على خيط لوحده
     * وبنعيد كتابة كل روابط السورة على نفس السيرفر النهائي.
     */
    private void resolveBaseIfNeeded(final int gen) {
        if (!followRedirect && !resolvePerSession) return;
        if (resolvedBase != null || resolving) return;
        final String first = urls.isEmpty() ? null : urls.get(0);
        if (first == null || !first.startsWith("http")) return;
        resolving = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String finalUrl = null;
                try {
                    java.net.HttpURLConnection c =
                            (java.net.HttpURLConnection) new java.net.URL(first).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    c.setRequestMethod("HEAD");
                    int code = c.getResponseCode();
                    String u = c.getURL().toString();
                    c.disconnect();
                    if (code >= 200 && code < 400 && u.startsWith("http")) finalUrl = u;
                } catch (Throwable ignored) {
                }
                final String got = finalUrl;
                ticker.post(new Runnable() {
                    @Override
                    public void run() {
                        // نتيجة تحويل اتبعتت لسورة قديمة: تتشال. قبل كده كانت بتحل محل
                        // أساس السورة الجديدة وتقدر تبدأ تشغيل فوق صوت شغال.
                        if (gen != startGen) return;
                        resolving = false;
                        if (got == null) {
                            resolvedBase = "";
                            if (player == null) startCurrent();
                            return;
                        }
                        int slash = got.lastIndexOf('/');
                        String newBase = slash > 0 ? got.substring(0, slash + 1) : "";
                        String oldBase = urls.isEmpty() ? "" : urls.get(0);
                        int s2 = oldBase.lastIndexOf('/');
                        oldBase = s2 > 0 ? oldBase.substring(0, s2 + 1) : oldBase;
                        rewriteBase(urls, oldBase, newBase);
                        resolvedBase = newBase;
                        // resolvePerSession: التحويل بيتحل في الجلسة دي بس ومش بيتحفظ.
                        // سبب عدم الحفظ: عقدة archive.org بتتغيّر، وأساس قديم متحفظ
                        // معناه روابط 404 من أول آية — أسوأ من التأخير اللي بنحاول نقلله.
                        if (!resolvePerSession) {
                            getSharedPreferences(NET_PREFS, MODE_PRIVATE).edit()
                                    .putString("base_" + curReciterId, newBase).apply();
                        }
                        // لو الصوت اشتغل خلاص على الرابط القديم مفيش داعي نبدأ من جديد:
                        // إعادة التشغيل هنا كانت بتعمل مشغّل تاني والصوت بيتداخل.
                        if (player == null) startCurrent();
                    }
                });
            }
        }).start();
    }

    /** أساس الرابط (لحد آخر /). */
    private static String baseOf(String url) {
        if (url == null) return "";
        int slash = url.lastIndexOf('/');
        return slash > 0 ? url.substring(0, slash + 1) : "";
    }

    /** نفس الهوست؟ (بيتحمي من إعادة كتابة أساس مصدر تاني بأساس الكاش) */
    static boolean sameHost(String a, String b) {
        try {
            String ha = new java.net.URL(a).getHost();
            String hb = new java.net.URL(b).getHost();
            return ha != null && ha.equalsIgnoreCase(hb);
        } catch (Throwable t) {
            return false;
        }
    }

    /** يعيد كتابة أساس كل الروابط على السيرفر النهائي بعد التحويل. */
    static void rewriteBase(List<String> list, String oldBase, String newBase) {
        if (list == null || oldBase == null || newBase == null) return;
        if (oldBase.length() == 0 || newBase.length() == 0) return;
        for (int k = 0; k < list.size(); k++) {
            String u = list.get(k);
            if (u != null && u.startsWith(oldBase)) {
                list.set(k, newBase + u.substring(oldBase.length()));
            }
        }
    }

    /** رقم الجيل: كل تشغيل جديد بيزوّده، فأي تحضير قديم بيتلغي بدل ما يركب مشغل غلط. */
    private int startGen;
    /** عشان نسجّل أزمنة التشغيل مرة واحدة لكل تشغيل. */
    private boolean timingSaved;

    /**
     * يبدأ الملف الحالي. تحضير المشغل (setDataSource على رابط شبكة) بيعمل اتصال فعلي
     * (DNS + TCP) وبيعلّق الخيط اللي بينده لثواني — لو كان خيط الواجهة التطبيق بيتجمّد.
     * عشان كده بنجهّز المشغل على خيط شغّال، وبعدها بنركّبه على الـmain looper
     * (المشغل بيتولد من غير Looper فكولباكاته بترجع على الـmain زي الأول).
     */
    private void startCurrent() {
        final int gen = ++startGen;
        resolveBaseIfNeeded(gen);
        final String url = localOr(urls.get(index));
        SourceStats.attempt(labelFor(index));
        new Thread(new Runnable() {
            @Override
            public void run() {
                MediaPlayer made = null;
                Throwable err = null;
                PlayTiming.mark(PlayTiming.OPEN);
                try {
                    made = create(url);
                } catch (Throwable t) {
                    err = t;
                }
                PlayTiming.mark(PlayTiming.OPENED);
                final MediaPlayer mp = made;
                final String why = reasonOf(err);
                ticker.post(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != startGen) {
                            kill(mp);
                            return;
                        }
                        if (mp == null) {
                            // المصدر فشل قبل ما الصوت يبدأ: البديل بنفس السورة/الآية والقارئ.
                            if (useBackup(index, why)) {
                                startCurrent();
                                return;
                            }
                            advance();
                            return;
                        }
                        attachPlayer(mp);
                    }
                });
            }
        }).start();
    }

    /** سبب مختصر للفشل يتكتب في السجل (نوع الاستثناء ورسالته لو موجودة). */
    static String reasonOf(Throwable t) {
        if (t == null) return "فشل التحضير";
        String m = t.getMessage();
        String s = t.getClass().getSimpleName();
        if (m != null && m.length() > 0) s = s + ": " + m;
        return s.length() > 90 ? s.substring(0, 90) : s;
    }

    /** القارئ اللي الجلسة دي بتشتغل بيه (قارئ المصحف أو قارئ الاستماع). */
    private QuranData.Reciter currentReciter(QuranData d) {
        if (d == null || !d.isLoaded()) return null;
        return d.reciter(sessionReciter != null && sessionReciter.length() > 0
                ? sessionReciter : new Prefs(this).getQuranPlayerReciter());
    }

    /**
     * رقم الآية اللي العنصر idx بيمثلها حسب خريطة الطابور نفسها — مفيش أي طرح.
     * بيرجع fallback لو الخريطة مش متظبطة (مسار قديم).
     */
    static int ayahForIndex(int[] map, int idx, int fallback) {
        if (map == null || idx < 0 || idx >= map.length) return fallback;
        return map[idx];
    }

    /** رقم الآية اللي العنصر idx بيمثلها (وضع السورة الكاملة = ١). */
    private int ayahOf(int idx) {
        if (singleFile) return 1;
        int a = firstAyah + idx - prepend;
        return a < 1 ? 1 : a;
    }

    /** وصف مختصر للعنصر الحالي في السجل: السورة والآية والقارئ. */
    private String whereOf(int idx) {
        return surahNo + ":" + ayahOf(idx) + " " + reciterName;
    }

    /** اسم المصدر اللي بيتجرّب دلوقتي للعنصر ده (الأساسي لو لسه ما اتحولش). */
    private String labelFor(int idx) {
        String l = srcLabel.get(idx);
        return l == null || l.length() == 0 ? SourceStats.PRIMARY : l;
    }

    /**
     * يحوّل العنصر {@code idx} للمصدر البديل اللي بعده (الأول ثم التاني…)، بنفس السورة
     * والآية ونفس القارئ — مفيش تبديل لقارئ تاني أبدًا. بيرجع false لو خلصت البدائل.
     */
    private boolean useBackup(int idx, String reason) {
        if (idx < 0 || idx >= urls.size()) return false;
        // ملف البسملة المنفصلة مش آية وليه بديله الخاص (001001).
        if (prepend == 1 && idx == 0) return false;
        QuranData d = QuranData.get();
        QuranData.Reciter rec = currentReciter(d);
        if (d == null || rec == null) return false;
        int k = srcIdx.containsKey(idx) ? srcIdx.get(idx) : 0;
        while (true) {
            k++;
            String u = d.backupUrl(rec, surahNo, ayahOf(idx), k - 1, singleFile);
            if (u == null) {
                if (k > 1) {
                    try {
                        AlarmLog.note(this, "الصوت: خلصت المصادر البديلة — " + whereOf(idx)
                                + " (" + reason + ")");
                    } catch (Throwable ignored) {
                    }
                }
                srcIdx.put(idx, k - 1);
                return false;
            }
            String label = d.backupLabel(rec, singleFile, k - 1);
            if (u.equals(urls.get(idx))) continue;
            srcIdx.put(idx, k);
            srcLabel.put(idx, label);
            urls.set(idx, u);
            try {
                AlarmLog.note(this, "الصوت: " + whereOf(idx) + " — الأساسي فشل (" + reason
                        + ")، بنشغّل البديل: " + label);
            } catch (Throwable ignored) {
            }
            return true;
        }
    }

    /** يركّب مشغل جاهز على الخيط الرئيسي ويربط كولباكاته. */
    /** package-private: التست بيستخدمها عشان يثبت إن التركيب بيقفل اللي قبله. */
    void attachPlayer(MediaPlayer mp) {
        // مشغّل قديم لسه مركّب؟ يتقفل الأول. قبل كده كان المرجع بيضيع من غير release
        // فالصوت القديم كان بيفضل شغال مع الجديد (سورتين مع بعض).
        if (player != null && player != mp) kill(player);
        attached.add(mp);
        player = mp;
        player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                // مشغّل اتلغى أو اتبدّل؟ ما يبدأش صوت خالص.
                if (mp != player) return;
                prepared = true;
                SourceStats.ok(labelFor(index));
                requestFocus();
                mp.start();
                playing = true;
                setVolume(duckedVolume);
                // تبديل القارئ: نرجع لنفس الثانية اللي كنا فيها في ملف السورة الكاملة.
                if (pendingSeekMs > 0 && singleFile) {
                    try {
                        int dur = mp.getDuration();
                        int to = dur > 0 ? Math.min(pendingSeekMs, dur) : pendingSeekMs;
                        mp.seekTo(to);
                        positionMs = to;
                    } catch (Throwable ignored) {
                    }
                }
                pendingSeekMs = 0;
                PlayTiming.mark(PlayTiming.PREPARED);
                ayahNo = ayahForIndex(urlAyah, index, firstAyah + index - prepend);
                prepareNext();
                publish();
            }
        });
        player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                // مشغّل مش هو الحالي (اتبدّل أو اتقفل): مايقدّمش الطابور.
                // من غير الحارس ده، وصول onCompletion متأخر من مشغّل قديم كان بيزوّد
                // index مرتين على الآية الواحدة، فالشاشة كانت تتنطّ آية ورا آية
                // (٤:١ ← ٤:٣ ← ٤:٥) والصوت يفضل متصل.
                if (mp != player) return;
                advance();
            }
        });
        player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer m, int what, int extra) {
                kill(m);
                if (player == m) player = null;
                // إعادة محاولة لنفس الآية مرة واحدة (الشبكة بتقطع ساعات)، وبعدها نعدّيها.
                // البسملة المنفصلة مش آية: لو فشلت بنعدّيها على طول من غير محاولة تانية.
                boolean basmalaFile = prepend == 1 && index == 0;
                if (basmalaFile && !basmalaFallbackTried) {
                    basmalaFallbackTried = true;
                    QuranData qd = QuranData.get();
                    QuranData.Reciter rec2 = qd == null ? null : qd.reciter(
                            sessionReciter != null && sessionReciter.length() > 0
                                    ? sessionReciter
                                    : new Prefs(QuranPlaybackService.this).getQuranPlayerReciter());
                    String fb = qd == null ? null : qd.basmalaFallbackUrl(rec2);
                    if (fb != null) {
                        urls.set(0, fb);
                        retries = 0;
                        startCurrent();
                        return true;
                    }
                }
                if (retries < 1 && !basmalaFile) {
                    retries++;
                    startCurrent();
                    return true;
                }
                retries = 0;
                // المصدر الأساسي فشل: البديل الأول وبعده التاني، بنفس السورة/الآية والقارئ.
                if (useBackup(index, "خطأ مشغّل " + what + "/" + extra)) {
                    retries = 1;   // كل بديل بياخد محاولة واحدة، مش محاولة زيادة
                    startCurrent();
                    return true;
                }
                // خطأ في آية: التخطي مسموح بحدود. اللف المتسلسل (آية ورا آية وسورة ورا
                // سورة) هو اللي خلّى المستخدم يشوف «عمال يقلب السور ومفيش حاجة شغالة»،
                // فبعد فشل متتالي بنقف ونقول السبب بدل ما نلف.
                consecutiveFailures++;
                if (shouldStopAfterFailure(consecutiveFailures, hasAyahSource())) {
                    failNoSource("خطأ مشغّل " + what + "/" + extra);
                    return true;
                }
                advance(false);
                return true;
            }
        });
        prepared = false;
        final int watchGen = startGen;
        final MediaPlayer watch = mp;
        ticker.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (watchGen != startGen || player != watch || prepared) return;
                // الصوت مش بيبدأ خالص: نقفل المشغّل ونجرّب البديل بنفس السورة/الآية.
                kill(watch);
                if (player == watch) player = null;
                if (useBackup(index, "مهلة " + (PREPARE_TIMEOUT_MS / 1000)
                        + " ثانية من غير تشغيل")) {
                    retries = 1;
                    startCurrent();
                } else {
                    consecutiveFailures++;
                    if (shouldStopAfterFailure(consecutiveFailures, hasAyahSource())) {
                        failNoSource("مهلة " + (PREPARE_TIMEOUT_MS / 1000) + " ثانية");
                    } else {
                        advance(false);
                    }
                }
            }
        }, PREPARE_TIMEOUT_MS);
        mp.prepareAsync();
    }

    /**
     * يجهّز الآية اللي بعدها في مشغّل تاني من غير ما يوصله بالمشغّل الحالي.
     * الوصل بـsetNextMediaPlayer كان بيخلي أندرويد ينقل للآية الجاية لوحده من غير ما
     * onCompletion يتنادى، فالتظليل كان بيقف على الآية القديمة والصوت بيكمل.
     * دلوقتي التقدّم كله من مكان واحد: onCompletion ← advance().
     */
    private void prepareNext() {
        if (index + 1 >= urls.size()) return;
        warmAhead();
        releaseNext();
        try {
            next = create(localOr(urls.get(index + 1)));
            nextPrepared = false;
            next.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    nextPrepared = true;
                }
            });
            next.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    // الآية اللي بعد كده مش جاهزة: بنسيطها، وهنتبنيها من جديد وقتها.
                    releaseNext();
                    return true;
                }
            });
            next.prepareAsync();
        } catch (Throwable ignored) {
            releaseNext();
        }
    }

    /**
     * تسخين اتصال الآية اللي بعد الجاية (DNS + TLS + أول كيلوبايتات) على خيط لوحده.
     * على المصادر البطيئة (archive.org) العقدة بتسبايك لثواني، والاتصال السخن بيقلل
     * الفجوة بين الآيات. بيتعمل للمصادر البطيئة بس عشان ما نضاعفش الطلبات.
     */
    private void warmAhead() {
        if (!resolvePerSession) return;
        final int i = index + 2;
        if (i >= urls.size()) return;
        final String u = urls.get(i);
        if (u == null || !u.startsWith("http")) return;
        final String one = index + 1 < urls.size() ? urls.get(index + 1) : null;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                // المخزن المحلي الأول: الآية اللي بعدها واللي بعد الجاية على الجهاز،
                // فسبايك العقدة مش بيبان كفجوة مسموعة.
                AyahCache.fetch(QuranPlaybackService.this, one);
                AyahCache.fetch(QuranPlaybackService.this, u);
                java.net.HttpURLConnection c = null;
                try {
                    c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
                    c.setConnectTimeout(6000);
                    c.setReadTimeout(6000);
                    c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("Range", "bytes=0-16383");
                    c.getResponseCode();
                    java.io.InputStream in = c.getInputStream();
                    if (in != null) {
                        byte[] buf = new byte[4096];
                        in.read(buf);
                        in.close();
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (c != null) {
                        try { c.disconnect(); } catch (Throwable ignored) { }
                    }
                }
            }
        }, "quran-warm");
        t.setDaemon(true);
        t.start();
    }

    /** لو الآية محفوظة في المخزن المحلي نستخدمها، وإلا الرابط زي ما هو. */
    private String localOr(String url) {
        try {
            java.io.File f = AyahCache.get(this, url);
            if (f != null && f.length() > 0) return f.getPath();
        } catch (Throwable ignored) {
        }
        return url;
    }

    private void releaseNext() {
        nextPrepared = false;
        if (next != null) {
            kill(next);
            next = null;
        }
    }

    /** القارئ الحالي (للجلسة أو من الإعدادات). */
    private QuranData.Reciter currentReciter() {
        QuranData qd = QuranData.get();
        if (qd == null) return null;
        return qd.reciter(sessionReciter != null && sessionReciter.length() > 0
                ? sessionReciter : new Prefs(this).getQuranPlayerReciter());
    }

    /**
     * قرار الوقفة بعد فشل: ٣ إخفاقات متتالية من غير صوت، أو قارئ مالوش أي مصدر آية بآية.
     * (دالة نقية عشان تتقاس من غير تشغيل الخدمة.)
     */
    static boolean shouldStopAfterFailure(int consecutiveFailures, boolean hasAyahSource) {
        return consecutiveFailures >= 3 || !hasAyahSource;
    }

    /** فيه مصدر آية بآية للقارئ ده؟ (الاحتياطي في backup_sources.json) */
    boolean hasAyahSource() {
        try {
            QuranData.Reciter r = currentReciter();
            if (r == null) return false;
            if (r.ayahBackups != null && !r.ayahBackups.isEmpty()) return true;
            return r.base != null && r.base.length() > 0;
        } catch (Throwable t) {
            return true;   // مش متأكدين: مانوقفش التشغيل بسبب فحص فشل
        }
    }

    /**
     * كل المصادر فشلت: وقفة واضحة بدل اللف على الآيات والسور.
     * إشعار فيه «إعادة المحاولة» و«تغيير القارئ»، والتشغيل بيقف مكانه.
     */
    void failNoSource(String reason) {
        try {
            lastFailSurah = surahNo;
            lastFailAyah = Math.max(1, firstAyah + index - prepend);
            android.util.Log.w("QuranPlayback", "مفيش مصدر صوت: " + reason
                    + " — " + lastFailSurah + ":" + lastFailAyah);
        } catch (Throwable ignored) {
        }
        playing = false;
        completed = false;
        active = false;
        releasePlayers();
        publish();
        try {
            QuranData.Reciter r = currentReciter();
            Notifications.showQuranNoSource(this, r == null ? "" : r.name,
                    lastFailSurah, lastFailAyah,
                    sessionReciter != null && sessionReciter.length() > 0
                            ? sessionReciter : new Prefs(this).getQuranPlayerReciter());
        } catch (Throwable ignored) {
        }
        stopSelf();
    }

    private void advance() {
        advance(true);
    }

    /**
     * يعدّي للآية اللي بعدها. لو خلص طابور السورة و{@code chain} مفعّل بيكمّل على أول آية
     * في السورة اللي بعدها (يعني الصفحة اللي بعدها) من غير توقف، وبيقف بس عند ١١٤:٦.
     */
    private void advance(boolean chain) {
        int kind = stepKind(index, urls.size(), surahNo, firstAyah + index - prepend, endSurah, endAyah, chain);
        if (kind == STEP_CHAIN) {
            int[] nx = nextStart(surahNo);
            if (nx != null) {
                startSurah(nx[0], nx[1]);
                return;
            }
        }
        if (kind != STEP_ADVANCE) {
            // طابور استماع: نكمّل على السورة اللي بعده لحد آخر الطابور.
            int nxPos = playlistNext(playlist, playlistPos);
            if (nxPos >= 0) {
                playlistPos = nxPos;
                startSurah(playlist[nxPos], 1);
                return;
            }
            // تشغيل متواصل (اختياري): سورة واحدة من المصحف تكمّل للي بعدها. بيقف عند ١١٤.
            if (chain && endSurah <= 0 && surahNo < 114
                    && new Prefs(QuranPlaybackService.this).isQuranContinuous()) {
                startSurah(surahNo + 1, 1);
                return;
            }
            // آخر آية في الصفحة (أو آخر المصحف): التشغيل يقف هنا ومش بيكمّل لسورة تانية.
            completed = true;
            playing = false;
            publish();
            if (reachedPageEnd(endSurah, endAyah, surahNo,
                    ayahForIndex(urlAyah, index, firstAyah + index - prepend))) stopSelf();
            return;
        }
        index++;
        retries = 0;
        MediaPlayer promoted = next;
        boolean ready = nextPrepared;
        next = null;
        nextPrepared = false;
        if (player != null) {
            kill(player);
            player = null;
        }
        // رقم الآية بيتغيّر في onPrepared بس، عشان التظليل يفضل على الآية اللي شغالة فعلاً.
        if (promoted != null && canPromote(true, ready)) {
            player = promoted;
            attached.add(promoted);
            player.setOnPreparedListener(null);
            // المشغّل اللي جاي من التجهيز المسبق كان متسجل عليه onPrepared/onError بس،
            // فكان بيقرا الآية ويسكت: مفيش onCompletion يعني مفيش تقدّم. ده سبب التوقف
            // بعد آيتين: الأولى من startCurrent، والتانية من الترقية، وبعدها سكوت.
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    if (mp != player) return;   // نفس الحارس: تقدّم واحد لكل آية
                    advance();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer m, int what, int extra) {
                    kill(m);
                    if (player == m) player = null;
                    startCurrent();
                    return true;
                }
            });
            try {
                player.start();
                playing = true;
                ayahNo = ayahForIndex(urlAyah, index, firstAyah + index - prepend);
                prepareNext();
                publish();
                return;
            } catch (Throwable t) {
                kill(promoted);
                player = null;
            }
        } else if (promoted != null) {
            kill(promoted);
        }
        startCurrent();
    }

    // ===== تركيز الصوت: التطبيق بياخد الصوت لنفسه، ولو مكالمة جت بيسكت، وبعدها بيكمّل =====
    private android.media.AudioFocusRequest focusRequest;
    private boolean focusHeld;
    private boolean pausedByFocus;
    private float duckedVolume = 1f;

    private final android.media.AudioManager.OnAudioFocusChangeListener focusListener =
            new android.media.AudioManager.OnAudioFocusChangeListener() {
                @Override
                public void onAudioFocusChange(int change) {
                    if (change == android.media.AudioManager.AUDIOFOCUS_LOSS) {
                        pausedByFocus = false;
                        if (playing) {
                            pause();
                            publish();
                        }
                        abandonFocus();
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        if (playing) {
                            pausedByFocus = true;
                            pause();
                            publish();
                        }
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                        duckedVolume = 0.2f;
                        setVolume(duckedVolume);
                    } else if (change == android.media.AudioManager.AUDIOFOCUS_GAIN) {
                        duckedVolume = 1f;
                        setVolume(1f);
                        if (pausedByFocus) {
                            pausedByFocus = false;
                            resume();
                            publish();
                        }
                    }
                }
            };

    private void setVolume(float v) {
        if (player == null) return;
        try {
            player.setVolume(v, v);
        } catch (Throwable ignored) {
        }
    }

    /** بياخد الصوت قبل ما نبدأ التشغيل. من غير كده الأغاني والمكالمات بتشتغل فوق القرآن. */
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
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build())
                        .setOnAudioFocusChangeListener(focusListener)
                        .build();
                am.requestAudioFocus(focusRequest);
            } else {
                am.requestAudioFocus(focusListener,
                        android.media.AudioManager.STREAM_MUSIC,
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
        pausedByFocus = false;
    }

    private void pause() {
        if (player != null && playing) {
            try {
                player.pause();
            } catch (Throwable ignored) {
            }
        }
        playing = false;
    }

    private void resume() {
        requestFocus();
        if (player != null) {
            try {
                if (completed) {
                    index = 0;
                    completed = false;
                    releasePlayers();
                    startCurrent();
                    return;
                }
                player.start();
                playing = true;
            } catch (Throwable ignored) {
            }
        } else {
            startSurah(surahNo, Math.max(1, ayahNo));
        }
    }

    private void releasePlayers() {
        if (next != null) {
            kill(next);
            next = null;
        }
        if (player != null) {
            kill(player);
            player = null;
        }
        // أي مشغّل لسه حيّ (اتسرّب من مسار تاني) بيتقفل هنا كمان — عشان «إنهاء» تنهي فعلاً.
        for (MediaPlayer leftover : new java.util.ArrayList<MediaPlayer>(live)) {
            kill(leftover);
        }
    }

    private int position() {
        try {
            return player != null ? player.getCurrentPosition() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private int duration() {
        try {
            return player != null ? player.getDuration() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    private void publish() {
        // الموضع والمدة بيتحدّثوا قبل أي بوابة: الشاشة بتقراهم للشريط.
        positionMs = position();
        durationMs = duration();
        // أول تقدّم فعلي في الوضع = الصوت بدأ. بنسجّل الطوابع مرة واحدة لكل تشغيل.
        if (playing && positionMs > 0 && !timingSaved) {
            PlayTiming.mark(PlayTiming.PLAYING);
            PlayTiming.save(this);
            timingSaved = true;
        }
        if (session == null) return;
        PlaybackState.Builder b = new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        position(), playing ? 1f : 0f);
        session.setPlaybackState(b.build());
        session.setMetadata(new android.media.MediaMetadata.Builder()
                .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, "سورة " + surahName)
                .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, reciterName)
                .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, duration())
                .build());
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIF_ID, buildNotification());
    }

    private Notification buildNotification() {
        PendingIntent toggle = PendingIntent.getService(this, 1,
                new Intent(this, QuranPlaybackService.class).setAction(ACTION_TOGGLE), piFlags());
        PendingIntent nextPi = PendingIntent.getService(this, 2,
                new Intent(this, QuranPlaybackService.class).setAction(ACTION_NEXT), piFlags());
        PendingIntent prevPi = PendingIntent.getService(this, 3,
                new Intent(this, QuranPlaybackService.class).setAction(ACTION_PREV), piFlags());
        PendingIntent stopPi = PendingIntent.getService(this, 5,
                new Intent(this, QuranPlaybackService.class).setAction(ACTION_STOP), piFlags());
        int notifPage = MushafActivity.pageForAyah(this, surahNo, ayahNo);
        if (notifPage <= 0) notifPage = 1;
        PendingIntent open = PendingIntent.getActivity(this, 4,
                new Intent(this, MushafActivity.class)
                        .putExtra(MushafActivity.EXTRA_PAGE, notifPage), piFlags());

        Notification.MediaStyle style = new Notification.MediaStyle()
                .setMediaSession(session.getSessionToken())
                .setShowActionsInCompactView(0, 1, 2);

        return new Notification.Builder(this, Notifications.CHANNEL_PLAYBACK)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("سورة " + surahName)
                .setContentText(reciterName + " · آية " + Text.num(ayahNo))
                .setContentIntent(open)
                .setStyle(style)
                .setOngoing(playing)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous, "السابق", prevPi).build())
                .addAction(new Notification.Action.Builder(
                        playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? "إيقاف" : "تشغيل", toggle).build())
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next, "التالي", nextPi).build())
                // زرار إيقاف نهائي: بيقفل الخدمة ويحرّر المشغّل. كان ناقص، وده اللي كان
                // بيخلي الصوت يفضل شغال من غير طريقة لإيقافه من الإشعار.
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_delete, "إنهاء", stopPi).build())
                .build();
    }

    private int piFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return flags;
    }

    /**
     * المستخدم شال التطبيق من قايمة الحديثة.
     * آية بآية من المصحف: يقف (ده اللي كان بيفضل شغال من غير طريقة لإيقافه).
     * الاستماع: بيكمّل زي ما هو — المالك طلب إن الاستماع ما يقفش لما يسيب التطبيق.
     */
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (readingMode) {
            AlarmLog.note(this, "القرآن (آية بآية): التطبيق اتشال من الحديثة — بنوقف التشغيل");
            releasePlayers();
            active = false;
            playing = false;
            abandonFocus();
            stopSelf();
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        active = false;
        playing = false;
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        abandonFocus();
        releasePlayers();
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        try {
            if (SourceStats.hadFailover()) {
                AlarmLog.note(this, "الصوت: حصيلة المصادر — " + SourceStats.summary());
            }
        } catch (Throwable ignored) {
        }
        SourceStats.flush(this);
        ticker.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
