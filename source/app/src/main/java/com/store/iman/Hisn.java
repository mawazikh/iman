package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * حصن المسلم كامل من res/raw/hisn.json: 133 باب و302 ذكر،
 * لكل ذكر النص بالتشكيل وعدد التكرار والمرجع.
 */
public class Hisn {

    public static class Dhikr {
        public final String text;
        public final String reference;
        public final int repeat;
        /** العدد كما هو في الملف قبل أي استخراج من النص. */
        public final int fileRepeat;
        /**
         * مفتاح الفضل في assets/adhkar/fadl.json: «رقم الباب:رقم الذكر في الملف».
         * الجزء الأول من ذكر مقسّم بياخد مفتاح الذكر الأصلي، وباقي الأجزاء
         * بياخدوا نفس المفتاح بـ«#٢» و«#٣» عشان الفضل القديم ميتلخبطش.
         */
        public final String fadlKey;
        /** مفتاح المجموعة: الذكر اللي اتقسّم لكذا سورة ليهم نفس المفتاح ده. */
        public final String groupKey;

        Dhikr(String text, String reference, int fileRepeat, int repeat) {
            this(text, reference, fileRepeat, repeat, null, null);
        }

        Dhikr(String text, String reference, int fileRepeat, int repeat, String fadlKey) {
            this(text, reference, fileRepeat, repeat, fadlKey, null);
        }

        Dhikr(String text, String reference, int fileRepeat, int repeat, String fadlKey, String groupKey) {
            this.text = text;
            this.reference = reference;
            this.fileRepeat = fileRepeat < 1 ? 1 : fileRepeat;
            this.repeat = repeat < 1 ? 1 : repeat;
            this.fadlKey = fadlKey;
            this.groupKey = groupKey;
        }

        /** «مرة واحدة» أو «٣ مرات». */
        public String repeatLabel() {
            if (repeat == 1) return "مرة واحدة";
            if (repeat == 2) return "مرتين";
            if (repeat >= 3 && repeat <= 10) return Text.num(repeat) + " مرات";
            return Text.num(repeat) + " مرة";
        }
    }

    public static class Chapter {
        public final int number;
        public final String title;
        public final List<Dhikr> adhkar;

        Chapter(int number, String title, List<Dhikr> adhkar) {
            this.number = number;
            this.title = title;
            this.adhkar = adhkar;
        }
    }


    /**
     * الملف هو المرجع الأساسي للعدد، والنص بيغطيه بس لما الملف يقول مرة واحدة:
     * «ثلاثاً» = ٣، «مرتين» = ٢، «سبعاً» = ٧، «مائة مرة» = ١٠٠ … إلخ.
     */

    /** يشيل التشكيل ويوحّد الحروف عشان البحث في النص يبقى سهل. */
    private static String flatten(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c >= 0x06D6 && c <= 0x06ED) continue;
            if (c == 0x0670 || c == 0x0640) continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';
            if (c == '\u0649') c = '\u064A';
            if (c == '\u0629') c = '\u0647';
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * عدد الملف هو المرجع الأساسي. التعديل من النص مسموح في حالتين بس
     * (باب ٢٥ ذكر ١ = ٣، وباب ٢٥ ذكر ٤ = ٣٣) زي ما المستخدم حدد.
     */
    private static int resolveRepeat(int chapterNumber, int position, int fileRepeat, String text) {
        if (fileRepeat > 1) return fileRepeat;
        if (chapterNumber == 25 && (position == 1 || position == 4)) return countFromText(text);
        return 1;
    }

    static int countFromText(String text) {
        String flat = flatten(text);
        if (isNarration(flat)) return 1;
        int compound = compoundCount(flat);
        if (compound > 0) return compound;
        return singleCount(flat);
    }

    /** الحكم في الروايات اللي بتحكي فضل الذكر، مش أمر بالتكرار. */
    private static boolean isNarration(String flat) {
        String[] starts = {"قال ", "وقال ", "عن ", "روى ", "ذكر ", "كان ", "لما ", "مر ", "دخل "};
        for (int i = 0; i < starts.length; i++) {
            if (flat.startsWith(starts[i])) return true;
        }
        return false;
    }

    /** الأعداد المركبة الأولوية: «ثلاثا وثلاثين» = ٣٣، «تسعا وتسعين» = ٩٩. */
    private static final String[] TENS = {
            "عشرين", "ثلاثين", "اربعين", "خمسين", "ستين", "سبعين", "ثمانين", "تسعين"
    };
    private static final int[] TENS_VALUE = {20, 30, 40, 50, 60, 70, 80, 90};

    private static final String[] UNITS = {
            "احدي", "احدى", "واحده", "اثنتين", "اثنين",
            "ثلاثا", "ثلاث", "اربعا", "اربع", "خمسا", "خمس",
            "ستا", "ست", "سبعا", "سبع", "ثمانيا", "ثمان", "تسعا", "تسع"
    };
    private static final int[] UNIT_VALUE = {1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9};

    private static int compoundCount(String flat) {
        String[] tokens = flat.split("[^\\p{L}]+");
        int at = 0;
        for (int i = 0; i + 1 < tokens.length; i++) {
            String t = tokens[i];
            int pos = flat.indexOf(t, at);
            if (pos < 0) continue;
            at = pos + t.length();
            int unit = unitValue(t);
            if (unit <= 0) continue;
            String next = tokens[i + 1];
            if (next.length() < 4 || next.charAt(0) != '\u0648') continue;
            int tens = tensValue(next.substring(1));
            if (tens > 0 && (nearParen(flat, pos, t.length()) || followedBy(flat, pos + t.length(), "مره"))) {
                return tens + unit;
            }
        }
        return 0;
    }

    private static int singleCount(String flat) {
        String[] tokens = flat.split("[^\\p{L}]+");
        int at = 0;
        for (int i = 0; i < tokens.length; i++) {
            String t = tokens[i];
            int pos = flat.indexOf(t, at);
            if (pos < 0) continue;
            at = pos + t.length();
            int value = countWord(t);
            if (value <= 0) continue;
            boolean marra = followedBy(flat, at, "مره") || followedBy(flat, at, "مرات")
                    || followedBy(flat, at, "تكبيرات") || followedBy(flat, at, "تسبيحات");
            if (marra || nearParen(flat, pos, t.length())) return value;
        }
        return 1;
    }

    private static boolean nearParen(String flat, int pos, int len) {
        int before = pos - 1;
        while (before >= 0 && flat.charAt(before) == ' ') before--;
        char b = before >= 0 ? flat.charAt(before) : ' ';
        int after = pos + len;
        while (after < flat.length() && flat.charAt(after) == ' ') after++;
        char a = after < flat.length() ? flat.charAt(after) : ' ';
        return b == '(' || b == ')' || a == ')' || a == '(';
    }

    private static boolean followedBy(String flat, int from, String word) {
        int at = from;
        while (at < flat.length() && flat.charAt(at) == ' ') at++;
        return flat.startsWith(word, at);
    }

    /** كلمات العدد اللي بتدل على التكرار لوحدها. */
    private static int countWord(String t) {
        if (t.equals("مرتين") || t.equals("مرتان")) return 2;
        if (t.equals("ثلاثا") || t.equals("ثلاث")) return 3;
        if (t.equals("اربعا") || t.equals("اربع")) return 4;
        if (t.equals("خمسا") || t.equals("خمس")) return 5;
        if (t.equals("ستا") || t.equals("ست")) return 6;
        if (t.equals("سبعا") || t.equals("سبع")) return 7;
        if (t.equals("ثمانيا") || t.equals("ثمان")) return 8;
        if (t.equals("تسعا") || t.equals("تسع")) return 9;
        if (t.equals("عشرا") || t.equals("عشر")) return 10;
        if (t.equals("مائه") || t.equals("مايه")) return 100;
        if (t.equals("عشرين")) return 20;
        if (t.equals("ثلاثين")) return 30;
        if (t.equals("اربعين")) return 40;
        if (t.equals("خمسين")) return 50;
        if (t.equals("ستين")) return 60;
        if (t.equals("سبعين")) return 70;
        if (t.equals("ثمانين")) return 80;
        if (t.equals("تسعين")) return 90;
        return 0;
    }

    /** صيغة «ثلاثاً» / «سبعاً» / «عشراً» بتدل على العدد حتى لو من غير كلمة مرة. */
    private static boolean isCountForm(String t) {
        return t.endsWith("ا") && countWord(t) > 1 && t.length() > 3;
    }

    private static int unitValue(String t) {
        for (int i = 0; i < UNITS.length; i++) {
            if (UNITS[i].equals(t)) return UNIT_VALUE[i];
        }
        return 0;
    }

    private static int tensValue(String t) {
        for (int i = 0; i < TENS.length; i++) {
            if (TENS[i].equals(t)) return TENS_VALUE[i];
        }
        return 0;
    }

    /** البسملة بعد شيل التشكيل: «الرحمن» و«الرحمن» (بالكسر) بيتساووا. */
    private static final String BASMALA_FLAT = "بسم الله الرحمن الرحيم";

    /**
     * بيقسّم ذكر فيه أكتر من سورة لأكتر من ذكر: كل سورة بكارت لوحدها.
     * القسمة على بداية السورة (البسملة). الكلام اللي قبل أول بسملة بيفضل مع
     * السورة الأولى، واللي بعد آخر سورة بيفضل معاها (زي «ثم يمسح بهما…»
     * في أذكار النوم). التكرار والمرجع بيتنقلوا لكل جزء من برّه.
     */
    static List<String> splitSurahs(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            out.add(text == null ? "" : text);
            return out;
        }
        StringBuilder flat = new StringBuilder(text.length());
        int[] origin = new int[text.length()];
        boolean lastSpace = false;
        for (int i = 0; i < text.length(); i++) {
            char f = flatChar(text.charAt(i));
            if (f == 0) continue;
            if (f == ' ') {
                if (flat.length() == 0 || lastSpace) continue;
                lastSpace = true;
            } else {
                lastSpace = false;
            }
            origin[flat.length()] = i;
            flat.append(f);
        }
        List<Integer> starts = new ArrayList<>();
        int from = 0;
        while (from < flat.length()) {
            int at = flat.indexOf(BASMALA_FLAT, from);
            if (at < 0) break;
            starts.add(at);
            from = at + BASMALA_FLAT.length();
        }
        if (starts.size() < 2) {
            out.add(text.trim());
            return out;
        }
        for (int k = 0; k < starts.size(); k++) {
            int begin = k == 0 ? 0 : origin[starts.get(k)];
            int end = (k + 1 < starts.size()) ? origin[starts.get(k + 1)] : text.length();
            String part = text.substring(begin, end).trim();
            if (!part.isEmpty()) out.add(part);
        }
        if (out.isEmpty()) out.add(text.trim());
        return out;
    }

    /** حرف واحد بلا تشكيل ولا تطويل، و0 معناه «اتشال». */
    private static char flatChar(char c) {
        if (c >= 0x064B && c <= 0x0652) return 0;
        if (c >= 0x06D6 && c <= 0x06ED) return 0;
        if (c == 0x0670 || c == 0x0640) return 0;
        if (c == '\u0623' || c == '\u0625' || c == '\u0622') return '\u0627';
        if (c == '\u0649') return '\u064A';
        if (c == '\u0629') return '\u0647';
        return c;
    }

    private static List<Chapter> sChapters = null;

    /** بيقرأ الملف مرة واحدة ويخزنه في الذاكرة. */
    public static synchronized void load(Context context) {
        if (sChapters != null || context == null) return;
        try {
            InputStream in = context.getResources().openRawResource(R.raw.hisn);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            in.close();

            JSONObject root = new JSONObject(new String(buf.toByteArray(), "UTF-8"));
            JSONArray chapters = root.getJSONArray("chapters");
            List<Chapter> out = new ArrayList<>();
            for (int i = 0; i < chapters.length(); i++) {
                JSONObject c = chapters.getJSONObject(i);
                JSONArray adhkar = c.optJSONArray("adhkar");
                List<Dhikr> items = new ArrayList<>();
                if (adhkar != null) {
                    for (int k = 0; k < adhkar.length(); k++) {
                        JSONObject a = adhkar.getJSONObject(k);
                        String text = a.optString("text", "");
                        String ref = a.optString("reference", "");
                        int fileRepeat = a.optInt("repeat", 1);
                        int number = c.optInt("number", i + 1);
                        int repeat = resolveRepeat(number, k + 1, fileRepeat, text);
                        String base = number + ":" + (k + 1);
                        List<String> parts = splitSurahs(text);
                        for (int j = 0; j < parts.size(); j++) {
                            String key = j == 0 ? base : base + "#" + (j + 1);
                            String group = parts.size() > 1 ? base : null;
                            items.add(new Dhikr(parts.get(j), ref, fileRepeat, repeat, key, group));
                        }
                    }
                }
                String title = c.optString("title_search", c.optString("title", ""));
                out.add(new Chapter(c.optInt("number", i + 1), title, items));
            }
            sChapters = out;
        } catch (Throwable ignored) {
            // لو الملف مش مقروء الشاشة بتعرض رسالة بدل ما تقع
            sChapters = new ArrayList<>();
        }
    }

    public static List<Chapter> chapters() {
        return sChapters == null ? new ArrayList<Chapter>() : sChapters;
    }

    public static boolean isLoaded() {
        return sChapters != null && !sChapters.isEmpty();
    }

    public static Chapter chapter(int number) {
        for (Chapter c : chapters()) {
            if (c.number == number) return c;
        }
        return null;
    }

    /** بيجمع أبواب في قائمة واحدة مع الاحتفاظ برقم الباب لكل ذكر. */
    public static List<Chapter> chapters(int... numbers) {
        List<Chapter> out = new ArrayList<>();
        for (int n : numbers) {
            Chapter c = chapter(n);
            if (c != null) out.add(c);
        }
        return out;
    }

    public static int totalAdhkar() {
        int sum = 0;
        for (Chapter c : chapters()) sum += c.adhkar.size();
        return sum;
    }
}
