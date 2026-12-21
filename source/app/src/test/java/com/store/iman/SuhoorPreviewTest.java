package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowMediaPlayer;

import java.util.List;

/**
 * نغمة السحور (المسحراتي): زرار «استمع»/«إيقاف» زي باقي الأصوات،
 * وبتشتغل من الملف المدمج في res/raw — أوفلاين، مفيش أي رابط نت.
 */
@RunWith(RobolectricTestRunner.class)
public class SuhoorPreviewTest {

    /** الملف المدمج: res/raw/suhoor_mesaharati.mp3 = 675,388 بايت. */
    private static final long BUNDLED_BYTES = 675388L;

    private static void registerPlayable(Context c, int resId) {
        android.net.Uri uri = android.net.Uri.parse(
                "android.resource://" + c.getPackageName() + "/" + resId);
        ShadowMediaPlayer.addMediaInfo(org.robolectric.shadows.util.DataSource.toDataSource(c, uri),
                new ShadowMediaPlayer.MediaInfo(28080, 0));
    }

    private static SuhoorCatalog.Sound mesaharati(Context c) {
        for (SuhoorCatalog.Sound s : SuhoorCatalog.all(c)) {
            if (s.raw != null && s.raw.startsWith("suhoor_mesaharati")) return s;
        }
        return null;
    }

    @Test
    public void bundledSuhoorFileExistsOffline() {
        Context c = RuntimeEnvironment.getApplication();
        SuhoorCatalog.Sound s = mesaharati(c);
        assertNotNull("لازم يكون فيه صوت مسحراتي مضمّن", s);
        int raw = SuhoorCatalog.rawId(c, s.id);
        assertTrue("ملف السحور لازم يكون مضمّن في res/raw", raw != 0);
        assertEquals("حجم الملف المضمّن", BUNDLED_BYTES,
                c.getResources().openRawResourceFd(raw).getLength());
    }

    @Test
    public void pressingListenTogglesLabelAndPlaysTheBundledFileOnly() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SuhoorCatalog.Sound s = mesaharati(c);
        assertNotNull(s);
        registerPlayable(c, SuhoorCatalog.rawId(c, s.id));

        assertEquals("قبل التشغيل", "استمع", SuhoorCatalog.previewLabel(null, s.id));

        SuhoorCatalog.toggle(c, s, null);
        assertEquals("بعد الضغط: الصوت ده شغّال", "إيقاف",
                SuhoorCatalog.previewLabel(SuhoorCatalog.playingId(), s.id));
        assertEquals("الحالة اتسجلت للصوت الصح", s.id, SuhoorCatalog.playingId());

        android.media.MediaPlayer mp = SuhoorCatalog.currentPreview();
        assertNotNull("لازم يكون فيه مشغل", mp);
        assertEquals("المعاينة لازم تبدأ تشغيل فعلي", ShadowMediaPlayer.State.STARTED.name(),
                Shadows.shadowOf(mp).getState().name());

        // أوفلاين: مصدر الصوت ملف مدمج، مش رابط شبكة.
        // (لو كان الكود فتح URL، التحضير كان فشل أصلًا لأننا مسجّلين media info للمورد المدمج بس.)
        String src = dataSourceText(Shadows.shadowOf(mp).getDataSource());
        assertTrue("المصدر لازم يكون ملف مدمج: " + src, src.contains("android.resource"));
        assertTrue("ممنوع أي مصدر شبكة: " + src, !src.toLowerCase().contains("http"));

        // خلص: يرجع «استمع» والحالة تتفرّغ
        ShadowMediaPlayer smp = Shadows.shadowOf(mp);
        android.media.MediaPlayer.OnCompletionListener done = smp.getOnCompletionListener();
        assertNotNull("لازم يكون فيه مستمع خلاص", done);
        done.onCompletion(mp);
        assertNull("مفيش صوت شغّال بعد الخلاص", SuhoorCatalog.playingId());
        assertEquals("الليبل رجع استمع", "استمع", SuhoorCatalog.previewLabel(null, s.id));
    }

    /** الضغط تاني على نفس الصوت بيوقفه ويرجّع «استمع». */
    @Test
    public void pressingListenTwiceStopsPlayback() {
        Context c = RuntimeEnvironment.getApplication();
        SuhoorCatalog.Sound s = mesaharati(c);
        assertNotNull(s);
        registerPlayable(c, SuhoorCatalog.rawId(c, s.id));

        SuhoorCatalog.toggle(c, s, null);
        assertEquals(s.id, SuhoorCatalog.playingId());
        SuhoorCatalog.toggle(c, s, null);
        assertNull("الضغط التاني بيوقف", SuhoorCatalog.playingId());
        assertEquals("استمع", SuhoorCatalog.previewLabel(SuhoorCatalog.playingId(), s.id));
    }

    /** نص مصدر الصوت من غير الاعتماد على toString: بنقرأ أي حقل جوه DataSource. */
    private static String dataSourceText(Object ds) {
        StringBuilder sb = new StringBuilder();
        if (ds == null) return "";
        sb.append(ds.getClass().getSimpleName()).append(' ');
        for (java.lang.reflect.Field f : ds.getClass().getDeclaredFields()) {
            try {
                f.setAccessible(true);
                Object v = f.get(ds);
                if (v != null) sb.append(v).append(' ');
            } catch (Throwable ignored) {
            }
        }
        return sb.toString();
    }
}
