package com.store.iman;

import android.app.Notification;
import android.graphics.Bitmap;
import android.util.LruCache;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import java.util.TimeZone;

/** إشعارات الأذان والإقامة والسحور. */
public class Notifications {

    public static final String CHANNEL_DEFAULT_ADHAN = "adhan_v4_default";
    /**
     * قناة الإقامة. الرقم بيتغيّر مع كل تعديل في إعداداتها: أندرويد بيثبّت القناة
     * أول ما تتعمل، فأي قناة اتعملت بصوت فاضي أو أهمية واطية بتفضل مقفولة للأبد
     * على جهاز المستخدم مهما عدّلنا في الكود. v4 = أول نسخة بعد بلاغ «الإقامة مش بتشتغل».
     */
    public static final String CHANNEL_IQAMA = "iqama_v5";
    public static final String CHANNEL_SUHOOR = "suhoor";
    public static final String CHANNEL_SUNRISE = "sunrise_v2";
    public static final String CHANNEL_SUNRISE_TONE = "sunrise_tone_v2";
    public static final String CHANNEL_PLAYBACK = "playback";
    /**
     * قناة التنبيه نفسه (الأذان/الإقامة/الشروق/السحور) وقت التشغيل: أهمية عالية عشان النظام
     * يسمح بشاشة ملء الشاشة، وساكتة عشان الصوت جاي من المشغّل نفسه ومش عايزين صوتين.
     * لازم قناة جديدة بالاسم: أهمية القناة مبتتغيّرش بعد إنشائها.
     */
    public static final String CHANNEL_ALERT = "adhan_alert_v1";
    /**
     * قناة الخدمة الأمامية للتنبيهات: أهمية عالية، **ساكتة بقصد**، والصوت كله من المشغل.
     * (نفس نمط Fossify Clock: القناة صوتها null والصوت بيتشغّل بـMediaPlayer.)
     */
    public static final String CHANNEL_ALERT_V6 = "alert_v6";
    /** إشعار تقدّم تنزيل التحديث — هادي وبلا صوت. */
    public static final String CHANNEL_UPDATE_PROGRESS = "update_progress";
    /** «التحديث جاهز — دوس للتسطيب». */
    public static final String CHANNEL_UPDATE_READY = "update_ready";

    public static final int ID_ADHAN = 1001;
    public static final int ID_IQAMA = 1002;
    public static final int ID_SUHOOR = 1003;
    public static final int ID_SUNRISE = 1004;
    public static final int ID_FASTING = 1005;
    /** إشعار إن منبهات التطبيق بتتلغي من النظام أكتر من مرة. */
    public static final int ID_SCHEDULE_DROP = 4244;
    /** إشعار «أذّن بديل» — ساكت، عشان ما يقطعش الأذان اللي شغال. */
    public static final int ID_ADHAN_SUBSTITUTE = 4245;
    public static final String CHANNEL_FASTING = "fasting";
    /** تنبيه المناسبة الإسلامية في الليلة اللي قبلها. */
    public static final String CHANNEL_OCCASION = "occasions_v1";
    public static final int ID_OCCASION = 1007;
    public static final String CHANNEL_DAILY = "daily_verse_v1";
    /** قناة مستقلة لأذكار الصباح والمساء: أهمية عادية وصوت إشعار عادي. */
    public static final String CHANNEL_ADHKAR = "adhkar_morning_evening_v1";
    public static final int ID_DAILY = 1006;

    private static final String EXTRA_ADHAN_ID = "adhan_id";

    public static final String KIND_ADHAN = "adhan";
    public static final String KIND_IQAMA = "iqama";
    public static final String KIND_SUNRISE = "sunrise";
    public static final String KIND_SUHOOR = "suhoor";
    public static final String KIND_ADHKAR = "adhkar";
    public static final String KIND_PRAYER_ADHKAR = "prayer_adhkar";

    /** السطر اللي بيتقال في الإقامة. */
    public static final String IQAMA_LINE = "قد قامت الصلاة";

    /** نص آية الشروق: الزمر ٦٩، بنفس نص المصحف المضمّن في التطبيق. */
    public static final String AYAH_SUNRISE =
            "وَأَشْرَقَتِ ٱلْأَرْضُ بِنُورِ رَبِّهَا وَوُضِعَ ٱلْكِتَٰبُ وَجِا۟ىٓءَ بِٱلنَّبِيِّـۧنَ وَٱلشُّهَدَآءِ "
            + "وَقُضِىَ بَيْنَهُم بِٱلْحَقِّ وَهُمْ لَا يُظْلَمُونَ";

    public static String channelFor(Context context, String adhanId) {
        // قناة الإشعار بتتحفظ بإعداداتها للأبد، فأي تغيير في مصدر الصوت لازم قناة جديدة.
        // عشان كده الاسم فيه إصدار + بصمة قصيرة لمصدر الصوت الفعلي.
        String base = AdhanCatalog.isBundled(context, adhanId) ? "adhan_v5_" + adhanId : "adhan_v5_default";
        return base + "_" + soundTag(adhanSound(context, adhanId));
    }

    /** بصمة قصيرة لمصدر الصوت، عشان القناة تتغير لو المصدر اتغير (وإلا هتفضل ساكتة للأبد). */
    static String soundTag(Uri sound) {
        if (sound == null) return "none";
        String s = sound.toString();
        return Integer.toHexString(s.hashCode());
    }

    /** قنوات التحديث: واحدة هادية للتقدّم وواحدة مهمة لما التنزيل يخلص. آمنة للتكرار. */
    public static void ensureUpdateChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL_UPDATE_PROGRESS) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_UPDATE_PROGRESS,
                    "تنزيل التحديث", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_UPDATE_READY) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_UPDATE_READY,
                    "التحديث جاهز", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
    }

    /** ينشئ قنوات الإشعارات (أندرويد ٨+). آمن للاستدعاء المتكرر. */
    public static void ensureChannels(Context context, String adhanId) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        String adhanChannel = channelFor(context, adhanId);
        // قنوات الأذان القديمة بتتمسح (v1..v4 وأي نسخة بمصدر صوت قديم) عشان مايفضلش
        // على الجهاز قناة ساكتة أو بصوت غلط المستخدم شايفها في الإعدادات.
        for (NotificationChannel old : nm.getNotificationChannels()) {
            String id = old == null ? null : old.getId();
            if (id == null || !id.startsWith("adhan_v")) continue;
            if (id.equals(adhanChannel)) continue;
            nm.deleteNotificationChannel(id);
        }
        if (nm.getNotificationChannel(adhanChannel) == null) {
            NotificationChannel ch = new NotificationChannel(adhanChannel, "الأذان", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("صوت الأذان عند دخول وقت الصلاة");
            // الصوت الأساسي من مشغل الخدمة (MediaPlayer على STREAM_ALARM) والإشعار العادي
            // بيطلع على قناة ساكتة. صوت القناة ده احتياطي: لو المشغل فشل، الإشعار المسموع
            // بيطلع على القناة دي وبيسمّع الأذان بدل السكوت.
            ch.setSound(adhanSound(context, adhanId), alarmAudioAttributes());
            ch.enableVibration(true);
            ch.setShowBadge(true);
            nm.createNotificationChannel(ch);
        }

        // قنوات الإقامة القديمة بتتمسح كلها (v1/v2/v3 وأي نسخة بصوت تاني)، عشان مايفضلش
        // على الجهاز قناة ساكتة المستخدم شايفها في الإعدادات.
        String iqamaId = iqamaChannel(context);
        for (NotificationChannel old : nm.getNotificationChannels()) {
            String id = old == null ? null : old.getId();
            if (id == null || !id.startsWith("iqama")) continue;
            if (id.equals(iqamaId)) continue;
            nm.deleteNotificationChannel(id);
        }
        if (nm.getNotificationChannel(iqamaId) == null) {
            NotificationChannel ch = new NotificationChannel(iqamaId, "الإقامة", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("صوت الإقامة وإشعارها بعد الأذان");
            ch.setSound(iqamaSound(context), alarmAudioAttributes());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }

        if (nm.getNotificationChannel(CHANNEL_DAILY) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_DAILY, "آية وحديث اليوم",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("آية وحديث بيتغيروا كل يوم");
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_ADHKAR) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ADHKAR, "أذكار الصباح والمساء",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("تذكير بأذكار الصباح بعد الفجر وأذكار المساء بعد العصر");
            ch.setSound(notificationSound(), notificationAudioAttributes());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_FASTING) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_FASTING, "تذكير الصيام", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه ليلة صيام الاثنين والخميس والأيام البيض");
            ch.setSound(defaultSound(), alarmAudioAttributes());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }

        if (nm.getNotificationChannel("sunrise") != null) nm.deleteNotificationChannel("sunrise");

        if (nm.getNotificationChannel(CHANNEL_OCCASION) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_OCCASION, "المناسبات الإسلامية",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه بالمناسبة الإسلامية في الليلة اللي قبلها");
            ch.setSound(notificationSound(), notificationAudioAttributes());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_PLAYBACK) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_PLAYBACK, "تشغيل الصوت", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("إشعار وقت تشغيل الأذان والإقامة وتلاوة الشروق");
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }

        if (nm.getNotificationChannel(CHANNEL_ALERT_V6) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ALERT_V6, "تنبيهات الصلاة",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("أذان وإقامة وشروق وسحور — الصوت من المشغل");
            ch.setSound(null, null);
            ch.setBypassDnd(true);
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CHANNEL_ALERT) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ALERT, "شاشة الأذان", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه الأذان والإقامة والشروق والسحور وقت تشغيله — بيفتح شاشة التنبيه");
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }

        if (nm.getNotificationChannel(CHANNEL_SUNRISE) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_SUNRISE, "الشروق", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تلاوة آية الشروق عند شروق الشمس");
            ch.setSound(rawSound(context, "sunrise_039069"), alarmAudioAttributes());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }

        if (nm.getNotificationChannel(CHANNEL_SUNRISE_TONE) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_SUNRISE_TONE, "الشروق (نغمة)", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه الشروق بنغمة التنبيه الافتراضية");
            ch.setSound(defaultSound(), alarmAudioAttributes());
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }

        // قناة السحور: لكل صوت مسحراتي قناة مستقلة، عشان تغيير الصوت يشتغل من غير ما نلمس إعدادات المستخدم القديمة.
        String suhoorId = new Prefs(context).getSuhoorSound();
        String suhoorChannel = CHANNEL_SUHOOR + "_" + suhoorId;
        if (nm.getNotificationChannel(suhoorChannel) == null) {
            NotificationChannel ch = new NotificationChannel(suhoorChannel, "السحور", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه السحور قبل الفجر");
            int raw = SuhoorCatalog.rawId(context, suhoorId);
            if (raw != 0) {
                ch.setSound(android.net.Uri.parse("android.resource://" + context.getPackageName() + "/" + raw), alarmAudioAttributes());
            } else {
                ch.setSound(defaultSound(), alarmAudioAttributes());
            }
            ch.enableVibration(true);
            nm.createNotificationChannel(ch);
        }
    }

    /** قناة إشعار السحور حسب الصوت المختار. */
    public static String suhoorChannel(Context context) {
        return CHANNEL_SUHOOR + "_" + new Prefs(context).getSuhoorSound();
    }

    /** قناة إشعار الشروق حسب اختيار المستخدم: تلاوة أو نغمة. */
    public static String sunriseChannel(Context context) {
        return new Prefs(context).isSunriseTone() ? CHANNEL_SUNRISE_TONE : CHANNEL_SUNRISE;
    }

    public static void showAdhan(Context context, String prayerName, long timeMillis, String adhanId) {
        ensureChannels(context, adhanId);
        String channel = channelFor(context, adhanId);
        Notification.Builder b = builder(context, channel);
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("الأذان، " + prayerName)
                .setContentText("حان وقت صلاة " + prayerName + "، " + Text.time(timeMillis, TimeZone.getDefault()))
                .setStyle(new Notification.BigTextStyle().bigText(
                        "حان وقت صلاة " + prayerName + "، " + Text.time(timeMillis, TimeZone.getDefault())))
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(contentIntent(context));
        applyPreO(context, b, adhanSound(context, adhanId));
        notify(context, ID_ADHAN, b);
    }

    public static void showIqama(Context context, String prayerName, long timeMillis) {
        ensureChannels(context, AdhanCatalog.DEFAULT_ID);
        Notification.Builder b = builder(context, iqamaChannel(context));
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("قد قامت الصلاة")
                .setContentText(prayerName + "، " + Text.time(timeMillis, TimeZone.getDefault()))
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(contentIntent(context));
        applyPreO(context, b, iqamaSound(context));
        notify(context, ID_IQAMA, b);
    }

    /** true لو الإشعار طلع فعلاً؛ false معناها إن النداء فشل ومحتاج يفك الحجز. */
    public static boolean showSuhoor(Context context, long fajrMillis) {
        try {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, suhoorChannel(context));
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("تنبيه السحور")
                    .setContentText("باقي وقت للسحور حتى الفجر، الفجر " + Text.time(fajrMillis, TimeZone.getDefault()))
                    .setCategory(Notification.CATEGORY_ALARM);
            applyPreO(context, b, defaultSound());
            decorateAlert(context, b, KIND_SUHOOR, PrayerTimes.FAJR, System.currentTimeMillis(), true);
            notify(context, ID_SUHOOR, b);
            return true;
        } catch (Throwable t) {
            AlarmLog.note(context, "تنبيه السحور فشل: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** قناة تنبيه «اقتربت الصلاة»: ظاهرة ومن غير صوت (قرار الصوت لسه عند المالك). */
    public static final String CHANNEL_PRE_ADHAN = "pre_adhan_v1";
    private static final int ID_PRE_ADHAN = 6101;

    /**
     * «اقتربت صلاة الفجر» — تنبيه تحضيري قبل الأذان بخمس دقايق.
     * إشعار بس: مفيش صوت، عشان ما يتلخبطش مع الأذان نفسه.
     */
    public static boolean showPreAdhan(Context context, int prayer, long atMillis) {
        try {
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && nm.getNotificationChannel(CHANNEL_PRE_ADHAN) == null) {
                // IMPORTANCE_LOW = ساكت بالكامل: مفيش صوت ولا اهتزاز ولا بانر ولا توليع شاشة.
                // المنبه نفسه (setAlarmClock) هو اللي بيصحّي الجهاز، مش الإشعار.
                NotificationChannel ch = new NotificationChannel(CHANNEL_PRE_ADHAN,
                        "اقتربت الصلاة", NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("تنبيه ساكت قبل الأذان بخمس دقايق");
                ch.setSound(null, null);
                ch.enableVibration(false);
                ch.setShowBadge(false);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
            }
            int idx = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, prayer));
            String name = PrayerTimes.NAMES[idx];
            String when = atMillis > 0L
                    ? "الأذان " + Text.time(atMillis, TimeZone.getDefault()) : "";
            Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(context, CHANNEL_PRE_ADHAN)
                    : new Notification.Builder(context);
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("اقتربت صلاة " + name)
                    .setContentText(when.isEmpty()
                            ? "باقي ٥ دقايق على الأذان" : when + " — باقي ٥ دقايق")
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent(context));
            return deliver(context, ID_PRE_ADHAN, b.build());
        } catch (Throwable t) {
            AlarmLog.note(context, "تنبيه ما قبل الأذان فشل: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** إشعار الشروق: العنوان «الشروق» ونصه آية الزمر ٦٩، وصوته تلاوة العفاسي. */
    public static void showSunrise(Context context, long timeMillis) {
        post(context, KIND_SUNRISE, PrayerTimes.FAJR, timeMillis, AdhanCatalog.DEFAULT_ID, false);
    }

    /**
     * إشعار الفوات المسموع: بيطلع على قناة النوع نفسها (مسموعة، فيها صوت الأذان/الإقامة)
     * مش على القناة الساكتة alert_v6، وفيه زرار «تشغيل الآن» اللي بيشغّل الصوت الكامل.
     * السكوت على صلاة فاتت ممنوع، حتى لو التأخير عدّى نافذة الضرب.
     */
    public static boolean showMissed(Context context, String kind, int prayer, long timeMillis,
                                     String adhanId) {
        try {
            ensureChannels(context, adhanId);
            String channel = KIND_IQAMA.equals(kind) ? iqamaChannel(context)
                    : KIND_SUNRISE.equals(kind) ? sunriseChannel(context)
                    : KIND_SUHOOR.equals(kind) ? suhoorChannel(context)
                    : channelFor(context, adhanId);
            int idx = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, prayer));
            String name = PrayerTimes.NAMES[idx];
            String label = KIND_IQAMA.equals(kind) ? "إقامة " + name
                    : KIND_SUNRISE.equals(kind) ? "الشروق"
                    : KIND_SUHOOR.equals(kind) ? "السحور"
                    : "أذان " + name;
            String at = Text.time(timeMillis, TimeZone.getDefault());
            String body = "الموعد كان " + at + " والتنبيه ماضربش. اضغط «تشغيل الآن» تسمعه كامل.";
            Notification.Builder b = builder(context, channel);
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("فات " + label)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent(context))
                    .addAction(android.R.drawable.ic_media_play, "تشغيل الآن",
                            playNowPendingIntent(context, kind, prayer, timeMillis, adhanId));
            return deliver(context, idFor(kind), b.build());
        } catch (Throwable t) {
            AlarmLog.note(context, "إشعار الفوات فشل: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** قناة إشعار «مفيش مصدر صوت»: ظاهرة، من غير صوت يقطع حاجة. */
    public static final String CHANNEL_QURAN_SOURCE = "quran_source_v1";

    /**
     * مفيش مصدر صوت للقارئ ده: وقفة واضحة بدل ما التطبيق يقلب آيات وسور.
     * زرارين: «إعادة المحاولة» (نفس السورة/الآية) و«تغيير القارئ» (شاشة القرّاء).
     */
    public static boolean showQuranNoSource(Context context, String reciterName,
                                            int surah, int ayah, String reciterId) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationManager nm = (NotificationManager)
                        context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && nm.getNotificationChannel(CHANNEL_QURAN_SOURCE) == null) {
                    NotificationChannel ch = new NotificationChannel(CHANNEL_QURAN_SOURCE,
                            "مصدر صوت القرآن", NotificationManager.IMPORTANCE_DEFAULT);
                    ch.setSound(null, null);
                    ch.setShowBadge(true);
                    nm.createNotificationChannel(ch);
                }
            }
            String who = reciterName == null || reciterName.isEmpty() ? "القارئ" : reciterName;
            String body = "مفيش مصدر صوت لـ" + who + " دلوقتي. جرّب تاني أو اختار قارئ تاني.";
            Notification.Builder b = builder(context, CHANNEL_QURAN_SOURCE);
            b.setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle("مفيش مصدر صوت للقارئ ده")
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent(context));

            Intent retry = new Intent(context, QuranPlaybackService.class)
                    .setAction(QuranPlaybackService.ACTION_PLAY)
                    .putExtra(QuranPlaybackService.EXTRA_RECITER, reciterId == null ? "" : reciterId)
                    .putExtra(QuranPlaybackService.EXTRA_SURAH, Math.max(1, surah))
                    .putExtra(QuranPlaybackService.EXTRA_AYAH, Math.max(1, ayah))
                    .putExtra(QuranPlaybackService.EXTRA_END_SURAH, 0)
                    .putExtra(QuranPlaybackService.EXTRA_END_AYAH, 0);
            b.addAction(android.R.drawable.ic_menu_rotate, "إعادة المحاولة",
                    PendingIntent.getService(context, 810, retry, pendingFlags()));

            Intent pick = new Intent(context, RecitersActivity.class);
            pick.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            b.addAction(android.R.drawable.ic_menu_sort_by_size, "تغيير القارئ",
                    PendingIntent.getActivity(context, 811, pick, pendingFlags()));

            return deliver(context, ID_QURAN_NO_SOURCE, b.build());
        } catch (Throwable t) {
            AlarmLog.note(context, "إشعار مفيش مصدر صوت فشل: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** إشعار واضح إن النظام رافض يجدول منبهات التطبيق، وفيه الخطوة اللي تصلّحها. */
    public static void showAlarmBlocked(Context context) {
        try {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, CHANNEL_PLAYBACK);
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("الأذان مش هيشتغل")
                    .setContentText("فعّل «المنبهات والتذكيرات» لتطبيق إيمان من إعدادات الجهاز.")
                    .setStyle(new Notification.BigTextStyle().bigText(
                            "النظام رافض يجدول منبهات إيمان، فالأذان مش هيصحّي. افتح الإعدادات ← "
                                    + "التطبيقات ← إيمان ← الصلاحيات الخاصة ← المنبهات والتذكيرات، وفعّلها."))
                    .setCategory(Notification.CATEGORY_ERROR)
                    .setAutoCancel(true)
                    .setContentIntent(exactAlarmSettingsIntent(context));
            notify(context, 4242, b);
        } catch (Throwable ignored) {
        }
    }

    /**
     * الضغط على إشعار «الأذان مش هيشتغل» بيفتح شاشة صلاحية المنبهات الدقيقة نفسها
     * (مش الشاشة الرئيسية) — عشان المستخدم يفعّلها في خطوة واحدة.
     */
    private static PendingIntent exactAlarmSettingsIntent(Context context) {
        Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:" + context.getPackageName()));
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 4243, i, pendingFlags());
    }

    /**
     * يلغي إشعار «الأذان مش هيشتغل» — بيتنادى كل مرة نتأكد إن الصلاحية **مفتوحة**،
     * عشان الإشعار ما يفضلش معلّق بعد ما المستخدم يفعّلها (كان بيفضل للأبد).
     */
    public static void clearAlarmBlocked(Context context) {
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(4242);
        } catch (Throwable ignored) {
        }
    }

    /** إشعار إن الجدولة بتضيع: منبهات ناقصة اتصلحت أكتر من مرة في نفس اليوم. */
    public static void showScheduleDropping(Context context, java.util.List<String> missing) {
        try {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            String why = scheduleRiskReason(context);
            StringBuilder sb = new StringBuilder();
            if (missing != null && !missing.isEmpty()) {
                sb.append("اللي كان ناقص: ");
                for (int i = 0; i < missing.size() && i < 6; i++) {
                    if (i > 0) sb.append(" · ");
                    sb.append(missing.get(i));
                }
                if (missing.size() > 6) sb.append(" · +" + Text.num(missing.size() - 6));
                sb.append("\n");
            }
            sb.append(why);
            Notification.Builder b = builder(context, CHANNEL_PLAYBACK);
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("الجدولة بتضيع")
                    .setContentText(why)
                    .setStyle(new Notification.BigTextStyle().bigText(
                            "منبهات إيمان اتلغت من النظام أكتر من مرة النهاردة، والتطبيق رجّعها.\n" + sb))
                    .setCategory(Notification.CATEGORY_ERROR)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent(context));
            notify(context, ID_SCHEDULE_DROP, b);
        } catch (Throwable ignored) {
        }
    }

    /** السبب المتوقع اللي بنقوله للمستخدم، من حالة النظام نفسه مش تخمين. */
    public static String scheduleRiskReason(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.app.AlarmManager am =
                        (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                if (am != null && !am.canScheduleExactAlarms()) {
                    return "السبب: مفيش إذن «المنبهات والتذكيرات» لتطبيق إيمان. الإعدادات ← التطبيقات ← إيمان ← الصلاحيات الخاصة.";
                }
            }
            android.os.PowerManager pm =
                    (android.os.PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(context.getPackageName())) {
                return "السبب: تحسين البطارية بيقفل التطبيق. استثني إيمان من تحسين البطارية.";
            }
        } catch (Throwable ignored) {
        }
        return "السبب: النظام بيلغي منبهات التطبيقات اللي شغالة في الخلفية على الجهاز ده.";
    }

    /** معرّف إشعار «مفيش مصدر صوت للقارئ». */
    public static final int ID_QURAN_NO_SOURCE = 3312;

    public static int idFor(String kind) {
        if (KIND_IQAMA.equals(kind)) return ID_IQAMA;
        if (KIND_SUNRISE.equals(kind)) return ID_SUNRISE;
        if (KIND_SUHOOR.equals(kind)) return ID_SUHOOR;
        return ID_ADHAN;
    }

    /** يمسح إشعار النوع ده (وبيوقف صوت القناة لو كان شغّال). */
    public static void cancel(Context context, String kind) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.cancel(idFor(kind));
    }

    /** ملف الصوت في res/raw لكل نوع، أو ٠ لو مش موجود. */
    public static int rawIdFor(Context context, String kind, int prayer, String adhanId) {
        if (KIND_IQAMA.equals(kind)) {
            return context.getResources().getIdentifier(iqamaRawName(context), "raw", context.getPackageName());
        }
        if (KIND_SUNRISE.equals(kind)) {
            return context.getResources().getIdentifier("sunrise_039069", "raw", context.getPackageName());
        }
        if (KIND_SUHOOR.equals(kind)) {
            int chosen = SuhoorCatalog.rawId(context, new Prefs(context).getSuhoorSound());
            if (chosen != 0) return chosen;
            // النغمة الافتراضية مش ملف مضمّن → نستخدم المسحراتي المضمّن بدل السكوت.
            return context.getResources().getIdentifier("suhoor_mesaharati", "raw", context.getPackageName());
        }
        return AdhanCatalog.rawIdFor(context, adhanId, prayer);
    }

    public static Notification build(Context context, String kind, int prayer, long timeMillis,
                                     String adhanId, boolean silent) {
        return build(context, kind, prayer, timeMillis, adhanId, silent, true);
    }

    public static Notification build(Context context, String kind, int prayer, long timeMillis,
                                     String adhanId, boolean silent, boolean fullScreen) {
        int idx = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, prayer));
        String name = PrayerTimes.NAMES[idx];
        String time = Text.time(timeMillis, TimeZone.getDefault());

        if (KIND_IQAMA.equals(kind)) {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, silent ? CHANNEL_ALERT_V6 : iqamaChannel(context));
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("قد قامت الصلاة")
                    .setContentText(name + "، " + time)
                    .setCategory(Notification.CATEGORY_ALARM);
            if (!silent) applyPreO(context, b, rawSound(context, iqamaRawName(context)));
            decorateAlert(context, b, KIND_IQAMA, prayer, timeMillis, fullScreen);
            return b.build();
        }

        if (KIND_SUHOOR.equals(kind)) {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, silent ? CHANNEL_ALERT_V6 : suhoorChannel(context));
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("تنبيه السحور")
                    .setContentText("باقي وقت للسحور — قوموا للسحور")
                    .setCategory(Notification.CATEGORY_ALARM);
            if (!silent) applyPreO(context, b, defaultSound());
            decorateAlert(context, b, KIND_SUHOOR, PrayerTimes.FAJR, timeMillis, fullScreen);
            return b.build();
        }

        if (KIND_SUNRISE.equals(kind)) {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, silent ? CHANNEL_ALERT_V6 : sunriseChannel(context));
            b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("الشروق")
                    .setContentText(AYAH_SUNRISE)
                    .setStyle(new Notification.BigTextStyle().bigText(AYAH_SUNRISE))
                    .setSubText("الشروق " + time)
                    .setCategory(Notification.CATEGORY_ALARM);
            if (!silent) {
                if (new Prefs(context).isSunriseTone()) applyPreO(context, b, defaultSound());
                else applyPreO(context, b, rawSound(context, "sunrise_039069"));
            }
            decorateAlert(context, b, KIND_SUNRISE, prayer, timeMillis, fullScreen);
            return b.build();
        }

        ensureChannels(context, adhanId);
        Notification.Builder b = builder(context, silent ? CHANNEL_ALERT_V6 : channelFor(context, adhanId));
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("الأذان، " + name)
                .setContentText("حان وقت صلاة " + name + "، " + time)
                .setStyle(new Notification.BigTextStyle().bigText("حان وقت صلاة " + name + "، " + time))
                .setCategory(Notification.CATEGORY_ALARM);
        if (!silent) applyPreO(context, b, adhanSound(context, adhanId));
        decorateAlert(context, b, KIND_ADHAN, prayer, timeMillis, fullScreen);
        return b.build();
    }

    /**
     * تجهيز الإشعار كإنذار وقت الأذان: بيفتح شاشة ملغ الشاشة (full-screen intent)
     * وفيه زرار «إيقاف» كبديل لو الجهاز رفض الشاشة.
     * الضغط على الإشعار نفسه مابيوقفش الصوت.
     */
    private static void decorateAlert(Context context, Notification.Builder b, String kind,
                                      int prayer, long timeMillis, boolean fullScreen) {
        b.setAutoCancel(false);
        if (!fullScreen) {
            b.setContentIntent(contentIntent(context));
            return;
        }
        b.setOngoing(true);
        b.setPriority(Notification.PRIORITY_MAX);
        b.setVisibility(Notification.VISIBILITY_PUBLIC);
        b.setContentIntent(PendingIntent.getActivity(context, 0,
                AdhanAlertActivity.intent(context, kind, prayer, timeMillis), pendingFlags()));
        if (fullScreenAllowed(context)) {
            try {
                b.setFullScreenIntent(PendingIntent.getActivity(context, 1,
                        AdhanAlertActivity.intent(context, kind, prayer, timeMillis), pendingFlags()), true);
            } catch (Throwable ignored) {
            }
        } else {
            // النظام مش هيسمح بشاشة كاملة (أندرويد ١٤+): بدل ما التنبيه يبقى ناشف من غير
            // صورة، بنحط الخلفية نفسها كصورة كبيرة في الإشعار العادي.
            Bitmap pic = backdropPicture(context, kind, prayer);
            if (pic != null) {
                Bitmap icon = squareCrop(pic, 256);
                if (icon != null) b.setLargeIcon(icon);
                b.setStyle(new Notification.BigPictureStyle().bigPicture(pic).bigLargeIcon((Bitmap) null));
            }
        }
        // زرار واحد بس في كل إشعارات التنبيه: «إيقاف». إحنا مابنغيّرش صوت الجهاز خالص.
        String suffix = VOLUME_SUFFIX.get();
        if (suffix != null) b.setSubText(suffix);
        b.addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف",
                stopPendingIntent(context, kind));
    }

    /**
     * هل النظام هيسمح بالشاشة الكاملة؟ أندرويد ١٤ وفوق ممكن يمنعها، وساعتها
     * setFullScreenIntent بتترفض والإشعار بيظهر عادي — فبنستبدلها بصورة كبيرة.
     */
    private static boolean fullScreenAllowed(Context c) {
        if (Build.VERSION.SDK_INT < 34) return true;
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm == null || nm.canUseFullScreenIntent();
        } catch (Throwable t) {
            return false;
        }
    }

    /** صورة خلفية الحدث مصغّرة (أقصى ضلع ٧٢٠) — أكبر من كده بيفشل الـbinder transaction. */
    private static Bitmap backdropPicture(Context ctx, String kind, int prayer) {
        String key = AdhanAlertActivity.backdropKeyFor(kind, prayer);
        Bitmap cached = PIC_CACHE.get(key);
        if (cached != null) return cached;
        Bitmap bmp = AdhanAlertActivity.decodeScaled(ctx.getAssets(), key + ".webp", 720);
        if (bmp == null) bmp = AdhanAlertActivity.decodeScaled(ctx.getAssets(), "adhan_night.png", 720);
        if (bmp != null) PIC_CACHE.put(key, bmp);
        return bmp;
    }

    /** مربّع من نص الصورة للـlargeIcon. */
    private static Bitmap squareCrop(Bitmap src, int side) {
        if (src == null) return null;
        try {
            int w = src.getWidth(), h = src.getHeight(), s = Math.min(w, h);
            Bitmap sq = Bitmap.createBitmap(src, (w - s) / 2, (h - s) / 2, s, s);
            return Bitmap.createScaledBitmap(sq, side, side, true);
        } catch (Throwable t) {
            return null;
        }
    }

    private static final LruCache<String, Bitmap> PIC_CACHE = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override
        protected int sizeOf(String k, Bitmap v) {
            return v == null ? 0 : v.getByteCount();
        }
    };

    /** سطر مستوى صوت المنبه اللي بيتعرض في الإشعار. */
    /** نص مستوى الصوت — بيتحدد لكل إشعار على حدة، مش حالة عامة. */
    private static final ThreadLocal<String> VOLUME_SUFFIX = new ThreadLocal<String>();

    public static void setVolumeSuffix(String v) {
        VOLUME_SUFFIX.set(v);
    }

    /**
     * ليه آخر post رجّع false: الإشعار نزل فعلًا على قناة ساكتة (true)، ولا اتمنع/فشل
     * خالص (false). الاتنين معناهم «مفيش تشغيل مسموع»، بس السجل لازم يوصف الصح.
     */
    private static final ThreadLocal<Boolean> LAST_POST_QUIET = new ThreadLocal<Boolean>();

    /** آخر نداء post: اتنشر على قناة ساكتة؟ (false = مامنعش ينشر أصلًا) */
    public static boolean lastPostWasQuiet() {
        Boolean b = LAST_POST_QUIET.get();
        return b != null && b.booleanValue();
    }

    /** نص المستوى: «الصوت: ٤/٧» أو تنبيه إن صوت المنبه على الجهاز مقفول. للعرض بس. */
    public static String volumeLine(int vol, int max) {
        if (vol <= 0) return "صوت المنبه على الجهاز مقفول";
        return "الصوت: " + vol + "/" + max;
    }

    /** زرار الإيقاف في الإشعار: مابيفتحش التطبيق، بيوقف الصوت ويمسح الإشعار. */
    private static PendingIntent stopPendingIntent(Context context, String kind) {
        Intent stop = new Intent(context, StopAlertReceiver.class)
                .setAction(StopAlertReceiver.ACTION_STOP_ALERT)
                .putExtra(StopAlertReceiver.EXTRA_KIND, kind);
        return PendingIntent.getBroadcast(context, 500 + idFor(kind), stop, pendingFlags());
    }

    private static int pendingFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return flags;
    }

    public static boolean post(Context context, String kind, int prayer, long timeMillis,
                               String adhanId, boolean silent) {
        return post(context, kind, prayer, timeMillis, adhanId, silent, true);
    }

    /** true = الإشعار اتنشر فعلًا. false = اتمنع أو فشل (السبب في السجل). */
    public static boolean post(Context context, String kind, int prayer, long timeMillis,
                               String adhanId, boolean silent, boolean fullScreen) {
        return deliver(context, idFor(kind),
                build(context, kind, prayer, timeMillis, adhanId, silent, fullScreen));
    }

    // ------------------------------------------------------------------

    /**
     * إشعار مسموع احتياطي: بيتنفّذ مرة واحدة بس في اليوم لكل نوع/صلاة، عشان لو المشغل
     * فشل يبقى فيه صوت من القناة نفسها بدل السكوت، ومن غير ما يتكرر كل ٣٠ ثانية.
     */
    public static boolean fallbackAudible(Context context, String kind, int prayer, long time,
                                          String adhanId) {
        try {
            String key = "fallback_" + Alerts.dayKey() + "_" + kind + "_" + prayer;
            if (!new Prefs(context).claimAlert(key)) {
                AlarmLog.note(context, "الاحتياطي المسموع اتعمل قبل كده النهاردة — مش هنكرره");
                return false;
            }
            boolean posted = post(context, kind, prayer, time, adhanId, false, true);
            if (!posted) {
                // النشر مااتنفذش (إشعارات مقفولة أو النظام رفض): مفيش صوت، فمينفعش
                // نكتب «اتشغّل» في الليدجر — وإلا الفحص يفتكر الأذان ضرب والاحتياطي يرفض نفسه.
                AlarmLog.note(context, lastPostWasQuiet()
                        ? "الاحتياطي المسموع: اتنشر على قناة ساكتة — مش تشغيل مسموع"
                        : "الاحتياطي المسموع: الإشعار مااتنشرش — مش هنعلّمه تشغيل");
                new Prefs(context).clearAlert("fallback_" + Alerts.dayKey() + "_" + kind + "_" + prayer);
                return false;
            }
            // صوت القناة ده تشغيل حقيقي: لازم يتكتب في سجل المنبهات
            AlarmLog.recordPlayed(context, kind, prayer, time, AlarmLog.VIA_FALLBACK);
            new Prefs(context).setFallbackAt(kind, prayer, System.currentTimeMillis());
            int idx = Math.max(0, Math.min(PrayerTimes.NAMES.length - 1, prayer));
            AlarmLog.note(context, "احتياطي مسموع: " + kind + " " + PrayerTimes.NAMES[idx]
                    + " — صوت القناة بدل المشغل");
            return true;
        } catch (Throwable t) {
            // الحجز لازم يتفكّ لو النشر نفسه فشل، وإلا الاحتياطي يتقفل لبقية اليوم.
            try {
                new Prefs(context).clearAlert("fallback_" + Alerts.dayKey() + "_" + kind + "_" + prayer);
            } catch (Throwable ignored) {
            }
            AlarmLog.note(context, "الاحتياطي المسموع فشل: " + t.getClass().getSimpleName());
            return false;
        }
    }

    private static Notification.Builder builder(Context context, String channelId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            warnIfChannelOff(context, channelId);
            return new Notification.Builder(context, channelId);
        }
        return new Notification.Builder(context);
    }

    /** القناة ممكن تكون مقفولة من إعدادات النظام: بنسجّلها بدل ما الإشعار يختفي في صمت. */
    private static void warnIfChannelOff(Context context, String channelId) {
        try {
            if (channelId == null) return;
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = nm.getNotificationChannel(channelId);
            if (ch == null) {
                AlarmLog.note(context, "قناة الإشعارات مش موجودة: " + channelId);
                return;
            }
            if (ch.getImportance() == NotificationManager.IMPORTANCE_NONE) {
                AlarmLog.note(context, "قناة الإشعارات مقفولة: " + channelId
                        + " — الإشعار مش هيبان ومش هيسمع");
            }
        } catch (Throwable ignored) {
        }
    }

    /** هل النظام هيقبل إشعار من التطبيق دلوقتي؟ (إذن أندرويد ١٣ + مفتاح الإشعارات العام) */
    public static boolean canPost(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.areNotificationsEnabled();
        } catch (Throwable t) {
            // الفحص نفسه فشل: مانمنعش الإشعار بسبب فحص.
            return true;
        }
    }

    /** قنوات التطبيق اللي بنتبّعها في فحص الحالة: أي واحدة مقفولة = الإشعار مش هيبان. */
    private static final String[] TRACKED_CHANNELS = {
            CHANNEL_ADHKAR, CHANNEL_ALERT_V6, CHANNEL_DEFAULT_ADHAN, CHANNEL_IQAMA,
            CHANNEL_SUHOOR, CHANNEL_SUNRISE, CHANNEL_DAILY, CHANNEL_FASTING, CHANNEL_PLAYBACK
    };

    /** الإشعارات شغالة فعلاً من ناحية النظام: إذن ممنوح ومفيش قناة مقفولة. */
    public static boolean systemAllows(Context context) {
        if (!canPost(context)) return false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationManager nm = (NotificationManager)
                        context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm == null) return false;
                for (String id : TRACKED_CHANNELS) {
                    NotificationChannel ch = nm.getNotificationChannel(id);
                    if (ch != null && ch.getImportance() == NotificationManager.IMPORTANCE_NONE) {
                        return false;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** السبب بالعربي اللي بيتكتب في سجل المنبهات لما الإشعار مينزلش. */
    public static String blockedReason(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return "إذن الإشعارات مرفوض للتطبيق";
            }
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return "خدمة الإشعارات مش متاحة";
            if (!nm.areNotificationsEnabled()) return "الإشعارات مقفولة للتطبيق من إعدادات الجهاز";
        } catch (Throwable ignored) {
        }
        return "الإشعارات مقفولة";
    }

    private static void applyPreO(Context context, Notification.Builder b, Uri sound) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            b.setSound(sound);
            b.setPriority(Notification.PRIORITY_HIGH);
            b.setDefaults(Notification.DEFAULT_VIBRATE);
        }
    }

    private static void notify(Context context, int id, Notification.Builder b) {
        deliver(context, id, b.build());
    }

    /** النشر الفعلي مع الفحص: مفيش إشعار بيسقط في صمت. */
    private static boolean deliver(Context context, int id, Notification n) {
        LAST_POST_QUIET.set(Boolean.FALSE);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            AlarmLog.note(context, "الإشعار مقدرش ينزل (" + id + "): خدمة الإشعارات مش متاحة");
            return false;
        }
        // المفتاح اللي في الإعدادات: مقفول = مفيش نشر خالص، وده قرار المستخدم نفسه.
        boolean userOn = true;
        try {
            userOn = new Prefs(context).notificationsOn();
        } catch (Throwable ignored) {
        }
        if (!userOn) {
            AlarmLog.note(context, "الإشعار مقدرش ينزل (" + id + "): الإشعارات مقفولة من إعدادات التطبيق");
            return false;
        }
        // الفحص مش بيمنع النشر (النظام بيرمي الإشعار بنفسه لو الإذن مرفوض) — الفحص
        // وظيفته إن السقوط ما يبقاش في صمت: سبب واضح في السجل + علم ظاهر للمستخدم.
        try {
            if (canPost(context)) {
                new Prefs(context).setNotificationsBlocked(false);
            } else {
                new Prefs(context).setNotificationsBlocked(true);
                AlarmLog.note(context, "الإشعار مقدرش ينزل (" + id + "): " + blockedReason(context));
                // إذن النظام مرفوض: notify() مش بيرمي استثناء، الإشعار بيتشال في صمت.
                // لازم نرجّع false، وإلا «الاحتياطي المسموع» يفتكر إنه نزّل صوت.
                return false;
            }
        } catch (Throwable ignored) {
        }
        // قناة مكتومة أو بلا صوت: الإشعار بيتنشر (الأثر لازم يفضل)، بس بنرجّع false
        // عشان «الاحتياطي المسموع» مايسجّلش «اتشغّل» وصوت مفيش.
        boolean audibleChannel = true;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                String chId = n.getChannelId();
                if (chId != null) {
                    NotificationChannel ch = nm.getNotificationChannel(chId);
                    // NONE = مكتومة، وMIN/LOW = بلا صوت فعليًا.
                    if (ch != null && (ch.getImportance() <= NotificationManager.IMPORTANCE_LOW
                            || ch.getSound() == null)) {
                        audibleChannel = false;
                        new Prefs(context).setNotificationsBlocked(true);
                        AlarmLog.note(context, "الإشعار اتنشر بس القناة " + chId
                                + " مكتومة/بلا صوت — مش تشغيل مسموع (" + id + ")");
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            nm.notify(id, n);
            LAST_POST_QUIET.set(Boolean.valueOf(!audibleChannel));
            return audibleChannel;
        } catch (Throwable t) {
            AlarmLog.note(context, "الإشعار فشل (" + id + "): " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** ضغطة الإشعار بتفتح الشاشة المطلوبة على طول (مش الرئيسية). */
    private static PendingIntent screenIntent(Context context, Class<?> screen, int requestCode) {
        Intent intent = new Intent(context, screen);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, requestCode, intent, flags);
    }

    private static PendingIntent contentIntent(Context context) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(context, 0, intent, flags);
    }

    /** «تشغيل الآن» في إشعار الفوات: بيشغّل الصوت الكامل لنفس الحدث اللي فات. */
    private static PendingIntent playNowPendingIntent(Context context, String kind, int prayer,
                                                     long timeMillis, String adhanId) {
        Intent i = new Intent(context, PlayNowReceiver.class);
        i.setAction(PlayNowReceiver.ACTION_PLAY_NOW);
        i.putExtra(PlayNowReceiver.EXTRA_KIND, kind);
        i.putExtra(PlayNowReceiver.EXTRA_PRAYER, prayer);
        i.putExtra(PlayNowReceiver.EXTRA_TIME, timeMillis);
        i.putExtra(PlayNowReceiver.EXTRA_ADHAN, adhanId);
        return PendingIntent.getBroadcast(context, 700 + idFor(kind), i, pendingFlags());
    }

    private static AudioAttributes alarmAudioAttributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    private static Uri adhanSound(Context context, String adhanId) {
        int resId = AdhanCatalog.rawIdFor(context, adhanId, PrayerTimes.DHUHR);
        if (resId != 0) {
            return Uri.parse("android.resource://" + context.getPackageName() + "/" + resId);
        }
        // الملف المحمّل في مسار خاص بالتطبيق: file:// النظام غالبًا مش هيقراه فالقناة تسكت،
        // فالاحتياطي بياخد التسجيل المضمّن بدل ما يسكت.
        int bundledFirst = AdhanCatalog.rawIdFor(context, AdhanCatalog.PREFERRED_DEFAULT_ID, PrayerTimes.DHUHR);
        if (bundledFirst != 0) {
            return Uri.parse("android.resource://" + context.getPackageName() + "/" + bundledFirst);
        }
        Uri system = defaultSound();
        if (system != null) return system;
        // مفيش نغمة منبه على الجهاز: التسجيل المضمّن بدل قناة ساكتة للأبد.
        int bundled = AdhanCatalog.rawIdFor(context, AdhanCatalog.PREFERRED_DEFAULT_ID, PrayerTimes.DHUHR);
        if (bundled != 0) {
            return Uri.parse("android.resource://" + context.getPackageName() + "/" + bundled);
        }
        return null;
    }

    private static Uri iqamaSound(Context context) {
        return rawSound(context, iqamaRawName(context));
    }

    /** اسم ملف الإقامة في res/raw حسب الاختيار المحفوظ. */
    private static String iqamaRawName(Context context) {
        return IqamaCatalog.rawNameFor(context, new Prefs(context).getIqamaSoundId());
    }

    /** قناة الإقامة بتتغير مع الصوت المختار، عشان أندرويد مش بيسمح بتعديل صوت قناة موجودة. */
    static String iqamaChannel(Context context) {
        // بصمة الصوت في الـid: أندرويد مش بيسمح بتعديل صوت قناة موجودة، فقناة قديمة
        // بصوت مش متاح على الجهاز كانت هتفضل ساكتة للأبد (نفس درس الأذان).
        return CHANNEL_IQAMA + "_" + iqamaRawName(context) + "_" + soundTag(iqamaSound(context));
    }

    /** إشعار آية وحديث اليوم. */
    /**
     * إشعار بديل: بيتعرض لما المسار الأساسي يفشل، عشان أي غياب يبان مش يعدّي في السكوت.
     */
    /**
     * إشعار ساكت بيقول للمالك حاجة عن الأذان من غير ما يقطع الصوت اللي شغال.
     * بيستخدم قناة التنبيه الساكتة، فمفيش نغمة إشعار فوق الأذان.
     */
    public static void showSilentNote(Context context, String title, String body) {
        try {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, CHANNEL_ALERT_V6);
            b.setSmallIcon(android.R.drawable.ic_menu_info_details)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true);
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(ID_ADHAN_SUBSTITUTE, b.build());
        } catch (Throwable ignored) {
        }
    }

    public static void showFallback(Context context, String title, String body) {
        try {
            ensureChannels(context, AdhanCatalog.DEFAULT_ID);
            Notification.Builder b = builder(context, CHANNEL_DAILY);
            b.setSmallIcon(android.R.drawable.ic_menu_agenda)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(screenIntent(context, DailyReminderActivity.class, 7300));
            applyPreO(context, b, notificationSound());
            notify(context, ID_FALLBACK, b);
        } catch (Throwable ignored) {
        }
    }

    private static final int ID_FALLBACK = 7399;

    public static void showDaily(Context context, String ayahLabel, String ayah, String hadithLabel) {
        ensureChannels(context, AdhanCatalog.DEFAULT_ID);
        Notification.Builder b = builder(context, CHANNEL_DAILY);
        b.setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle("آية وحديث اليوم")
                .setContentText(ayahLabel + " — " + shorten(ayah))
                .setStyle(new Notification.BigTextStyle().bigText(
                        ayahLabel + "\n" + ayah + "\n\n" + hadithLabel))
                .setAutoCancel(true)
                .setContentIntent(screenIntent(context, DailyReminderActivity.class, 7200));
        applyPreO(context, b, notificationSound());
        notify(context, ID_DAILY, b);
    }

    /** معرّفات ثابتة: إشعار واحد لكل فترة في اليوم، مش بيتكدس. */
    private static final int ID_PRAYER_ADHKAR = 7410;
    private static final int ID_ADHKAR_MORNING = 7401;
    private static final int ID_ADHKAR_EVENING = 7402;

    /**
     * تذكير أذكار الصباح/المساء. الضغط بيفتح شاشة الأذكار على التاب المناسب.
     * الفترة بتتحدد من الصلاة اللي التذكير مربوط بيها (الفجر = صباح، العصر = مساء).
     */
    public static void showAdhkar(Context context, int prayer, long atMillis) {
        boolean morning = prayer != PrayerTimes.ASR;
        ensureChannels(context, AdhanCatalog.DEFAULT_ID);
        Notification.Builder b = builder(context, CHANNEL_ADHKAR);
        String title = morning ? "أذكار الصباح" : "أذكار المساء";
        b.setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle(title)
                .setContentText(morning ? "ابدأ يومك بأذكار الصباح" : "اختم يومك بأذكار المساء")
                .setAutoCancel(true)
                .setContentIntent(adhkarIntent(context, morning ? AdhkarSections.TAB_MORNING
                        : AdhkarSections.TAB_EVENING));
        applyPreO(context, b, notificationSound());
        notify(context, morning ? ID_ADHKAR_MORNING : ID_ADHKAR_EVENING, b);
    }

    /** تذكير أذكار بعد الصلاة — لكل صلاة إشعارها، وبيفتح تبويب أذكار الصلاة. */
    public static void showPrayerAdhkar(Context context, int prayer, long atMillis) {
        ensureChannels(context, AdhanCatalog.DEFAULT_ID);
        Notification.Builder b = builder(context, CHANNEL_ADHKAR);
        String name = prayer >= 0 && prayer < PrayerTimes.NAMES.length ? PrayerTimes.NAMES[prayer] : "";
        b.setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setContentTitle("أذكار بعد الصلاة")
                .setContentText("خلصت صلاة " + name + "؟ خد دقيقتين أذكار.")
                .setAutoCancel(true)
                .setContentIntent(adhkarIntent(context, AdhkarSections.TAB_PRAYER));
        applyPreO(context, b, notificationSound());
        notify(context, ID_PRAYER_ADHKAR + Math.max(0, Math.min(5, prayer)), b);
    }

    private static PendingIntent adhkarIntent(Context context, int tab) {
        Intent intent = new Intent(context, AdhkarSectionActivity.class);
        intent.putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, 7100 + tab, intent, flags);
    }

    private static String shorten(String s) {
        if (s == null) return "";
        return s.length() <= 90 ? s : s.substring(0, 88) + "…";
    }

    /** تذكير ليلي بالصيام قبل اليوم اللي بعده. */
    public static void showFasting(Context context, String reason) {
        ensureChannels(context, AdhanCatalog.DEFAULT_ID);
        Notification.Builder b = builder(context, CHANNEL_FASTING);
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("بكرة صيام")
                .setContentText("بكرة " + reason + "، ناوي تصوم؟")
                .setAutoCancel(true)
                .setContentIntent(screenIntent(context, FastingActivity.class, 7201));
        applyPreO(context, b, defaultSound());
        notify(context, ID_FASTING, b);
    }

    /** مناسبة إسلامية بكرة: إشعار بس، في الليلة اللي قبلها. */
    public static void showOccasion(Context context, String name) {
        ensureChannels(context, AdhanCatalog.DEFAULT_ID);
        Notification.Builder b = builder(context, CHANNEL_OCCASION);
        b.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("بكرة: " + name)
                .setContentText("مناسبة إسلامية بكرة — اضغط لتفاصيل المناسبات")
                .setAutoCancel(true)
                .setContentIntent(screenIntent(context, IslamicEventsActivity.class, 7202));
        applyPreO(context, b, defaultSound());
        notify(context, ID_OCCASION, b);
    }

    private static Uri rawSound(Context context, String name) {
        int resId = context.getResources().getIdentifier(name, "raw", context.getPackageName());
        if (resId != 0) {
            return Uri.parse("android.resource://" + context.getPackageName() + "/" + resId);
        }
        return notificationSound();
    }

    /** سمات صوت الإشعار العادي — مش صوت المنبه. */
    private static android.media.AudioAttributes notificationAudioAttributes() {
        return new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    private static Uri notificationSound() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (uri == null) uri = defaultSound();
        return uri;
    }

    private static Uri defaultSound() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) {
            uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        }
        return uri;
    }
}
