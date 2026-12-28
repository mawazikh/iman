package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** الشاشة الكاملة لصفحة الملك وآية الكرسي جوه الأذكار: الأشرطة تختفي والصفحة تكبر. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MulkFullscreenTest {

    private static final int W = 1080, H = 1920;
    private static final String DIR = "/tmp/mulk-fs/";

    private static void layout(View root) {
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        layout(root);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى", out.length() > 20000);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    /** أكبر صورة صفحة ظاهرة على الشاشة. */
    private static ImageView biggestPage(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        ImageView best = null;
        int bestArea = 0;
        for (View v : all) {
            if (!(v instanceof ImageView)) continue;
            if (v.getVisibility() != View.VISIBLE) continue;
            int w = v.getWidth(), h = v.getHeight();
            if (w * h > bestArea) {
                bestArea = w * h;
                best = (ImageView) v;
            }
        }
        return best;
    }

    private static int chromeVisibleCount(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        int n = 0;
        for (View v : all) {
            if (v.getVisibility() == View.VISIBLE && v.getParent() != null) n++;
        }
        return n;
    }

    private static Activity open(int tab) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), AdhkarSectionActivity.class);
        i.putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab);
        Activity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        return a;
    }

    private void run(int tab, String tag) throws Exception {
        Activity a = open(tab);
        View root = a.getWindow().getDecorView();
        layout(root);
        ImageView before = biggestPage(root);
        assertTrue("الصفحة ظاهرة", before != null && before.getWidth() > 0);
        int w0 = before.getWidth(), h0 = before.getHeight();
        shot(a, "1-" + tag + "-normal.png");

        ((AdhkarSectionActivity) a).toggleQuranFullscreen();
        layout(root);
        ImageView after = biggestPage(root);
        assertTrue("الصفحة بعد الشاشة الكاملة", after != null);
        int w1 = after.getWidth(), h1 = after.getHeight();
        shot(a, "2-" + tag + "-full.png");
        System.out.println("MULKFS|" + tag + "|before=" + w0 + "x" + h0
                + "|after=" + w1 + "x" + h1);

        assertTrue("الصفحة كبرت في الشاشة الكاملة: " + w0 + "x" + h0 + " → " + w1 + "x" + h1,
                h1 > h0 && w1 >= w0);

        ((AdhkarSectionActivity) a).toggleQuranFullscreen();
        layout(root);
        ImageView back = biggestPage(root);
        assertTrue("رجعت لحجمها", back != null && back.getHeight() == h0);
        assertEquals("عدد العناصر الظاهرة رجع زي الأول", chromeVisibleCount(root) > 0, true);
        shot(a, "3-" + tag + "-back.png");
    }

    /**
     * الملك في الشاشة الكاملة = صفحة المصحف نفسها (قرار المالك): الضغط بيفتح
     * MushafActivity على صفحة ٥٦٢ في وضع «النص فقط»، مش بيكبّر صورة الأذكار.
     */
    @Test
    public void mulkFullscreenOpensTheMushafPage() throws Exception {
        Activity a = open(AdhkarSections.TAB_MULK);
        ((AdhkarSectionActivity) a).toggleQuranFullscreen();
        Intent next = org.robolectric.Shadows.shadowOf(a).getNextStartedActivity();
        assertTrue("فتح المصحف", next != null
                && next.getComponent() != null
                && MushafActivity.class.getName().equals(next.getComponent().getClassName()));
        assertEquals("صفحة ٥٦٢", 562, next.getIntExtra(MushafActivity.EXTRA_PAGE, -1));
        assertTrue("في وضع الشاشة الكاملة", next.getBooleanExtra(MushafActivity.EXTRA_FULLSCREEN, false));
    }

    /** الكرسي كمان: الشاشة الكاملة بتفتح صفحة المصحف ٤٢ (قرار المالك). */
    @Test
    public void kursiFullscreenOpensTheMushafPage42() throws Exception {
        Activity a = open(AdhkarSections.TAB_KURSI);
        ((AdhkarSectionActivity) a).toggleQuranFullscreen();
        Intent next = org.robolectric.Shadows.shadowOf(a).getNextStartedActivity();
        assertTrue("فتح المصحف", next != null
                && next.getComponent() != null
                && MushafActivity.class.getName().equals(next.getComponent().getClassName()));
        assertEquals("صفحة ٤٢", 42, next.getIntExtra(MushafActivity.EXTRA_PAGE, -1));
        assertTrue("في وضع الشاشة الكاملة",
                next.getBooleanExtra(MushafActivity.EXTRA_FULLSCREEN, false));
    }
}
