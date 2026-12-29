package com.store.iman;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** نص المصحف وقائمة القراء من أصول داخل التطبيق، مع البحث في النص. */
public class QuranData {

    public static final String DEFAULT_AUDIO_BASE = "https://everyayah.com/data/";

    public static class Surah {
        public int n;
        public String name;
        public String type;
        public int count;
        public String[] ayat;
    }

    public static class Reciter {
        public String id;
        public String name;
        public String dir;
        /** ayah = ملف لكل آية، surah = ملف لكل سورة. */
        public String mode = "ayah";
        public String base;
        public String note;
        public boolean reading = true;
        public String pattern = "%03d%03d.mp3";
        /** نمط ملف البسملة لو المصدر فيه ملف منفصل لها (مثال: %03d000.mp3). */
        public String basmala = null;
        /** مصدر تاني لملف البسملة لو مش على نفس سيرفر القارئ (مثال: قراء السورة الكاملة). */
        public String basmalaBase = null;
        /** المصدر بيعمل تحويل (302)؟ لازم نمشي التحويل قبل التشغيل. */
        public boolean followRedirect = false;
        public final java.util.Map<Integer, String> surahs = new java.util.HashMap<Integer, String>();
        /** مصدر «سورة كاملة» لنفس القارئ (ملف لكل سورة) — جانب من الكاتالوج المزدوج. */
        public String surahBase = null;
        public String surahPattern = "%03d.mp3";
        /** روابط سورة كاملة صريحة (لما المصدر مش بنمط واحد). */
        public final java.util.Map<Integer, String> surahFiles = new java.util.HashMap<Integer, String>();
        public final java.util.Map<Integer, Boolean> availableSurahs = new java.util.HashMap<Integer, Boolean>();
        public final java.util.Map<String, String> headers = new java.util.HashMap<String, String>();
        /** ملفات آيات مخصّصة لسورة معيّنة: سورة ← (آية ← اسم ملف أو رابط أو asset:). */
        public final java.util.Map<Integer, java.util.Map<Integer, String>> ayahFiles =
                new java.util.HashMap<Integer, java.util.Map<Integer, String>>();

        /**
         * مصادر بديلة متحققة لنفس القارئ (من ملف البحث: verified_live بس).
         * كل عنصر {اسم المصدر، قالب الرابط}. الأساسي دايمًا الأول، والبدائل بعده بالترتيب.
         */
        public final java.util.List<String[]> surahBackups = new java.util.ArrayList<String[]>();
        public final java.util.List<String[]> ayahBackups = new java.util.ArrayList<String[]>();

        public boolean isAyahMode() {
            return !"surah".equals(mode);
        }

        /**
         * متاح ليه تلاوة آية بآية للمصحف كامل؟ (١١٤ سورة)
         * الخريطة availableSurahs جاية من تدقيق الاكتمال في الكاتالوج نفسه؛ فاضية = مفيش تقييد = كامل.
         */
        public boolean hasFullAyahMushaf() {
            if (!isAyahMode()) return false;
            if (availableSurahs.isEmpty()) return true;
            for (int n = 1; n <= 114; n++) {
                if (!availableSurahs.containsKey(n)) return false;
            }
            return true;
        }
    }

    public static class Juz {
        public int n;
        public int surah;
        public int ayah;
    }

    public static class Hit {
        public int surah;
        public int ayah;
        public String text;
    }

    public interface Ready {
        void onReady(boolean ok);
    }

    private static QuranData instance;

    private Surah[] surahs = new Surah[0];
    private Juz[] juzs = new Juz[0];
    private Reciter[] reciters = new Reciter[0];
    private String[] normalized = new String[0];
    /** نفس التطبيع بس بفرض إن الألف الخنجرية ألف عادية (الكتابة العثمانية). */
    private String[] normalized2 = new String[0];
    private String audioBase = DEFAULT_AUDIO_BASE;
    private int totalAyahs;
    private boolean loaded;
    private boolean loading;
    private final List<Ready> pending = new ArrayList<Ready>();

    public static synchronized QuranData get() {
        if (instance == null) instance = new QuranData();
        return instance;
    }

    public synchronized boolean isLoaded() {
        return loaded;
    }

    public static void preload(Context context, final Ready ready) {
        final QuranData d = get();
        final Context app = context.getApplicationContext();
        synchronized (d) {
            if (d.loaded) {
                if (ready != null) ready.onReady(true);
                return;
            }
            if (ready != null) d.pending.add(ready);
            if (d.loading) return;
            d.loading = true;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok = true;
                try {
                    d.load(app);
                } catch (Throwable t) {
                    ok = false;
                }
                final boolean fok = ok;
                synchronized (d) {
                    d.loading = false;
                    d.loaded = fok;
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        List<Ready> copy;
                        synchronized (d) {
                            copy = new ArrayList<Ready>(d.pending);
                            d.pending.clear();
                        }
                        for (Ready r : copy) r.onReady(fok);
                    }
                });
            }
        }).start();
    }

    private void load(Context c) throws Exception {
        JSONObject root = new JSONObject(readAsset(c, "quran/surahs.json"));
        JSONArray arr = root.getJSONArray("surahs");
        Surah[] s = new Surah[arr.length()];
        int total = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Surah su = new Surah();
            su.n = o.getInt("n");
            su.name = o.getString("name");
            su.type = o.getString("type");
            JSONArray a = o.getJSONArray("ayat");
            su.count = a.length();
            su.ayat = new String[su.count];
            for (int k = 0; k < su.count; k++) su.ayat[k] = a.getString(k);
            s[i] = su;
            total += su.count;
        }
        JSONObject r = new JSONObject(readAsset(c, "quran/reciters.json"));
        audioBase = r.optString("base", DEFAULT_AUDIO_BASE);
        JSONArray ra = r.getJSONArray("reciters");
        Reciter[] rr = new Reciter[ra.length()];
        for (int i = 0; i < ra.length(); i++) {
            JSONObject o = ra.getJSONObject(i);
            Reciter rec = new Reciter();
            rec.id = o.getString("id");
            rec.name = o.getString("name");
            rec.dir = o.optString("dir", rec.id);
            rec.mode = o.optString("mode", "ayah");
            rec.note = o.optString("note", null);
            rec.reading = o.optBoolean("reading", true);
            rec.base = o.optString("base", DEFAULT_AUDIO_BASE + rec.dir + "/");
            rec.pattern = o.optString("pattern", "%03d%03d.mp3");
            rec.basmala = o.has("basmala") ? o.optString("basmala", null) : null;
            rec.basmalaBase = o.has("basmala_base") ? o.optString("basmala_base", null) : null;
            rec.surahBase = o.has("surah_base") ? o.optString("surah_base", null) : null;
            rec.surahPattern = o.optString("surah_pattern", "%03d.mp3");
            JSONObject sfiles = o.optJSONObject("surah_urls");
            if (sfiles != null) {
                java.util.Iterator<String> ks = sfiles.keys();
                while (ks.hasNext()) {
                    String k = ks.next();
                    try {
                        rec.surahFiles.put(Integer.parseInt(k), sfiles.getString(k));
                    } catch (Throwable ignored) {
                    }
                }
            }
            rec.followRedirect = o.optBoolean("follow_redirect", false);
            JSONObject afiles = o.optJSONObject("ayah_files");
            if (afiles != null) {
                java.util.Iterator<String> sk = afiles.keys();
                while (sk.hasNext()) {
                    String skey = sk.next();
                    JSONObject inner = afiles.optJSONObject(skey);
                    if (inner == null) continue;
                    java.util.Map<Integer, String> m = new java.util.HashMap<Integer, String>();
                    java.util.Iterator<String> ak = inner.keys();
                    while (ak.hasNext()) {
                        String akey = ak.next();
                        try {
                            m.put(Integer.parseInt(akey), inner.getString(akey));
                        } catch (Throwable ignored) {
                        }
                    }
                    try {
                        rec.ayahFiles.put(Integer.parseInt(skey), m);
                    } catch (Throwable ignored) {
                    }
                }
            }
            JSONArray avail = o.optJSONArray("available_surahs");
            if (avail != null) {
                for (int k = 0; k < avail.length(); k++) rec.availableSurahs.put(avail.getInt(k), Boolean.TRUE);
            }
            JSONObject hdrs = o.optJSONObject("headers");
            if (hdrs != null) {
                java.util.Iterator<String> hk = hdrs.keys();
                while (hk.hasNext()) {
                    String k = hk.next();
                    rec.headers.put(k, hdrs.optString(k, ""));
                }
            }
            JSONObject surahs = o.optJSONObject("surahs");
            if (surahs != null) {
                java.util.Iterator<String> keys = surahs.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    try {
                        rec.surahs.put(Integer.parseInt(k), surahs.getString(k));
                    } catch (Throwable ignored) {
                    }
                }
            }
            rr[i] = rec;
        }
        try {
            JSONObject jz = new JSONObject(readAsset(c, "quran/juz.json"));
            Juz[] arrJ = new Juz[30];
            int found = 0;
            for (int j = 1; j <= 30; j++) {
                JSONArray pair = jz.optJSONArray(String.valueOf(j));
                if (pair == null) continue;
                Juz o = new Juz();
                o.n = j;
                o.surah = pair.getInt(0);
                o.ayah = pair.getInt(1);
                arrJ[j - 1] = o;
                found++;
            }
            juzs = found == 30 ? arrJ : new Juz[0];
        } catch (Throwable ignored) {
        }

        String[] nz = new String[total];
        String[] nz2 = new String[total];
        int idx = 0;
        for (Surah su : s) {
            for (String t : su.ayat) {
                nz[idx] = norm(t, 0);
                nz2[idx] = norm(t, 1);
                idx++;
            }
        }
        java.util.HashSet<String> words = new java.util.HashSet<String>();
        for (String t : nz) {
            int from = 0;
            while (from < t.length()) {
                int sp = t.indexOf(' ', from);
                int end = sp < 0 ? t.length() : sp;
                if (end > from) words.add(t.substring(from, end));
                if (sp < 0) break;
                from = sp + 1;
            }
        }
        // إزاحة كل سورة في ترقيم الآيات المتصل (١–٦٢٣٦) — بيحتاجها مصدر {globalAyah}.
        int[] off = new int[s.length + 1];
        int run = 0;
        for (int k = 0; k < s.length; k++) {
            off[k] = run;
            run += s[k].count;
        }
        off[s.length] = run;
        ayahOffsets = off;
        try {
            loadBackups(c, rr);
        } catch (Throwable ignored) {
        }
        corpusWords = words;
        surahs = s;
        reciters = rr;
        normalized = nz;
        normalized2 = nz2;
        totalAyahs = total;
    }

    private String readAsset(Context c, String path) throws Exception {
        InputStream in = c.getAssets().open(path);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    public int surahCount() {
        return surahs.length;
    }

    public int totalAyahs() {
        return totalAyahs;
    }

    public Surah surah(int n) {
        if (n < 1 || n > surahs.length) return surahs.length > 0 ? surahs[0] : null;
        return surahs[n - 1];
    }

    public Surah[] surahs() {
        return surahs;
    }

    public Juz[] juzs() {
        return juzs;
    }

    /**
     * القرّاء المتاحين للاختيار: آية بآية بس.
     * السبعة «سورة كاملة» اتشالوا — ملفهم واحد للسورة، فمستحيل يتزامنوا آية بآية
     * والتظليل بيتجمّد معاهم.
     */
    public Reciter[] reciters() {
        if (ayahOnly == null) {
            java.util.List<Reciter> keep = new java.util.ArrayList<Reciter>();
            for (Reciter r : reciters) if (r.isAyahMode()) keep.add(r);
            ayahOnly = keep.toArray(new Reciter[0]);
        }
        return ayahOnly;
    }

    /** كل القرّاء زي ما هم في الكاتالوج (بما فيهم سورة كاملة) — للتدقيق والتشخيص بس. */
    public Reciter[] allReciters() {
        return reciters;
    }

    private Reciter[] ayahOnly;

    /** قراء وضع القراءة بالتظليل بس. */
    /** نتيجة تدقيق قارئ: {المتوقع، الموجود، الناقص، المكرر/الغلط}. */
    public static class Audit {
        public final int expected, found, missing, mismatched;

        Audit(int expected, int found, int missing, int mismatched) {
            this.expected = expected;
            this.found = found;
            this.missing = missing;
            this.mismatched = mismatched;
        }

        public boolean complete() {
            return missing == 0 && mismatched == 0 && expected > 0;
        }
    }

    /**
     * تدقيق تلاوة آية بآية لقارئ واحد على المصحف كله:
     * كل آية ليها رابط، ومفيش رابطين لنفس الآية، والرابط بيلف على (سورة، آية) بالترتيب الصح.
     * الترتيب بيتأكد من إن الروابط الفريدة = عدد الآيات المتوقعة بالظبط، ومن صحة صيغة كل رابط.
     */
    public Audit audit(Reciter r) {
        if (r == null) return new Audit(0, 0, 0, 0);
        int expected = 0, found = 0, missing = 0, mismatched = 0;
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (Surah s : surahs()) {
            for (int a = 1; a <= s.count; a++) {
                expected++;
                String u = audioUrl(r, s.n, a);
                if (u == null) {
                    missing++;
                    continue;
                }
                found++;
                if (!r.isAyahMode()) continue;   // قارئ ملف-سورة: الرابط الواحد بيخدم كل آيات السورة
                if (!seen.add(u)) {
                    mismatched++;   // نفس الرابط مستخدم لآية تانية = إسناد غلط
                    continue;
                }
                // الآية اللي ليها ملف مخصّص (ayah_files) أو سورة بملف واحد (surahs)
                // مش بتتبع نمط أسماء الملفات، فمينفعش نطلب منها الصيغة القياسية:
                // الإسناد فيها صريح ومقصود، والفحص هنا للنمط المُولَّد بس.
                java.util.Map<Integer, String> perAyah = r.ayahFiles.get(s.n);
                boolean explicit = perAyah != null && perAyah.containsKey(a);
                if (!r.surahs.containsKey(s.n) && !explicit) {
                    // لازم الرابط يحتوي السورة والآية بصيغة النمط نفسه
                    String want = String.format(java.util.Locale.US, r.pattern, s.n, a);
                    if (!u.endsWith(want)) mismatched++;
                }
            }
        }
        return new Audit(expected, found, missing, mismatched);
    }

    /** القراء اللي ينفع يقرأوا المصحف كامل آية بآية — لازم يعدّوا التدقيق كامل. */
    public java.util.List<Reciter> fullAyahReciters() {
        java.util.List<Reciter> out = new java.util.ArrayList<Reciter>();
        for (Reciter r : reciters()) {
            if (!r.hasFullAyahMushaf()) continue;
            if (audit(r).complete()) out.add(r);
        }
        return out;
    }

    public java.util.List<Reciter> readingReciters() {
        java.util.List<Reciter> out = new java.util.ArrayList<Reciter>();
        for (Reciter r : reciters) {
            if (r.reading) out.add(r);
        }
        return out;
    }

    /** هل القارئ عنده نسخة «سورة كاملة»؟ (الكاتالوج المزدوج) */
    public boolean hasSurahFile(Reciter r) {
        return r != null && (r.surahBase != null || !r.surahFiles.isEmpty() || !r.isAyahMode());
    }

    /** رابط ملف السورة الكاملة لقارئ، أو null لو مفيش. */
    public String surahFileUrl(Reciter r, int surah) {
        if (r == null) return null;
        String single = r.surahs.get(surah);
        if (single != null) return single.startsWith("http") ? single : r.base + encodePath(single);
        if (r.surahFiles.containsKey(surah)) return r.surahFiles.get(surah);
        if (r.surahBase != null) return r.surahBase + String.format(Locale.US, r.surahPattern, surah);
        if (!r.isAyahMode()) return audioUrl(r, surah, 1);
        return null;
    }

    /** عدد السور المتاحة كملف سورة كاملة (١١٤ يعني كامل). */
    public int surahFileCount(Reciter r) {
        if (r == null) return 0;
        if (!r.surahFiles.isEmpty()) return r.surahFiles.size();
        if (r.surahBase != null || !r.isAyahMode()) return surahs().length;
        return 0;
    }

    /** هل القارئ عنده السورة دي؟ */
    public boolean hasSurah(Reciter reciter, int surah) {
        return audioUrl(reciter, surah, 1) != null;
    }

    public Reciter reciter(String id) {
        if (reciters.length == 0) return null;
        if (id != null) {
            for (Reciter r : reciters) {
                if (r.id.equals(id)) return r;
            }
        }
        // الافتراضي: أول قارئ آية-بآية (مش قارئ سورة كاملة)
        for (Reciter r : reciters) {
            if (r.isAyahMode()) return r;
        }
        return reciters[0];
    }

    /** وصف وضع القارئ للعرض: «آية بآية» أو «سورة كاملة». */
    public static String modeLabel(Reciter r) {
        if (r == null) return "";
        boolean ayah = r.isAyahMode();
        boolean surah = r.surahBase != null || !r.surahFiles.isEmpty() || !ayah;
        if (ayah && surah) return "آية بآية وسورة كاملة";
        return ayah ? "آية بآية" : "سورة كاملة";
    }

    /** رابط التلاوة، أو null لو القارئ مش عنده الملف ده. */
    /**
     * رابط ملف البسملة المنفصل لو المصدر فيه واحد.
     * مفيش بسملة في الفاتحة (آية ١ هي البسملة) ولا في التوبة.
     */
    public String basmalaUrl(Reciter reciter, int surah) {
        if (reciter == null || reciter.basmala == null || reciter.basmala.length() == 0) return null;
        if (surah <= 1 || surah == 9) return null;
        String base = reciter.basmalaBase != null && reciter.basmalaBase.length() > 0
                ? reciter.basmalaBase : reciter.base;
        return base + String.format(Locale.US, reciter.basmala, surah);
    }

    /**
     * بديل مقطع البسملة: لو ملف NNN000 مش موجود للسورة دي، بنستخدم 001001.mp3
     * (الفاتحة آية 1) بتاع نفس القارئ — نصها بسملة وهي متاحة عند كل القراء.
     */
    public String basmalaFallbackUrl(Reciter reciter) {
        if (reciter == null || reciter.basmala == null || reciter.basmala.length() == 0) return null;
        if (reciter.basmala.indexOf('%') < 0) return null;
        String base = reciter.basmalaBase != null && reciter.basmalaBase.length() > 0
                ? reciter.basmalaBase : reciter.base;
        return base + "001001.mp3";
    }

    public String audioUrl(Reciter reciter, int surah, int ayah) {
        if (reciter == null) return null;
        String single = reciter.surahs.get(surah);
        if (single != null) {
            // ملف سورة كاملة: الرابط جاهز أو اسم ملف في نفس المصدر
            return single.startsWith("http") ? single : reciter.base + encodePath(single);
        }
        if (!reciter.isAyahMode()) {
            // قارئ «سورة كاملة»: ملف لكل سورة بنفس النمط (٠٠١.mp3 … ١١٤.mp3)
            if (!reciter.surahs.isEmpty()) return null;
            if (!reciter.availableSurahs.isEmpty() && !reciter.availableSurahs.containsKey(surah)) return null;
            return reciter.base + String.format(Locale.US, reciter.pattern, surah);
        }
        if (!reciter.availableSurahs.isEmpty() && !reciter.availableSurahs.containsKey(surah)) return null;
        // ملف مخصّص لآية بعينها (مصدر مصحّح لسورة معيّنة)
        java.util.Map<Integer, String> perAyah = reciter.ayahFiles.get(surah);
        if (perAyah != null) {
            String f = perAyah.get(ayah);
            if (f != null && f.length() > 0) {
                if (f.startsWith("http") || f.startsWith("asset:")) return f;
                return reciter.base + encodePath(f);
            }
        }
        return reciter.base + String.format(Locale.US, reciter.pattern, surah, ayah);
    }

    /** إزاحة أول آية في كل سورة في الترقيم المتصل (index 0 = سورة ١). */
    private int[] ayahOffsets = new int[0];

    /** رقم الآية في المصحف كله (١–٦٢٣٦) — الأساس اللي بيستخدمه مصدر {globalAyah}. */
    public int globalAyah(int surah, int ayah) {
        if (surah < 1 || surah > ayahOffsets.length - 1) return 0;
        return ayahOffsets[surah - 1] + ayah;
    }

    /** عدد المصادر البديلة المتاحة للقارئ (سورة كاملة أو آية بآية). */
    public int backupCount(Reciter r, boolean surahFile) {
        if (r == null) return 0;
        return surahFile ? r.surahBackups.size() : r.ayahBackups.size();
    }

    /** اسم المصدر البديل رقم {@code which} (من صفر)، أو "" لو مش موجود. */
    public String backupLabel(Reciter r, boolean surahFile, int which) {
        if (r == null) return "";
        java.util.List<String[]> list = surahFile ? r.surahBackups : r.ayahBackups;
        if (which < 0 || which >= list.size()) return "";
        return list.get(which)[0];
    }

    /**
     * رابط الملف من المصدر البديل رقم {@code which} (من صفر) لنفس القارئ ونفس (سورة، آية).
     * null لو مفيش بديل بالرقم ده.
     */
    public String backupUrl(Reciter r, int surah, int ayah, int which, boolean surahFile) {
        if (r == null) return null;
        java.util.List<String[]> list = surahFile ? r.surahBackups : r.ayahBackups;
        if (which < 0 || which >= list.size()) return null;
        String tpl = list.get(which)[1];
        if (tpl == null || tpl.length() == 0) return null;
        return fillTemplate(tpl, surah, Math.max(1, ayah), globalAyah(surah, Math.max(1, ayah)));
    }

    /** تعبئة قالب الرابط: أرقام السورة والآية (منفصلة أو ٣ خانات) ورقم الآية المتصل. */
    static String fillTemplate(String tpl, int surah, int ayah, int globalAyah) {
        String s = tpl;
        String s3 = String.format(Locale.US, "%03d", surah);
        String a3 = String.format(Locale.US, "%03d", ayah);
        s = s.replace("{surah3}", s3).replace("{s3}", s3).replace("{NNN}", s3);
        s = s.replace("{surah}", String.valueOf(surah)).replace("{s}", String.valueOf(surah));
        s = s.replace("{ayah3}", a3).replace("{globalAyah}", String.valueOf(globalAyah));
        return s;
    }

    /** يقرأ ملف المصادر البديلة (verified_live بس) ويربطه بكل قارئ بمعرّفه. */
    private void loadBackups(Context c, Reciter[] rr) throws Exception {
        JSONObject root = new JSONObject(readAsset(c, "quran/backup_sources.json"));
        JSONArray arr = root.optJSONArray("reciters");
        if (arr == null) return;
        java.util.Map<String, Reciter> byId = new java.util.HashMap<String, Reciter>();
        for (Reciter r : rr) if (r.id != null) byId.put(r.id, r);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Reciter r = byId.get(o.optString("id", ""));
            if (r == null) continue;
            readBackupList(o.optJSONArray("surah"), r.surahBackups);
            readBackupList(o.optJSONArray("ayah"), r.ayahBackups);
        }
    }

    private static void readBackupList(JSONArray a, java.util.List<String[]> into) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            JSONObject b = a.optJSONObject(i);
            if (b == null) continue;
            String url = b.optString("url", "");
            if (url.length() == 0) continue;
            String src = b.optString("source", "بديل");
            into.add(new String[]{src, url});
        }
    }

    /** هل القارئ عنده السورة دي كملف واحد (مش آية بآية)؟ */
    public boolean isSingleFile(Reciter reciter, int surah) {
        if (reciter == null) return false;
        if (reciter.surahs.containsKey(surah)) return true;
        return !reciter.isAyahMode() && reciter.surahs.isEmpty();
    }

    private static String encodePath(String file) {
        try {
            return java.net.URLEncoder.encode(file, "UTF-8").replace("+", "%20");
        } catch (Throwable t) {
            return file;
        }
    }

    /** نص للبحث: من غير تشكيل ولا فروق بين الألف والهمزة والتاء المربوطة. */
    public static String norm(String s) {
        return norm(s, 0);
    }

    /** كل كلمات النص المطبّعة — بتتبنى مرة واحدة مع الفهرس. */
    private static java.util.HashSet<String> corpusWords;

    static boolean isRealWord(String w) {
        if (w == null || w.isEmpty()) return false;
        java.util.HashSet<String> set = corpusWords;
        return set != null && set.contains(w);
    }

    /**
     * تطبيع البحث في القرآن.
     * variant=0: الألف الخنجرية (U+0670) تتشال — «الرحمٰن» ← «الرحمن».
     * variant=1: تتفسر ألف عادية — «إبرٰهيم» ← «ابراهيم» و«صلوٰة» ← «صلاه».
     * (الكتابة العثمانية بتكتب الألف الخنجرية مكان ألف عادية في كلمات كتير،
     * وبتكتبها في «الرحمن» من غير ما المستخدم يكتبها — فبنحتفظ بالشكلين ونطابق أي واحد.)
     * وتنوين الفتح + ألف (ـًا) بيتشالوا سوا عشان «محمدًا» تطابق «محمد».
     */
    public static String norm(String s, int variant) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\u064B' && i + 1 < s.length() && s.charAt(i + 1) == '\u0627') {
                i++;    // ألف التنوين مش ألف أصلية
                continue;
            }
            if (ch >= '\u0610' && ch <= '\u061A') continue;
            if (ch >= '\u064B' && ch <= '\u065F') continue;
            if (ch == '\u0640') continue;
            if (ch >= '\u06D6' && ch <= '\u06ED') continue;
            if (ch >= '\u06DF' && ch <= '\u06E8') continue;
            if (ch == '\u0670') {
                if (variant == 0) continue;
                if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\u0648') {
                    sb.setCharAt(sb.length() - 1, '\u0627');
                } else {
                    sb.append('\u0627');
                }
                continue;
            }
            switch (ch) {
                case '\u0671':
                case '\u0622':
                case '\u0623':
                case '\u0625':
                    ch = '\u0627';
                    break;
                case '\u0649':
                    ch = '\u064A';
                    break;
                case '\u0629':
                    ch = '\u0647';
                    break;
                case '\u0624':
                    ch = '\u0648';
                    break;
                case '\u0626':
                    ch = '\u064A';
                    break;
                default:
                    break;
            }
            sb.append(ch);
        }
        return sb.toString();
    }

    /**
     * الكلمة لازم تيجي كلمة كاملة بين مسافتين (أو في أول/آخر النص).
     * النص هنا مطبَّع (بلا تشكيل ولا كشيدة)، فالمقارنة حرفية على حدود الكلمة.
     */
    /** حروف الجر والعطف والاستقبال اللي بتلتصق بأول الكلمة. */
    static final String PREFIX_LETTERS = "وفبكل";

    static boolean hasWord(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty()) return false;
        int from = 0;
        int n = haystack.length();
        while (from <= n) {
            int sp = haystack.indexOf(' ', from);
            int end = sp < 0 ? n : sp;
            if (end > from && matchesWithPrefix(haystack.substring(from, end), needle)) return true;
            if (sp < 0) return false;
            from = sp + 1;
        }
        return false;
    }

    /**
     * الكلمة بتطابق لو كانت هي نفسها، أو بعد شيل حرف أو حرفين بادئة (و ف ب ك ل) وباقي على الأقل حرفين،
     * وأشكال «الله» اللي الألف بتتحذف فيها بعد اللام (لله، بالله، والله، فالله، كالله، تالله).
     */
    static boolean matchesWithPrefix(String word, String needle) {
        if (word == null || needle == null) return false;
        if (word.equals(needle)) return true;
        if ("الله".equals(needle) && word.length() <= 5 && word.endsWith("لله")) return true;
        // البادئة بتتطبق على كلمة حقيقية من ٣ حروف علاقل، وبحرف بادئة واحد بس:
        // تشيل حرفين كان بيطلّع مطابقات غلط (كانوا←انوا، فيها←يها).
        // مأجّل لحد ما عيب مكان التظليل يتأكد (طلب المراجع): القاعدة زي ما كانت.
        if (needle.length() < 3) return false;
        if (!isRealWord(needle)) return false;
        if (word.length() < 2) return false;
        if (PREFIX_LETTERS.indexOf(word.charAt(0)) < 0) return false;
        return word.substring(1).equals(needle);
    }

    /** الكلمة لازم تكون محصورة بين مسافتين (أو حدود النص). */
    static boolean hasWordExact(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty()) return false;
        int from = 0;
        while (true) {
            int i = haystack.indexOf(needle, from);
            if (i < 0) return false;
            boolean startOk = i == 0 || haystack.charAt(i - 1) == ' ';
            int end = i + needle.length();
            boolean endOk = end >= haystack.length() || haystack.charAt(end) == ' ';
            if (startOk && endOk) return true;
            from = i + 1;
        }
    }

    public List<Hit> search(String query, int limit) {
        List<Hit> out = new ArrayList<Hit>();
        if (!loaded) return out;
        String q0 = norm(query == null ? "" : query, 0).trim();
        String q1 = norm(query == null ? "" : query, 1).trim();
        if (q0.length() < 2) return out;
        boolean hasTwo = normalized2 != null && normalized2.length == normalized.length;
        int idx = 0;
        for (Surah su : surahs) {
            for (int k = 0; k < su.count; k++) {
                // مطابقة كلمة كاملة: «مع» ماتجيبش «معهم» ولا «جمع».
                boolean hit = hasWord(normalized[idx], q0)
                        || (hasTwo && hasWord(normalized2[idx], q1));
                if (hit) {
                    Hit h = new Hit();
                    h.surah = su.n;
                    h.ayah = k + 1;
                    h.text = su.ayat[k];
                    out.add(h);
                    if (limit > 0 && out.size() >= limit) return out;
                }
                idx++;
            }
        }
        return out;
    }

    /** كل نتايج البحث من غير سقف — الشاشة بتعرضهم على صفحات بدل ما تقصّهم في صمت. */
    public List<Hit> searchAll(String query) {
        return search(query, 0);
    }
}
