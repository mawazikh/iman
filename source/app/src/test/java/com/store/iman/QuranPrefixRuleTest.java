package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** قياس قاعدة البادئات (و ف ب ك ل) قبل/بعد، والأمثلة اللي اتغيرت. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class QuranPrefixRuleTest {

    private static QuranData load() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    /** المطابقة القديمة: الكلمة نفسها أو «و» ملتصقة/منفصلة. */
    private static boolean oldMatch(String hay, String needle) {
        return QuranData.hasWordExact(hay, needle)
                || QuranData.hasWordExact(hay, "\u0648" + needle)
                || QuranData.hasWordExact(hay, "\u0648 " + needle);
    }

    private static int countOld(QuranData d, String q) {
        String q0 = QuranData.norm(q, 0);
        int n = 0;
        for (int s = 1; s <= 114; s++) {
            QuranData.Surah su = d.surah(s);
            if (su == null) continue;
            for (int k = 0; k < su.count; k++) {
                if (oldMatch(QuranData.norm(su.ayat[k], 0), q0)) n++;
            }
        }
        return n;
    }

    @Test
    public void prefixRuleMeasurements() throws Exception {
        QuranData d = load();
        String[] qs = {"\u0627\u0644\u0644\u0647", "\u0627\u0644\u0635\u0644\u0627\u0629", "\u0645\u0639", "\u0631\u062d\u0645\u0629"};
        for (String q : qs) {
            int before = countOld(d, q);
            int after = d.searchAll(q).size();
            System.out.println("Q|" + q + "|before=" + before + "|after=" + after);
        }

        // أكتر الكلمات اللي عددها اتغير: نجمع الكلمات اللي بتظهر ببادئة في نفس الآية
        // من غير ما تكون ظاهرة بشكلها المجرّد.
        Map<String, Integer> gain = new HashMap<String, Integer>();
        Map<String, String> example = new HashMap<String, String>();
        Map<String, String> exampleAyah = new HashMap<String, String>();
        for (int s = 1; s <= 114; s++) {
            QuranData.Surah su = d.surah(s);
            if (su == null) continue;
            for (int k = 0; k < su.count; k++) {
                String n = QuranData.norm(su.ayat[k], 0);
                String[] w = n.split(" ");
                java.util.Set<String> present = new java.util.HashSet<String>();
                for (String x : w) present.add(x);
                for (String x : w) {
                    for (int c = 1; c <= 2 && c < x.length(); c++) {
                        if (QuranData.PREFIX_LETTERS.indexOf(x.charAt(c - 1)) < 0) break;
                        String rest = x.substring(c);
                        if (rest.length() < 2) break;
                        if (present.contains(rest)) continue;   // كانت بتطابق قبل كده برضه
                        Integer cur = gain.get(rest);
                        gain.put(rest, cur == null ? 1 : cur + 1);
                        if (!example.containsKey(rest)) {
                            example.put(rest, x);
                            exampleAyah.put(rest, s + ":" + (k + 1));
                        }
                    }
                }
            }
        }
        List<Map.Entry<String, Integer>> top = new ArrayList<Map.Entry<String, Integer>>(gain.entrySet());
        java.util.Collections.sort(top, new java.util.Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                return b.getValue() - a.getValue();
            }
        });
        int shown = 0;
        for (Map.Entry<String, Integer> e : top) {
            if (shown >= 10) break;
            System.out.println("TOP|" + e.getKey() + "|newMatches=" + e.getValue()
                    + "|example=" + example.get(e.getKey()) + "|at=" + exampleAyah.get(e.getKey()));
            shown++;
        }

        String[] qs2 = {"الله", "رحمة", "مع", "الصلاة"};
        for (String q : qs2) {
            String q0 = QuranData.norm(q, 0);
            int shown2 = 0;
            for (int s2 = 1; s2 <= 114 && shown2 < 3; s2++) {
                QuranData.Surah su2 = d.surah(s2);
                if (su2 == null) continue;
                for (int k2 = 0; k2 < su2.count && shown2 < 3; k2++) {
                    String n2 = QuranData.norm(su2.ayat[k2], 0);
                    boolean now = QuranData.hasWord(n2, q0);
                    boolean before = oldMatch(n2, q0);
                    if (now && !before) {
                        String w = "";
                        for (String x : n2.split(" ")) {
                            if (!x.equals(q0) && QuranData.matchesWithPrefix(x, q0)) { w = x; break; }
                        }
                        System.out.println("NEW|" + q + "|" + s2 + ":" + (k2 + 1) + "|word=" + w);
                        shown2++;
                    }
                }
            }
        }
        // أمثلة لازم تطابق: الصلاة ← بالصلاة / والصلوة، مع ← ومعهم، رحمة ← ورحمة
        assertTrue("«الصلاة» بتلاقي اللي قبلها ببادئة", d.searchAll("\u0627\u0644\u0635\u0644\u0627\u0629").size()
                > countOld(d, "\u0627\u0644\u0635\u0644\u0627\u0629"));
        assertTrue("«الله» بتلاقي «بالله»", d.searchAll("\u0627\u0644\u0644\u0647").size() > 1566);
    }
}
