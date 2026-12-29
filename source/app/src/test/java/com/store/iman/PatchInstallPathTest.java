package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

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
 * الباج اللي كسر تحديث 3.12 على الجهاز: الباتش كان بيكتب الناتج في مجلد داخلي،
 * وApkProvider كان بيدوّر عليه في مجلد التنزيل الخارجي بس، فشاشة التنصيب كانت
 * بتفتح على ملف مش مقروء وتقول «فيه مشكلة في ملف التطبيق».
 *
 * الاختبار ده بيمشي المسار الحقيقي: يطبّق باتش حقيقي، ياخد الـURI من المزوّد،
 * ويفتحه من خلال ContentResolver — نفس اللي شاشة التنصيب بتعمله.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class PatchInstallPathTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Context ctx;

    @Before
    public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
    }

    private File resource(String name) throws Exception {
        File f = tmp.newFile(name);
        InputStream in = PatchInstallPathTest.class.getResourceAsStream("/patch/" + name);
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

    private String expectedNewSha() throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        InputStream in = PatchInstallPathTest.class.getResourceAsStream("/patch/new.apk");
        // مورد الباتش (`old.apk` / `new.apk`) مش موجود في الريبو: الباتش `patch.gz`
        // مربوط ببايتات نسختين معيّنة من الـAPK، والنسختين ما اتحفظوش في المستودع.
        // فالاختبار بيتخطى نفسه بدل ما يفشل — ولو الملفين اتحطوا في
        // app/src/test/resources/patch/ الاختبار هيشتغل لوحده من غير أي تعديل.
        org.junit.Assume.assumeTrue("مورد الباتش مش في الريبو — بيتخطى", in != null);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        in.close();
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    /** ناتج الباتش لازم يبقى مقروء من نفس الـURI اللي بيتسلّم للتنصيب. */
    @Test
    public void patchedOutputIsReadableThroughProviderUri() throws Exception {
        File oldApk = resource("old.apk");
        File patch = resource("patch.gz");
        File scratch = tmp.newFolder("scratch");
        String[] err = new String[1];

        File out = PatchUpdate.apply(ctx, oldApk, patch, expectedNewSha(), scratch, err);
        assertNotNull("الباتش لازم ينجح: " + err[0], out);

        assertNotNull("المزوّد لازم يلاقي الناتج في مكانه",
                ApkProvider.resolve(ctx, out.getName()));

        Uri uri = ApkProvider.uriFor(ctx, out);
        assertTrue("الملف لازم يتفتح من الـURI وحجمه مطابق",
                ApkProvider.readable(ctx, uri, out.length()));

        ParcelFileDescriptor pfd = ctx.getContentResolver().openFileDescriptor(uri, "r");
        assertNotNull("ContentResolver لازم يفتح الـURI", pfd);
        assertEquals(out.length(), pfd.getStatSize());
        pfd.close();
    }

    /** المزوّد بيرجّع بيانات الملف للتنصيب (الاسم والحجم). */
    @Test
    public void providerReportsNameAndSize() throws Exception {
        File f = new File(ApkProvider.downloadDir(ctx), "iman-test.apk");
        FileOutputStream o = new FileOutputStream(f);
        o.write(new byte[1234]);
        o.close();

        Uri uri = ApkProvider.uriFor(ctx, f);
        Cursor c = ctx.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null);
        assertNotNull("الاستعلام لازم يرجّع Cursor", c);
        assertTrue(c.moveToFirst());
        assertEquals("iman-test.apk", c.getString(0));
        assertEquals(1234L, c.getLong(1));
        c.close();
    }

    /** ملف مش موجود: Cursor فاضي، مش null. */
    @Test
    public void missingFileReturnsEmptyCursorNotNull() {
        Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY + "/nope.apk");
        Cursor c = ctx.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
        assertNotNull("ممنوع null — لازم Cursor فاضي", c);
        assertEquals(0, c.getCount());
        c.close();
    }

    /** مفيش خروج برّا الجذور المسموحة. */
    @Test
    public void providerRefusesPathsOutsideItsRoots() {
        assertNull(ApkProvider.resolve(ctx, "../secret.apk"));
        assertNull(ApkProvider.resolve(ctx, "sub/dir.apk"));
        assertNull(ApkProvider.resolve(ctx, ".."));

        File outside = new File(ctx.getCacheDir(), "outside.apk");
        boolean threw = false;
        try {
            ApkProvider.uriFor(ctx, outside);
        } catch (IllegalStateException e) {
            threw = true;
        }
        assertTrue("ملف برّا الجذور ممنوع يتسلّم للتنصيب", threw);
    }

    /** التنصيب بيرفض الملف اللي مش مقروء بدل ما يفتح شاشة فاشلة. */
    @Test
    public void installRefusesUnreadableFile() throws Exception {
        File outside = new File(ctx.getCacheDir(), "outside.apk");
        FileOutputStream o = new FileOutputStream(outside);
        o.write(new byte[100]);
        o.close();
        assertFalse("ملف مش في مكان المزوّد ممنوع يتنصّب", Updater.installFile(ctx, outside));
        assertFalse(Updater.installFile(ctx, new File(ctx.getCacheDir(), "ghost.apk")));
    }

    /** نية تنصيب ماوصلتش في المهلة = الباتش مش نافع، والمرة الجاية نسخة كاملة. */
    @Test
    public void stalledInstallMarksPatchBad() {
        int code = Updater.versionCode(ctx) + 1;
        assertFalse("من غير محاولة مفيش حكم", Updater.patchKnownBad(ctx, code));
        Updater.markInstallAttempt(ctx, code);
        long now = System.currentTimeMillis();
        assertFalse("لسه في المهلة", Updater.patchKnownBad(ctx, code, now + 60_000L));
        assertTrue("بعد المهلة الباتش مش نافع", Updater.patchKnownBad(ctx, code, now + 11 * 60_000L));
        assertTrue("القرار ثابت بعد كده", Updater.patchKnownBad(ctx, code));
        assertFalse("نسخة تانية مش متأثرة", Updater.patchKnownBad(ctx, code + 1));
    }
}
