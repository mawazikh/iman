package com.store.iman;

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

/** ٣ بدائل لأيقونة القارئ في شاشة الاستماع — لقطات للمالك يختار. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReciterIconShotTest {

    private static final String DIR = "/tmp/reciter-icons/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private void shot(int iconRes, String name) throws Exception {
        QuranListenActivity.reciterIconRes = iconRes;
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override public void onReady(boolean ok) { }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) { idle(50); }
        Intent i = new Intent(ctx, QuranListenActivity.class);
        QuranListenActivity a = Robolectric.buildActivity(QuranListenActivity.class, i).setup().get();
        idle(500);
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    @Test
    public void threeReciterIcons() throws Exception {
        shot(R.drawable.ic_reciter_mic, "1-mic.png");
        shot(R.drawable.ic_reciter_headset, "2-headset.png");
        shot(R.drawable.ic_reciter_person, "3-person-waves.png");
    }
}
