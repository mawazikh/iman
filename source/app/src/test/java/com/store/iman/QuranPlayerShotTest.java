package com.store.iman;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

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
 * لقطات حقيقية لشاشة القرآن: المربعين (قراءة + أيقونة التشغيل)، وحالة البحث.
 * الرسم بالبكسل من الكود نفسه، مش موك.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QuranPlayerShotTest {

    private static final String DIR = "/tmp/quran-player-shots/";

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080;
        int h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 20000);
    }

    private static void shotView(View root, String name) throws Exception {
        int w = 1080;
        int h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFFF4F1E8);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 20000);
    }

    /** أعلى نقطة تمرير ظاهرة في الشيت. */

    private static List<String> texts(android.app.Activity a) {
        List<View> v = new ArrayList<>();
        collect(a.getWindow().getDecorView(), TextView.class, v);
        List<String> out = new ArrayList<>();
        for (View t : v) out.add(((TextView) t).getText() == null ? "" : ((TextView) t).getText().toString());
        return out;
    }

    private static int surahRows(List<String> texts) {
        int n = 0;
        for (String t : texts) if (t.matches("^[\u0660-\u0669]+\\. .*")) n++;
        return n;
    }

    private static int svTop(android.app.Dialog d) {
        List<View> svs = new ArrayList<>();
        collect(d.getWindow().getDecorView(), android.widget.ScrollView.class, svs);
        if (svs.isEmpty()) return 0;
        return ((android.widget.ScrollView) svs.get(0)).getScrollY();
    }

    /** ظاهر فعلاً: هو وكل أبوه. */
    private static boolean visible(View v) {
        View cur = v;
        while (cur != null) {
            if (cur.getVisibility() != View.VISIBLE) return false;
            if (!(cur.getParent() instanceof View)) break;
            cur = (View) cur.getParent();
        }
        return true;
    }

    private static void collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    @Test
    public void capturePlayer() throws Exception {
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
        assertTrue("بيانات القرآن لازم تتحمّل", QuranData.get().isLoaded());

        // اختيار جزء ٣٠ = نقطة بداية جوه الطابور الكامل.
        android.content.Intent i = new android.content.Intent(ctx, QuranPlayerActivity.class);
        i.putExtra(QuranPlayerActivity.EXTRA_JUZ, 30);
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class, i).setup().get();
        idle(300);

        List<View> texts = new ArrayList<>();
        collect(a.getWindow().getDecorView(), TextView.class, texts);
        List<String> all = new ArrayList<>();
        for (View t : texts) {
            if (visible(t)) {
                all.add(((TextView) t).getText() == null ? "" : ((TextView) t).getText().toString());
            }
        }
        System.out.println("PLAYER_TEXTS=" + all);
        assertTrue("مفيش كلمة «واقف»", !all.contains("واقف"));
        assertTrue("مفيش عنوان «الطابور» على الشاشة", !all.contains("الطابور"));
        assertTrue("مفيش سطر المصدر", !all.toString().contains("المصدر"));
        // «اختار سورة من القائمة وابدأ التشغيل» هو نص الحالة الفاضية (مفيش حاجة شغالة)،
        // مش كارت إرشادي فوق الأيقونات — فبيظهر في وضع السكون بالظبط مرة واحدة،
        // ولازم يختفي أول ما يبقى فيه سورة شغالة (التأكيد تحت في حالة التشغيل).
        int emptyHints = 0;
        for (String t : all) if (t.startsWith("اختار")) emptyHints++;
        assertEquals("نص الحالة الفاضية ظاهر مرة واحدة وقت السكون", 1, emptyHints);
        // القايمة مش مفرودة على الشاشة
        for (String t : all) {
            assertTrue("القايمة مش مفرودة: " + t, !t.startsWith("1. الفاتحة"));
        }
        assertTrue("مفيش اسم سورة في وضع السكون", !all.toString().contains("النبإ"));

        List<View> icons = new ArrayList<>();
        collect(a.getWindow().getDecorView(), ImageView.class, icons);
        System.out.println("PLAYER_ICONS=" + icons.size());
        assertTrue("٤ أيقونات: تلات تحكّم + بلاي ليست", icons.size() >= 4);
        shot(a, "1-player-idle.png");

        // حالة التشغيل: اسم السورة + القارئ + شريط التقدم
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahName = "النبإ";
        QuranPlaybackService.reciterName = "مشاري راشد العفاسي";
        QuranPlaybackService.playlistPos = 77;
        QuranPlaybackService.positionMs = 65000;
        QuranPlaybackService.durationMs = 240000;
        // onResume بيعيد تشغيل مؤقّت التحديث، وبعدها الشاشة بتقرا الحالة الجديدة.
        a.onResume();
        a.refresh();
        idle(800);
        System.out.println("DBG active=" + QuranPlaybackService.active
                + " playing=" + QuranPlaybackService.playing
                + " surah=" + QuranPlaybackService.surahName
                + " dur=" + QuranPlaybackService.durationMs);
        List<View> texts2 = new ArrayList<>();
        collect(a.getWindow().getDecorView(), TextView.class, texts2);
        List<String> playing = new ArrayList<>();
        for (View t : texts2) {
            if (visible(t)) {
                playing.add(((TextView) t).getText() == null ? "" : ((TextView) t).getText().toString());
            }
        }
        System.out.println("PLAYING_TEXTS=" + playing);
        // وقت التشغيل مفيش أي نص إرشادي — الشاشة بتعرض السورة والقارئ والوقت بس.
        for (String t : playing) {
            assertTrue("مفيش نص إرشادي وقت التشغيل: " + t, !t.startsWith("اختار"));
        }
        assertTrue("اسم السورة ظاهر", playing.contains("النبإ"));
        assertTrue("اسم القارئ ظاهر", playing.contains("مشاري راشد العفاسي"));
        assertTrue("وقت الحالي ظاهر", playing.contains("1:05"));
        assertTrue("المتبقي ظاهر", playing.toString().contains("-2:55"));
        shot(a, "2-player-playing.png");

        // زرار البلاي ليست بيفتح الطابور كامل
        // زرار الطابور اتوصيفه في التطبيق بالعربي: «قائمة التشغيل» (QuranPlayerActivity:310)،
        // مش "playlist" — والتست كان بيدوّر على الاسم القديم وبيقع على أي أيقونة.
        View playlistBtn = null;
        for (View v : icons) {
            if (v.getContentDescription() != null
                    && v.getContentDescription().toString().contains("قائمة التشغيل")) {
                playlistBtn = v;
            }
        }
        assertNotNull("زرار «قائمة التشغيل» موجود", playlistBtn);
        playlistBtn.performClick();
        idle(300);
        // الطابور بقى شاشة لوحده (`PlaylistActivity`)، مش شيت/ديالوج — والتست كان لسه
        // مستني Dialog. بنتأكد إن الزرار فتح الشاشة الصح وبعدين نقرا محتواها.
        android.content.Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("زرار الطابور فتح شاشة", next);
        assertNotNull(next.getComponent());
        assertEquals("الطابور بيفتح PlaylistActivity",
                PlaylistActivity.class.getName(), next.getComponent().getClassName());

        PlaylistActivity pl = Robolectric.buildActivity(PlaylistActivity.class, next).setup().get();
        idle(300);
        // شاشة الطابور بتعرض **قائمة المستخدم المحفوظة** (Playlist.list) مش الـ١١٤ كلهم،
        // وبتكون فاضية في تست جديد — بنتأكد من الحالتين.
        List<String> rowsText = texts(pl);
        System.out.println("SHEET_EMPTY_TEXTS=" + rowsText);
        assertTrue("حالة فاضية: رسالة «قائمة التشغيل فاضية»",
                rowsText.toString().contains("قائمة التشغيل فاضية"));
        assertEquals("مفيش سطور سور في القائمة الفاضية", 0, surahRows(rowsText));

        // بنضيف سورتين ونرجع للشاشة — لازم يظهروا بترقيم عربي.
        Playlist.add(ctx, 1);
        Playlist.add(ctx, 78);
        pl.onResume();
        idle(300);
        List<String> filled = texts(pl);
        System.out.println("SHEET_ROWS=" + surahRows(filled) + " first=" + filled);
        assertEquals("سورتين في الطابور", 2, surahRows(filled));
        assertTrue("الفاتحة أول الطابور", filled.toString().contains("١. الفاتحة"));
        assertTrue("النبإ موجودة", filled.toString().contains("٢. النبإ"));
        shot(pl, "2-player-playlist.png");
    }
}
