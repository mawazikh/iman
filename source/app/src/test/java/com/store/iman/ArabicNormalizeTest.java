package com.store.iman;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ArabicNormalizeTest {

    @Test
    public void stripsTashkeel() {
        assertEquals("الرحمن الرحيم", ArabicNormalize.normalize("الرَّحْمَٰنِ الرَّحِيمِ"));
    }

    @Test
    public void mapsAlefForms() {
        assertEquals("ان ابراهيم امن", ArabicNormalize.normalize("أَن إبراهيم آمن"));
        assertEquals("ايمان", ArabicNormalize.normalize("إِيمَان"));
        assertEquals("الله", ArabicNormalize.normalize("ٱللَّه"));
    }

    @Test
    public void mapsAlefMaksuraAndTaaMarbuta() {
        assertEquals("علي هدي", ArabicNormalize.normalize("على هدى"));
        assertEquals("صلاه", ArabicNormalize.normalize("صلاة"));
    }

    @Test
    public void removesTatweelAndQuranicMarks() {
        assertEquals("محمد", ArabicNormalize.normalize("مـحـــمد"));
        assertEquals("قال", ArabicNormalize.normalize("قَالَ ۖ"));
    }

    @Test
    public void arabicCommaIsSeparatorNotGlue() {
        assertEquals("الصلاه خير من النوم", ArabicNormalize.normalize("الصلاة، خير من النوم؟"));
    }

    @Test
    public void punctuationBecomesSpaceAndSpacesCollapse() {
        assertEquals("قال رسول الله", ArabicNormalize.normalize("قال: رسولُ اللهِ."));
        assertEquals("حديث ٥", ArabicNormalize.normalize("  حديث   ٥  "));
        assertEquals("", ArabicNormalize.normalize("   ...  "));
    }

    @Test
    public void termsSplit() {
        assertArrayEquals(new String[]{"الصلاه", "خير", "من", "النوم"},
                ArabicNormalize.terms("الصلاة خير من النوم"));
        assertArrayEquals(new String[0], ArabicNormalize.terms("؟!"));
    }

    @Test
    public void matchExpressionAndsQuotedTerms() {
        assertEquals("\"الصلاه\" \"النوم\"",
                ArabicNormalize.matchExpression(new String[]{"الصلاه", "النوم"}));
    }

    @Test
    public void mapPointsBackToOriginalIndexes() {
        String src = "الرَّحْمَٰن";
        int[] map = new int[src.length() + 1];
        String norm = ArabicNormalize.normalizeWithMap(src, map);
        assertEquals("الرحمن", norm);
        // أول حرف مطبّع = أول حرف أصلي
        assertEquals(0, map[0]);
        // آخر حرف مطبّع (ن) لازم يشاور على حرف أصلي موجود في النص
        char last = src.charAt(map[norm.length() - 1]);
        assertEquals('ن', last);
    }
}
