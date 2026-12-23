package com.store.iman;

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

/** لقطة مشغّل الدرس جوه التطبيق (شاشة المشغل نفسها). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LecturePlayerShotTest {

    private static final String DIR = System.getProperty("shot.dir", "/tmp/player-shots/");
    private static final int W = 1080, H = 1920;

    @Test
    public void playerScreen() throws Exception {
        android.content.Intent in = new android.content.Intent(
                RuntimeEnvironment.getApplication(), LecturePlayerActivity.class)
                .putExtra(LecturePlayerActivity.EXTRA_ID, "jMKS-yQzkF8")
                .putExtra(LecturePlayerActivity.EXTRA_TITLE,
                        "أنبياء ذكرهم القرآن ولا يعرف الكثيرون قصصهم… أسرار حياة إلياس")
                .putExtra(LecturePlayerActivity.EXTRA_SHEIKH, "الشعراوي")
                .putExtra(LecturePlayerActivity.EXTRA_DATE, "٢٦ نوفمبر ٢٠٢٦");
        LecturePlayerActivity a = Robolectric.buildActivity(LecturePlayerActivity.class, in).setup().get();
        for (int k = 0; k < 12; k++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, "lecture-player.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SHOT|lecture-player.png");
    }
}
