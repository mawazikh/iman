package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** شاشة الفهرس وشاشة الباب: التحميل والتقسيم والتنقل والأبواب الفرعية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class QasasScreensTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.runUiThreadTasksIncludingDelayedTasks();
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static boolean hasText(View root, String want) {
        List<View> all = new ArrayList<View>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
                if (t.contains(want)) return true;
            }
        }
        return false;
    }

    private static void waitLoaded() throws Exception {
        for (int i = 0; i < 200 && !QasasData.isLoaded(); i++) {
            idle(50);
            Thread.sleep(10);
        }
        assertTrue("المحتوى اتحمّل: " + QasasData.lastError, QasasData.isLoaded());
    }

    @Before
    public void setUp() {
        QasasData.resetForTests();
    }

    @Test
    public void listShowsChaptersAndAppendices() throws Exception {
        QasasActivity a = Robolectric.buildActivity(QasasActivity.class).setup().get();
        waitLoaded();
        for (int i = 0; i < 200 && a.listForTest().getChildCount() == 0; i++) idle(50);
        assertNotNull("كارت الفهرس", a.listForTest());
        // عنوان الأبواب + ٢٥ باب + فاصل + عنوان الملاحق + ١٠ ملاحق
        assertEquals("كل الأبواب والملاحق ظاهرة (chapters=" + QasasData.chapters().size()
                + " apps=" + QasasData.appendices().size() + " err=" + QasasData.lastError
                + " note=" + (a.noteForTest() == null ? "null" : a.noteForTest().getText()) + ")",
                38, a.listForTest().getChildCount());
        assertTrue("فيه عنوان القسم", hasText(a.getWindow().getDecorView(), "قصص الأنبياء"));
        assertTrue("عدّاد الأبواب", hasText(a.getWindow().getDecorView(), "٢٥ باب"));
    }

    @Test
    public void chapterPagesAndSubChapters() throws Exception {
        Intent in = new Intent(RuntimeEnvironment.getApplication(), QasasChapterActivity.class);
        in.putExtra(QasasChapterActivity.EXTRA_NODE, "adam");
        QasasChapterActivity a = Robolectric.buildActivity(QasasChapterActivity.class, in).setup().get();
        for (int i = 0; i < 200 && a.pagesForTest().isEmpty(); i++) {
            idle(50);
            Thread.sleep(10);
        }
        assertTrue("النص اتقسم صفحات (loaded=" + QasasData.isLoaded() + " err=" + QasasData.lastError
                + " blocks=" + (QasasData.node("muhammad") == null ? -1 : QasasData.node("muhammad").blocks.size()) + ")",
                a.pagesForTest().size() > 10);
        assertEquals("بيبدأ من أول صفحة", 0, a.pageForTest());
        assertNotNull("فيه نص معروض", a.contentForTest());
        assertTrue("فيه محتوى في الصفحة", a.contentForTest().getChildCount() > 0);
        Intent m = new Intent(RuntimeEnvironment.getApplication(), QasasChapterActivity.class);
        m.putExtra(QasasChapterActivity.EXTRA_NODE, "muhammad");
        QasasChapterActivity mm = Robolectric.buildActivity(QasasChapterActivity.class, m).setup().get();
        idle(200);
        assertTrue("الأبواب الفرعية باينة", hasText(mm.getWindow().getDecorView(), "جوه الباب ده"));

        a.showPage(1);
        idle(100);
        assertEquals("اتنقل لصفحة ١", 1, a.pageForTest());
        a.showPage(0);
        assertEquals("رجعت لأول صفحة", 0, a.pageForTest());
    }
}
