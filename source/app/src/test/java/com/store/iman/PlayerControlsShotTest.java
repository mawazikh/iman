package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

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

/** شاشة الاستماع كشاشة مشغل: كل الزراير موجودة + لقطة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlayerControlsShotTest {

    private static final String DIR = "/tmp/player-controls/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out, Class<?> type) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out, type);
        }
    }

    @Test
    public void playerHasAllControls() throws Exception {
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
        Intent i = new Intent(ctx, QuranPlayerActivity.class)
                .putExtra(QuranPlayerActivity.EXTRA_SURAH, 36);
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class, i).setup().get();
        idle(600);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);

        List<View> tvs = new ArrayList<>();
        collect(root, tvs, TextView.class);
        List<View> ivs = new ArrayList<>();
        collect(root, ivs, android.widget.ImageView.class);
        java.util.Set<String> descs = new java.util.HashSet<>();
        for (View v : ivs) {
            CharSequence d = v.getContentDescription();
            if (d != null) descs.add(d.toString());
        }
        System.out.println("DESCS " + descs);
        assertTrue("minus 10s icon", descs.contains("\u062a\u0623\u062e\u064a\u0631 \u0661\u0660 \u062b\u0648\u0627\u0646\u064a"));
        assertTrue("plus 10s icon", descs.contains("\u062a\u0642\u062f\u064a\u0645 \u0661\u0660 \u062b\u0648\u0627\u0646\u064a"));
        assertTrue("prev icon", descs.contains("\u0627\u0644\u0633\u0627\u0628\u0642"));
        assertTrue("next icon", descs.contains("\u0627\u0644\u062a\u0627\u0644\u064a"));
        assertTrue("playlist icon", descs.contains("\u0642\u0627\u0626\u0645\u0629 \u0627\u0644\u062a\u0634\u063a\u064a\u0644"));

        boolean emptyMsg = false;
        for (View v : tvs) {
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (t.contains("\u0627\u062e\u062a\u0627\u0631 \u0633\u0648\u0631\u0629")) emptyMsg = true;
        }
        assertTrue("empty state message", emptyMsg);
        shoot(root, "2-empty.png");

        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahName = "\u064a\u0633";
        QuranPlaybackService.reciterName = "\u0639\u0628\u062f \u0627\u0644\u0628\u0627\u0633\u0637 \u0639\u0628\u062f \u0627\u0644\u0635\u0645\u062f";
        QuranPlaybackService.positionMs = 96000;
        QuranPlaybackService.durationMs = 480000;
        java.lang.reflect.Method upd = QuranPlayerActivity.class.getDeclaredMethod("refresh");
        upd.setAccessible(true);
        upd.invoke(a);
        idle(300);
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);

        tvs.clear();
        collect(root, tvs, TextView.class);
        boolean name = false, reciter = false, elapsed = false, stopBtn = false;
        for (View v : tvs) {
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (t.equals("\u064a\u0633")) name = true;
            if (t.contains("\u0639\u0628\u062f \u0627\u0644\u0628\u0627\u0633\u0637")) reciter = true;
            if (t.equals("1:36")) elapsed = true;
            if (t.contains("\u0625\u064a\u0642\u0627\u0641")) stopBtn = true;
        }
        assertTrue("surah name shown", name);
        assertTrue("reciter shown", reciter);
        assertTrue("elapsed time shown", elapsed);
        boolean pauseDesc = false;
        for (View v : ivs) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().contains("\u0625\u064a\u0642\u0627\u0641")) pauseDesc = true;
        }
        assertTrue("play button in pause state", pauseDesc);
        shoot(root, "1-playing.png");
    }

    private static void shoot(View root, String name) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }
}
