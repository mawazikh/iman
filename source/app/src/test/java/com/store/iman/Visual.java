package com.store.iman;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * بوابة اللقطات: كل شاشة ليها صورة مرجعية معتمدة في app/src/test/resources/visual/.
 * اللقطة الحالية بتتحفظ في /tmp/visual/current/ دايمًا، والاختبار بيفشل لو الشاشة
 * اتغيرت عن المرجع أو لو مفيش مرجع معتمد.
 *
 * اعتماد صورة جديدة: bash scripts/visual.sh approve
 */
public final class Visual {

    public static final int W = 1080, H = 1920;
    public static final String CURRENT = "/tmp/visual/current/";
    public static final String DIFF = "/tmp/visual/diff/";

    /** نسبة البكسلات المسموح تختلف — أقل من ٠٫٠٥٪ (نص شاشة ١٠٨٠×١٩٢٠). */
    private static final double MAX_DIFF = 0.0005;

    private Visual() {
    }

    public static Bitmap draw(View root) {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        return bmp;
    }

    public static void save(Bitmap bmp, String dir, String name) throws Exception {
        File f = new File(dir + name + ".png");
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    /** بياخد لقطة الشاشة ويقارنها بالمرجع المعتمد. */
    public static void check(View root, String name) throws Exception {
        check(root, name, MAX_DIFF);
    }

    /** نفس الفحص بنسبة اختلاف مسموحة مختلفة (شاشات فيها وقت/تاريخ حقيقي). */
    public static void check(View root, String name, double tolerance) throws Exception {
        Bitmap now = draw(root);
        save(now, CURRENT, name);
        assertTrue("اللقطة فيها محتوى: " + name, new File(CURRENT + name + ".png").length() > 20000);

        InputStream in = Visual.class.getResourceAsStream("/visual/" + name + ".png");
        if (in == null) {
            fail("مفيش صورة مرجعية معتمدة للشاشة «" + name + "». راجع اللقطة في "
                    + CURRENT + name + ".png وبعدين اعتمدها بـ: bash scripts/visual.sh approve");
            return;
        }
        Bitmap base = BitmapFactory.decodeStream(in);
        in.close();
        if (base.getWidth() != now.getWidth() || base.getHeight() != now.getHeight()) {
            fail("مقاس اللقطة اتغير: " + name + " المرجع " + base.getWidth() + "x" + base.getHeight()
                    + " والحالي " + now.getWidth() + "x" + now.getHeight());
        }
        long diff = 0;
        for (int y = 0; y < now.getHeight(); y += 2) {
            for (int x = 0; x < now.getWidth(); x += 2) {
                int a = now.getPixel(x, y), b = base.getPixel(x, y);
                int dr = Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
                int dg = Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF));
                int db = Math.abs((a & 0xFF) - (b & 0xFF));
                if (Math.max(dr, Math.max(dg, db)) > 8) diff++;
            }
        }
        long total = (long) (now.getWidth() / 2) * (now.getHeight() / 2);
        double ratio = diff / (double) total;
        System.out.println("VISUAL " + name + " diff=" + diff + " (" + String.format(java.util.Locale.US, "%.4f%%", ratio * 100) + ")");
        if (ratio > tolerance) {
            save(now, DIFF, name);
            fail("الشاشة «" + name + "» اتغيرت عن المرجع: " + diff + " بكسل مختلف ("
                    + String.format(java.util.Locale.US, "%.3f%%", ratio * 100) + "). "
                    + "شوف اللقطة في " + CURRENT + name + ".png والفرق في " + DIFF + name + ".png. "
                    + "لو التغيير مقصود اعتمدها بـ: bash scripts/visual.sh approve");
        }
    }
}
