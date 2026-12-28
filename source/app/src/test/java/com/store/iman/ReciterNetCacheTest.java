package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * إسلام صبحي (4.22): الصوت كان صفر في الوضعين لأن أساس archive.org المحفوظ في الكاش
 * كان بيتكتب فوق أساس وضع السورة الكاملة (مصدر مختلف تمامًا) فتطلع روابط 404.
 *
 * التستات دي بتقيس الجزئين اللي بيتحكموا في ده:
 * ١) الكاش القديم بيتشال مرة واحدة (net_cache_v2).
 * ٢) إعادة كتابة الأساس مسموحة بس لما الهوست يبقى نفس هوست القارئ.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ReciterNetCacheTest {

    private static final String NET_PREFS = "quran_net";
    private SharedPreferences sp;

    @Before
    public void setUp() {
        Context ctx = RuntimeEnvironment.getApplication();
        sp = ctx.getSharedPreferences(NET_PREFS, Context.MODE_PRIVATE);
        sp.edit().clear().commit();
    }

    @Test
    public void legacyCachedBaseIsPurgedOnce() {
        sp.edit()
                .putString("base_islam_sobhi",
                        "https://dn721906.ca.archive.org/0/items/Islam_Sobhi_Murattal/")
                .putString("base_other", "https://ia801.us.archive.org/0/items/x/")
                .putString("keep_me", "v")
                .commit();

        QuranPlaybackService.purgeLegacyNetCache(sp);

        assertFalse("أساس archive المحفوظ اتشال",
                sp.contains("base_islam_sobhi"));
        assertFalse("أي أساس محفوظ تاني اتشال", sp.contains("base_other"));
        assertEquals("مفاتيح تانية ما اتلمستش", "v", sp.getString("keep_me", ""));
        assertTrue("النسخة اتسجلت فمش هيتكرر", sp.getBoolean("net_cache_v2", false));

        // تشغيل تاني مايمسحش حاجة جديدة اتكتبت بعد الترقية.
        sp.edit().putString("base_islam_sobhi", "https://cdn.example/audio/").commit();
        QuranPlaybackService.purgeLegacyNetCache(sp);
        assertEquals("الكاش الجديد بيفضل", "https://cdn.example/audio/",
                sp.getString("base_islam_sobhi", ""));
    }

    @Test
    public void rewriteOnlyHappensOnTheReciterHost() {
        // أساس الكاش = archive.org، وأساس وضع السورة الكاملة = mp3quran → ممنوع rewrite.
        assertFalse("مصدرين مختلفين ممنوع يتخلطوا",
                QuranPlaybackService.sameHost("https://cdn.mp3quran.net/audio/islam-sobhi/",
                        "https://archive.org/download/Islam_Sobhi_Murattal/"));
        // نفس الهوست = التحويل مسموح.
        assertTrue(QuranPlaybackService.sameHost(
                "https://archive.org/download/Islam_Sobhi_Murattal/002001.mp3",
                "https://archive.org/download/Islam_Sobhi_Murattal/"));
        assertTrue("العقدة النهائية نفس الهوست",
                QuranPlaybackService.sameHost(
                        "https://dn721906.ca.archive.org/0/items/Islam_Sobhi_Murattal/002001.mp3",
                        "https://dn721906.ca.archive.org/0/items/Islam_Sobhi_Murattal/"));
    }
}
