package com.store.iman;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

/** شاشة اختيار قارئ المصحف: قايمة من غير السطرين + بحث فوري بالاسم. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RecitersSearchShotTest {

    private static final String DIR = "/tmp/reciters-search/";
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

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    @Test
    public void pickerSearch() throws Exception {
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
        Intent i = new Intent(ctx, RecitersActivity.class)
                .putExtra(RecitersActivity.EXTRA_ONLY_FULL, true);
        RecitersActivity a = Robolectric.buildActivity(RecitersActivity.class, i).setup().get();
        idle(500);
        View root = a.getWindow().getDecorView();

        List<View> edits = new ArrayList<>();
        collect(root, edits, EditText.class);
        assertTrue("search box present", edits.size() == 1);
        EditText search = (EditText) edits.get(0);

        save(root, "1-list.png");
        List<View> tvs = new ArrayList<>();
        collect(root, tvs, TextView.class);
        boolean hasOldHint = false, hasMode = false;
        for (View v : tvs) {
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (t.contains("دول بس اللي عندهم")) hasOldHint = true;
            if (t.contains("آية بآية وسورة كاملة")) hasMode = true;
        }
        assertTrue("old hint removed", !hasOldHint);
        assertTrue("mode line removed", !hasMode);

        search.setText("احمد");
        idle(400);
        save(root, "2-search-results.png");
        tvs.clear();
        collect(root, tvs, TextView.class);
        int rows = 0;
        for (View v : tvs) {
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (t.contains("أحمد") || t.contains("احمد")) rows++;
        }
        assertTrue("search found reciters", rows >= 1);

        search.setText("ززززز");
        idle(400);
        save(root, "3-search-empty.png");
        tvs.clear();
        collect(root, tvs, TextView.class);
        boolean emptyLine = false;
        for (View v : tvs) {
            String t = ((TextView) v).getText() == null ? "" : ((TextView) v).getText().toString();
            if (t.contains("مفيش قارئ بالاسم ده")) emptyLine = true;
        }
        assertTrue("empty line shown", emptyLine);
    }
}
