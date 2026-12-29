package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.File;
import java.io.FileOutputStream;

/** مخزن آخر آيتين: تسمية الملفات، تحديد المصادر البطيئة، والسقف. */
@RunWith(RobolectricTestRunner.class)
public class AyahCacheTest {

    private Context c;

    @Before
    public void setUp() {
        c = RuntimeEnvironment.getApplication();
        AyahCache.clear(c);
    }

    @After
    public void tearDown() {
        AyahCache.clear(c);
    }

    @Test
    public void onlyArchiveCountsAsSlow() {
        assertTrue(AyahCache.slowSource(
                "https://archive.org/download/Islam_Sobhi_Murattal/002001.mp3"));
        assertTrue(AyahCache.slowSource(
                "https://dn721906.ca.archive.org/0/items/Islam_Sobhi_Murattal/002001.mp3"));
        assertFalse("everyayah مش بطيء", AyahCache.slowSource(
                "https://everyayah.com/data/Abdul_Basit_Murattal_192kbps/002001.mp3"));
        assertFalse(AyahCache.slowSource(null));
        assertFalse(AyahCache.slowSource(""));
    }

    @Test
    public void nameIsStableAndUnique() {
        String a = AyahCache.nameOf("https://archive.org/download/x/001001.mp3");
        String b = AyahCache.nameOf("https://archive.org/download/x/001001.mp3");
        String d = AyahCache.nameOf("https://archive.org/download/x/001002.mp3");
        assertEquals("نفس الرابط = نفس الاسم", a, b);
        assertFalse("روابط مختلفة = أسماء مختلفة", a.equals(d));
        assertTrue(a.endsWith(".mp3"));
    }

    @Test
    public void missBeforeFetch() {
        assertNull("مفيش ملف قبل التنزيل",
                AyahCache.get(c, "https://archive.org/download/x/002001.mp3"));
    }

    @Test
    public void trimsToCap() throws Exception {
        File d = new File(c.getCacheDir(), "ayah-cache");
        assertTrue(d.exists() || d.mkdirs());
        for (int i = 0; i < AyahCache.MAX_FILES + 3; i++) {
            File f = new File(d, "f" + i + ".mp3");
            FileOutputStream out = new FileOutputStream(f);
            out.write(new byte[]{1, 2, 3});
            out.close();
            f.setLastModified(1000L + i * 1000L);
        }
        AyahCache.trim(c);
        File[] left = d.listFiles();
        assertNotNull(left);
        assertEquals("السقف مطبّق", AyahCache.MAX_FILES, left.length);
    }
}
