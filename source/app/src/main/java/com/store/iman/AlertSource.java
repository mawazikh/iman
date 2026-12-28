package com.store.iman;

import android.content.Context;
import android.net.Uri;

/**
 * مصدر الصوت لكل تنبيه: بيرجّع Uri (مضمّن / ملف محمّل / بث) مع بديل مضمّن لو الأساسي مش موجود.
 * كل المسارات بتتفتح بـ`MediaPlayer.setDataSource(context, uri)` — مش كنص مسار،
 * لأن النص بيتعامل مع «android.resource://» كمسار ملف على أجهزة كتير وبيرمي استثناء.
 */
public final class AlertSource {

    /** نتيجة الحل: المصدر الأساسي، والبديل المضمّن لو الأساسي فشل. */
    public static final class Resolved {
        public final Uri primary;
        public final Uri fallback;
        /** وصف للّوج: «مضمّن» / «ملف محمّل» / «بث» / «بديل». */
        public final String label;
        /** بدائل أذان حقيقية بالترتيب: لو الأساسي فشل بنجرب اللي بعده قبل أي حل تاني. */
        public final java.util.List<Uri> backups;

        Resolved(Uri primary, Uri fallback, String label) {
            this(primary, fallback, label, fallback == null
                    ? new java.util.ArrayList<Uri>()
                    : new java.util.ArrayList<Uri>(java.util.Collections.singletonList(fallback)));
        }

        Resolved(Uri primary, Uri fallback, String label, java.util.List<Uri> backups) {
            this.primary = primary;
            this.fallback = fallback;
            this.label = label;
            this.backups = backups;
        }
    }

    private AlertSource() {
    }

    /**
     * بدائل أذان حقيقية (ملفات مضمّنة) بالترتيب: عبد الباسط الأول وبعده أي مؤذن مضمّن تاني.
     * الهدف إن الأذان ما يتحولش أبدًا لنغمة إشعار — الصوت لازم يطلع أذان في كل الحالات.
     */
    static java.util.List<Uri> backups(Context context, int prayer, Uri primary, Uri first) {
        java.util.List<Uri> out = new java.util.ArrayList<Uri>();
        if (first != null) out.add(first);
        // الافتراضي (الأذان المكي) الأول — أذان المالك الافتراضي مايطلعش بصوت تاني،
        // وبعده باقي المضمّنين.
        String[] ids = {AdhanCatalog.PREFERRED_DEFAULT_ID, "abdulbasit", "alafasy_hejaz2010",
                "majed_hakim", "abdulaziz_bukhari", "mullah", "daghriri"};
        for (String id : ids) {
            Uri u = raw(context, AdhanCatalog.rawIdFor(context, id, prayer));
            if (u == null || out.contains(u) || u.equals(primary)) continue;
            out.add(u);
        }
        return out;
    }

    public static Uri raw(Context context, int resId) {
        if (resId == 0) return null;
        return Uri.parse("android.resource://" + context.getPackageName() + "/" + resId);
    }

    /** حل المصدر للتنبيه ده. */
    public static Resolved resolve(Context context, String kind, int prayer, String adhanId) {
        if (Notifications.KIND_IQAMA.equals(kind)) {
            int rawId = Notifications.rawIdFor(context, kind, prayer, null);
            int backup = context.getResources().getIdentifier("iqama_short_esam", "raw", context.getPackageName());
            return new Resolved(raw(context, rawId), raw(context, backup), "إقامة مضمّنة");
        }
        if (Notifications.KIND_SUNRISE.equals(kind)) {
            int rawId = Notifications.rawIdFor(context, kind, prayer, null);
            return new Resolved(raw(context, rawId), null, "شروق مضمّن");
        }
        if (Notifications.KIND_SUHOOR.equals(kind)) {
            int rawId = Notifications.rawIdFor(context, kind, prayer, null);
            return new Resolved(raw(context, rawId), null, "سحور مضمّن");
        }
        // الأذان: الملف المحمّل على الجهاز الأول (ده اللي المستخدم اختاره ونزّله)،
        // وبعده المضمّن، وبعده البث، وأخيرًا التسجيل الافتراضي المضمّن.
        // الترتيب القديم كان بيسأل عن المضمّن قبل المحمّل، فالصوت اللي المستخدم
        // نزّله كان ممكن ما يتشغّلش خالص.
        String path = AdhanCatalog.localPathFor(context, adhanId, prayer);
        if (path != null) {
            int backup = AdhanCatalog.rawIdFor(context, AdhanCatalog.PREFERRED_DEFAULT_ID, prayer);
            return new Resolved(Uri.fromFile(new java.io.File(path)), raw(context, backup), "أذان محمّل");
        }
        int rawId = AdhanCatalog.rawIdFor(context, adhanId, prayer);
        if (rawId != 0) {
            int backup = AdhanCatalog.rawIdFor(context, AdhanCatalog.PREFERRED_DEFAULT_ID, prayer);
            return new Resolved(raw(context, rawId), raw(context, backup), "أذان مضمّن");
        }
        String remote = AdhanCatalog.remoteUrlFor(context, adhanId, prayer);
        if (remote != null && !remote.isEmpty()) {
            int backup = AdhanCatalog.rawIdFor(context, AdhanCatalog.PREFERRED_DEFAULT_ID, prayer);
            return new Resolved(Uri.parse(remote), raw(context, backup), "أذان بث");
        }
        int bundled = AdhanCatalog.rawIdFor(context, AdhanCatalog.PREFERRED_DEFAULT_ID, prayer);
        Uri only = raw(context, bundled);
        return new Resolved(only, null, "أذان بديل مضمّن", backups(context, prayer, null, only));
    }
}
