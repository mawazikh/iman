package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** التحديث: قراءة version.json الحقيقي، وتجميع الأجزاء والتحقق من البصمة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class UpdateFlowTest {

    @Test
    public void liveVersionJsonIsReadable() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Updater.Info> got = new AtomicReference<>();
        final AtomicReference<String> err = new AtomicReference<>();
        Updater.check(ctx, true, new Updater.Callback() {
            @Override
            public void done(Updater.Info info, String error) {
                got.set(info);
                err.set(error);
                done.countDown();
            }
        });
        assertTrue("الفحص خلص في الوقت", done.await(20, TimeUnit.SECONDS));
        if (got.get() == null) {
            System.out.println("LIVE|فشل الاتصال: " + err.get());
            return;   // بيئة بدون نت
        }
        Updater.Info i = got.get();
        System.out.println("LIVE|code=" + i.versionCode + "|name=" + i.versionName
                + "|parts=" + (i.parts == null ? 0 : i.parts.length()) + "|sha=" + i.sha256);
        assertTrue("نسخة ٣٫٢٨ موجودة في version.json", i.versionCode >= 49);
        assertNotNull("فيها أجزاء", i.parts);
        assertEquals("١٣ جزء", 13, i.parts.length());
        assertEquals("بصمة الـAPK", "4a2f0b3d5cc709d49a89549582e71ffb63c785a4288611996c63a4cf6d753028", i.sha256);
    }

    @Test
    public void joiningPartsVerifiesShaAndCleansUp() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        File dir = ApkProvider.downloadDir(ctx);
        assertNotNull(dir);
        if (!dir.exists()) dir.mkdirs();
        // جزءين صغيرين: "abc" + "def"
        byte[] a = "abc".getBytes(), b = "def".getBytes();
        File p1 = new File(dir, "iman-99-part1.bin");
        File p2 = new File(dir, "iman-99-part2.bin");
        try (FileOutputStream o = new FileOutputStream(p1)) { o.write(a); }
        try (FileOutputStream o = new FileOutputStream(p2)) { o.write(b); }

        Updater.Info info = new Updater.Info();
        info.versionCode = 99;
        info.sha256 = "";
        String[] err = new String[1];
        File joined = Updater.joinPartsByCount(ctx, info, 2, err);
        assertNotNull("التجميع نجح", joined);
        assertEquals("المحتوى متسلسل", "abcdef", new String(java.nio.file.Files.readAllBytes(joined.toPath())));
        assertTrue("الأجزاء اتمسحت", !p1.exists() && !p2.exists());

        // نفس الشيء ببصمة غلط → لازم يفشل ويشيل الملف
        try (FileOutputStream o = new FileOutputStream(p1)) { o.write(a); }
        try (FileOutputStream o = new FileOutputStream(p2)) { o.write(b); }
        info.sha256 = "0000";
        String[] err2 = new String[1];
        File bad = Updater.joinPartsByCount(ctx, info, 2, err2);
        assertNull("البصمة الغلط لازم ترفض", bad);
        assertEquals("سبب واضح", "بصمة الملف النهائي غلط", err2[0]);
    }

    @Test
    public void realVersionJsonParsesWithAllThirteenParts() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("version_live.json");
        assertNotNull("نسخة version.json الحقيقية موجودة في موارد التست", in);
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        Updater.Info info = Updater.infoFromJson(bo.toString("UTF-8"));
        assertEquals(49, info.versionCode);
        assertEquals("3.28", info.versionName);
        assertNotNull(info.parts);
        assertEquals("١٣ جزء", 13, info.parts.length());
        for (int i = 0; i < info.parts.length(); i++) {
            JSONObject p = info.parts.optJSONObject(i);
            assertNotNull("الجزء " + i, p);
            String u = p.optString("url");
            assertTrue("رابط الجزء " + i + " على v49: " + u, u.startsWith("https://github.com/mawazikh/iman/releases/download/v49/"));
            assertTrue("حجم الجزء " + i, p.optLong("bytes") > 0);
            assertTrue("بصمة الجزء " + i, p.optString("sha256").length() == 64);
        }
    }
}
