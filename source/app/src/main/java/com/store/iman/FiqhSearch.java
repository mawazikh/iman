package com.store.iman;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * بحث الفقه الشامل: بيقرا الفهرس اللي بيتبني وقت البيلد
 * (assets/fiqh/fiqh_search_index.txt.gz — سطر لكل موضوع: الباب، الموضوع، الاسم، ثم النص المطبّع)
 * ويدوّر في عنوان الموضوع ونصه مع بعض، أوفلاين ومن غير أي شبكة.
 */
public class FiqhSearch {

    public static class Match {
        public int chapter;
        public int topic;
        public String name;
        public String chapterName;
        /** عدد مرات ظهور الجملة في النص — للترتيب. */
        public int hits;
        /** ٢ = الجملة في العنوان، ١ = الجملة في النص، ٠ = كل الكلمات بس متفرقة. */
        public int rank;
    }

    private static int[] chapters = new int[0];
    private static int[] topics = new int[0];
    private static String[] names = new String[0];
    /** نفس الاسم مطبّع وبمسافة قبله وبعده، لمطابقة حدود الكلمة. */
    private static String[] normNames = new String[0];
    private static String[] texts = new String[0];
    private static boolean loaded;
    private static boolean failed;

    /** آخر بحث مالوش جملة كاملة، بس فيه كل الكلمات متفرقة. */
    public static boolean lastQueryLoose;

    /** أرقام حقيقية من آخر تشغيل (مش تقديرات). */
    public static long lastLoadMs;
    public static long lastQueryMs;

    public static synchronized void load(Context context) {
        if (loaded || failed || context == null) return;
        long t0 = System.currentTimeMillis();
        try {
            // أدوات البناء بتفك الـ.gz وتشيل الامتداد، فبنجرب الاتنين (زي FiqhData).
            InputStream in;
            try {
                in = new BufferedInputStream(
                        context.getAssets().open("fiqh/fiqh_search_index.txt.gz"));
            } catch (Exception e) {
                in = new BufferedInputStream(
                        context.getAssets().open("fiqh/fiqh_search_index.txt"));
            }
            in.mark(2);
            int b1 = in.read();
            int b2 = in.read();
            in.reset();
            InputStream src = (b1 == 0x1f && b2 == 0x8b) ? new GZIPInputStream(in) : in;
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = src.read(chunk)) > 0) buf.write(chunk, 0, n);
            src.close();

            String[] lines = new String(buf.toByteArray(), "UTF-8").split("\n");
            int count = 0;
            for (String line : lines) if (line.indexOf('\t') > 0) count++;
            // سطرين لكل موضوع: الاسم، ثم النص المطبّع
            int topicsCount = count / 2;
            chapters = new int[topicsCount];
            topics = new int[topicsCount];
            names = new String[topicsCount];
            normNames = new String[topicsCount];
            texts = new String[topicsCount];

            int i = 0;
            int k = 0;
            while (i + 1 < lines.length && k < topicsCount) {
                String a = lines[i];
                String b = lines[i + 1];
                i += 2;
                String[] pa = a.split("\t");
                String[] pb = b.split("\t");
                if (pa.length < 3 || pb.length < 3) continue;
                chapters[k] = Integer.parseInt(pa[0].trim());
                topics[k] = Integer.parseInt(pa[1].trim());
                names[k] = pa[2];
                normNames[k] = " " + ArabicNormalize.normalize(pa[2]) + " ";
                // النص مطبّع أصلاً وقت البيلد، فبنحط مسافة قبله وبعده عشان
                // الكلمة تتطابق على حدودها مش جوه كلمة تانية.
                texts[k] = " " + pb[2] + " ";
                k++;
            }
            loaded = k > 0;
            failed = !loaded;
        } catch (Throwable t) {
            failed = true;
        }
        lastLoadMs = System.currentTimeMillis() - t0;
    }

    public static boolean isLoaded() {
        return loaded;
    }

    public static int topicsCount() {
        return names.length;
    }

    /**
     * بحث بالكلمات مع مطابقة على حدود الكلمة:
     * ١. كل كلمات البحث لازم تكون موجودة ككلمة كاملة (مش جوه كلمة تانية).
     * ٢. الترتيب: اللي فيه الجملة كاملة في العنوان الأول، بعده اللي فيها الجملة في النص،
     *    وبعدهم اللي فيه كل الكلمات بس مش ورا بعض.
     * ٣. لو مفيش ولا موضوع فيه كل الكلمات، بترجع لستة فاضية والشاشة بتقول «مفيش نتايج».
     */
    public static List<Match> search(Context context, String query, int limit) {
        long t0 = System.currentTimeMillis();
        List<Match> out = new ArrayList<Match>();
        String q = ArabicNormalize.normalize(query == null ? "" : query).trim();
        if (q.length() == 0 || !loaded) {
            lastQueryMs = System.currentTimeMillis() - t0;
            return out;
        }
        String[] terms = q.split(" ");
        String paddedQuery = " " + q + " ";
        List<String[]> chapterIndex = FiqhData.index(context);

        for (int i = 0; i < texts.length; i++) {
            String text = texts[i];
            String name = normNames[i];
            boolean all = true;
            for (String term : terms) {
                if (term.length() == 0) continue;
                if (!hasWord(text, term) && !hasWord(name, term)) {
                    all = false;
                    break;
                }
            }
            if (!all) continue;
            Match m = new Match();
            m.chapter = chapters[i];
            m.topic = topics[i];
            m.name = names[i];
            m.chapterName = m.chapter < chapterIndex.size() ? chapterIndex.get(m.chapter)[0] : "";
            boolean namePhrase = hasPhrase(name, paddedQuery);
            int phraseHits = countOccurrences(text, paddedQuery);
            m.rank = namePhrase ? 2 : (phraseHits > 0 ? 1 : 0);
            m.hits = phraseHits + (namePhrase ? 100 : 0);
            out.add(m);
        }
        Collections.sort(out, new Comparator<Match>() {
            @Override
            public int compare(Match a, Match b) {
                if (a.rank != b.rank) return b.rank - a.rank;
                if (a.hits != b.hits) return b.hits - a.hits;
                return a.chapter != b.chapter ? a.chapter - b.chapter : a.topic - b.topic;
            }
        });
        // لو فيه نتايج فيها الجملة كاملة، الباقي (كلمات متفرقة) حشو ومش بيتعرض
        boolean hasPhrase = false;
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i).rank >= 1) {
                hasPhrase = true;
                break;
            }
        }
        lastQueryLoose = !hasPhrase && !out.isEmpty();
        if (hasPhrase) {
            List<Match> tight = new ArrayList<Match>();
            for (int i = 0; i < out.size(); i++) {
                if (out.get(i).rank >= 1) tight.add(out.get(i));
            }
            out = tight;
        }
        if (out.size() > limit) out = new ArrayList<Match>(out.subList(0, limit));
        lastQueryMs = System.currentTimeMillis() - t0;
        return out;
    }

    /** كلمة كاملة في نص مطبّع مبطّن بمسافات، مع «ال» و«وال/فال/بال/كال/لال» قبلها. */
    private static boolean hasWord(String padded, String term) {
        if (padded.indexOf(" " + term + " ") >= 0) return true;
        if (padded.indexOf(" ال" + term + " ") >= 0) return true;
        for (int i = 0; i < PREFIXES.length; i++) {
            if (padded.indexOf(" " + PREFIXES[i] + "ال" + term + " ") >= 0) return true;
        }
        return false;
    }

    /** الجملة كاملة كلمات ورا بعض (مع نفس مراعاة «ال» على أول كلمة). */
    private static boolean hasPhrase(String padded, String paddedPhrase) {
        if (padded.indexOf(paddedPhrase) >= 0) return true;
        String first = paddedPhrase.substring(1, paddedPhrase.indexOf(' ', 1));
        String rest = paddedPhrase.substring(paddedPhrase.indexOf(' ', 1));
        return padded.indexOf(" ال" + first + rest) >= 0;
    }

    private static final String[] PREFIXES = {"و", "ف", "ب", "ك", "ل"};

    private static int countOccurrences(String text, String q) {
        int n = 0;
        int from = 0;
        while (true) {
            int at = text.indexOf(q, from);
            if (at < 0) break;
            n++;
            from = at + q.length();
            if (n > 50) break;
        }
        return n;
    }
}
