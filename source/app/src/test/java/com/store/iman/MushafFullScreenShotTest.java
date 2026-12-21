package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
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
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafFullScreenShotTest {

    private static final String DIR = "/tmp/mushaf-full/";

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("لقطة فيها محتوى", f.length() > 20000);
    }

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static float pageScale(Activity a) {
        List<View> imgs = new ArrayList<>();
        collect(a.getWindow().getDecorView(), ImageView.class, imgs);
        float best = 0f;
        for (View v : imgs) if (v.getScaleX() > best && v.getWidth() > 500) best = v.getScaleX();
        return best;
    }

    @Test
    public void fullScreenTogglesBarsAndKeepsTextSize() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        android.content.Intent i = new android.content.Intent(ctx, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 142);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        List<View> icons = new ArrayList<>();
        collect(a.getWindow().getDecorView(), ImageView.class, icons);
        boolean hasFull = false;
        for (View v : icons) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().contains("شاشة كاملة")) hasFull = true;
        }
        System.out.println("FULLSCREEN_ICON=" + hasFull + " images=" + icons.size());
        assertTrue("فيه أيقونة شاشة كاملة", hasFull);
        shot(a, "1-normal.png");
        float before = pageScale(a);

        a.toggleChrome();
        idle(600);
        float after = pageScale(a);
        System.out.println("SCALE before=" + before + " after=" + after);
        // الشاشة الكاملة بقت بتكبّر الصفحة (تكبير على الطول + قص الزيادة العرضية)،
        // فالمقياس لازم يزيد أو يفضل زي ما هو، ومينفعش يصغر.
        assertTrue("الشاشة الكاملة مش بتصغّر الصفحة", after >= before - 0.001f);
        shot(a, "2-fullscreen.png");

        a.toggleChrome();
        idle(600);
        shot(a, "3-back.png");
        assertTrue("المقياس رجع زي الأول بعد الخروج", Math.abs(pageScale(a) - before) < 0.001f);
    }
}
