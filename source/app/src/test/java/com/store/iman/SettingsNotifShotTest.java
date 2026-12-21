package com.store.iman;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;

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
 * صف «الإشعارات» في الإعدادات: حالته بتعكس الواقع، واللقطة بتوريه في مكانه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsNotifShotTest {

    private static final String DIR = "/downloads/screens/";
    private static final int W = 1080, H = 1920;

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

    private static CheckBox notifBox(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof CheckBox && "الإشعارات".contentEquals(((CheckBox) v).getText())) {
                return (CheckBox) v;
            }
        }
        return null;
    }

    private static void shot(android.app.Activity a, String name, View intoView) throws Exception {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(300);
        if (intoView != null) {
            // نزّل الشاشة لحد الصف المطلوب عشان يبان كامل في اللقطة.
            List<View> all = new ArrayList<>();
            collect(root, all);
            for (View v : all) {
                if (!(v instanceof android.widget.ScrollView)) continue;
                int top = 0;
                View cur = intoView;
                while (cur != null && cur != v) {
                    top += cur.getTop();
                    cur = (View) cur.getParent();
                }
                ((android.widget.ScrollView) v).scrollTo(0, Math.max(0, top - 300));
                break;
            }
            idle(300);
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT " + name);
    }

    @Test
    public void theRowReflectsRealityAndIsShownInSettings() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs p = new Prefs(c);
        p.setGeo("EG", "الجيزة", 30.0131, 31.2089);
        p.setNotificationsOn(true);
        Shadows.shadowOf((android.app.Application) c)
                .grantPermissions("android.permission.POST_NOTIFICATIONS");

        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle(600);
        CheckBox box = notifBox(a.getWindow().getDecorView());
        assertTrue("صف «الإشعارات» موجود في الإعدادات", box != null);
        assertTrue("مفتوح ومفيهوش مانع → علامة صح", box.isChecked());
        shot(a, "settings-notifications.png", box);
        a.finish();

        // المستخدم قفلها من الإعدادات → الصف مش متعلّم
        p.setNotificationsOn(false);
        SettingsActivity b = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle(600);
        assertFalse("مقفولة → مش متعلّم", notifBox(b.getWindow().getDecorView()).isChecked());
        b.finish();

        // مفتوحة في التطبيق بس إذن النظام مرفوض → الصف مش متعلّم (بيعكس الواقع)
        p.setNotificationsOn(true);
        Shadows.shadowOf((android.app.Application) c)
                .denyPermissions("android.permission.POST_NOTIFICATIONS");
        SettingsActivity d = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle(600);
        assertFalse("النظام مانع → مش متعلّم",
                notifBox(d.getWindow().getDecorView()).isChecked());
        d.finish();
    }
}
