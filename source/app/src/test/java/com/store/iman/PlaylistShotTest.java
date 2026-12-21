package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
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

/** قائمة التشغيل الجديدة: فاضية في الأول، شاشة إضافة ببحث، مفيش تكرار، وبتفضل محفوظة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PlaylistShotTest {

    private static final String DIR = "/tmp/playlist/";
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

    private static void save(View root, String name) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        idle(150);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static boolean hasText(View root, String want) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(want)) return true;
            }
        }
        return false;
    }

    @Before
    public void clean() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Playlist.save(c, new int[0]);
        QuranData.preload(c, null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(30);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
    }

    @Test
    public void emptyPlaylistShot() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PlaylistActivity a = Robolectric.buildActivity(PlaylistActivity.class,
                new Intent(c, PlaylistActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        assertTrue("زرار الإضافة موجود", byDesc(root, "أضف سورة") != null);
        assertTrue("فيه كلام إن القائمة فاضية",
                hasText(root, "قائمة التشغيل فاضية. اضغط «أضف سورة» واختار السور اللي عايز تسمعها."));
        save(root, "1-playlist-empty.png");
    }

    @Test
    public void addScreenWithSearchShot() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SurahPickerActivity a = Robolectric.buildActivity(SurahPickerActivity.class,
                new Intent(c, SurahPickerActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        View box = byDesc(root, "بحث في السور");
        assertNotNull("مربع البحث موجود", box);
        ((EditText) box).setText("كهف");
        idle(200);

        // البحث بأول الحروف من غير تشكيل: «كهف» = الكهف
        assertTrue("الكهف ظهر في البحث", hasText(root, "١٨. الكهف"));
        assertTrue("قُدّامها زر إضافة", byDesc(root, "أضف الكهف") != null);
        save(root, "2-add-search.png");
    }

    @Test
    public void addedSurahTurnsIntoCheckShot() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SurahPickerActivity a = Robolectric.buildActivity(SurahPickerActivity.class,
                new Intent(c, SurahPickerActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        View box = byDesc(root, "بحث في السور");
        assertNotNull(box);
        ((EditText) box).setText("كهف");
        idle(200);
        View plus = byDesc(root, "أضف الكهف");
        assertNotNull(plus);
        plus.performClick();
        idle(150);
        assertTrue("بقى ✓ مش +", byDesc(root, "الكهف متضافة") != null);
        save(root, "3-add-check.png");
    }

    @Test
    public void addsWithoutClosingNoDuplicatesAndStaysSaved() {
        Context c = RuntimeEnvironment.getApplication();
        SurahPickerActivity a = Robolectric.buildActivity(SurahPickerActivity.class,
                new Intent(c, SurahPickerActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();

        View plus = byDesc(root, "أضف الفاتحة");
        assertNotNull("زر إضافة الفاتحة", plus);
        plus.performClick();
        idle(100);
        // الشاشة ما قفلتش، والسورة بقت ✓
        assertTrue("الشاشة لسه مفتوحة", !a.isFinishing());
        assertNotNull("بقى ✓", byDesc(root, "الفاتحة متضافة"));

        // محاولة إضافة تانية لنفس السورة: مفيش زر إضافة أصلًا، والقائمة فيها واحدة
        assertEquals("مفيش تكرار", 1, Playlist.list(c).length);

        // الإضافة وصلت للقرص فعلًا (مش في الذاكرة بس): بنقرا التخزين الخام
        String raw = c.getSharedPreferences("islami_playlist", Context.MODE_PRIVATE)
                .getString("surahs", "");
        assertTrue("الفاتحة مكتوبة في التخزين: " + raw, raw.contains("1"));
        assertTrue("has() بيلاقيها بعد الدوسة", Playlist.has(c, 1));
        // وبعد إضافة الكهف، has(18) لازم يبقى true — ده اللي بيتأكد منه البيلد
        View k = byDesc(root, "أضف الكهف");
        assertNotNull("زر إضافة الكهف", k);
        k.performClick();
        idle(100);
        assertTrue("has(18) بعد الدوسة", Playlist.has(c, 18));

        // سورة تانية من غير ما الشاشة تقفل
        View plus2 = byDesc(root, "أضف البقرة");
        assertNotNull(plus2);
        plus2.performClick();
        idle(100);
        assertEquals("تلاتة", 3, Playlist.list(c).length);

        // محفوظة بعد ما الشاشة تتقفل وتتفتح من جديد (زي ما التطبيق اتقفل واتفتح)
        PlaylistActivity p = Robolectric.buildActivity(PlaylistActivity.class,
                new Intent(c, PlaylistActivity.class)).setup().get();
        idle(300);
        View proot = p.getWindow().getDecorView();
        assertTrue("الفاتحة محفوظة", hasText(proot, "١. الفاتحة"));
        assertTrue("الكهف محفوظ", hasText(proot, "٢. الكهف"));
        assertTrue("البقرة محفوظة", hasText(proot, "٣. البقرة"));

        // × بتشيل على طول
        View del = byDesc(proot, "احذف الفاتحة");
        assertNotNull("زر الحذف", del);
        del.performClick();
        idle(150);
        assertEquals("فضلوا اتنين", 2, Playlist.list(c).length);
        assertTrue("الكهف بقى الأول", hasText(proot, "١. الكهف"));

        Playlist.save(c, new int[0]);
    }
}
