package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** التشغيل مربوط بالصفحة: بيقف عند آخر آية فيها ومش بيكمّل لسورة تانية. */
@RunWith(RobolectricTestRunner.class)
public class QuranPageBoundTest {

    @Test
    public void stopsAtLastAyahOfPage() {
        assertFalse("لسه في نص الصفحة", QuranPlaybackService.reachedPageEnd(2, 5, 2, 4));
        assertTrue("آخر آية في الصفحة", QuranPlaybackService.reachedPageEnd(2, 5, 2, 5));
        assertTrue("عدّيناها", QuranPlaybackService.reachedPageEnd(2, 5, 2, 6));
        assertFalse("سورة تانية", QuranPlaybackService.reachedPageEnd(2, 5, 3, 1));
        assertFalse("مفيش حد للصفحة", QuranPlaybackService.reachedPageEnd(0, 0, 2, 286));
    }
}
