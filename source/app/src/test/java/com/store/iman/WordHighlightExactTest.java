package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * قرار المالك (4.22): التظليل لازم يقع على الكلمة المطابقة **تمامًا**،
 * مش على أول كلمة تحتوي البحث («لا» كانت تظلل «ولا»).
 */
public class WordHighlightExactTest {

    private static String[] words(String s) {
        return s.trim().split("\\s+");
    }

    @Test
    public void exactMatchWinsOverSubstring() {
        // مفيش «لا» تامة → الخطة التانية (تحتوي) هي الصح هنا
        assertEquals(0, MushafActivity.wordIndexFor("ولا هم ينقذون شيئا", "لا"));

        String t2 = "لا هم ينقذون ولا هم";
        assertEquals(0, MushafActivity.wordIndexFor(t2, "لا"));

        String t3 = "بعضكم من بعض";
        assertEquals("«بعض» تروح للثانية مش «بعضكم»", 2, MushafActivity.wordIndexFor(t3, "بعض"));
    }

    @Test
    public void fallsBackToContainsWhenNoExactWord() {
        // «كهف» مش كلمة تامة في «الكهف» → الخطة التانية
        assertEquals(0, MushafActivity.wordIndexFor("الكهف", "كهف"));
        assertEquals(2, MushafActivity.wordIndexFor("قالوا يا ويلنا", "ويل"));
    }

    @Test
    public void choosesTheSameWordTheSearchMatchedOverCorpusSamples() {
        String[][] cases = {
                {"من", "ومن الناس من يقول آمنا بالله وباليوم الآخر وما هم بمؤمنين"},
                {"على", "وعلى ربهم يتوكلون"},
                {"إلا", "لا إله إلا هو"},
                {"لله", "الحمد لله رب العالمين"},
                {"سفيهنا", "وأنه كان يقول سفيهنا على الله شططا"},
        };
        for (String[] c : cases) {
            String term = c[0];
            String[] ws = words(c[1]);
            int picked = MushafActivity.wordIndexFor(c[1], term);
            assertTrue("«" + term + "» لازم تلاقي كلمة", picked >= 0);
            String got = ArabicNormalize.normalize(ws[picked]);
            String want = ArabicNormalize.normalize(term);
            // لو فيه تطابق تام في الآية، المختار لازم يكون هو
            boolean hasExact = false;
            for (String w : ws) if (ArabicNormalize.normalize(w).equals(want)) hasExact = true;
            if (hasExact) assertEquals("«" + term + "»", want, got);
            System.out.println("PICK " + term + " -> " + got + " (exact=" + hasExact + ")");
        }
    }
}
