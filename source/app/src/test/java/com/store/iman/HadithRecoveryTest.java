package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;

/**
 * سيناريوهات الانقطاع: البناء بيتقفل في النص، أو الملف بيتخرب —
 * لازم يعيد البناء من الأول من غير ما يضاعف الصفوف أو يبوّظ القاعدة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class HadithRecoveryTest {

    private void junk(File f, int bytes) throws Exception {
        FileOutputStream out = new FileOutputStream(f);
        byte[] b = new byte[bytes];
        for (int i = 0; i < bytes; i++) b[i] = (byte) (i * 31 + 7);
        out.write(b);
        out.close();
    }

    @Test
    public void staleTempFileDoesNotBreakBuild() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        File target = ctx.getDatabasePath("hadith.db");
        File tmp = new File(target.getAbsolutePath() + ".tmp");
        if (target.exists()) target.delete();
        if (tmp.exists()) tmp.delete();

        // كأن البناء اتقفل في النص: ملف مؤقت نص-نص وجزء ناقص، ومفيش قاعدة نهائية
        junk(tmp, 4096);
        assertFalse(db.isReady());

        db.build(null);
        assertTrue(db.isReady());
        assertEquals(31826, db.count());
        assertFalse("الملف المؤقت لازم يتشال بعد النجاح", tmp.exists());
    }

    @Test
    public void corruptDbIsRebuiltWithoutDuplicates() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        File target = ctx.getDatabasePath("hadith.db");

        db.build(null);
        int first = db.count();
        assertEquals(31826, first);

        // نخرب الملف النهائي: البايتات تبقى عشوائية
        junk(target, 5000);
        assertFalse("قاعدة مخربة مش المفروض تتحسب جاهزة", db.isReady());

        db.build(null);
        assertTrue(db.isReady());
        assertEquals("إعادة البناء مينفعش تضاعف الصفوف", 31826, db.count());
        assertEquals("البحث لازم يشتغل بعد الإصلاح", true, !db.search("الصلاة", 3).isEmpty());
    }
}
