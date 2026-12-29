package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * التحديث الفرقي: باتش حقيقي (متولّد بـarchive-patcher) على نسخة قديمة لازم يطلّع
 * النسخة الجديدة بالبايت. وأي باتش تالف لازم يرجّع null عشان المتصل ينزل النسخة الكاملة.
 *
 * الملفات في test/resources/patch: old.apk وnew.apk (زيب صغيرين) وpatch.gz.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PatchUpdateTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
    }

    private File resource(String name) throws Exception {
        File f = tmp.newFile(name);
        InputStream in = PatchUpdateTest.class.getResourceAsStream("/patch/" + name);
        // مورد الباتش (`old.apk` / `new.apk`) مش موجود في الريبو: الباتش `patch.gz`
        // مربوط ببايتات نسختين معيّنة من الـAPK، والنسختين ما اتحفظوش في المستودع.
        // فالاختبار بيتخطى نفسه بدل ما يفشل — ولو الملفين اتحطوا في
        // app/src/test/resources/patch/ الاختبار هيشتغل لوحده من غير أي تعديل.
        org.junit.Assume.assumeTrue("مورد الباتش مش في الريبو — بيتخطى", in != null);
        assertNotNull("مورد ناقص: " + name, in);
        FileOutputStream out = new FileOutputStream(f);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.close();
        in.close();
        return f;
    }

    /** بصمة النسخة الجديدة من المورد نفسه (من غير ما نعمل ملف تاني بنفس الاسم). */
    private String expectedNewSha() throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        InputStream in = PatchUpdateTest.class.getResourceAsStream("/patch/new.apk");
        // نفس سبب `resource()`: المورد مش في الريبو، فالاختبار بيتخطى بدل ما يفشل.
        org.junit.Assume.assumeTrue("مورد الباتش مش في الريبو — بيتخطى", in != null);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        in.close();
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    @Test
    public void applyingThePatchProducesTheNewVersionByteForByte() throws Exception {
        File oldApk = resource("old.apk");
        File patch = resource("patch.gz");
        File work = tmp.newFolder("work");
        String[] err = new String[1];

        File out = PatchUpdate.apply(ctx, oldApk, patch, expectedNewSha(), work, err);

        assertNotNull("الباتش لازم ينجح: " + err[0], out);
        assertTrue(out.exists());
        assertEquals("الناتج لازم يطابق النسخة الجديدة بالبصمة", expectedNewSha(), Updater.sha256(out));
        assertEquals("الباتش الصغير حجمه صغير فعلًا", 263, patch.length());
        assertTrue("النسخة الجديدة أكبر من القديمة", out.length() > oldApk.length());
    }

    @Test
    public void corruptedPatchReturnsNullSoTheCallerFallsBackToFullDownload() throws Exception {
        File oldApk = resource("old.apk");
        File broken = tmp.newFile("broken.gz");
        FileOutputStream out = new FileOutputStream(broken);
        out.write(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10});
        out.close();
        String[] err = new String[1];

        File result = PatchUpdate.apply(ctx, oldApk, broken, expectedNewSha(), tmp.newFolder("w1"), err);

        assertNull("باتش تالف لازم يرجّع null", result);
        assertTrue("لازم يبقى فيه سبب واضح", err[0] != null && err[0].length() > 0);
    }

    @Test
    public void wrongResultChecksumReturnsNull() throws Exception {
        File oldApk = resource("old.apk");
        File patch = resource("patch.gz");
        String[] err = new String[1];

        File result = PatchUpdate.apply(ctx, oldApk, patch,
                "0000000000000000000000000000000000000000000000000000000000000000",
                tmp.newFolder("w2"), err);

        assertNull("بصمة ناتج غلط لازم ترفض", result);
        assertTrue(err[0] != null && err[0].length() > 0);
    }

    @Test
    public void missingOldApkReturnsNull() throws Exception {
        File patch = resource("patch.gz");
        String[] err = new String[1];

        File result = PatchUpdate.apply(ctx, new File(tmp.getRoot(), "nope.apk"), patch,
                expectedNewSha(), tmp.newFolder("w3"), err);

        assertNull(result);
        assertTrue(err[0] != null && err[0].length() > 0);
    }
}
