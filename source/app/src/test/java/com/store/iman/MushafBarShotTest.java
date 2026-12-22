package com.store.iman;

import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;

/** لقطة حقيقية لشريط المشغل تحت في المصحف: زرار واحد (▶ وهو واقف، ❚❚ وهو شغّال). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafBarShotTest {

    private static final String DIR = "/tmp/mushaf-bar/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        for (int i = 0; i < 3; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(new File(dir, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static TextView playBtn(Activity a) throws Exception {
        Field f = MushafActivity.class.getDeclaredField("playBtn");
        f.setAccessible(true);
        TextView t = (TextView) f.get(a);
        assertNotNull("فيه زرار تحكم في الشريط", t);
        return t;
    }

    @Test
    public void capturePlayerBar() throws Exception {
        Intent i = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 1);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        // استنى صورة الصفحة تتحمّل
        Field f = MushafActivity.class.getDeclaredField("img");
        f.setAccessible(true);
        MushafActivity.PageView img = (MushafActivity.PageView) f.get(a);
        for (int k = 0; k < 60; k++) {
            idle();
            Object d = img == null ? null : img.getPage();
            if (d != null) break;
            Thread.sleep(200);
        }
        idle();

        TextView btn = playBtn(a);
        System.out.println("STOPPED_LABEL=[" + btn.getText() + "]");
        shot(a, "1-bar-stopped.png");

        // نخلي الخدمة «شغالة» ونعيد رسم الشريط: المفروض يبقى ❚❚
        Field act = QuranPlaybackService.class.getDeclaredField("active");
        act.setAccessible(true);
        act.set(null, Boolean.TRUE);
        Field pl = QuranPlaybackService.class.getDeclaredField("playing");
        pl.setAccessible(true);
        pl.set(null, Boolean.TRUE);
        java.lang.reflect.Method m = MushafActivity.class.getDeclaredMethod("refreshPlayer");
        m.setAccessible(true);
        m.invoke(a);
        idle();
        TextView btn2 = playBtn(a);
        System.out.println("PLAYING_LABEL=[" + btn2.getText() + "]");
        shot(a, "2-bar-playing.png");
    }
}
