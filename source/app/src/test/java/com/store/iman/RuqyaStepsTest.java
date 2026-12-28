package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** صفة الرقية: ٧ خطوات مرقّمة، وكل خطوة تحتها نصها الكامل من المصدر. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RuqyaStepsTest {

    private static final String DIR = "/tmp/ruqya/";
    private static final int W = 1080, H = 1920;

    private static void idle(long ms) {
        org.robolectric.shadows.ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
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

    private static String allText(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        StringBuilder sb = new StringBuilder();
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null) sb.append(t).append('\n');
            }
        }
        return sb.toString();
    }

    private static void save(View root, String name) throws Exception {
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(40);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى", out.length() > 20000);
    }

    /** لقطة بحيث يبدأ العنوان المطلوب من أول الشاشة. */
    private static void saveAt(View root, String name, String headingPart) throws Exception {
        List<View> all = new ArrayList<>();
        collect(root, all);
        ScrollView sv = null;
        TextView target = null;
        for (View v : all) {
            if (v instanceof ScrollView && sv == null) sv = (ScrollView) v;
            if (v instanceof TextView && ((TextView) v).getText() != null
                    && ((TextView) v).getText().toString().contains(headingPart)) target = (TextView) v;
        }
        assertNotNull("لقيت العنوان: " + headingPart, target);
        assertNotNull("لقيت السكرول", sv);
        for (int k = 0; k < 4; k++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            idle(40);
        }
        int y = 0;
        View cur = target;
        while (cur != null && cur != sv) {
            y += cur.getTop();
            if (!(cur.getParent() instanceof View)) break;
            cur = (View) cur.getParent();
        }
        sv.scrollTo(0, Math.max(0, y - 10));
        idle(80);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File(DIR);
        if (!dir.exists()) dir.mkdirs();
        File out = new File(dir, name);
        FileOutputStream os = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
        os.close();
        assertTrue("اللقطة فيها محتوى", out.length() > 20000);
    }

    @Test
    public void sevenNumberedStepsWithFullText() throws Exception {
        RuqyaActivity a = Robolectric.buildActivity(RuqyaActivity.class).setup().get();
        idle(1200);
        View root = a.getWindow().getDecorView();
        String text = allText(root);

        Ruqya.Group method = null;
        for (Ruqya.Group g : Ruqya.groups()) if ("method".equals(g.id)) method = g;
        assertNotNull("فيه قسم صفة الرقية", method);
        assertEquals("عدد خطوات صفة الرقية", 7, method.items.size());

        String[] titles = {
                "النفث على محل المرض والدعاء",
                "الفاتحة سبع مرات",
                "آية الكرسي",
                "ما تيسر من القرآن",
                "الإخلاص والمعوذتين ثلاثًا",
                "دعاء: اللهم أذهب الباس رب الناس",
                "دعاء: باسم الله أرقيك",
        };
        for (String t : titles) assertTrue("الخطوة ظاهرة: " + t, text.contains(t));

        // كل خطوة تحتها نصها الكامل — مفيش إحالة على قسم تاني.
        int[] full = {1, 2, 4};
        for (int idx : full) {
            Ruqya.Item it = method.items.get(idx);
            assertTrue("الخطوة " + it.title + " نصها كامل: " + it.text.length(),
                    it.text.length() > 100);
            String head = it.text.substring(0, Math.min(30, it.text.length()));
            assertTrue("نص الخطوة ظاهر على الشاشة: " + it.title, text.contains(head));
        }
        assertTrue("مفيش إحالة على قسم تاني", !text.contains("النص كامل في قسم"));

        // النص الشرعي للدعاءين زي ما هو في الفتوى
        assertTrue("دعاء أذهب الباس بنصه",
                text.contains("اللهم أذهب الباس رب الناس، واشف أنت الشافي، لا شفاء إلا شفاؤك، شفاءً لا يغادر سقمًا"));
        assertTrue("دعاء باسم الله أرقيك بنصه",
                text.contains("باسم الله أرقيك من كل شيء يؤذيك، من شر كل نفس، أو عين حاسد، الله يشفيك باسم الله أرقيك"));
        assertTrue("مصدر القسم مذكور", text.contains("فتوى ابن باز"));
        assertTrue("١٧ آية لسه موجودة", text.contains("آيات قرآنية"));
        assertTrue("٧ أذكار لسه موجودة", text.contains("أذكار نبوية"));

        save(root, "1-ruqya-top.png");
        saveAt(root, "2-ruqya-steps.png", "خطوات مرقّمة");
        saveAt(root, "3-ruqya-muawwidhat.png", "الإخلاص والمعوذتين");
        System.out.println("RUQYA steps=" + method.items.size()
                + " | fatiha=" + method.items.get(1).text.length()
                + " | kursi=" + method.items.get(2).text.length()
                + " | muawwidhat=" + method.items.get(4).text.length());
    }
}
