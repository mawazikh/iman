package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.FrameLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

/**
 * مشغل الدرس: بيحمّل صفحة التضمين مباشرة، والـUA مش ويب فيو،
 * وزرار الشاشة الكاملة بيدخل ويخرج من غير ما يقفل الشاشة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LecturePlayerTest {

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static WebView webOf(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (v instanceof WebView) return (WebView) v;
        return null;
    }

    /** كل تيست بياخد مجلد بيانات لوحده، فبنبني الكتالوج جوه التيست نفسه. */
    private static void buildDb() {
        LecturesDb db = new LecturesDb(RuntimeEnvironment.getApplication());
        try {
            if (!db.isReady()) db.build(null);
        } catch (Exception e) {
            throw new AssertionError("بناء الكتالوج فشل: " + e);
        }
    }

    private static Activity open(String vid) {
        buildDb();
        Intent i = new Intent(RuntimeEnvironment.getApplication(), LecturesPlayerActivity.class);
        i.putExtra(LecturesPlayerActivity.EXTRA_ID, vid);
        i.putExtra(LecturesPlayerActivity.EXTRA_TITLE, "درس تجريبي");
        i.putExtra(LecturesPlayerActivity.EXTRA_SHEIKH, "شيخ");
        Activity a = Robolectric.buildActivity(LecturesPlayerActivity.class, i).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        return a;
    }

    @Test
    public void embedPageAndBrowserUa() {
        Activity a = open("GE2jd6IUo9Q");
        WebView web = webOf(a.getWindow().getDecorView());
        assertNotNull("فيه ويب فيو", web);
        String ua = web.getSettings().getUserAgentString();
        assertFalse("الـUA مش ويب فيو: " + ua, ua.contains("; wv"));
        assertTrue("الـUA كروم", ua.contains("Chrome/"));
        assertTrue("جافاسكريبت", web.getSettings().getJavaScriptEnabled());
        String url = web.getUrl();
        assertTrue("صفحة التضمين مباشرة: " + url,
                url != null && url.startsWith("https://www.youtube.com/embed/GE2jd6IUo9Q"));
        assertTrue("autoplay وplaysinline", url.contains("playsinline=1"));
    }

    @Test
    public void fullscreenInAndOut() {
        LecturesPlayerActivity a = (LecturesPlayerActivity) open("77S5azAvkTE");
        View root = a.getWindow().getDecorView();
        WebView web = webOf(root);
        assertNotNull(web);

        // محاكاة ضغط يوتيوب على زرار التكبير
        View fake = new View(a);
        WebChromeClient.CustomViewCallback cb = new WebChromeClient.CustomViewCallback() {
            @Override public void onCustomViewHidden() { }
        };
        try {
            java.lang.reflect.Method m = LecturesPlayerActivity.class
                    .getDeclaredMethod("enterFullscreen", View.class,
                            WebChromeClient.CustomViewCallback.class);
            m.setAccessible(true);
            m.invoke(a, fake, cb);
        } catch (Exception e) {
            throw new AssertionError("مدخل الشاشة الكاملة مش موجود: " + e);
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        List<View> all = new ArrayList<>();
        collect(root, all);
        boolean fakeShown = false;
        for (View v : all) if (v == fake && v.getVisibility() == View.VISIBLE
                && v.getParent() != null) fakeShown = true;
        assertTrue("الفيديو اتحط فوق كل حاجة", fakeShown);
        assertEquals("الويب فيو اتخبى", View.INVISIBLE, web.getVisibility());

        // الرجوع بيخرج من الشاشة الكاملة ومش بيقفل الشاشة
        a.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertFalse("الشاشة لسه مفتوحة", a.isFinishing());
        assertEquals("الويب فيو رجع", View.VISIBLE, web.getVisibility());
        List<View> all2 = new ArrayList<>();
        collect(root, all2);
        boolean stillThere = false;
        for (View v : all2) if (v == fake && v.getParent() != null) stillThere = true;
        assertFalse("طبقة الشاشة الكاملة اتشالت", stillThere);
    }

    @Test
    public void embedDisabledShowsCard() {
        LecturesPlayerActivity a = (LecturesPlayerActivity) open("NwjNNRU0cIo");
        View root = a.getWindow().getDecorView();
        WebView web = webOf(root);
        assertNotNull(web);
        // سلسلة الحل بقت: مشغلنا (استخراج المسار) ← صفحة المشاهدة ← الكارت.
        // أول نداء بيجرّب الاستخراج (بيرجع فاشل في بيئة التست، مفيش شبكة)،
        // والنداء اللي بعده بيعرض الكارت — وده اللي التست بيتأكد منه.
        a.showEmbedCard();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        a.showEmbedCard();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("المشغل اتشال", View.GONE, web.getVisibility());
        List<View> all = new ArrayList<>();
        collect(root, all);
        boolean card = false, reason = false;
        for (View v : all) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t == null) continue;
                if (t.toString().contains("مش بيقبل التشغيل")) card = true;
                if (t.toString().contains("افتح في يوتيوب")) reason = true;
            }
        }
        assertTrue("كارت السبب ظاهر", card);
        assertTrue("طريق يوتيوب مذكور", reason);
    }

    @Test
    public void backWithoutFullscreenCloses() {
        LecturesPlayerActivity a = (LecturesPlayerActivity) open("TWCzSLUa85M");
        a.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("الرجوع العادي بيقفل الشاشة", a.isFinishing());
    }
}
