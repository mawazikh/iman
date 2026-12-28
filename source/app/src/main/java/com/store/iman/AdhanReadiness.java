package com.store.iman;

import android.content.Context;

/**
 * هل صوت المؤذن اللي المستخدم اختاره جاهز فعلًا قبل الأذان؟
 * الجهاز مش بيتحقق من ده لوحده، ولما الصوت ما يبقاش جاهز التطبيق كان بيبدّل
 * لمؤذن تاني في صمت — هنا بنقول للمالك بدري عشان يلحق ينزّله.
 */
public final class AdhanReadiness {

    /** الصوت جاهز: مضمّن في التطبيق أو ملف محمّل متحقق. */
    public static final int READY = 0;
    /** مش جاهز وبينزل دلوقتي. */
    public static final int DOWNLOADING = 1;
    /** مش جاهز ومش بينزل (مفيش رابط أو التنزيل واقف). */
    public static final int MISSING = 2;

    private AdhanReadiness() {
    }

    /** اسم المؤذن للعرض، أو «الافتراضي» لو الاختيار نغمة منبه. */
    public static String label(Context c, String id) {
        if (id == null || AdhanCatalog.DEFAULT_ID.equals(id)) return "نغمة المنبه الافتراضية";
        AdhanCatalog.Adhan a = AdhanCatalog.find(c, id);
        return a == null ? id : a.label;
    }

    /**
     * يفحص جاهزية صوت الصلاة دي، ويبدأ التنزيل لو ناقص.
     *
     * @param notifyOwner لو true وطلع مش جاهز: إشعار للمالك باسم المؤذن والسبب.
     */
    public static int check(Context context, int prayer, boolean notifyOwner) {
        int state = state(context, prayer);
        if (state == READY) return READY;

        String id = new Prefs(context).getAdhanId(prayer);
        String who = label(context, id);
        String prayerName = prayer >= 0 && prayer < PrayerTimes.NAMES.length
                ? PrayerTimes.NAMES[prayer] : "";
        String why = state == DOWNLOADING
                ? "بينزل دلوقتي"
                : (AdhanDownloads.errors.get(id) != null
                        ? AdhanDownloads.errors.get(id)
                        : "مش متاح للتنزيل");
        AlarmLog.note(context, "صوت الأذان مش جاهز لـ" + prayerName + " — المؤذن المطلوب: "
                + who + " (" + why + ")");
        if (notifyOwner) {
            Notifications.showFallback(context,
                    "صوت أذان " + prayerName + " مش جاهز",
                    "المؤذن اللي اخترته (" + who + ") " + why
                            + ". نزّله من إعدادات الأذان قبل الوقت.");
        }
        return state;
    }

    /** الحالة بس، من غير إشعار ولا تنزيل. */
    public static int state(Context context, int prayer) {
        Prefs prefs = new Prefs(context);
        String id = prefs.getAdhanId(prayer);
        if (id == null || AdhanCatalog.DEFAULT_ID.equals(id)) return READY;
        AdhanCatalog.Adhan a = AdhanCatalog.find(context, id);
        if (a == null || a.adhanFile == null) return MISSING;
        if (AdhanCatalog.rawIdFor(context, id, prayer) != 0) return READY;
        if (AdhanCatalog.localFile(context, a.adhanFile) != null) return READY;
        if (a.adhanUrl == null) return MISSING;
        Integer st = AdhanDownloads.progress.get(id);
        if (st != null && st >= 0 && st < 100) return DOWNLOADING;
        if (st != null && st == -1) return MISSING;
        // مش جاهز ومش بينزل: نبدأ التنزيل دلوقتي بدل ما نستنى وقت الأذان.
        AdhanDownloads.start(context, id);
        return DOWNLOADING;
    }
}
