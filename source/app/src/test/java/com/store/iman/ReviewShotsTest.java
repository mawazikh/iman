package com.store.iman;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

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

/** لقطات حقيقية من الشاشات: الملك والكرسي من غير مستطيل دهبي، سحب صفحة الملك، ورمز التشغيل. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReviewShotsTest {

    private static final int W = 1080, H = 1920;
    private static final String DIR = "/tmp/review-shots/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View byDesc(View root, String d) {
        List<View> all = new ArrayList<View>();
        collect(root, all);
        for (View v : all) if (d.equals(v.getContentDescription())) return v;
        return null;
    }

    private static Bitmap shot(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(100);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        return b;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
    }

    private static void drag(View target, float fromX, float fromY, float toX, float toY) {
        long t = SystemClock.uptimeMillis();
        target.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, fromY, 0));
        target.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_MOVE,
                (fromX + toX) / 2, (fromY + toY) / 2, 0));
        target.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, toX, toY, 0));
        target.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_UP, toX, toY, 0));
        idle(300);
    }

    @Test
    public void mulkAndKursiWithoutGoldRectangle() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        for (int[] tab : new int[][]{{AdhkarSections.TAB_MULK, 0}, {AdhkarSections.TAB_KURSI, 1}}) {
            Intent i = new Intent(ctx, AdhkarSectionActivity.class)
                    .putExtra(AdhkarSectionActivity.EXTRA_SECTION, tab[0]);
            AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i)
                    .setup().get();
            idle(900);
            save(shot(a.getWindow().getDecorView()),
                    tab[1] == 0 ? "adhkar-mulk.png" : "adhkar-kursi.png");
        }
    }

    @Test
    public void mulkPageAfterSwipe() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, AdhkarSectionActivity.class)
                .putExtra(AdhkarSectionActivity.EXTRA_SECTION, AdhkarSections.TAB_MULK);
        AdhkarSectionActivity a = Robolectric.buildActivity(AdhkarSectionActivity.class, i)
                .setup().get();
        idle(900);
        View root = a.getWindow().getDecorView();
        save(shot(root), "mulk-swipe-before.png");

        // سحب حقيقي بالإصبع على الصفحة: يمين = اللي بعدها في RTL
        // السحب بيتقرا في dispatchTouchEvent بتاع النشاط نفسه، مش في الـView
        long t = SystemClock.uptimeMillis();
        a.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, W * 0.25f, H * 0.5f, 0));
        a.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_MOVE, W * 0.5f, H * 0.5f, 0));
        a.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, W * 0.75f, H * 0.5f, 0));
        a.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_UP, W * 0.75f, H * 0.5f, 0));
        idle(400);
        save(shot(root), "mulk-swipe-after.png");
    }

    @Test
    public void playerButtonWithBiggerGlyph() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent i = new Intent(ctx, QuranPlayerActivity.class)
                .putExtra(QuranPlayerActivity.EXTRA_SURAH, 1);
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class, i)
                .setup().get();
        idle(700);
        Bitmap full = shot(a.getWindow().getDecorView());
        save(full, "player-full.png");
        // نفس اللقطة من المرجع المعتمد (الرمز القديم) عشان المقارنة تبقى حقيقية
        java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("visual/player-controls.png");
        if (in != null) {
            Bitmap ref = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            if (ref != null) save(ref, "player-reference.png");
        }
    }
}
