package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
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

/** صفحات الشيوخ: الشعراوي ودار الإفتاء وحازم شومان. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SheikhShotTest {

    private static final String DIR = "/tmp/sheikh-shots/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void shot(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة فيها محتوى", f.length() > 15000);
    }

    @Test
    public void threeSheikhPages() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        // ملف الفيد زي ما بينزل من النت (نفس محتوى اللي جوه التطبيق)
        java.nio.file.Files.copy(java.nio.file.Paths.get("app/src/main/assets/lectures_feed.json"),
                SheikhActivity.cacheFile(c).toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        String[] names = {"الشعراوي", "دار الإفتاء المصرية", "حازم شومان", "علي جمعة", "أسامة الأزهري"};
        String[] files = {"1-sharawi.png", "2-daralifta.png", "3-shouman.png", "4-gomaa.png", "5-azhari.png"};
        for (int i = 0; i < names.length; i++) {
            Intent it = new Intent(c, SheikhActivity.class).putExtra(SheikhActivity.EXTRA_NAME, names[i]);
            SheikhActivity a = Robolectric.buildActivity(SheikhActivity.class, it).setup().get();
            idle(400);
            shot(a.getWindow().getDecorView(), files[i]);
        }
    }
}
