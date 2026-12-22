package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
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

/** لقطات صفحة الملك وآية الكرسي من قسم الأذكار — للتأكد إنهم بقوا بنفس ثيم المصحف. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MulkKursiShotTest {

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("/tmp/mushaf-shot/");
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
        assertTrue("اللقطة فيها محتوى", out.length() > 20000);
    }

    private static Activity open(int tab) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), AdhkarSectionActivity.class);
        i.putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab);
        Activity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        return a;
    }

    @Test
    public void mulkPage() throws Exception {
        Activity a = open(AdhkarSections.TAB_MULK);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Thread.sleep(600);
        shot(a, "adhkar-mulk.png");
    }

    @Test
    public void kursiPage() throws Exception {
        Activity a = open(AdhkarSections.TAB_KURSI);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Thread.sleep(600);
        shot(a, "adhkar-kursi.png");
    }
}
