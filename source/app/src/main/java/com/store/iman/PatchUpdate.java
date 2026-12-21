package com.store.iman;

import android.content.Context;

import com.google.archivepatcher.applier.FileByFileV1DeltaApplier;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * التحديث الفرقي (delta): بننزّل باتش صغير ونطبّقه على الـAPK المثبّت بدل ما ننزّل ٧٣ ميجا.
 *
 * الباتش بيتولّد بـarchive-patcher من جوجل (file-by-file، جافا خالص) وبيتضغط gzip قبل النشر،
 * لأن الأداة بتطلّع الـdelta خام غير مضغوط.
 *
 * القاعدة: أي خطوة تفشل (الباتش مش موجود، النسخة القديمة مش مطابقة، الناتج بصمته غلط،
 * مساحة مش كفاية) بترجّع null — والمتصل بيرجع للنسخة الكاملة. مفيش طريق مسدود.
 */
public class PatchUpdate {

    /** تنزيل بسيط لملف مع نسبة تقدّم (0..100 أو -1 لو الحجم مش معروف). */
    public interface Progress {
        void onProgress(int percent);
    }

    /** يطبّق باتش مضغوط على ملف APK قديم ويرجّع APK جديد متحقَّق منه، أو null لو فشل. */
    public static File apply(Context ctx, File oldApk, File patchGz, String expectedSha256,
                             File scratchDir, String[] err) {
        File raw = new File(scratchDir, "patch.raw");
        // الناتج لازم يتكتب في المجلد اللي ApkProvider بيقرا منه، مش في مكان تاني.
        File out = new File(ApkProvider.downloadDir(ctx), "patched.apk");
        FileInputStream patchIn = null;
        GZIPInputStream gz = null;
        FileOutputStream outStream = null;
        try {
            if (oldApk == null || !oldApk.exists() || oldApk.length() == 0) {
                err[0] = "النسخة القديمة مش موجودة";
                return null;
            }
            if (patchGz == null || !patchGz.exists() || patchGz.length() == 0) {
                err[0] = "الباتش مش موجود";
                return null;
            }
            if (scratchDir == null || (!scratchDir.exists() && !scratchDir.mkdirs())) {
                err[0] = "مفيش مكان مؤقت";
                return null;
            }
            if (out.exists() && !out.delete()) {
                err[0] = "مش قادر أمسح الناتج القديم";
                return null;
            }
            // مساحة كافية: النسخة القديمة موجودة أصلًا، محتاجين مكان للباتش المفكوك + الناتج
            long need = Math.max(patchGz.length() * 8L, oldApk.length() + 8L * 1024 * 1024);
            if (out.getParentFile() != null && out.getParentFile().getUsableSpace() > 0
                    && out.getParentFile().getUsableSpace() < need) {
                err[0] = "المساحة مش كفاية";
                return null;
            }

            patchIn = new FileInputStream(patchGz);
            gz = new GZIPInputStream(patchIn, 1 << 16);
            outStream = new FileOutputStream(raw);
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = gz.read(buf)) > 0) outStream.write(buf, 0, n);
            outStream.close();
            outStream = null;
            gz.close();
            gz = null;
            patchIn.close();
            patchIn = null;

            FileByFileV1DeltaApplier applier = new FileByFileV1DeltaApplier(scratchDir);
            FileInputStream delta = new FileInputStream(raw);
            FileOutputStream result = new FileOutputStream(out);
            try {
                applier.applyDelta(oldApk, delta, result);
            } finally {
                delta.close();
                result.close();
            }

            if (out.length() == 0) {
                err[0] = "الناتج فاضي";
                cleanup(raw, out);
                return null;
            }
            // المزوّد لازم يلاقي الملف بنفسه — وإلا شاشة التنصيب هتفتح على ملف مش مقروء.
            if (ApkProvider.resolve(ctx, out.getName()) == null) {
                err[0] = "الناتج مش في مكان المزوّد";
                cleanup(raw, out);
                return null;
            }
            if (expectedSha256 != null && expectedSha256.length() > 0) {
                String got = Updater.sha256(out);
                if (!got.equalsIgnoreCase(expectedSha256)) {
                    err[0] = "بصمة الناتج مش مطابقة";
                    cleanup(raw, out);
                    return null;
                }
            }
            raw.delete();
            return out;
        } catch (Throwable t) {
            err[0] = "تطبيق الباتش فشل";
            cleanup(raw, out);
            return null;
        } finally {
            closeQuietly(gz);
            closeQuietly(patchIn);
            closeQuietly(outStream);
        }
    }

    /** ينزّل رابط لملف محلي. بيرمي استثناء لو فشل. */
    public static void download(String url, File target, Progress progress) throws IOException {
        HttpURLConnection c = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "ommati");
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            long total = c.getContentLength();
            in = c.getInputStream();
            out = new FileOutputStream(target);
            byte[] buf = new byte[1 << 16];
            long got = 0;
            int n;
            int last = -1;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                got += n;
                if (progress != null && total > 0) {
                    int pc = (int) (got * 100 / total);
                    if (pc != last) {
                        last = pc;
                        progress.onProgress(pc);
                    }
                }
            }
            out.flush();
            if (total > 0 && got != total) throw new IOException("نزّل ناقص");
        } finally {
            closeQuietly(in);
            closeQuietly(out);
            if (c != null) c.disconnect();
        }
    }

    /**
     * تنزيل بيكمّل من حيث وقف: الملف بيتكتب في {@code <target>.tmp}، ولو موجود بنبعت
     * {@code Range} ونكمّل عليه. مفيش حذف للناقص — ده اللي بيخلي إعادة المحاولة رخيصة.
     * التحقق من الحجم بيحصل في الآخر، والبصمة عند المتصل.
     */
    public static void downloadResumable(String url, File target, Progress progress)
            throws IOException {
        if (url == null || url.isEmpty()) throw new IOException("مفيش رابط");
        File tmp = new File(target.getPath() + ".tmp");
        long have = tmp.exists() ? tmp.length() : 0L;
        HttpURLConnection c = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "ommati");
            if (have > 0) c.setRequestProperty("Range", "bytes=" + have + "-");
            int code = c.getResponseCode();
            long total;
            if (code == 206) {
                total = have + c.getContentLength();
            } else if (code == 200) {
                have = 0L;   // السيرفر رفض الاستكمال: نبدأ من الأول
                total = c.getContentLength();
            } else {
                throw new IOException("HTTP " + code);
            }
            in = c.getInputStream();
            out = new FileOutputStream(tmp, have > 0);
            byte[] buf = new byte[1 << 16];
            long got = have;
            int n;
            int last = -1;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                got += n;
                if (progress != null && total > 0) {
                    int pc = (int) (got * 100 / total);
                    if (pc != last) {
                        last = pc;
                        progress.onProgress(pc);
                    }
                }
            }
            out.flush();
            out.close();
            out = null;
            if (total > 0 && got != total) throw new IOException("نزّل ناقص");
            if (target.exists() && !target.delete()) throw new IOException("مش قادر أستبدل الملف");
            if (!tmp.renameTo(target)) throw new IOException("مش قادر أثبّت الملف");
        } finally {
            closeQuietly(in);
            closeQuietly(out);
            if (c != null) c.disconnect();
        }
    }

    /** الـAPK المثبّت حاليًا على الجهاز. */
    public static File installedApk(Context ctx) {
        try {
            String p = ctx.getApplicationInfo().sourceDir;
            return p == null ? null : new File(p);
        } catch (Throwable t) {
            return null;
        }
    }

    /** مكان الشغل المؤقت — نفس مجلد ApkProvider، مفيش نسخة تانية من الحقيقة. */
    public static File workDir(Context ctx) {
        return ApkProvider.workDir(ctx);
    }

    private static void cleanup(File... files) {
        for (File f : files) {
            try {
                if (f != null && f.exists()) f.delete();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void closeQuietly(java.io.Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Throwable ignored) {
        }
    }
}
