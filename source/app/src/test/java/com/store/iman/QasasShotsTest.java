package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/** لقطات حقيقية لشاشة قائمة الأبواب وشاشة الباب. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QasasShotsTest {

    private static final String DIR = "/tmp/qasas-shots/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.runUiThreadTasksIncludingDelayedTasks();
        sl.idle();
    }

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    @Test
    public void listAndChapterPages() throws Exception {
        QasasData.resetForTests();
        QasasData.load(RuntimeEnvironment.getApplication());
        QasasActivity list = Robolectric.buildActivity(QasasActivity.class).setup().get();
        idle(300);
        save(list.getWindow().getDecorView(), "qasas-list.png");

        Intent in = new Intent(RuntimeEnvironment.getApplication(), QasasChapterActivity.class);
        in.putExtra(QasasChapterActivity.EXTRA_NODE, "adam");
        QasasChapterActivity ch = Robolectric.buildActivity(QasasChapterActivity.class, in).setup().get();
        for (int i = 0; i < 200 && ch.pagesForTest().isEmpty(); i++) {
            idle(50);
            Thread.sleep(10);
        }
        assertTrue("فيه صفحات", ch.pagesForTest().size() > 1);
        idle(200);
        save(ch.getWindow().getDecorView(), "qasas-chapter-p1.png");
        ch.showPage(1);
        idle(200);
        save(ch.getWindow().getDecorView(), "qasas-chapter-p2.png");

        assertNotNull(list.listForTest());
    }

    @Test
    public void darkModeChapterPage() throws Exception {
        QasasData.resetForTests();
        QasasData.load(RuntimeEnvironment.getApplication());
        new Prefs(RuntimeEnvironment.getApplication()).setDarkMode(true);
        Intent in = new Intent(RuntimeEnvironment.getApplication(), QasasChapterActivity.class);
        in.putExtra(QasasChapterActivity.EXTRA_NODE, "nasab_mawlid");
        QasasChapterActivity ch = Robolectric.buildActivity(QasasChapterActivity.class, in).setup().get();
        for (int i = 0; i < 200 && ch.pagesForTest().isEmpty(); i++) {
            idle(50);
            Thread.sleep(10);
        }
        assertTrue("فيه صفحات", ch.pagesForTest().size() > 0);
        idle(200);
        save(ch.getWindow().getDecorView(), "qasas-chapter-dark.png");
        new Prefs(RuntimeEnvironment.getApplication()).setDarkMode(false);
    }
}
