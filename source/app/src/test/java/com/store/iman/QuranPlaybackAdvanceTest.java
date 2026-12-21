package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * قاعدة التقدّم بين الآيات: المشغّل المجهّز بس هو اللي بيترقّى.
 * أي حاجة تانية (لسه بيتحمّل أو فشل) معناها إننا نبني مشغّل جديد للآية،
 * وإلا الطابور بيقف: الصوت بيسكت والتظليل بيفضل على آية مش شغالة.
 */
@RunWith(RobolectricTestRunner.class)
public class QuranPlaybackAdvanceTest {

    @Test
    public void onlyPreparedPrefetchIsPromoted() {
        assertFalse("مفيش مشغّل مجهّز: مفيش ترقية", QuranPlaybackService.canPromote(false, true));
        assertFalse("مشغّل لسه بيتحمّل: مفيش ترقية", QuranPlaybackService.canPromote(true, false));
        assertFalse("مفيش حاجة أصلاً", QuranPlaybackService.canPromote(false, false));
        assertTrue("مجهّز فعلاً: نرقّيه", QuranPlaybackService.canPromote(true, true));
    }

    /** طابور الاستماع: بيكمّل للي بعده، وبيقف عند آخر الطابور من غير لف. */
    @Test
    public void playlistMovesForwardAndStopsAtEnd() {
        int[] pl = {1, 2, 36};
        org.junit.Assert.assertEquals(1, QuranPlaybackService.playlistNext(pl, 0));
        org.junit.Assert.assertEquals(2, QuranPlaybackService.playlistNext(pl, 1));
        org.junit.Assert.assertEquals("آخر الطابور: مفيش لف على الأول",
                -1, QuranPlaybackService.playlistNext(pl, 2));
        org.junit.Assert.assertEquals("مفيش طابور: مفيش تقدّم",
                -1, QuranPlaybackService.playlistNext(null, 0));
    }

    /** الرجوع في الطابور بيقف عند الأول، ومش بيرجع لآخر الطابور. */
    @Test
    public void playlistBackStopsAtFirst() {
        int[] pl = {18, 19, 20};
        org.junit.Assert.assertEquals(1, QuranPlaybackService.playlistPrev(pl, 2));
        org.junit.Assert.assertEquals(0, QuranPlaybackService.playlistPrev(pl, 1));
        org.junit.Assert.assertEquals(-1, QuranPlaybackService.playlistPrev(pl, 0));
        org.junit.Assert.assertEquals(-1, QuranPlaybackService.playlistPrev(null, 0));
    }
}
