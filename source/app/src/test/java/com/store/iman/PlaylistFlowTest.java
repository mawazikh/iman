package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * مسار قائمة التشغيل زي ما المستخدم طلبه بالظبط:
 * زرار القائمة → قائمة التشغيل → «أضف سورة» → قائمة السور بمربع بحث → دوسة تضيف.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PlaylistFlowTest {

    private static void idle(long ms) {
        ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(Duration.ofMillis(ms));
        sl.idle();
    }

    private static void loadQuran(Context ctx) throws Exception {
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
            }
        });
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            idle(50);
            Thread.sleep(50);
        }
        assertTrue("بيانات القرآن اتحمّلت", QuranData.get().isLoaded());
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> all(View root) {
        List<View> out = new ArrayList<View>();
        collect(root, out);
        return out;
    }

    private static View byDesc(View root, String desc) {
        for (View v : all(root)) {
            CharSequence d = v.getContentDescription();
            if (d != null && desc.contentEquals(d)) return v;
        }
        return null;
    }

    private static int countDescStarting(View root, String prefix) {
        int n = 0;
        for (View v : all(root)) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().startsWith(prefix)) n++;
        }
        return n;
    }

    @Test
    public void playerPlaylistButtonOpensPlaylistScreen() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        loadQuran(ctx);
        QuranPlaybackService.active = true;
        QuranPlaybackService.playing = false;
        QuranPlayerActivity a = Robolectric.buildActivity(QuranPlayerActivity.class).setup().get();
        idle(600);
        View btn = byDesc(a.getWindow().getDecorView(), "قائمة التشغيل");
        assertNotNull("زرار القائمة موجود في صف التحكم", btn);
        btn.performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("دوسة القائمة بتفتح شاشة", next);
        assertEquals("بتفتح شاشة قائمة التشغيل", PlaylistActivity.class.getName(),
                next.getComponent().getClassName());
    }

    @Test
    public void playlistHasAddButtonAndMarksCurrentSurah() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        loadQuran(ctx);
        // القائمة بقت محفوظة في Playlist (SharedPreferences) والشاشة بتقرا منها،
        // مش من مصفوفة السيرفس — فالبذر بقى في المكان اللي الشاشة بتقراه.
        Playlist.save(ctx, new int[]{2, 18, 36});
        QuranPlaybackService.playlist = new int[]{2, 18, 36};
        // اللي بيتلا فعلًا سورة ١٨: الشاشة لازم تعلّمها هي، مش أول سورة في القائمة.
        QuranPlaybackService.surahNo = 18;
        QuranPlaybackService.playlistPos = 1;
        QuranPlaybackService.active = true;
        PlaylistActivity a = Robolectric.buildActivity(PlaylistActivity.class).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();

        View add = null;
        for (View v : all(root)) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                // لازم يكون الزرار نفسه: نص «قائمة التشغيل فاضية… اضغط أضف سورة» فيه
                // نفس الكلام بس مش بيدوس حاجة.
                if (t != null && t.toString().contains("أضف سورة") && v.isClickable()) add = v;
            }
        }
        assertNotNull("زرار «أضف سورة» جوه القائمة", add);

        String kahf = QuranData.get().surah(18).name;
        assertNotNull("السورة الشغالة متعلّمة", byDesc(root, "بتتلا دلوقتي: " + kahf));
        assertEquals("٣ سور في القائمة", 3, countDescStarting(root, "احذف "));

        add.performClick();
        Intent next = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(next);
        assertEquals("«أضف سورة» بيفتح قائمة السور", SurahPickerActivity.class.getName(),
                next.getComponent().getClassName());
    }

    @Test
    public void searchThenTapAddsSurahToPlaylist() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        loadQuran(ctx);
        Playlist.save(ctx, new int[]{1});
        QuranPlaybackService.playlist = new int[]{1};
        QuranPlaybackService.playlistPos = 0;
        SurahPickerActivity a = Robolectric.buildActivity(SurahPickerActivity.class).setup().get();
        idle(400);
        View root = a.getWindow().getDecorView();

        EditText search = null;
        for (View v : all(root)) if (v instanceof EditText) search = (EditText) v;
        assertNotNull("مربع البحث فوق", search);

        String kahf = QuranData.get().surah(18).name;
        search.setText(kahf);
        idle(200);

        View row = byDesc(root, kahf);
        assertNotNull("السورة ظهرت بعد البحث", row);
        // البحث ضيّق القائمة: مفيش ١١٤ صف
        assertTrue("البحث بيقلّل القائمة", countDescStarting(root, kahf) < 114);

        // الإضافة بقت من زر ➕ اللي جنب السورة (الصف نفسه مش بيدّي عليه حاجة)،
        // والقائمة المحفوظة هي المصدر — الشاشة مش بتقفل بعد الإضافة، بتتحدّث.
        View plus = byDesc(root, "أضف " + kahf);
        assertNotNull("زر الإضافة جنب السورة", plus);
        plus.performClick();
        idle(200);
        int[] q = Playlist.list(ctx);
        assertEquals("السورة اتضافت لآخر الطابور", 18, q[q.length - 1]);
        assertEquals("الطابور بقى سورتين", 2, q.length);
        assertNotNull("الصف بقى متعلّم إنه متضاف", byDesc(root, kahf + " متضافة"));
    }
}
