package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;

import org.junit.After;
import org.junit.Before;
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

/**
 * تنبيه السحور في رمضان: بيتفتح لوحده، والمفتاح بيبان متعلّم،
 * ولو المستخدم قفله بنفسه يفضل قافل لآخر رمضان، وأول ما رمضان يخلص يقفل.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SuhoorRamadanTest {

    private static final String DIR = "/downloads/screens/";
    private static final int W = 1080, H = 1920;

    private Context ctx;
    private Prefs prefs;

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

    private static CheckBox suhoorBox(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof CheckBox
                    && "تنبيه السحور قبل الفجر".contentEquals(((CheckBox) v).getText())) return (CheckBox) v;
        }
        return null;
    }

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = new Prefs(ctx);
        prefs.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        prefs.setSuhoorMonth("");
        Prefs.hijriMonthForTests = null;
        // نبدأ من حالة نظيفة: مفيش تفعيل ولا تجاوز
        prefs.setSuhoorEnabled(false);
    }

    @After
    public void tearDown() {
        Prefs.hijriMonthForTests = null;
    }

    /** الحالة ١: دخل رمضان ومحدش لمس حاجة → التنبيه شغّال والمربع متعلّم. */
    @Test
    public void ramadanTurnsItOnAndTicksTheBox() {
        Prefs.hijriMonthForTests = 9;
        assertTrue("التنبيه شغّال في رمضان", prefs.suhoorEffective());
        assertTrue("والمربع متعلّم", suhoorBox(adhanScreen()) != null && suhoorBox(adhanScreen()).isChecked());
    }

    /** الحالة ٢: قفله بنفسه جوه رمضان → قافل ومش بيتفتح لوحده تاني. */
    @Test
    public void manualOffInRamadanSticks() {
        Prefs.hijriMonthForTests = 9;
        assertTrue(prefs.suhoorEffective());
        prefs.setSuhoorEffective(false);
        assertFalse("قافل بعد قراره", prefs.suhoorEffective());
        assertFalse("ومش بيتفتح لوحده في فتحة تانية", prefs.suhoorEffective());
        CheckBox box = suhoorBox(adhanScreen());
        assertTrue("المربع مش متعلّم", box != null && !box.isChecked());
    }

    /** الحالة ٣: بره رمضان → قافل والمربع مش متعلّم، ومفتوح لو المستخدم فعّله. */
    @Test
    public void outsideRamadanItIsOffUnlessHeTurnsItOn() {
        Prefs.hijriMonthForTests = 10;
        assertFalse("قافل بره رمضان", prefs.suhoorEffective());
        assertFalse(suhoorBox(adhanScreen()).isChecked());
        prefs.setSuhoorEffective(true);
        assertTrue("لو فعّله بنفسه يشتغل", prefs.suhoorEffective());
    }

    /** نهاية رمضان: القفل بيتصفّر، والتنبيه يرجع مقفول. */
    @Test
    public void ramadanEndingTurnsItOff() {
        Prefs.hijriMonthForTests = 9;
        assertTrue(prefs.suhoorEffective());        // دخل رمضان
        Prefs.hijriMonthForTests = 10;              // خلص رمضان
        assertFalse("قفل بعد رمضان", prefs.suhoorEffective());
        assertFalse("والمفتاح المخزّن مقفول كمان", prefs.isSuhoorEnabled());
    }

    /** لقطة شاشة للحالة اللي هو بيسأل عنها: رمضان والمربع متعلّم. */
    @Test
    public void ramadanScreenShot() throws Exception {
        Prefs.hijriMonthForTests = 9;
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        idle(700);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(300);
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof android.widget.ScrollView) {
                ((android.widget.ScrollView) v).scrollTo(0, 100000);
                break;
            }
        }
        idle(300);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + "adhan-suhoor-ramadan.png");
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        a.finish();
    }

    private View adhanScreen() {
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        idle(500);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(200);
        return root;
    }
}
