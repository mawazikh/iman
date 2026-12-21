package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowMediaPlayer;

import java.util.List;

/**
 * معاينة صوت الإقامة: الضغط على «اسمع» لازم يبدأ تشغيل فعلي،
 * مش بس يغيّر شكل الزرار. (البلاغ: مفيش صوت بيطلع.)
 */
@RunWith(RobolectricTestRunner.class)
public class IqamaPreviewTest {

    private static void registerPlayable(Context c, int resId) {
        android.net.Uri uri = android.net.Uri.parse(
                "android.resource://" + c.getPackageName() + "/" + resId);
        ShadowMediaPlayer.addMediaInfo(org.robolectric.shadows.util.DataSource.toDataSource(c, uri),
                new ShadowMediaPlayer.MediaInfo(1000, 0));
    }

    @Test
    public void pressingListenOnIqamaSoundStartsPlayback() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        List<IqamaCatalog.Sound> list = IqamaCatalog.all(c);
        assertFalse("لازم يكون فيه أصوات إقامة", list.isEmpty());

        AdhanActivity screen = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        for (IqamaCatalog.Sound snd : list) {
            int raw = IqamaCatalog.rawId(c, snd.id);
            assertTrue("صوت الإقامة " + snd.id + " مش مربوط بملف", raw != 0);
            registerPlayable(c, raw);
            screen.toggleIqamaPreview(snd);
            assertNotNull("المعاينة لازم تعمل مشغل لـ" + snd.id, screen.preview);
            assertEquals("المعاينة لازم تبدأ تشغيل لـ" + snd.id,
                    ShadowMediaPlayer.State.STARTED.name(),
                    Shadows.shadowOf(screen.preview).getState().name());
            ShadowMediaPlayer smp = Shadows.shadowOf(screen.preview);
            android.media.MediaPlayer.OnCompletionListener l = smp.getOnCompletionListener();
            if (l != null) l.onCompletion(screen.preview);
        }
    }

    /** بعد الضغط: الصف اللي شغّال مكتوب عليه «■ إيقاف» والباقي «اسمع». */
    @Test
    public void playingIqamaRowShowsStopLabel() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        List<IqamaCatalog.Sound> list = IqamaCatalog.all(c);
        assertTrue(list.size() >= 2);
        IqamaCatalog.Sound snd = list.get(0);
        registerPlayable(c, IqamaCatalog.rawId(c, snd.id));

        AdhanActivity screen = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        java.lang.reflect.Method pick = AdhanActivity.class.getDeclaredMethod(
                "pickIqamaSound", android.widget.TextView.class);
        pick.setAccessible(true);
        pick.invoke(screen, new android.widget.TextView(c));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        screen.toggleIqamaPreview(snd);
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        android.app.Dialog d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("لازم تفتح ليستة أصوات الإقامة", d);
        java.util.List<String> texts = new java.util.ArrayList<String>();
        collect(d.getWindow().getDecorView(), texts);
        int stop = 0, play = 0;
        for (String t : texts) {
            if ("■ إيقاف".equals(t)) stop++;
            else if ("اسمع".equals(t)) play++;
        }
        assertEquals("صف واحد بس بيبقى شغّال", 1, stop);
        assertEquals("الباقي بيفضل «اسمع»", list.size() - 1, play);
    }

    private static void collect(android.view.View v, java.util.List<String> out) {
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t != null) out.add(t.toString());
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }
}
