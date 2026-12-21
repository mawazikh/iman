package com.store.iman;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * بيقدّم ملف الـAPK لشاشة التنصيب من غير أي مكتبات إضافية.
 *
 * مصدر واحد للحقيقة: نفس الدالة اللي بتحدد مجلد الملفات (downloadDir) هي اللي المزوّد
 * بيدوّر فيها، فمستحيل ملف يتكتب في مكان والمزوّد يدوّر في مكان تاني — وده اللي كان
 * بيخلّي التنصيب يفشل برسالة «فيه مشكلة في ملف التطبيق».
 */
public class ApkProvider extends ContentProvider {

    public static final String AUTHORITY = "com.store.iman.apk";

    /** المجلد اللي بيتكتب فيه الـAPK اللي هيتنصّب، والمزوّد بيقرا منه. */
    public static File downloadDir(Context c) {
        File d = c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (d == null) d = new File(c.getFilesDir(), "downloads");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** مجلد شغل مؤقت (باتش مفكوك، ملفات الناتج القديمة). مقروء كمان للتوافق مع نسخ قديمة. */
    public static File workDir(Context c) {
        File d = new File(c.getFilesDir(), "update-work");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** الجذور المسموح القراءة منها وبس. أي حاجة برّاها مرفوضة. */
    private static File[] roots(Context c) {
        return new File[]{downloadDir(c), workDir(c)};
    }

    /** اسم ملف آمن: من غير فواصل ولا رجوع لفوق. */
    static boolean safeName(String name) {
        if (name == null || name.isEmpty() || name.length() > 128) return false;
        if (name.equals(".") || name.equals("..")) return false;
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch == '/' || ch == '\\' || ch == '\u0000') return false;
        }
        return true;
    }

    /** يلاقي الملف بالاسم في الجذور المسموحة، أو null. */
    public static File resolve(Context c, String name) {
        if (c == null || !safeName(name)) return null;
        for (File root : roots(c)) {
            File f = new File(root, name);
            if (f.isFile()) return f;
        }
        return null;
    }

    /**
     * URI للملف. بيرمي لو الملف مش في مكان مسموح — أحسن من ما نسلّم URI ميت لشاشة التنصيب.
     */
    public static Uri uriFor(Context c, File f) {
        if (f == null || resolve(c, f.getName()) == null) {
            throw new IllegalStateException("الملف مش في مكان مسموح للمزوّد: "
                    + (f == null ? "null" : f.getAbsolutePath()));
        }
        return Uri.parse("content://" + AUTHORITY + "/" + f.getName());
    }

    /** يتأكد إن الـURI بيتفتح فعلًا وحجمه مطابق. ده اللي بيمنع فشل التنصيب المفاجئ. */
    public static boolean readable(Context c, Uri u, long expectedSize) {
        if (c == null || u == null) return false;
        ParcelFileDescriptor pfd = null;
        try {
            pfd = c.getContentResolver().openFileDescriptor(u, "r");
            if (pfd == null) return false;
            long size = pfd.getStatSize();
            return expectedSize <= 0 || size == expectedSize;
        } catch (Throwable t) {
            return false;
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private File fileFor(Uri u) {
        if (u == null) return null;
        return resolve(getContext(), u.getLastPathSegment());
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws java.io.FileNotFoundException {
        File f = fileFor(uri);
        if (f == null) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        String[] cols = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols, 1);
        File f = fileFor(uri);
        // ملف مش موجود: Cursor فاضي (مش null) — شاشة التنصيب بتسأل قبل ما تفتح.
        if (f == null) return c;
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
            else row[i] = null;
        }
        c.addRow(row);
        return c;
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
