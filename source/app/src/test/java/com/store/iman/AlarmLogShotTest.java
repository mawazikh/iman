package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** لقطة سجل المنبه — من جوه الشاشة نفسها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AlarmLogShotTest {

    private static final String DIR = "/tmp/alarm-log-shot/";

    @Test
    public void captureAlarmLog() throws Exception {
        // نكتب أحداث حقيقية في السجل عشان اللقطة تبان فيها حاجة
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        long now = System.currentTimeMillis();
        AlarmLog.record(ctx, "adhan", 1, now - 3600_000L);
        AlarmLog.record(ctx, "adhan", 2, now - 1800_000L);
        AlarmLog.record(ctx, "iqama", 2, now - 1500_000L);
        AlarmLog.note(ctx, "المنبه اتراجع: ٥ منبهات مضبوطة");
        AlarmLog.note(ctx, "استماع: البقرة — آية بآية — عبد الباسط عبد الصمد");
        AlarmLogActivity a = Robolectric.buildActivity(AlarmLogActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "alarm-log.png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("لقطة فيها محتوى", f.length() > 20000);
    }
}
