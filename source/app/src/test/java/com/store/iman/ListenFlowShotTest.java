package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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

/** تتابع «استماع» كامل بلقطات حقيقية: المدخل ← اختيار السورة ← المشغل ← شيت البلاي ليست. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ListenFlowShotTest {

    private static final String DIR = "/tmp/listen-flow/";

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, Class<?> type, List<View> out) {
        if (type.isInstance(v)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static void save(View root, String name) throws Exception {
        int w = 1080, h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFFF6F4EE);
        root.draw(c);
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream o = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, o);
        o.close();
        assertTrue("لقطة فيها محتوى: " + name, f.length() > 20000);
    }

    private static List<String> texts(Activity a) {
        List<View> tv = new ArrayList<>();
        collect(a.getWindow().getDecorView(), TextView.class, tv);
        List<String> out = new ArrayList<>();
        for (View v : tv) if (v.getVisibility() == View.VISIBLE && v.getWidth() > 0) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.length() > 0) out.add(cs.toString());
        }
        return out;
    }

    /** الشاشات الثلاث من كارتات شاشة الاستماع: القرّاء، السور، الأجزاء. */
    @Test
    public void captureListenCards() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Intent r = new Intent(ctx, RecitersActivity.class);
        RecitersActivity rec = Robolectric.buildActivity(RecitersActivity.class, r).setup().get();
        idle(500);
        save(rec.getWindow().getDecorView(), "5-reciters.png");

        Intent s1 = new Intent(ctx, QuranIndexActivity.class);
        s1.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_LISTEN);
        s1.putExtra(QuranIndexActivity.EXTRA_BROWSE, QuranIndexActivity.BROWSE_SURAH);
        QuranIndexActivity su = Robolectric.buildActivity(QuranIndexActivity.class, s1).setup().get();
        idle(500);
        save(su.getWindow().getDecorView(), "6-surah-list.png");

        Intent j1 = new Intent(ctx, QuranIndexActivity.class);
        j1.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_LISTEN);
        j1.putExtra(QuranIndexActivity.EXTRA_BROWSE, QuranIndexActivity.BROWSE_JUZ);
        QuranIndexActivity ju = Robolectric.buildActivity(QuranIndexActivity.class, j1).setup().get();
        idle(500);
        save(ju.getWindow().getDecorView(), "7-juz-list.png");
    }

    @Test
    public void captureListenFlow() throws Exception {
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
        assertTrue(QuranData.get().isLoaded());

        // ١) من وجهة القرآن: الضغط على «استماع» بيفتح شاشة الاستماع
        Intent home = new Intent(ctx, QuranHomeActivity.class);
        QuranHomeActivity h = Robolectric.buildActivity(QuranHomeActivity.class, home).setup().get();
        idle(400);
        View listenTile = null;
        List<View> tvs = new ArrayList<>();
        collect(h.getWindow().getDecorView(), TextView.class, tvs);
        for (View v : tvs) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && "استماع".contentEquals(cs)) listenTile = v;
        }
        assertTrue("فيه مربع «استماع» في وجهة القرآن", listenTile != null);
        View clickable = listenTile;
        for (int k = 0; k < 4 && clickable != null && !clickable.isClickable(); k++) {
            clickable = (View) clickable.getParent();
        }
        assertTrue("مربع الاستماع قابل للضغط", clickable != null && clickable.isClickable());
        clickable.performClick();
        Intent started = Shadows.shadowOf(h).getNextStartedActivity();
        assertTrue("الضغط على «استماع» بيفتح شاشة الاستماع",
                started != null && started.getComponent() != null
                        && started.getComponent().getClassName().contains("QuranListenActivity"));

        // ١) شاشة الاستماع نفسها
        Intent li = new Intent(ctx, QuranListenActivity.class);
        QuranListenActivity l = Robolectric.buildActivity(QuranListenActivity.class, li).setup().get();
        idle(400);
        System.out.println("LISTEN_TEXTS=" + texts(l));
        save(l.getWindow().getDecorView(), "1-listen-entry.png");

        // ٢) اختيار السورة (وضع الاستماع)
        Intent idx = new Intent(ctx, QuranIndexActivity.class);
        idx.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_LISTEN);
        idx.putExtra(QuranIndexActivity.EXTRA_BROWSE, QuranIndexActivity.BROWSE_SURAH);
        QuranIndexActivity x = Robolectric.buildActivity(QuranIndexActivity.class, idx).setup().get();
        idle(400);
        System.out.println("INDEX_TEXTS=" + texts(x).subList(0, Math.min(6, texts(x).size())));
        save(x.getWindow().getDecorView(), "2-surah-index.png");

        // ٣) المشغل بعد اختيار سورة (النبإ) وهو شغال
        Intent pl = new Intent(ctx, QuranPlayerActivity.class);
        pl.putExtra(QuranPlayerActivity.EXTRA_JUZ, 30);
        QuranPlayerActivity p = Robolectric.buildActivity(QuranPlayerActivity.class, pl).setup().get();
        idle(400);
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = true;
        QuranPlaybackService.surahName = "النبإ";
        QuranPlaybackService.reciterName = "مشاري راشد العفاسي";
        QuranPlaybackService.playlistPos = 77;
        QuranPlaybackService.positionMs = 65000;
        QuranPlaybackService.durationMs = 240000;
        p.onResume();
        p.refresh();
        idle(800);
        System.out.println("PLAYER_TEXTS=" + texts(p));
        save(p.getWindow().getDecorView(), "3-player-playing.png");

        // ٤) شيت البلاي ليست
        List<View> icons = new ArrayList<>();
        collect(p.getWindow().getDecorView(), ImageView.class, icons);
        View playlistBtn = null;
        for (View v : icons) {
            // الزرار بقى بوصف عربي «قائمة التشغيل» (كان "playlist") — بنقبل الاتنين.
            if (v.getContentDescription() != null
                    && ("playlist".equals(v.getContentDescription().toString())
                        || "قائمة التشغيل".equals(v.getContentDescription().toString()))) {
                playlistBtn = v;
            }
        }
        StringBuilder cds = new StringBuilder();
        for (View v : icons) cds.append(v.getContentDescription()).append(" | ");
        System.out.println("PLAYER_ICONS_CD=" + cds);
        // مفيش بديل «آخر أيقونة»: آخر أيقونة بقت أيقونة من غير وصف، والضغط عليها
        // كان بيفتح شيت غلط ويخلّي الفحص يفشل بسبب التيست مش التطبيق.
        assertTrue("فيه زرار بلاي ليست", playlistBtn != null);
        // زر قائمة التشغيل بقى بيفتح شاشة كاملة (PlaylistActivity) مش شيت Dialog.
        playlistBtn.performClick();
        idle(400);
        Intent opened = Shadows.shadowOf(p).getNextStartedActivity();
        assertTrue("زر قائمة التشغيل بيفتح شاشة القائمة", opened != null);
        assertEquals("شاشة القائمة", PlaylistActivity.class.getName(),
                opened.getComponent() == null ? "" : opened.getComponent().getClassName());
        PlaylistActivity pl2 = Robolectric.buildActivity(PlaylistActivity.class, opened).setup().get();
        idle(600);
        List<View> sheetTv = new ArrayList<>();
        collect(pl2.getWindow().getDecorView(), TextView.class, sheetTv);
        int rows = 0;
        for (View v : sheetTv) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.toString().matches("^\\d+\\. .*")) rows++;
        }
        System.out.println("SHEET_ROWS=" + rows);
        save(pl2.getWindow().getDecorView(), "4-playlist-sheet.png");
        QuranPlaybackService.active = false;
        QuranPlaybackService.playing = false;
    }
}
