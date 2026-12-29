package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * اختيار الكلمة اللي تتظلل في صفحة المصحف بعد البحث.
 *
 * القاعدة (قرار ١٥ ديسمبر): الكلمة اللي اتبحث عنها بس هي اللي تتظلل.
 * والعيب اللي كان: `contains` نصي، فـ«من» كانت بتختار «مؤمنين» و«يعملون»
 * وأي كلمة فيها حروف «من» — والتظليل يقع على كلمة مالهاش علاقة بالبحث.
 */
public class WordIndexTest {

    /** الكلمة المستقلة. */
    @Test
    public void picksTheStandaloneWord() {
        String ayah = "وَمِنَ ٱلنَّاسِ مَن يَقُولُ ءَامَنَّا بِٱللَّهِ";
        assertEquals("مَن في أول الآية", 2, MushafActivity.wordIndexFor(ayah, "من"));
    }

    /** الكلمة اللي قبلها حرف بادئة واحد (و/ب/ل/ك) — قرار المالك. */
    @Test
    public void acceptsOnePrefixLetter() {
        assertEquals("وَمِن", 0, MushafActivity.wordIndexFor("وَمِنَ ٱلنَّاسِ", "من"));
        assertEquals("بِمَن", 0, MushafActivity.wordIndexFor("بِمَن يَشَآءُ", "من"));
        assertEquals("لِمَن", 0, MushafActivity.wordIndexFor("لِمَنِ ٱلْمُلْكُ", "من"));
        assertEquals("كَمَن", 0, MushafActivity.wordIndexFor("كَمَن مَّثَلُهُ", "من"));
    }

    /** ممنوع الاحتواء النصي: كلمات فيها حروف «من» مش مطابقة. */
    @Test
    public void neverMatchesInsideAnotherWord() {
        assertEquals("مؤمنين مش «من»", -1,
                MushafActivity.wordIndexFor("وَمَا هُم بِمُؤْمِنِينَ", "من"));
        assertEquals("يعملون مش «من»", -1,
                MushafActivity.wordIndexFor("يَجْعَلُونَ أَصَٰبِعَهُمْ", "من"));
        assertEquals("المنام مش «من»", -1,
                MushafActivity.wordIndexFor("رَأَىٰ فِي ٱلْمَنَامِ", "من"));
    }

    /** «الله» تتظلل في «بالله» كلمة كاملة (بادئة ب). */
    @Test
    public void allahWithPrefix() {
        assertEquals("بِٱللَّهِ", 0, MushafActivity.wordIndexFor("بِٱللَّهِ ٱلَّذِى", "الله"));
        assertTrue("بدون مطابقة → مفيش تظليل كلمة", MushafActivity.wordIndexFor("ٱلْحَمْدُ لِلَّهِ", "الصلاة") < 0);
    }
}
