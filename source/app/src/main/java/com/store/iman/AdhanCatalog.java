package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * كتالوج أصوات الأذان، يُقرأ من assets/adhan/catalog.json وقت التشغيل.
 * كل مدخل فيه: المؤذن، المسجد، المدينة، وملف الأذان وملف الفجر.
 * لو الكاتالوج مش موجود أو مفيش ملفات صوت مضمّنة، الاختيار الوحيد هو نغمة المنبه الافتراضية.
 */
public class AdhanCatalog {

    public static final String DEFAULT_ID = "default";
    private static final String CATALOG_ASSET = "adhan/catalog.json";

    public static class Adhan {
        public final String id;
        public final String label;
        public final String muezzin;
        public final String mosque;
        public final String city;
        /** اسم الملف في res/raw من غير الامتداد، أو null. */
        public final String adhanFile;
        public String adhanUrl;

        Adhan(String id, String label, String muezzin, String mosque, String city,
              String adhanFile) {
            this.id = id;
            this.label = label;
            this.muezzin = muezzin;
            this.mosque = mosque;
            this.city = city;
            this.adhanFile = adhanFile;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * هل الأذان الافتراضي يكون تسجيل مضمَّن بدل نغمة المنبه؟
     * true = الافتراضي أذان مكي حقيقي مضمّن جوه التطبيق (قاعدة المالك).
     * بيتغيّر بسكربت scripts/variant.py وقت تجهيز نسخة، مش من التطبيق.
     */
    public static final boolean DEFAULT_IS_BUNDLED_RECORDING = true;

    /**
     * الأذان الافتراضي: مؤذن الحرم المكي (٢) — مضمّن في res/raw.
     * قاعدة قديمة من المالك: الافتراضي لازم يكون الأذان المكي، وكان زعل لما اتغيّر قبل كده.
     */
    public static final String PREFERRED_DEFAULT_ID = "haram_makkah_2";

    /** اسم الافتراضي في القايمة — «نغمة المنبه» اسم مضلّل، ده أذان مكي حقيقي. */
    public static final String DEFAULT_LABEL = "الأذان المكي (افتراضي)";

    private static List<Adhan> cached;

    public static synchronized List<Adhan> all(Context context) {
        if (cached != null) return cached;
        List<Adhan> out = new ArrayList<Adhan>();
        out.add(new Adhan(DEFAULT_ID, DEFAULT_LABEL, "", "", "", null));
        try {
            String json = readAsset(context, CATALOG_ASSET);
            if (json != null) {
                JSONArray arr = new JSONObject(json).getJSONArray("muezzins");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String id = o.optString("id", "");
                    if (id.length() == 0) continue;
                    String name = o.optString("name_ar", "");
                    String mosque = o.optString("mosque_ar", "");
                    String city = o.optString("city_ar", "");
                    JSONObject adhanObj = o.optJSONObject("adhan");
                    String adhanFile = fileName(adhanObj);
                    String adhanUrl = urlOf(adhanObj);

                    StringBuilder label = new StringBuilder(name);
                    if (mosque.length() > 0) label.append(" · ").append(mosque);
                    if (city.length() > 0) label.append(" · ").append(city);
                    Adhan ad = new Adhan(id, label.toString(), name, mosque, city, adhanFile);
                    ad.adhanUrl = adhanUrl;
                    out.add(ad);
                }
            }
        } catch (Throwable ignored) {
            // كاتالوج ناقص أو مش موجود: نكمل بالافتراضي.
        }
        if (DEFAULT_IS_BUNDLED_RECORDING) {
            Adhan chosen = null;
            for (Adhan a : out) {
                if (PREFERRED_DEFAULT_ID.equals(a.id) && isPlayable(context, a)) { chosen = a; break; }
            }
            if (chosen == null) {
                for (Adhan a : out) {
                    if (!DEFAULT_ID.equals(a.id) && isPlayable(context, a)) { chosen = a; break; }
                }
            }
            if (chosen != null) {
                out.set(0, new Adhan(DEFAULT_ID, DEFAULT_LABEL + " — " + chosen.label,
                        chosen.muezzin, chosen.mosque, chosen.city, chosen.adhanFile));
            }
        }
        cached = out;
        return out;
    }

    /** هل الصوت ده مضمَّن فعلًا في res/raw؟ */
    private static boolean isPlayable(Context context, Adhan a) {
        return a != null && a.adhanFile != null && rawId(context, a.adhanFile) != 0;
    }

    private static String urlOf(JSONObject o) {
        if (o == null) return null;
        String u = o.optString("download_url", "");
        return u.length() > 0 && !"null".equals(u) ? u : null;
    }

    private static String fileName(JSONObject o) {
        if (o == null) return null;
        String f = o.optString("file", "");
        if (f.length() == 0) return null;
        int dot = f.lastIndexOf('.');
        return dot > 0 ? f.substring(0, dot) : f;
    }

    private static String readAsset(Context context, String path) {
        try {
            InputStream in = context.getAssets().open(path);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    public static Adhan find(Context context, String id) {
        if (id == null) return null;
        for (Adhan a : all(context)) {
            if (a.id.equals(id)) return a;
        }
        return null;
    }

    /** هل ملف الأذان مضمّن فعلًا في res/raw؟ */
    public static boolean isBundled(Context context, String id) {
        Adhan a = find(context, id);
        return a != null && a.adhanFile != null && rawId(context, a.adhanFile) != 0;
    }

    /** مسار الملف المحمّل على الجهاز، أو null. */
    public static java.io.File localFile(Context context, String fileName) {
        if (fileName == null) return null;
        java.io.File f = new java.io.File(new java.io.File(context.getFilesDir(), "adhan"), fileName + ".mp3");
        // «موجود» مش كفاية: ملف مقطوع من تنزيل ناقص لازم مايتحسبش جاهز،
        // وإلا المشغل بيفشل عليه وقت الأذان ونرجع لصوت تاني بصمت.
        if (!f.exists() || f.length() < AdhanDownloads.MIN_BYTES) return null;
        return AdhanDownloads.looksLikeMp3(f) ? f : null;
    }

    /** 0 = متضمّن، 1 = متحمّل، 2 = محتاج تنزيل، 3 = مش متاح للتنزيل. */
    public static int stateOf(Context context, Adhan a) {
        if (a == null || a.adhanFile == null) return 3;
        if (rawId(context, a.adhanFile) != 0) return 0;
        if (localFile(context, a.adhanFile) != null) return 1;
        return a.adhanUrl != null ? 2 : 3;
    }

    /** مسار تشغيل الأذان: ملف محمّل أو null. */
    public static String localPathFor(Context context, String id, int prayer) {
        Adhan a = find(context, id);
        if (a == null || a.adhanFile == null) return null;
        // الفجر بياخد نفس ملف المؤذن زي باقي الصلوات.
        java.io.File f = localFile(context, a.adhanFile);
        return f != null ? f.getAbsolutePath() : null;
    }

    /** رابط البث لملف الصلاة المطلوبة (ملف الفجر للفجر)، أو null لو مفيش. */
    public static String remoteUrlFor(Context context, String id, int prayer) {
        Adhan a = find(context, id);
        if (a == null) return null;
        return a.adhanUrl;
    }

    public static int rawId(Context context, String rawName) {
        if (rawName == null) return 0;
        return context.getResources().getIdentifier(rawName, "raw", context.getPackageName());
    }

    /** ملف الأذان للصلاة المطلوبة: الفجر له ملفه الخاص لو موجود، والباقي الملف الأساسي. */
    public static int rawIdFor(Context context, String id, int prayer) {
        Adhan a = find(context, id);
        if (a == null || a.adhanFile == null) return 0;
        // ملف واحد لكل الصلوات بما فيها الفجر.
        return rawId(context, a.adhanFile);
    }

    /** مصدر تشغيل الأذان لصلاة معيّنة، بنفس ترتيب التشغيل الحقيقي. */
    public static class Source {
        /** معرّف الملف المضمّن، أو صفر. */
        public final int rawId;
        /** مسار الملف المنزّل على الجهاز، أو null. */
        public final String path;
        /** رابط البث، أو null. */
        public final String url;

        Source(int rawId, String path, String url) {
            this.rawId = rawId;
            this.path = path;
            this.url = url;
        }

        public boolean isBundled() { return rawId != 0; }

        public boolean isLocal() { return rawId == 0 && path != null; }

        public boolean isStream() { return rawId == 0 && path == null && url != null; }

        public boolean isNone() { return rawId == 0 && path == null && url == null; }
    }

    /**
     * نفس ترتيب التشغيل الحقيقي: مضمّن ← ملف منزّل ← بث.
     * المعاينة بتستخدم الدالة دي عشان ما يبقىش فيه اختلاف بين اللي بتسمعه واللي بيتشغّل وقت الأذان.
     */
    public static Source sourceFor(Context context, String id, int prayer) {
        int raw = rawIdFor(context, id, prayer);
        if (raw != 0) return new Source(raw, null, null);
        String path = localPathFor(context, id, prayer);
        if (path != null) return new Source(0, path, null);
        String url = remoteUrlFor(context, id, prayer);
        if (url != null) return new Source(0, null, url);
        return new Source(0, null, null);
    }

    /** الاختيارات المتاحة: الافتراضي، ثم كل مدخل ملفه مضمّن، بترتيب الكاتالوج. */
    public static List<Adhan> choices(Context context) {
        List<Adhan> out = new ArrayList<Adhan>();
        for (Adhan a : all(context)) {
            if (DEFAULT_ID.equals(a.id)) {
                out.add(a);
            } else if (a.adhanFile != null && rawId(context, a.adhanFile) != 0) {
                out.add(a);
            }
        }
        return out;
    }
}
