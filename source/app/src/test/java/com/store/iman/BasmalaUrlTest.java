package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;

/**
 * البسملة: بعض المصادر بتحطها في ملف منفصل (مثال إسلام صبحي: 002000.mp3).
 * القواعد: مفيش بسملة في الفاتحة (آية ١ هي البسملة) ولا في التوبة، والباقي بيتشغّل قبل الآية ١.
 */
@RunWith(RobolectricTestRunner.class)
public class BasmalaUrlTest {

    private void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private QuranData load() throws Exception {
        final boolean[] ok = {false};
        QuranData.preload(RuntimeEnvironment.getApplication(), new QuranData.Ready() {
            @Override
            public void onReady(boolean ready) {
                ok[0] = ready;
            }
        });
        for (int i = 0; i < 200 && !ok[0]; i++) {
            idle();
            Thread.sleep(50);
        }
        return QuranData.get();
    }

    @Test
    public void sobhiHasSeparateBasmala() throws Exception {
        QuranData d = load();
        QuranData.Reciter r = d.reciter("islam_sobhi");
        assertTrue("إسلام صبحي في الكاتالوج", r != null);
        assertEquals("https://archive.org/download/Islam_Sobhi_Murattal/001001.mp3",
                d.basmalaUrl(r, 2));
        assertEquals("https://archive.org/download/Islam_Sobhi_Murattal/001001.mp3",
                d.basmalaUrl(r, 36));
        assertNull("الفاتحة: آية ١ هي البسملة", d.basmalaUrl(r, 1));
        assertNull("التوبة: مفيش بسملة", d.basmalaUrl(r, 9));
    }

    /** القارئ اللي ملف أول آية عنده مفيهوش بسملة: بنجيب ملف البسملة المستقل بتاع نفس السورة. */
    @Test
    public void ayahReciterGetsSeparateBasmalaFile() throws Exception {
        QuranData d = load();
        QuranData.Reciter r = d.reciter("Abdul_Basit_Murattal_192kbps");
        assertTrue(r != null);
        assertEquals("https://everyayah.com/data/Abdul_Basit_Murattal_192kbps/002000.mp3",
                d.basmalaUrl(r, 2));
        assertNull("الفاتحة: آية ١ هي البسملة", d.basmalaUrl(r, 1));
        assertNull("التوبة: مفيش بسملة", d.basmalaUrl(r, 9));
    }

    /** القارئ اللي عنده بسملة جوه ملف أول آية: مفيش أي إضافة (مفيش تكرار). */
    @Test
    public void reciterWithBasmalaInsideFileReturnsNull() throws Exception {
        QuranData d = load();
        QuranData.Reciter r = d.reciter("Ahmed_ibn_Ali_al-Ajamy_128kbps_ketaballah.net");
        assertTrue(r != null);
        assertNull("البسملة جوه الملف", d.basmalaUrl(r, 2));
    }

    /** قراء السورة الكاملة: البسملة من مصدر تاني (نفس القارئ) قبل ملف السورة. */
    @Test
    public void surahModeReciterGetsBasmalaFromOwnSource() throws Exception {
        QuranData d = load();
        QuranData.Reciter r = d.reciter("Abdul_Basit_Murattal_192kbps");
        assertTrue(r != null);
        assertEquals("https://everyayah.com/data/Abdul_Basit_Murattal_192kbps/003000.mp3",
                d.basmalaUrl(r, 3));
        assertNull("الفاتحة", d.basmalaUrl(r, 1));
        assertNull("التوبة", d.basmalaUrl(r, 9));
    }

    /** بعد ما نمشي التحويل، كل روابط السورة تتكتب على السيرفر النهائي. */
    @Test
    public void redirectBaseRewritesEveryUrl() {
        java.util.List<String> urls = new java.util.ArrayList<String>();
        urls.add("https://archive.org/download/Islam_Sobhi_Murattal/002000.mp3");
        urls.add("https://archive.org/download/Islam_Sobhi_Murattal/002001.mp3");
        urls.add("https://everyayah.com/data/x/002001.mp3");
        QuranPlaybackService.rewriteBase(urls,
                "https://archive.org/download/Islam_Sobhi_Murattal/",
                "https://ia600407.us.archive.org/0/items/Islam_Sobhi_Murattal/");
        assertEquals("https://ia600407.us.archive.org/0/items/Islam_Sobhi_Murattal/002000.mp3", urls.get(0));
        assertEquals("https://ia600407.us.archive.org/0/items/Islam_Sobhi_Murattal/002001.mp3", urls.get(1));
        assertEquals("رابط من مصدر تاني ما اتغيّرش",
                "https://everyayah.com/data/x/002001.mp3", urls.get(2));
    }
}
