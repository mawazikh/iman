package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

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
import java.util.ArrayList;
import java.util.List;

/** لقطة لشاشة المساجد القريبة بعد إضافة زر Google Maps. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MosqueMapsButtonShotTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    @Test
    public void buttonIsOnScreen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = new Intent(c, NearbyMosquesActivity.class);
        i.putExtra(NearbyMosquesActivity.EXTRA_LAT, 30.0380);
        i.putExtra(NearbyMosquesActivity.EXTRA_LON, 31.2100);
        Activity a = Robolectric.buildActivity(NearbyMosquesActivity.class, i).setup().get();
        idle();

        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle();
        }

        List<TextView> all = new ArrayList<>();
        collect(root, all);
        TextView btn = null;
        for (TextView t : all) {
            if (t.getText() != null
                    && t.getText().toString().contains("البحث عن مساجد على Google Maps")) btn = t;
        }
        System.out.println("BUTTON_FOUND=" + (btn != null) + " visible="
                + (btn != null && btn.getVisibility() == View.VISIBLE));
        if (btn != null) {
            int[] pos = new int[2];
            btn.getLocationOnScreen(pos);
            System.out.println("BUTTON_POS=" + pos[0] + "," + pos[1] + " h=" + btn.getHeight());
        }

        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("/tmp/mosque/");
        dir.mkdirs();
        File out = new File(dir, "nearby-with-maps-button.png");
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("SHOT|" + out.getAbsolutePath() + "|" + out.length());
    }
}
