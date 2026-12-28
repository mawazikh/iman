package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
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
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * قرار المالك (4.22): وضع الشاشة الكاملة في المصحف كان بيقفل على المستخدم —
 * مفيش زرار خروج، وزرار الرجوع بتاع النظام كان بينهي الشاشة كلها.
 * المطلوب: الرجوع يخرج من الوضع الكامل الأول، وفيه زرار ظاهر للخروج.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MushafFullscreenExitTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static boolean chromeHidden(MushafActivity a) throws Exception {
        Field f = MushafActivity.class.getDeclaredField("chromeHidden");
        f.setAccessible(true);
        return f.getBoolean(a);
    }

    private static void collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static ImageView exitIcon(Activity a) {
        List<View> imgs = new ArrayList<View>();
        collect(a.getWindow().getDecorView(), ImageView.class, imgs);
        for (View v : imgs) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().contains("خروج من الشاشة الكاملة")) return (ImageView) v;
        }
        return null;
    }

    private MushafActivity open() throws Exception {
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
        Intent i = new Intent(ctx, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, 142);
        MushafActivity a = Robolectric.buildActivity(MushafActivity.class, i).setup().get();
        idle(600);
        return a;
    }

    @Test
    public void backLeavesFullscreenInsteadOfClosingTheScreen() throws Exception {
        MushafActivity a = open();
        assertFalse("البداية مش شاشة كاملة", chromeHidden(a));

        a.toggleChrome();
        idle(400);
        assertTrue("دخلنا الشاشة الكاملة", chromeHidden(a));

        a.onBackPressed();
        idle(400);
        assertFalse("الرجوع خرج من الشاشة الكاملة", chromeHidden(a));
        assertFalse("الشاشة ما اتقفلتش", a.isFinishing());

        // رجوع تاني = قفل عادي، زي أي شاشة.
        a.onBackPressed();
        idle(200);
        assertTrue("رجوع تاني بيقفل الشاشة", a.isFinishing());
    }

    @Test
    public void fullscreenShowsAVisibleExitButton() throws Exception {
        MushafActivity a = open();
        a.toggleChrome();
        idle(500);
        List<View> imgs = new ArrayList<View>();
        collect(a.getWindow().getDecorView(), ImageView.class, imgs);
        for (View v : imgs) {
            CharSequence cd = v.getContentDescription();
            if (cd != null && cd.toString().contains("خروج")) {
                int[] loc = new int[2];
                v.getLocationOnScreen(loc);
                System.out.println("EXIT_ICON vis=" + v.getVisibility() + " shown=" + v.isShown()
                        + " size=" + v.getWidth() + "x" + v.getHeight()
                        + " at=" + loc[0] + "," + loc[1]
                        + " parent=" + (v.getParent() == null ? "null" : v.getParent().getClass().getSimpleName()));
            }
        }
        ImageView before = exitIcon(a);
        assertTrue("زرار الخروج موجود في الشجرة", before != null);
        assertTrue("ظاهر في الشاشة الكاملة", before.getVisibility() == View.VISIBLE);
        assertTrue("ومرسوم على الشاشة فعلًا", before.isShown() && before.getWidth() > 0);

        a.toggleChrome();
        idle(400);
        ImageView after = exitIcon(a);
        assertTrue("اتخفي تاني بعد الخروج", after != null && after.getVisibility() != View.VISIBLE);
    }
}
