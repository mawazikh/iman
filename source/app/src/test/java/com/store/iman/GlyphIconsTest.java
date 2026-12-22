package com.store.iman;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** رسم كل أيقونة لوحدها في مربع ٤٠dp للتأكد من شكلها الحقيقي. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GlyphIconsTest {

    private static void render(int res, String name) throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        int box = Ui.dp(c, 40);
        Drawable d = c.getDrawable(res);
        d.setBounds(0, 0, box, box);
        Bitmap b = Bitmap.createBitmap(box * 2, box * 2, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(0xFF0E2B26);
        cv.scale(2f, 2f);
        d.draw(cv);
        new File("/tmp/icons/").mkdirs();
        File out = new File("/tmp/icons/" + name + ".png");
        FileOutputStream os = new FileOutputStream(out);
        b.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        System.out.println("ICON|" + out.getAbsolutePath() + "|" + b.getWidth() + "x" + b.getHeight());
    }

    @Test
    public void both() throws Exception {
        render(R.drawable.ic_player_play, "play-new");
        render(R.drawable.ic_player_pause, "pause-new");
        render(R.drawable.ic_media_play, "play-old");
        render(R.drawable.ic_media_pause, "pause-old");
    }
}
