package com.store.iman;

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

/** لقطة حقيقية من شاشة سجل المنبهات بعد إعادة بناء الجدولة — لإثبات سطر «sync بدأ». */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SyncLogShotTest {

    private static final String DIR = "/tmp/sync-log-shot/";
    private static final int W = 1080, H = 1920;

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void logShowsSyncStart() throws Exception {
        android.content.Context ctx = RuntimeEnvironment.getApplication();
        PrayerScheduler.rescheduleAll(ctx, com.store.iman.sched.AlarmSync.Reason.START);
        idle();

        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class,
                new Intent(ctx, AlarmLogActivity.class)).setup().get();
        for (int i = 0; i < 6; i++) idle();

        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle();
        }
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File d = new File(DIR);
        if (!d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(new File(d, "alarm-log-sync.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        System.out.println("SYNCLOG|shot=alarm-log-sync.png");
        a.finish();
    }
}
