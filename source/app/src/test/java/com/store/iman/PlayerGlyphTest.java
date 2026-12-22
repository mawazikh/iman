package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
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

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;

/**
 * مقاس رمز التشغيل/الإيقاف: قياس حبر الرمز بالبكسل + إن الزرارين (المصحف والاستماع)
 * بيرسموا الرمز من نفس المقاس (Ui.PLAY_GLYPH_DP) + لقطات للحالتين.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlayerGlyphTest {

    private static final String DIR = "/tmp/playerglyph/";

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    /** يرسم الأيقونة في مربع boxDp ويرجّع حدود الحبر بالـdp: {عرض, ارتفاع}. */
    private static float[] ink(int res, int boxDp) {
        Context c = RuntimeEnvironment.getApplication();
        int box = Ui.dp(c, boxDp);
        Drawable d = c.getDrawable(res);
        assertNotNull("الأيقونة موجودة: " + res, d);
        d.setBounds(0, 0, box, box);
        Bitmap b = Bitmap.createBitmap(box, box, Bitmap.Config.ARGB_8888);
        d.draw(new Canvas(b));
        int minX = box, minY = box, maxX = -1, maxY = -1;
        int[] px = new int[box * box];
        b.getPixels(px, 0, box, 0, 0, box, box);
        for (int y = 0; y < box; y++) {
            for (int x = 0; x < box; x++) {
                if ((px[y * box + x] >>> 24) > 40) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        float dens = c.getResources().getDisplayMetrics().density;
        return new float[]{(maxX - minX + 1) / dens, (maxY - minY + 1) / dens};
    }

    @Test
    public void glyphInkBeforeAndAfter() {
        float[] oldPlay = ink(R.drawable.ic_media_play, 30);
        float[] oldPause = ink(R.drawable.ic_media_pause, 30);
        float[] newPlay = ink(R.drawable.ic_player_play, Ui.PLAY_GLYPH_DP);
        float[] newPause = ink(R.drawable.ic_player_pause, Ui.PLAY_GLYPH_DP);
        System.out.printf("BEFORE play %.1fx%.1f dp  pause %.1fx%.1f dp%n", oldPlay[0], oldPlay[1], oldPause[0], oldPause[1]);
        System.out.printf("AFTER  play %.1fx%.1f dp  pause %.1fx%.1f dp%n", newPlay[0], newPlay[1], newPause[0], newPause[1]);
        System.out.println("GLYPH_DP " + Ui.PLAY_GLYPH_DP);
        assertTrue("رمز التشغيل كبر", newPlay[1] > oldPlay[1] * 1.3f);
        assertTrue("رمز الإيقاف كبر", newPause[1] > oldPause[1] * 1.3f);
    }

    /** الزرارين بياخدوا مقاس الرمز من نفس المكان: محتوى ٤٠dp جوّه إطار ٤٨dp. */
    @Test
    public void bothPlayersUseSameGlyphBox() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Activity p = Robolectric.buildActivity(QuranPlayerActivity.class,
                new Intent(c, QuranPlayerActivity.class)).setup().get();
        idle();
        Intent i = new Intent(c, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 1);
        Activity m = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();

        ImageView pb = (ImageView) field(QuranPlayerActivity.class, "playBtn").get(p);
        ImageView mb = (ImageView) field(MushafActivity.class, "playBtn").get(m);
        assertNotNull(pb);
        assertNotNull(mb);
        int box = Ui.dp(c, 48);
        assertEquals("إطار زرار الاستماع ٤٨dp", box, pb.getLayoutParams().height);
        assertEquals("إطار زرار المصحف ٤٨dp", box, mb.getLayoutParams().height);
        assertEquals("محتوى الرمز في الاستماع", Ui.dp(c, Ui.PLAY_GLYPH_DP), box - 2 * pb.getPaddingTop());
        assertEquals("محتوى الرمز في المصحف", Ui.dp(c, Ui.PLAY_GLYPH_DP), box - 2 * mb.getPaddingTop());
    }

    private static Field field(Class<?> k, String name) throws Exception {
        Field f = k.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        for (int k = 0; k < 3; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 1080, 1920);
            idle();
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        new File(DIR).mkdirs();
        FileOutputStream out = new FileOutputStream(new File(DIR, name));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT|" + new File(DIR, name).getAbsolutePath());
    }

    private static void cropAround(Activity a, ImageView b, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        Bitmap bmp = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        int[] xy = new int[2];
        b.getLocationInWindow(xy);
        int pad = 12;
        int l = Math.max(0, xy[0] - pad), t = Math.max(0, xy[1] - pad);
        int r = Math.min(1080, xy[0] + b.getWidth() + pad), bo = Math.min(1920, xy[1] + b.getHeight() + pad);
        Bitmap crop = Bitmap.createBitmap(bmp, l, t, r - l, bo - t);
        Bitmap big = Bitmap.createScaledBitmap(crop, (r - l) * 3, (bo - t) * 3, true);
        new File(DIR).mkdirs();
        FileOutputStream out = new FileOutputStream(new File(DIR, name));
        big.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("CROP|" + new File(DIR, name).getAbsolutePath() + "|" + big.getWidth() + "x" + big.getHeight());
    }

    @Test
    public void shotsBothPlayersBothStates() throws Exception {
        Context c = RuntimeEnvironment.getApplication();

        // مشغّل الاستماع: وهو واقف (سهم) وبعدين وهو شغّال (خطين)
        QuranPlayerActivity p = Robolectric.buildActivity(QuranPlayerActivity.class,
                new Intent(c, QuranPlayerActivity.class)).setup().get();
        idle();
        p.showPlayState(false);
        idle();
        shot(p, "listen-stopped.png");
        cropAround(p, (ImageView) field(QuranPlayerActivity.class, "playBtn").get(p), "listen-stopped-btn.png");
        p.showPlayState(true);
        idle();
        shot(p, "listen-playing.png");
        cropAround(p, (ImageView) field(QuranPlayerActivity.class, "playBtn").get(p), "listen-playing-btn.png");

        // مشغّل المصحف: نفس الحالتين من نفس المكان
        Intent i = new Intent(c, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 1);
        MushafActivity m = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle();
        java.lang.reflect.Method rp = MushafActivity.class.getDeclaredMethod("refreshPlayer");
        rp.setAccessible(true);
        Field act = QuranPlaybackService.class.getDeclaredField("active");
        act.setAccessible(true);
        Field pl = QuranPlaybackService.class.getDeclaredField("playing");
        pl.setAccessible(true);
        act.set(null, Boolean.FALSE);
        pl.set(null, Boolean.FALSE);
        rp.invoke(m);
        idle();
        shot(m, "mushaf-stopped.png");
        cropAround(m, (ImageView) field(MushafActivity.class, "playBtn").get(m), "mushaf-stopped-btn.png");
        act.set(null, Boolean.TRUE);
        pl.set(null, Boolean.TRUE);
        rp.invoke(m);
        idle();
        shot(m, "mushaf-playing.png");
        cropAround(m, (ImageView) field(MushafActivity.class, "playBtn").get(m), "mushaf-playing-btn.png");
        act.set(null, Boolean.FALSE);
        pl.set(null, Boolean.FALSE);
    }
}
