package com.store.iman;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** لقطات من شاشات حقيقية: خطب ودروس، والمساجد القريبة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreensShotTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        for (int k = 0; k < 8; k++) {
            idle();
            Thread.sleep(150);
            a.getWindow().getDecorView().measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            a.getWindow().getDecorView().layout(0, 0, 1080, 2400);
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File("/tmp/screens-shot/");
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT " + out.getAbsolutePath());
    }

    @Test
    public void lectures() throws Exception {
        Activity a = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        shot(a, "lectures");
    }

    @Test
    public void mosques() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), NearbyMosquesActivity.class);
        i.putExtra(NearbyMosquesActivity.EXTRA_LAT, 30.0131);
        i.putExtra(NearbyMosquesActivity.EXTRA_LON, 31.2089);
        Activity a = Robolectric.buildActivity(NearbyMosquesActivity.class, i).setup().get();
        shot(a, "mosques");
    }

    @Test
    public void sheikh() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), SheikhActivity.class);
        i.putExtra(SheikhActivity.EXTRA_NAME, "الشعراوي");
        Activity a = Robolectric.buildActivity(SheikhActivity.class, i).setup().get();
        shot(a, "sheikh");
    }

    @Test
    public void lecturePlayer() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), LecturePlayerActivity.class);
        i.putExtra(LecturePlayerActivity.EXTRA_ID, "jMKS-yQzkF8");
        i.putExtra(LecturePlayerActivity.EXTRA_TITLE, "أنبياء ذكرهم القرآن ولا يعرف الكثيرون قصصهم");
        i.putExtra(LecturePlayerActivity.EXTRA_SHEIKH, "الشعراوي");
        i.putExtra(LecturePlayerActivity.EXTRA_DATE, "١٨ ديسمبر ٢٠٢٦");
        Activity a = Robolectric.buildActivity(LecturePlayerActivity.class, i).setup().get();
        shot(a, "player");
    }

    @Test
    public void tafsirHome() throws Exception {
        Activity a = Robolectric.buildActivity(TafsirHomeActivity.class).setup().get();
        shot(a, "tafsir-home");
    }

    @Test
    public void tafsirSurahList() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_TAFSIR);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, QuranIndexActivity.BROWSE_SURAH);
        Activity a = Robolectric.buildActivity(QuranIndexActivity.class, i).setup().get();
        shot(a, "tafsir-surahs");
    }

    @Test
    public void ramadan() throws Exception {
        Activity a = Robolectric.buildActivity(RamadanActivity.class).setup().get();
        shot(a, "ramadan");
    }

    @Test
    public void home() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "home");
    }

    @Test
    public void channel() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), ChannelActivity.class);
        i.putExtra(ChannelActivity.EXTRA_NAME, "قناة الناس");
        Activity a = Robolectric.buildActivity(ChannelActivity.class, i).setup().get();
        shot(a, "channel");
    }

    @Test
    public void playlistEpisodes() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PlaylistEpisodesActivity.class);
        i.putExtra(PlaylistEpisodesActivity.EXTRA_PLAYLIST, "PLcjh2otLYJHc");
        i.putExtra(PlaylistEpisodesActivity.EXTRA_TITLE, "حفل ختام المسابقة العالمية للقرآن الكريم الثالثة والثلاثين");
        i.putExtra(PlaylistEpisodesActivity.EXTRA_CHANNEL, "قناة الناس");
        Activity a = Robolectric.buildActivity(PlaylistEpisodesActivity.class, i).setup().get();
        shot(a, "episodes");
    }

    @Test
    public void lecturesChannels() throws Exception {
        LecturesActivity a = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        for (int k = 0; k < 6; k++) {
            idle();
            Thread.sleep(120);
            a.getWindow().getDecorView().measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            a.getWindow().getDecorView().layout(0, 0, 1080, 2400);
        }
        a.scroll.fullScroll(View.FOCUS_DOWN);
        shot(a, "channels-list");
    }

    @Test
    public void channelRahma() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), ChannelActivity.class);
        i.putExtra(ChannelActivity.EXTRA_NAME, "قناة الرحمة");
        Activity a = Robolectric.buildActivity(ChannelActivity.class, i).setup().get();
        shot(a, "channel-rahma");
    }

    @Test
    public void channelDawla() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), ChannelActivity.class);
        i.putExtra(ChannelActivity.EXTRA_NAME, "دولة التلاوة");
        Activity a = Robolectric.buildActivity(ChannelActivity.class, i).setup().get();
        shot(a, "channel-dawla");
    }

    @Test
    public void episodesBig() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PlaylistEpisodesActivity.class);
        i.putExtra(PlaylistEpisodesActivity.EXTRA_PLAYLIST, "PLzE-b-Ue0X-zdpWtSExBzzOItQ6STlAIu");
        i.putExtra(PlaylistEpisodesActivity.EXTRA_TITLE, "برنامج دولة التلاوة | مقاطع");
        i.putExtra(PlaylistEpisodesActivity.EXTRA_CHANNEL, "دولة التلاوة");
        Activity a = Robolectric.buildActivity(PlaylistEpisodesActivity.class, i).setup().get();
        shot(a, "episodes-big");
        // نتأكد إن اللي اترسم دفعة مش القايمة كلها
        android.widget.LinearLayout body = ((BaseActivity) a).body;
        int rows = 0;
        for (int k = 0; k < body.getChildCount(); k++) if (body.getChildAt(k) instanceof android.widget.LinearLayout) rows++;
        System.out.println("LAZY rows drawn=" + rows + " of 835");
    }

    @Test
    public void episodesBigScrolled() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PlaylistEpisodesActivity.class);
        i.putExtra(PlaylistEpisodesActivity.EXTRA_PLAYLIST, "PLzE-b-Ue0X-zdpWtSExBzzOItQ6STlAIu");
        i.putExtra(PlaylistEpisodesActivity.EXTRA_TITLE, "برنامج دولة التلاوة | مقاطع");
        PlaylistEpisodesActivity a = Robolectric.buildActivity(PlaylistEpisodesActivity.class, i).setup().get();
        shot(a, "episodes-big-top");
        // نمرّر لآخر القايمة المحمّلة عشان نشوف صفوف من غير تاريخ
        a.scroll.scrollTo(0, 100000);
        for (int k = 0; k < 6; k++) { idle(); Thread.sleep(150); }
        shot(a, "episodes-big-deep");
        System.out.println("LAZY2 rows drawn=" + a.body.getChildCount());
    }
}
