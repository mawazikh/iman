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

import java.io.File;
import java.io.FileOutputStream;

/** ٨ لقطات: وضع عادي/شاشة كاملة × بتظليل/بدونه × صفحة بعلامة حزب/بدونها. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafTallShotTest {

    private static final String DIR = "/tmp/mushaf-tall/";

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void save(View root, String name) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static void shot(int page, int surah, int ayah, boolean full, boolean hl, String name) throws Exception {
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
        Intent i = new Intent(ctx, MushafActivity.class).putExtra(MushafActivity.EXTRA_PAGE, page);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(700);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2400);
        if (full) {
            a.toggleChrome();
            idle(700);
        }
        QuranPlaybackService.active = hl;
        QuranPlaybackService.playing = hl;
        QuranPlaybackService.surahNo = surah;
        QuranPlaybackService.ayahNo = ayah;
        java.lang.reflect.Method upd = MushafActivity.class.getDeclaredMethod("updateHighlight");
        upd.setAccessible(true);
        upd.invoke(a);
        idle(500);
        try {
            java.lang.reflect.Field fo = MushafActivity.class.getDeclaredField("overlay");
            fo.setAccessible(true);
            View ov = (View) fo.get(a);
            java.lang.reflect.Field fl = MushafActivity.class.getDeclaredField("pageLayer");
            fl.setAccessible(true);
            View pl = (View) fl.get(a);
            java.lang.reflect.Field fi = MushafActivity.class.getDeclaredField("img");
            fi.setAccessible(true);
            View iv = (View) fi.get(a);
            StringBuilder sb = new StringBuilder();
            sb.append("overlay left=").append(ov.getLeft()).append(" top=").append(ov.getTop())
              .append(" w=").append(ov.getWidth()).append(" h=").append(ov.getHeight())
              .append(" | pageLayer left=").append(pl.getLeft()).append(" top=").append(pl.getTop())
              .append(" w=").append(pl.getWidth()).append(" h=").append(pl.getHeight())
              .append(" | img left=").append(iv.getLeft()).append(" w=").append(iv.getWidth())
              .append(" h=").append(iv.getHeight());
            // where the overlay actually sits on screen (walk up to decor)
            int[] loc = new int[2]; ov.getLocationInWindow(loc);
            sb.append(" | overlay inWindow x=").append(loc[0]).append(" y=").append(loc[1]);
            int[] loc2 = new int[2]; pl.getLocationInWindow(loc2);
            sb.append(" | pageLayer inWindow x=").append(loc2[0]).append(" y=").append(loc2[1]);
            java.io.FileWriter fw = new java.io.FileWriter("/tmp/dbg-view.txt", true);
            fw.write(sb + "\n"); fw.close();
        } catch (Throwable t) {
            try { java.io.FileWriter fw = new java.io.FileWriter("/tmp/dbg-view.txt", true);
                fw.write("ERR " + t + "\n"); fw.close(); } catch (Throwable ignored) {}
        }
        save(root, name);
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
        a.finish();
        idle(200);
    }

    @Test
    public void tallFour() throws Exception {
        shot(142, 6, 111, false, true, "n142-normal-hl.png");
        shot(142, 6, 111, true, true, "n142-full-hl.png");
        shot(1, 1, 1, false, true, "n1-normal-hl.png");
        shot(1, 1, 1, true, true, "n1-full-hl.png");
    }
}
