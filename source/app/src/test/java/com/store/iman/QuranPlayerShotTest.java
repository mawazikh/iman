package com.store.iman;

import static org.junit.Assert.assertTrue;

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
        // مفيش كارت فوق الأيقونات: مفيش ولا سطر «اختار سورة…».
        for (String t : all) {
            assertTrue("مفيش نص إرشادي فوق الأيقونات: " + t, !t.startsWith("اختار"));
        }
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
        assertTrue("اسم السورة ظاهر", playing.contains("النبإ"));
        assertTrue("اسم القارئ ظاهر", playing.contains("مشاري راشد العفاسي"));
        assertTrue("وقت الحالي ظاهر", playing.contains("1:05"));
        assertTrue("المتبقي ظاهر", playing.toString().contains("-2:55"));
        shot(a, "2-player-playing.png");

        // زرار البلاي ليست بيفتح الطابور كامل
        View playlistBtn = null;
        for (View v : icons) {
            if (v.getContentDescription() != null && "playlist".equals(v.getContentDescription().toString())) {
                playlistBtn = v;
            }
        }
        if (playlistBtn == null) playlistBtn = icons.get(icons.size() - 1);
        playlistBtn.performClick();
        idle(300);
        android.app.Dialog d = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue("شيت البلاي ليست اتفتح", d != null && d.isShowing());
        List<View> sheetTexts = new ArrayList<>();
        collect(d.getWindow().getDecorView(), TextView.class, sheetTexts);
        List<String> rowsText = new ArrayList<>();
        for (View t : sheetTexts) {
            rowsText.add(((TextView) t).getText() == null ? "" : ((TextView) t).getText().toString());
        }
        int surahRows = 0;
        for (String t : rowsText) if (t.matches("^\\d+\\. .*")) surahRows++;
        System.out.println("SHEET_ROWS=" + surahRows + " first=" + (rowsText.isEmpty() ? "" : rowsText.get(0))
                + " hasFatiha=" + rowsText.toString().contains("1. الفاتحة")
                + " hasNaba=" + rowsText.toString().contains("78. النبإ"));
        assertTrue("الطابور كامل ١١٤ سورة في الشيت", surahRows == 114);
        assertTrue("الفاتحة أول الطابور", rowsText.toString().contains("1. الفاتحة"));
        assertTrue("النبإ موجودة", rowsText.toString().contains("78. النبإ"));
        assertTrue("الشيت بيفتح من أول القايمة لما مفيش تشغيل", svTop(d) <= 40);
        shotView(d.getWindow().getDecorView(), "2-player-playlist.png");
    }
}
