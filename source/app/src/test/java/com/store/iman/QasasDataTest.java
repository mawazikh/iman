package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/** قصص الأنبياء: قراءة المحتوى من assets وتقسيمه على صفحات من غير فقد نص. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class QasasDataTest {

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        QasasData.resetForTests();
        QasasData.load(ctx);
    }

    @Test
    public void contentLoadsWithAllChaptersAndAppendices() {
        assertTrue("المحتوى اتحمّل: " + QasasData.lastError, QasasData.isLoaded());
        assertEquals("عدد الأبواب", 25, QasasData.chapters().size());
        assertEquals("عدد الملاحق", 10, QasasData.appendices().size());
        assertEquals("عقد المحتوى", 47, QasasData.lastCount);
    }

    @Test
    public void chapterHasBlocksAndFirstIsHeading() {
        QasasData.Node adam = QasasData.node("adam");
        assertNotNull("باب آدم موجود", adam);
        assertTrue("فيه بلوكات", adam.blocks.size() > 100);
        assertTrue("أول بلوك عنوان", adam.blocks.get(0).heading);
        assertFalse("العنوان مش فاضي", adam.blocks.get(0).text.trim().isEmpty());
    }

    @Test
    public void subChaptersAreReachable() {
        QasasData.Node muhammad = QasasData.node("muhammad");
        assertNotNull("باب محمد ﷺ", muhammad);
        assertEquals("٥ أبواب فرعية", 5, muhammad.children.size());
        QasasData.Node ghazawat = QasasData.node("ghazawat");
        assertNotNull("الغزوات", ghazawat);
        assertEquals("٧ سنوات", 7, ghazawat.children.size());
        assertNull("مفيش عقدة وهمية", QasasData.node("nope"));
    }

    @Test
    public void pagesSplitWithoutLosingText() {
        QasasData.Node adam = QasasData.node("adam");
        List<List<QasasData.Block>> pages = QasasData.pagesFor(adam, QasasChapterActivity.PAGE_CHARS);
        assertTrue("النص اتقسم صفحات كتير", pages.size() > 10);
        int wordsIn = 0, wordsOut = 0;
        for (QasasData.Block b : adam.blocks) wordsIn += b.text.trim().split("\\s+").length;
        for (List<QasasData.Block> page : pages) {
            int size = 0;
            for (QasasData.Block b : page) {
                size += b.text.length();
                wordsOut += b.text.trim().split("\\s+").length;
            }
            assertTrue("الصفحة مش أطول من الحد: " + size, size <= QasasChapterActivity.PAGE_CHARS * 2);
        }
        assertEquals("مفيش كلمة ضاعت", wordsIn, wordsOut);
    }

    @Test
    public void longParagraphIsCutOnWordBoundaries() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) sb.append("كلمة").append(i).append(' ');
        List<String> parts = QasasData.splitLong(sb.toString(), 100);
        assertTrue("اتقسم", parts.size() > 1);
        int words = 0;
        for (String p : parts) {
            assertTrue("جزء أطول من الحد", p.length() <= 100);
            words += p.trim().split("\\s+").length;
        }
        assertEquals("عدد الكلمات زي ما هو", 200, words);
    }
}
