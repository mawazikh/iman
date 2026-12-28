package com.store.iman;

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

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;

/** صفحة الملك في ملء الشاشة = صفحة المصحف ٥٦٢ بنفس كود المصحف، والحبر بيلمس حرف الشاشة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafFromMulkTest {

    private static final String DIR = "/tmp/mulk-fs/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        org.robolectric.shadows.ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static Bitmap shot(android.app.Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(60);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى", out.length() > 20000);
        return bmp;
    }

    private MushafActivity open(int page) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_FULLSCREEN, true);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(4000);
        return a;
    }

    private static boolean isInk(int p) {
        int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
        return r > 120 && g > 100 && b < 130;
    }

    @Test
    public void mulkFullscreenIsTheMushafPageInTextOnlyMode() throws Exception {
        MushafActivity a = open(562);
        Bitmap bmp = shot(a, "4-mulk-fullscreen.png");
        assertTrue("الشاشة الكاملة شغالة", a.chromeHiddenForTest());
        assertTrue("وضع النص فقط", a.fsModeForTest() == 3);
        int w = bmp.getWidth(), h = bmp.getHeight();
        int left = -1, right = -1;
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y += 3) {
                if (isInk(bmp.getPixel(x, y))) {
                    if (left < 0) left = x;
                    right = x;
                    break;
                }
            }
        }
        assertTrue("فيه حبر", left >= 0 && right > left);
        System.out.println("MULKFS|ink|left=" + left + "|right=" + right + "|W=" + w
                + "|leftGap=" + left + "|rightGap=" + (w - 1 - right));
        assertTrue("الحبر بيبدأ من حرف الشاشة: " + left, left <= 24);
        assertTrue("والحبر بينتهي عند الحرف: " + right, w - 1 - right <= 24);
    }

    /** الكرسي كمان: صفحة ٤٢ بنفس الكود، والحبر بيلمس حرف الشاشة. */
    @Test
    public void kursiFullscreenIsTheMushafPage42() throws Exception {
        MushafActivity a = open(42);
        Bitmap bmp = shot(a, "6-kursi-fullscreen.png");
        assertTrue("الشاشة الكاملة شغالة", a.chromeHiddenForTest());
        assertTrue("وضع النص فقط", a.fsModeForTest() == 3);
        int w = bmp.getWidth(), h = bmp.getHeight();
        int left = -1, right = -1;
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y += 3) {
                if (isInk(bmp.getPixel(x, y))) {
                    if (left < 0) left = x;
                    right = x;
                    break;
                }
            }
        }
        assertTrue("فيه حبر", left >= 0 && right > left);
        System.out.println("KURSIFS|ink|left=" + left + "|right=" + right + "|W=" + w);
        assertTrue("الحبر بيلمس الشمال: " + left, left <= 40);
        assertTrue("الحبر بيلمس اليمين: " + right, w - 1 - right <= 40);
    }
}
