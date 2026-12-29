package com.store.iman;

import android.content.Context;
import android.content.SharedPreferences;

/** إعدادات التطبيق. */
public class Prefs {

    private static final String FILE = "islami_prefs";

    private final SharedPreferences sp;
    private final Context ctx;

    public Prefs(Context context) {
        ctx = context.getApplicationContext();
        sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** عدد التسبيح المحفوظ لليوم ده (مفتاح اليوم من التقويم). */
    public int getTasbihCount(String dayKey) {
        return sp.getInt("tasbih_" + dayKey, 0);
    }

    public void setTasbihCount(String dayKey, int v) {
        sp.edit().putInt("tasbih_" + dayKey, v).apply();
    }

    // ---------------- الإشعارات ----------------

    /** آخر محاولة نشر إشعار لقيت الإشعارات مقفولة — التحذير بيفضل ظاهر للمستخدم. */
    public boolean notificationsBlocked() {
        return sp.getBoolean("notifications_blocked", false);
    }

    public void setNotificationsBlocked(boolean v) {
        sp.edit().putBoolean("notifications_blocked", v).apply();
    }

    /** مفتاح «الإشعارات» في الإعدادات: مقفول = مفيش أي إشعار بيتنشر خالص. */
    /** آخر مرة اشتغل فيها الفحص الدوري (ms) — عشان نعرف لو الفحص نفسه اتأخر. */
    public long keeperLastRun() {
        return sp.getLong("keeper_last_run", 0L);
    }

    public void setKeeperLastRun(long at) {
        sp.edit().putLong("keeper_last_run", at).apply();
    }

    public boolean notificationsOn() {
        return sp.getBoolean("notifications_on", true);
    }

    public void setNotificationsOn(boolean v) {
        sp.edit().putBoolean("notifications_on", v).apply();
    }

    /** اتطلب إذن الإشعارات مرة قبل كده؟ (مانسألش كل مرة) */
    public boolean notificationsAsked() {
        return sp.getBoolean("notifications_asked", false);
    }

    public void setNotificationsAsked(boolean v) {
        sp.edit().putBoolean("notifications_asked", v).apply();
    }

    // ---------------- أول تشغيل ----------------

    public boolean isSetupDone() {
        return sp.getBoolean("setup_done", false);
    }

    public void setSetupDone(boolean v) {
        sp.edit().putBoolean("setup_done", v).apply();
    }

    /** آخر versionCode اتعرضت فيه شاشة الإعداد (عشان متتكررش كل فتحة). */
    public int getSetupShownVersion() {
        return sp.getInt("setup_shown_version", 0);
    }

    public void setSetupShownVersion(int v) {
        sp.edit().putInt("setup_shown_version", v).apply();
    }

    /** آخر versionCode اتعرضت فيها بطاقة «بعد التحديث». ٠ = لسه ما اتعرضتش ولا مرة. */
    public int getUpdateCardVersion() {
        return sp.getInt("update_card_version", 0);
    }

    public void setUpdateCardVersion(int v) {
        sp.edit().putInt("update_card_version", v).apply();
    }

    // ---------------- الموقع ----------------

    public boolean isUseGps() {
        return sp.getBoolean("use_gps", false);
    }

    public void setUseGps(boolean v) {
        sp.edit().putBoolean("use_gps", v).apply();
    }

    public String getCityId() {
        return sp.getString("city_id", EgyptLocations.defaultCity().id());
    }

    public void setCityId(String id) {
        sp.edit().putString("city_id", id).apply();
    }

    public boolean hasGeo() {
        return sp.contains("geo_lat");
    }

    /**
     * فيه موقع حقيقي حفظه المستخدم؟ (مش القيمة الافتراضية)
     * واحد من تلاتة: إحداثيات GPS محفوظة، أو مدينة جغرافية مختارة، أو city_id اتسجل باختيار المستخدم.
     * ممنوع نستخدم getCityId() كاختبار — بترجع الجيزة حتى لو مفيش حاجة محفوظة.
     */
    public boolean hasRealLocation() {
        if (sp.contains("geo_lat") && sp.contains("geo_lon")) return true;
        if (sp.contains("lat_bits") && sp.contains("lon_bits")) return true;
        return sp.contains("city_id");
    }

    public void setGeo(String iso, String label, double lat, double lon) {
        sp.edit().putString("geo_iso", iso).putString("geo_label", label)
                .putLong("geo_lat", Double.doubleToRawLongBits(lat))
                .putLong("geo_lon", Double.doubleToRawLongBits(lon)).apply();
    }

    public String getGeoIso() {
        return sp.getString("geo_iso", "EG");
    }

    public double getLat() {
        if (isUseGps()) {
            return Double.longBitsToDouble(
                    sp.getLong("lat_bits", Double.doubleToRawLongBits(EgyptLocations.defaultCity().lat)));
        }
        if (hasGeo()) return Double.longBitsToDouble(sp.getLong("geo_lat", 0L));
        EgyptLocations.City c = EgyptLocations.find(getCityId());
        return c != null ? c.lat : EgyptLocations.defaultCity().lat;
    }

    public double getLon() {
        if (isUseGps()) {
            return Double.longBitsToDouble(
                    sp.getLong("lon_bits", Double.doubleToRawLongBits(EgyptLocations.defaultCity().lon)));
        }
        if (hasGeo()) return Double.longBitsToDouble(sp.getLong("geo_lon", 0L));
        EgyptLocations.City c = EgyptLocations.find(getCityId());
        return c != null ? c.lon : EgyptLocations.defaultCity().lon;
    }

    /** آخر إحداثيات اتجدولت عليها المنبهات — عشان ما نعيدش الجدولة على كل قراية GPS. */
    public double getScheduledLat() {
        return Double.longBitsToDouble(sp.getLong("sched_lat_bits", 0L));
    }

    public double getScheduledLon() {
        return Double.longBitsToDouble(sp.getLong("sched_lon_bits", 0L));
    }

    public boolean hasScheduledCoords() {
        return sp.contains("sched_lat_bits");
    }

    public void setScheduledCoords(double lat, double lon) {
        sp.edit().putLong("sched_lat_bits", Double.doubleToRawLongBits(lat))
                .putLong("sched_lon_bits", Double.doubleToRawLongBits(lon)).apply();
    }

    public void setGpsCoords(double lat, double lon) {
        sp.edit()
                .putLong("lat_bits", Double.doubleToRawLongBits(lat))
                .putLong("lon_bits", Double.doubleToRawLongBits(lon))
                .apply();
    }

    public String getLocationLabel() {
        if (isUseGps()) {
            return sp.getString("gps_label", "موقعي الحالي");
        }
        if (hasGeo()) return sp.getString("geo_label", "موقعي");
        EgyptLocations.City c = EgyptLocations.find(getCityId());
        return c != null ? c.name : "الجيزة";
    }

    public void setGpsLabel(String label) {
        sp.edit().putString("gps_label", label).apply();
    }

    // ---------------- الأذان ----------------

    public boolean isAdhanEnabled() {
        return sp.getBoolean("adhan_on", true);
    }

    public void setAdhanEnabled(boolean v) {
        sp.edit().putBoolean("adhan_on", v).apply();
    }

    /** مؤذن كل صلاة على حدة. الافتراضي = الأذان المدمج. */
    /** بصمة مواعيد اليوم (٦ أوقات) — بنقارن بيها عشان نعرف لو المواعيد اتغيرت. */
    public String getTimesFingerprint() {
        return sp.getString("times_fingerprint", "");
    }

    public void setTimesFingerprint(String v) {
        sp.edit().putString("times_fingerprint", v == null ? "" : v).apply();
    }

    /**
     * المؤذن بقى إعداد واحد لكل الصلوات (شاشة الأذان المشتركة).
     * القيمة القديمة كانت لكل صلاة — بناخد قيمة الفجر مرة واحدة ونرحّل، وبعد كده
     * المصدر الوحيد هو المفتاح المشترك، ومفيش قراءة لقيم الصلوات تاني.
     */
    private void migrateSharedAdhanOnce() {
        if (sp.getBoolean("shared_adhan_migrated", false)) return;
        SharedPreferences.Editor e = sp.edit().putBoolean("shared_adhan_migrated", true);
        String fajr = sp.getString("adhan_id_" + PrayerTimes.FAJR, null);
        if (fajr != null && !fajr.isEmpty()) e.putString("adhan_id_shared", fajr);
        int fajrMin = sp.getInt("iqama_min_" + PrayerTimes.FAJR, 20);
        e.putInt("iqama_min_shared", fajrMin);
        e.commit();
    }

    public String getAdhanIdShared() {
        migrateSharedAdhanOnce();
        String v = sp.getString("adhan_id_shared", null);
        if (v == null || v.isEmpty()) {
            // أول تشغيل خالص: نفس الافتراضي القديم.
            v = sp.getString("adhan_id_" + PrayerTimes.FAJR, AdhanCatalog.DEFAULT_ID);
        }
        return v;
    }

    public void setAdhanIdShared(String id) {
        migrateSharedAdhanOnce();
        sp.edit().putString("adhan_id_shared", id == null ? AdhanCatalog.DEFAULT_ID : id).apply();
    }

    public int getIqamaMinutesShared() {
        migrateSharedAdhanOnce();
        return sp.getInt("iqama_min_shared", sp.getInt("iqama_min_" + PrayerTimes.FAJR, 20));
    }

    public void setIqamaMinutesShared(int v) {
        migrateSharedAdhanOnce();
        sp.edit().putInt("iqama_min_shared", v).apply();
    }

    /** أي صلاة بترجع نفس المؤذن المشترك — النداءات القديمة بتفضل شغالة زي ما هي. */
    public String getAdhanId(int prayer) {
        return getAdhanIdShared();
    }

    public boolean hasAdhanId(int prayer) {
        return sp.contains("adhan_id_shared") || sp.contains("adhan_id_" + prayer);
    }

    public void setAdhanId(int prayer, String id) {
        setAdhanIdShared(id);
    }

    public boolean isAdhanEnabled(int prayer) {
        return sp.getBoolean("adhan_on_" + prayer, true);
    }

    public void setAdhanEnabled(int prayer, boolean v) {
        sp.edit().putBoolean("adhan_on_" + prayer, v).apply();
    }

    // ---------------- أذونات المنبهات ----------------

    /** آخر versionCode اتطلبت فيه أذونات المنبهات (مرة واحدة لكل نسخة، مع كل تسطيب). */
    public int getPermsAskedVersion() {
        return sp.getInt("perms_asked_version", 0);
    }

    public void setPermsAskedVersion(int v) {
        sp.edit().putInt("perms_asked_version", v).apply();
    }

    // ---------------- علامة «الأذان اشتغل» (منع التكرار بين المنبه والخدمة) ----------------

    public boolean isPrayerFired(String dayKey, int prayer) {
        // نفس نوع claimAlert (long) — نوعين تحت نفس المفتاح كان بيولّد ClassCastException.
        try {
            return sp.getLong("fired_" + dayKey + "_" + prayer, 0L) > 0L;
        } catch (Throwable t) {
            return false;
        }
    }

    public void markPrayerFired(String dayKey, int prayer) {
        sp.edit().putLong("fired_" + dayKey + "_" + prayer, System.currentTimeMillis()).commit();
    }

    /** مدة حجز التنبيه: تمنع التكرار في نفس اللحظة، ومش بتقفل الصلاة لليوم كله. */
    private static final long CLAIM_WINDOW_MS = 5L * 60L * 1000L;

    /** حجز ذرّي عام بمفتاح حر (للإقامة/الشروق/السحور): true لأول مرة بس. */
    public boolean claimAlert(String key) {
        synchronized (sp) {
            long now = System.currentTimeMillis();
            long at = 0L;
            try {
                at = sp.getLong(key, 0L);
            } catch (Throwable t) {
                at = 0L;   // قيم قديمة كانت boolean
            }
            // حجز حديث = منع تكرار. رجوع الوقت لورا (now < at) مش بيمنع التنبيه.
            if (at > 0L && now >= at && now - at < CLAIM_WINDOW_MS) return false;
            return sp.edit().putLong(key, now).commit();
        }
    }

    // ---------------- مراجعة الجدولة الدورية (AlarmKeeper) ----------------

    /** يزوّد عدّاد مرات اكتشاف نقص في الجدولة النهاردة، ويرجّع العدّاد بعد الزيادة. */
    public int bumpScheduleGap() {
        String k = "sched_gap_" + Alerts.dayKey();
        synchronized (sp) {
            int n = sp.getInt(k, 0) + 1;
            sp.edit().putInt(k, n).commit();
            return n;
        }
    }

    public int getScheduleGapCount() {
        return sp.getInt("sched_gap_" + Alerts.dayKey(), 0);
    }

    /** إشعار «الجدولة بتضيع» بيطلع مرة واحدة في اليوم. */
    public boolean isScheduleGapNotified() {
        return sp.getBoolean("sched_gap_said_" + Alerts.dayKey(), false);
    }

    public void markScheduleGapNotified() {
        sp.edit().putBoolean("sched_gap_said_" + Alerts.dayKey(), true).commit();
    }

    /**
     * وقت آخر «احتياطي مسموع» اتعمل لنوع/صلاة. المشغل بيقرأه عشان ما يشتغلش
     * والصوت الاحتياطي لسه شغّال (صوتين مع بعض).
     */
    public long getFallbackAt(String kind, int prayer) {
        try {
            return sp.getLong("fb_at_" + kind + "_" + prayer, 0L);
        } catch (Throwable t) {
            return 0L;
        }
    }

    public void setFallbackAt(String kind, int prayer, long at) {
        sp.edit().putLong("fb_at_" + kind + "_" + prayer, at).commit();
    }

    /** يفك حجز بمفتاح حر (الإقامة/الشروق/السحور) لما التنبيه يفشل. */
    public void clearAlert(String key) {
        sp.edit().remove(key).commit();
    }

    /**
     * حجز ذرّي: بترجع true لأول واحد بس (المنبه أو الخدمة)، وبعدها بتكتب العلامة
     * بـcommit() متزامن عشان مفيش سباق بين الاتنين فيشغّلوا الأذان مرتين.
     */
    public boolean claimPrayerFire(String dayKey, int prayer) {
        String k = "fired_" + dayKey + "_" + prayer;
        synchronized (sp) {
            long at = 0L;
            try {
                at = sp.getLong(k, 0L);
            } catch (Throwable t) {
                at = 0L;
            }
            if (at > 0L) return false;
            return sp.edit().putLong(k, System.currentTimeMillis()).commit();
        }
    }

    /** يرجّع علامة «الأذان اشتغل» عشان المحاولة الجاية تشتغل تاني (فشل التشغيل). */
    public void clearPrayerFired(String dayKey, int prayer) {
        // remove مش putBoolean(false): المفتاح ده بيقراه claimAlert كـlong.
        // (claimAlert بيمسك ClassCastException، بس القيمة بتبقى ٠ = «مفيش حجز»
        // فحجز الخمس دقايق يبقى بلا أثر — عشان كده النوع لازم يفضل long، والفكّ بـremove.)
        sp.edit().remove("fired_" + dayKey + "_" + prayer).commit();
    }

    public String getIqamaSoundId() {
        return sp.getString("iqama_sound", "mishary");
    }

    public void setIqamaSoundId(String id) {
        sp.edit().putString("iqama_sound", id).apply();
    }

    public String getAdhanId() {
        return sp.getString("adhan_id", AdhanCatalog.DEFAULT_ID);
    }

    public void setAdhanId(String id) {
        sp.edit().putString("adhan_id", id).apply();
    }

    public boolean isIqamaEnabled() {
        return sp.getBoolean("iqama_on", true);
    }

    public void setIqamaEnabled(boolean v) {
        sp.edit().putBoolean("iqama_on", v).apply();
    }

    public int getIqamaMinutes() {
        return sp.getInt("iqama_min", 15);
    }

    public void setIqamaMinutes(int v) {
        sp.edit().putInt("iqama_min", v).apply();
    }

    public boolean isSuhoorEnabled() {
        return sp.getBoolean("suhoor_on", false);
    }

    /**
     * ضبط تنبيه السحور من المفتاح: في رمضان بيتسجّل كقرار صريح للمستخدم
     * (قافل يفضل قافل لآخر رمضان، ومش بيتفتح لوحده تاني)، وبره رمضان بيتسجّل عادي.
     */
    public void setSuhoorEffective(boolean on) {
        if (hijriMonth() == 9) {
            sp.edit().putBoolean("suhoor_on", on)
                    .putBoolean("suhoor_manual_in_ramadan", true)
                    .putBoolean("suhoor_in_ramadan", true).apply();
        } else {
            sp.edit().putBoolean("suhoor_on", on).apply();
        }
    }

    public void setSuhoorEnabled(boolean v) {
        SharedPreferences.Editor e = sp.edit().putBoolean("suhoor_on", v);
        // لو المستخدم لمس المفتاح وهو في رمضان: نسجّل إن دي رغبته هو، مش تفعيل تلقائي.
        if (hijriMonth() == 9) e.putBoolean("suhoor_manual_in_ramadan", true);
        e.apply();
    }

    /** شهر ثابت للاختبارات بس — بيفضل null في التطبيق. */
    static Integer hijriMonthForTests;

    /** الشهر الهجري الحالي، أو -1 لو مش معروف. */
    public int hijriMonth() {
        if (hijriMonthForTests != null) return hijriMonthForTests;
        try {
            return HijriDate.parts(System.currentTimeMillis())[1];
        } catch (Throwable t) {
            return -1;
        }
    }

    /**
     * السحور الفعّال: بره رمضان = رغبة المستخدم. في رمضان = شغّال تلقائيًا
     * إلا لو المستخدم قفله بنفسه جوه رمضان. وأول ما رمضان يخلص، المفتاح بيرجع لحالته القديمة.
     */
    public boolean suhoorEffective() {
        boolean user = sp.getBoolean("suhoor_on", false);
        int month = hijriMonth();
        boolean inRamadan = month == 9;
        boolean wasInRamadan = sp.getBoolean("suhoor_in_ramadan", false);

        if (inRamadan && !wasInRamadan) {
            sp.edit().putBoolean("suhoor_pre_ramadan", user)
                    .putBoolean("suhoor_manual_in_ramadan", false)
                    .putBoolean("suhoor_in_ramadan", true).commit();
            return true;
        }
        if (!inRamadan && wasInRamadan) {
            // قراره: أول ما رمضان يخلص، تنبيه السحور يقف والمفتاح يرجع مقفول.
            sp.edit().putBoolean("suhoor_on", false)
                    .putBoolean("suhoor_manual_in_ramadan", false)
                    .putBoolean("suhoor_in_ramadan", false).apply();
            return false;
        }
        if (inRamadan) {
            return sp.getBoolean("suhoor_manual_in_ramadan", false) ? user : true;
        }
        return user;
    }

    /** آخر شهر هجري اتزامن عليه تنبيه السحور، بصيغة "سنة-شهر". */
    public String getSuhoorMonth() {
        return sp.getString("suhoor_month", "");
    }

    public void setSuhoorMonth(String v) {
        sp.edit().putString("suhoor_month", v).apply();
    }

    public int getSuhoorMinutes() {
        return sp.getInt("suhoor_min", 30);
    }

    public void setSuhoorMinutes(int v) {
        sp.edit().putInt("suhoor_min", v).apply();
    }

    /**
     * صوت المسحراتي المختار لتنبيه السحور.
     * الافتراضي بقى تسجيل المسحراتي المضمّن نفسه (مش نغمة عامة) — ولو المستخدم
     * اختار النغمة الافتراضية بنفسه، اختياره بيفضل زي ما هو.
     */
    public String getSuhoorSound() {
        if (!sp.contains("suhoor_sound")) {
            java.util.List<SuhoorCatalog.Sound> all = SuhoorCatalog.all(ctx);
            for (SuhoorCatalog.Sound s : all) {
                if (!SuhoorCatalog.DEFAULT_ID.equals(s.id)) return s.id;
            }
            return SuhoorCatalog.DEFAULT_ID;
        }
        return sp.getString("suhoor_sound", SuhoorCatalog.DEFAULT_ID);
    }

    public void setSuhoorSound(String id) {
        sp.edit().putString("suhoor_sound", id).apply();
    }

    /** تنبيه الشروق: true = نغمة افتراضية، false = تلاوة مشاري «أشرقت الأرض بنور ربها». */
    public boolean isSunriseTone() {
        return sp.getBoolean("sunrise_tone", false);
    }

    public void setSunriseTone(boolean v) {
        sp.edit().putBoolean("sunrise_tone", v).apply();
    }

    // ---------------- التقويم الهجري ----------------

    /** فرق أيام يعدّله المستخدم لو الرؤية خالفت الحساب: +١ متقدّم، -١ متأخّر.
     *  الفرق محفوظ لكل دولة على حدة، والدولة الافتراضية هي اللي مختارة في الموقع. */
    public int getHijriOffset() {
        return getHijriOffsetFor(getGeoIso());
    }

    /** فرق الدولة: لو المستخدم ظبطه يدوي يغلب، وإلا الفرق التلقائي من جدول الدول. */
    public int getHijriOffsetFor(String iso) {
        String key = "hijri_manual_" + (iso == null ? "" : iso);
        if (sp.contains(key)) return sp.getInt(key, 0);
        return HijriOffsets.auto(ctx, iso);
    }

    public boolean hasManualHijriOffset() {
        return sp.contains("hijri_manual_" + getGeoIso());
    }

    public void setHijriOffset(int days) {
        sp.edit().putInt("hijri_manual_" + getGeoIso(), days).apply();
    }

    public void clearManualHijriOffset() {
        sp.edit().remove("hijri_manual_" + getGeoIso()).apply();
    }

    /** مطابقة التقويم مع حساب Aladhan الفلكي عبر الإنترنت لما يكون متاح. */
    public boolean isHijriOnline() {
        return sp.getBoolean("hijri_online", true);
    }

    public void setHijriOnline(boolean v) {
        sp.edit().putBoolean("hijri_online", v).apply();
    }

    /** آخر مرة جرّبنا ننزّل جدول الفروق من الأونلاين. */
    public long getHijriRemoteTry() {
        return sp.getLong("hijri_remote_try", 0L);
    }

    public void setHijriRemoteTry(long ms) {
        sp.edit().putLong("hijri_remote_try", ms).apply();
    }

    public String getHijriSyncDate() {
        return sp.getString("hijri_sync_date", "");
    }

    public int getHijriSyncDelta() {
        return sp.getInt("hijri_sync_delta", 0);
    }

    public String getHijriSyncSource() {
        return sp.getString("hijri_sync_source", "");
    }

    /** آخر فرق ناجح من المصدر الرسمي، بيفضل محفوظ ومطبّق حتى لو النت قطع. */
    public int getHijriLastDelta() {
        return sp.getInt("hijri_last_delta", 0);
    }

    public String getHijriLastDate() {
        return sp.getString("hijri_last_date", "");
    }

    public void setHijriSync(String date, int delta, String source) {
        sp.edit().putString("hijri_sync_date", date).putInt("hijri_sync_delta", delta)
                .putString("hijri_sync_source", source)
                .putInt("hijri_last_delta", delta).putString("hijri_last_date", date).apply();
    }

    public void clearHijriSync() {
        sp.edit().remove("hijri_sync_date").remove("hijri_sync_delta").remove("hijri_sync_source")
                .remove("hijri_last_delta").remove("hijri_last_date").apply();
    }

    public boolean isHijriAlertDone(String key) {
        return sp.getBoolean("hijri_alert_" + key, false);
    }

    public void markHijriAlertDone(String key) {
        sp.edit().putBoolean("hijri_alert_" + key, true).apply();
    }

    // ---------------- عدّادات الأذكار ----------------

    public int getAdhkarCount(String key) {
        return sp.getInt("adh_" + key, 0);
    }

    public void setAdhkarCount(String key, int value) {
        sp.edit().putInt("adh_" + key, value).apply();
    }

    public void resetAdhkar(String key) {
        sp.edit().remove("adh_" + key).apply();
    }

    // ---------------- عام ----------------

    public boolean isDailyReminderEnabled() {
        return sp.getBoolean("daily_reminder", false);
    }

    public void setDailyReminderEnabled(boolean v) {
        sp.edit().putBoolean("daily_reminder", v).apply();
    }

    public boolean isFastingMondayThursday() {
        return sp.getBoolean("fasting_mon_thu", false);
    }

    public void setFastingMondayThursday(boolean v) {
        sp.edit().putBoolean("fasting_mon_thu", v).apply();
    }

    public boolean isFastingWhiteDays() {
        return sp.getBoolean("fasting_white_days", false);
    }

    public void setFastingWhiteDays(boolean v) {
        sp.edit().putBoolean("fasting_white_days", v).apply();
    }

    /** تنبيه كل أيام رمضان — شغال افتراضيًا زي ما المستخدم طلب. */
    public boolean isFastingRamadan() {
        return sp.getBoolean("fasting_ramadan", true);
    }

    public void setFastingRamadan(boolean v) {
        sp.edit().putBoolean("fasting_ramadan", v).apply();
    }

    public int getFastingHour() {
        return sp.getInt("fasting_hour", 20);
    }

    public void setFastingHour(int v) {
        sp.edit().putInt("fasting_hour", v).apply();
    }

    // ---------------- القرآن ----------------

    /** وضع الاستماع: "ayah" آية بآية أو "surah" سورة كاملة (الكاتالوج المزدوج). */
    public String getQuranListenMode() {
        return sp.getString("quran_listen_mode", "ayah");
    }

    public void setQuranListenMode(String m) {
        sp.edit().putString("quran_listen_mode", m).apply();
    }

    public String getQuranReciter() {
        return sp.getString("quran_reciter", "");
    }

    public void setQuranReciter(String id) {
        sp.edit().putString("quran_reciter", id).apply();
    }

    /**
     * قارئ القراءة (المصحف) لوحده — منفصل عن اختيار الاستماع.
     * لسه بيرجع لاختيار الاستماع لو محدش اتختار للقراءة بعد.
     */
    public String getQuranReadReciter() {
        String id = sp.getString("quran_read_reciter", "");
        return id.length() > 0 ? id : getQuranReciter();
    }

    public void setQuranReadReciter(String id) {
        sp.edit().putString("quran_read_reciter", id).apply();
    }

    public int getQuranSurah() {
        return sp.getInt("quran_surah", 1);
    }

    public void setQuranSurah(int n) {
        sp.edit().putInt("quran_surah", n).apply();
    }

    public int getMushafPage() {
        return sp.getInt("mushaf_page", 1);
    }

    public void setMushafPage(int n) {
        sp.edit().putInt("mushaf_page", n).apply();
    }

    public int getQuranAyah() {
        return sp.getInt("quran_ayah", 1);
    }

    public void setQuranAyah(int n) {
        sp.edit().putInt("quran_ayah", n).apply();
    }

    public boolean isSunriseAlertEnabled() {
        return sp.getBoolean("sunrise_alert", true);
    }

    public void setSunriseAlertEnabled(boolean v) {
        sp.edit().putBoolean("sunrise_alert", v).apply();
    }

    // ---------------- إشعار الإقامة لكل صلاة ----------------

    /** أرقام الصلوات اللي عليها إقامة: فجر، ظهر، عصر، مغرب، عشاء. */
    private static final int[] IQAMA_PRAYERS = {0, 2, 3, 4, 5};

    /** مرة واحدة: ينقل إعداد الإقامة القديم (قيمة واحدة) لكل صلاة. */
    private void migrateIqamaOnce() {
        if (sp.getBoolean("iqama_migrated", false)) return;
        int initial = 20;
        if (sp.contains("iqama_after")) {
            initial = sp.getInt("iqama_after", 20);
        } else if (sp.contains("iqama_min")) {
            initial = sp.getInt("iqama_min", 20);
        }
        SharedPreferences.Editor e = sp.edit();
        for (int p : IQAMA_PRAYERS) {
            e.putInt("iqama_min_" + p, initial);
            e.putBoolean("iqama_on_" + p, true);
        }
        e.putBoolean("iqama_migrated", true);
        e.apply();
    }

    public boolean isIqamaEnabled(int prayer) {
        migrateIqamaOnce();
        return sp.getBoolean("iqama_on_" + prayer, true);
    }

    public void setIqamaEnabled(int prayer, boolean v) {
        migrateIqamaOnce();
        sp.edit().putBoolean("iqama_on_" + prayer, v).apply();
    }

    /** دقايق الإقامة بقت إعداد واحد لكل الصلوات — نفس منطق المؤذن المشترك. */
    public int getIqamaMinutes(int prayer) {
        return getIqamaMinutesShared();
    }

    public void setIqamaMinutes(int prayer, int v) {
        setIqamaMinutesShared(v);
    }

    public String getQuranBrowse() {
        return sp.getString("quran_browse", "surah");
    }

    public void setQuranBrowse(String mode) {
        sp.edit().putString("quran_browse", mode).apply();
    }

    public String getQuranPlayMode() {
        return sp.getString("quran_play_mode", "highlight");
    }

    public void setQuranPlayMode(String mode) {
        sp.edit().putString("quran_play_mode", mode).apply();
    }

    public String getQuranPlayerReciter() {
        String id = sp.getString("quran_player_reciter", "");
        return id.length() > 0 ? id : getQuranReciter();
    }

    /** تاريخ الحول في حاسبة الزكاة: نص بيتحفظ، ومفيش أي تنبيه. */
    public String getZakatHawl() {
        return sp.getString("zakat_hawl", "");
    }

    public void setZakatHawl(String v) {
        sp.edit().putString("zakat_hawl", v == null ? "" : v).apply();
    }

    /** أساس النصاب: "silver" أو "gold". */
    public String getZakatBasis() {
        return sp.getString("zakat_basis", "silver");
    }

    public void setZakatBasis(String v) {
        sp.edit().putString("zakat_basis", v == null ? "silver" : v).apply();
    }

    /** تشغيل متواصل: لما تخلص السورة يكمّل اللي بعدها من غير بلاي ليست. */
    public boolean isQuranContinuous() {
        return sp.getBoolean("quran_continuous", false);
    }

    public void setQuranContinuous(boolean v) {
        sp.edit().putBoolean("quran_continuous", v).apply();
    }

    public void setQuranPlayerReciter(String id) {
        sp.edit().putString("quran_player_reciter", id).apply();
    }

    // ---------------- طريقة الحساب ----------------

    public String getPrayerMethod() {
        String m = sp.getString("prayer_method", "");
        return m.length() > 0 ? m : PrayerTimes.defaultMethodFor(getGeoIso());
    }

    public void setPrayerMethod(String id) {
        sp.edit().putString("prayer_method", id).apply();
    }

    public boolean isHanafiAsr() {
        return sp.getBoolean("asr_hanafi", false);
    }

    public void setHanafiAsr(boolean v) {
        sp.edit().putBoolean("asr_hanafi", v).apply();
    }
}
