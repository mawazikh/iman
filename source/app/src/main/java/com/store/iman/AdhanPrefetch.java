package com.store.iman;

import android.content.Context;

import java.io.File;

/**
 * ينزّل صوت المؤذن المختار تلقائيًا في الخلفية،
 * عشان وقت الأذان ميبقاش فيه انتظار ولا يرجع لصوت بديل.
 */
public class AdhanPrefetch {

    private static final int[] PRAYERS = {
            PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
            PrayerTimes.MAGHRIB, PrayerTimes.ISHA};

    private static boolean bundled(Context c, String fileName) {
        if (fileName == null) return false;
        String base = fileName.endsWith(".mp3") ? fileName.substring(0, fileName.length() - 4) : fileName;
        return c.getResources().getIdentifier(base, "raw", c.getPackageName()) != 0;
    }

    private static boolean saved(Context c, String fileName) {
        // نفس معيار AdhanCatalog.localFile: موجود + الحجم معقول + هيدر mp3 سليم.
        return AdhanCatalog.localFile(c, fileName) != null;
    }

    /** ينزّل اللي ناقص من أصوات المؤذنين المختارين، من غير ما يزعج المستخدم. */
    public static void ensure(Context context) {
        try {
            Prefs prefs = new Prefs(context);
            for (int p : PRAYERS) {
                String id = prefs.getAdhanId(p);
                if (id == null || AdhanCatalog.DEFAULT_ID.equals(id)) continue;
                AdhanCatalog.Adhan a = AdhanCatalog.find(context, id);
                if (a == null) continue;
                boolean needAdhan = !bundled(context, a.adhanFile) && !saved(context, a.adhanFile);
                if (!needAdhan) continue;
                Integer st = AdhanDownloads.progress.get(id);
                if (st != null && st >= 0 && st < 100) continue;   // بينزّل خلاص
                AdhanDownloads.start(context, id);
            }
        } catch (Throwable ignored) {
        }
    }
}
