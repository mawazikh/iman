package com.store.iman;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * قاعدة الأحاديث: بتتبني مرة واحدة من ملف gzip اللي في assets إلى SQLite + FTS4،
 * وبعد كده كل البحث بيحصل محليًا بدون إنترنت.
 */
public class HadithDb {

    public static final String ASSET = "hadith/hadith.jsonl.gzip";
    private static final String FILE = "hadith.db";
    private static final int VERSION = 6;

    public static class Book {
        public String key;
        public String name;
        public int count;
        /** اسم الطبعة اللي الترقيم مبني عليها. */
        public String edition;
        public int sahih;
        public int hasan;
        public int daif;
        public int ungraded;
    }

    public static class Chapter {
        public long id;
        public String name;
        public int count;
    }

    public static class Row {
        public long id;
        public String bookKey;
        public String bookName;
        public int num;
        public String chapterName;
        public String text;
        public String gradesJson;
        public String evidenceJson;
        public long chapterId;
        public int score;
    }

    public interface Progress {
        void onProgress(int done, int total);
    }

    private final Context ctx;

    public HadithDb(Context c) {
        ctx = c.getApplicationContext();
    }

    private File file() {
        return ctx.getDatabasePath(FILE);
    }

    public boolean isReady() {
        File f = file();
        if (!f.exists() || f.length() < 1024) return false;
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(f.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            Cursor c = db.rawQuery("SELECT v FROM meta WHERE k='ready'", null);
            boolean ok = c.moveToFirst() && String.valueOf(VERSION).equals(c.getString(0));
            c.close();
            return ok;
        } catch (Throwable t) {
            return false;
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }

    /** يبني القاعدة من الملف. بيتنادى من ثريد خلفي. */
    public void build(Progress progress) throws Exception {
        File target = file();
        File dir = target.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        File tmp = new File(target.getAbsolutePath() + ".tmp");
        if (tmp.exists()) tmp.delete();

        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(tmp, null);
        try {
            // PRAGMA journal_mode بيرجّع صف، فبيتنفّذ كاستعلام مش execSQL
            try { db.rawQuery("PRAGMA journal_mode=OFF", null).close(); } catch (Throwable ignored) { }
            db.execSQL("PRAGMA synchronous=OFF");
            db.execSQL("CREATE TABLE meta (k TEXT PRIMARY KEY, v TEXT)");
            db.execSQL("CREATE TABLE books (key TEXT PRIMARY KEY, name TEXT, n INTEGER,"
                    + " ed TEXT, sahih INTEGER, hasan INTEGER, daif INTEGER, ungraded INTEGER)");
            db.execSQL("CREATE TABLE hadiths (id INTEGER PRIMARY KEY, b TEXT, bn TEXT, n INTEGER,"
                    + " k INTEGER, kn TEXT, t TEXT, g TEXT, cid INTEGER, ev TEXT)");
            db.execSQL("CREATE INDEX hadiths_cid ON hadiths(cid)");
            db.execSQL("CREATE TABLE chapters (id INTEGER PRIMARY KEY, b TEXT, name TEXT, n INTEGER)");
            db.execSQL("CREATE INDEX chapters_b ON chapters(b)");
            db.execSQL("CREATE VIRTUAL TABLE fts USING fts4(norm)");

            InputStream raw = ctx.getAssets().open(ASSET);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(new GZIPInputStream(new BufferedInputStream(raw, 65536)), "UTF-8"), 65536);

            String indexLine = in.readLine();
            JSONObject index = new JSONObject(indexLine == null ? "{}" : indexLine);
            int total = index.optInt("total", 0);
            JSONArray books = index.optJSONArray("books");
            if (books != null) {
                for (int i = 0; i < books.length(); i++) {
                    JSONObject b = books.getJSONObject(i);
                    db.execSQL("INSERT OR REPLACE INTO books(key,name,n,ed,sahih,hasan,daif,ungraded)"
                                    + " VALUES(?,?,?,?,?,?,?,?)",
                            new Object[]{b.optString("key"), b.optString("name_ar"), b.optInt("count"),
                                    b.optString("edition"), b.optInt("sahih"), b.optInt("hasan"),
                                    b.optInt("daif"), b.optInt("ungraded")});
                }
            }
            db.execSQL("INSERT INTO meta(k,v) VALUES('index',?)", new Object[]{indexLine});

            SQLiteStatement st = db.compileStatement(
                    "INSERT INTO hadiths(id,b,bn,n,k,kn,t,g,cid,ev) VALUES(?,?,?,?,?,?,?,?,?,?)");
            SQLiteStatement cs = db.compileStatement(
                    "INSERT INTO chapters(id,b,name,n) VALUES(?,?,?,?)");
            SQLiteStatement fs = db.compileStatement("INSERT INTO fts(docid,norm) VALUES(?,?)");

            String line;
            int id = 0;
            long cid = 0;
            int repaired = 0;
            long chapterSeq = 0;
            String curBook = null;
            String curChap = null;
            int curChapCount = 0;
            db.beginTransaction();
            try {
                while ((line = in.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    JSONObject o;
                    try {
                        o = new JSONObject(line);
                    } catch (Throwable bad) {
                        continue;
                    }
                    String text = o.optString("t");
                    if (text.isEmpty()) continue;
                    id++;
                    String rowBook = o.optString("b");
                    String rowChap = o.optString("kn").trim();
                    // صفوف كتير في المصدر اسم بابها «مقدمة» بالغلط وهي جوه كتاب.
                    // بنلحقها بالباب اللي هي جواه بدل ما نعمل باب وهمي.
                    if ("مقدمة".equals(rowChap) && rowBook.equals(curBook)
                            && curChap != null && !curChap.isEmpty() && !"مقدمة".equals(curChap)) {
                        rowChap = curChap;
                        repaired++;
                    }
                    boolean newChapter = curBook == null || !curBook.equals(rowBook)
                            || (curChap == null ? !rowChap.isEmpty() : !curChap.equals(rowChap));
                    if (newChapter) {
                        if (curChap != null && !curChap.isEmpty()) {
                            cs.clearBindings();
                            cs.bindLong(1, cid);
                            cs.bindString(2, curBook);
                            cs.bindString(3, curChap);
                            cs.bindLong(4, curChapCount);
                            cs.executeInsert();
                        }
                        curBook = rowBook;
                        curChap = rowChap;
                        curChapCount = 0;
                        cid = rowChap.isEmpty() ? 0 : ++chapterSeq;
                    }
                    if (!rowChap.isEmpty()) curChapCount++;
                    st.clearBindings();
                    st.bindLong(1, id);
                    st.bindString(2, o.optString("b"));
                    st.bindString(3, o.optString("bn"));
                    st.bindLong(4, o.optInt("n"));
                    st.bindLong(5, o.optInt("k"));
                    st.bindString(6, o.optString("kn"));
                    st.bindString(7, text);
                    st.bindString(8, String.valueOf(o.opt("g")));
                    st.bindLong(9, cid);
                    Object ev = o.opt("ev");
                    if (ev == null || ev == JSONObject.NULL) st.bindNull(10);
                    else st.bindString(10, String.valueOf(ev));
                    st.executeInsert();

                    fs.clearBindings();
                    fs.bindLong(1, id);
                    fs.bindString(2, ArabicNormalize.normalize(text));
                    fs.executeInsert();

                    if (id % 500 == 0 && progress != null) progress.onProgress(id, total);
                }
                if (curChap != null && !curChap.isEmpty()) {
                    cs.clearBindings();
                    cs.bindLong(1, cid);
                    cs.bindString(2, curBook);
                    cs.bindString(3, curChap);
                    cs.bindLong(4, curChapCount);
                    cs.executeInsert();
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            in.close();

            db.execSQL("INSERT OR REPLACE INTO meta(k,v) VALUES('ready',?)", new Object[]{String.valueOf(VERSION)});
            db.execSQL("INSERT OR REPLACE INTO meta(k,v) VALUES('count',?)", new Object[]{String.valueOf(id)});
            db.execSQL("INSERT OR REPLACE INTO meta(k,v) VALUES('repaired',?)", new Object[]{String.valueOf(repaired)});
            if (progress != null) progress.onProgress(id, total);
        } finally {
            try { db.close(); } catch (Throwable ignored) { }
        }
        if (target.exists()) target.delete();
        if (!tmp.renameTo(target)) {
            throw new java.io.IOException("مش قادر أحفظ قاعدة الأحاديث");
        }
    }

    private SQLiteDatabase open() {
        return SQLiteDatabase.openDatabase(file().getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
    }

    public List<Book> books() {
        List<Book> out = new ArrayList<Book>();
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT key,name,n,ed,sahih,hasan,daif,ungraded FROM books", null);
            while (c.moveToNext()) {
                Book b = new Book();
                b.key = c.getString(0);
                b.name = c.getString(1);
                b.count = c.getInt(2);
                b.edition = c.isNull(3) ? "" : c.getString(3);
                b.sahih = c.getInt(4);
                b.hasan = c.getInt(5);
                b.daif = c.getInt(6);
                b.ungraded = c.getInt(7);
                out.add(b);
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    public List<Row> byBook(String key, int limit, int offset) {
        List<Row> out = new ArrayList<Row>();
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT h.id,h.b,IFNULL(bk.name,h.bn),h.n,h.kn,h.t,h.g,h.ev FROM hadiths h"
                    + " LEFT JOIN books bk ON bk.key=h.b WHERE h.b=?"
                    + " ORDER BY h.n LIMIT ? OFFSET ?",
                    new String[]{key, String.valueOf(limit), String.valueOf(offset)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    /** أبواب الكتاب بترتيبها في المصدر. كتب ملهاش أبواب (النووي/القدسية) بترجع فاضية. */
    public List<Chapter> chapters(String key, int limit, int offset) {
        List<Chapter> out = new ArrayList<Chapter>();
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT id,name,n FROM chapters WHERE b=? ORDER BY id LIMIT ? OFFSET ?",
                    new String[]{key, String.valueOf(limit), String.valueOf(offset)});
            while (c.moveToNext()) {
                Chapter ch = new Chapter();
                ch.id = c.getLong(0);
                ch.name = c.getString(1);
                ch.count = c.getInt(2);
                out.add(ch);
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    /** المستوى اللي أسماء الأبواب بتمثله فعلًا: «كتاب» ولا «باب». من غير تخمين. */
    public String chapterUnit(String key) {
        SQLiteDatabase db = null;
        int kitab = 0;
        int total = 0;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT name FROM chapters WHERE b=? LIMIT 40", new String[]{key});
            while (c.moveToNext()) {
                String n = c.getString(0);
                total++;
                if (n != null && n.trim().startsWith("كتاب")) kitab++;
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return (total > 0 && kitab * 2 > total) ? "كتاب" : "باب";
    }

    public int chapterCount(String key) {
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT COUNT(*) FROM chapters WHERE b=?", new String[]{key});
            int n = c.moveToFirst() ? c.getInt(0) : 0;
            c.close();
            return n;
        } catch (Throwable ignored) {
            return 0;
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }

    /** عدد الصفوف اللي ملهاش أي حكم في البيانات المنشورة. */
    public int countWithoutGrade() {
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT COUNT(*) FROM hadiths"
                    + " WHERE g IS NULL OR g='[]' OR g='null'", null);
            int n = c.moveToFirst() ? c.getInt(0) : 0;
            c.close();
            return n;
        } catch (Throwable ignored) {
            return -1;
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }

    /** الباب اللي فيه حديث معيّن. */
    public Chapter chapterOf(long hadithId) {
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT c.id,c.name,c.n FROM hadiths h JOIN chapters c ON c.id=h.cid"
                    + " WHERE h.id=?", new String[]{String.valueOf(hadithId)});
            if (c.moveToFirst()) {
                Chapter ch = new Chapter();
                ch.id = c.getLong(0);
                ch.name = c.getString(1);
                ch.count = c.getInt(2);
                c.close();
                return ch;
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return null;
    }

    public List<Row> byChapter(long chapterId, int limit, int offset) {
        List<Row> out = new ArrayList<Row>();
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT h.id,h.b,IFNULL(bk.name,h.bn),h.n,h.kn,h.t,h.g,h.ev FROM hadiths h"
                    + " LEFT JOIN books bk ON bk.key=h.b WHERE h.cid=?"
                    + " ORDER BY h.n LIMIT ? OFFSET ?",
                    new String[]{String.valueOf(chapterId), String.valueOf(limit), String.valueOf(offset)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return out;
    }

    public Row byId(long id) {
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT h.id,h.b,IFNULL(bk.name,h.bn),h.n,h.kn,h.t,h.g,h.ev FROM hadiths h"
                    + " LEFT JOIN books bk ON bk.key=h.b WHERE h.id=?", new String[]{String.valueOf(id)});
            if (c.moveToFirst()) {
                Row r = row(c);
                c.close();
                return r;
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return null;
    }

    private Row row(Cursor c) {
        Row r = new Row();
        r.id = c.getLong(0);
        r.bookKey = c.getString(1);
        r.bookName = c.getString(2);
        r.num = c.getInt(3);
        r.chapterName = c.getString(4);
        r.text = c.getString(5);
        r.gradesJson = c.getString(6);
        r.evidenceJson = c.isNull(7) ? null : c.getString(7);
        return r;
    }

    /** بحث: كل الكلمات لازم تتحقق (AND)، والترتيب بالأقرب (أكتر تكرار). */
    public List<Row> search(String query, int limit) {
        return search(query, limit, null);
    }

    /** بحث داخل كتاب واحد لو bookKey متحدّد، أو في كل الكتب لو null. */
    public List<Row> search(String query, int limit, String bookKey) {
        List<Row> out = new ArrayList<Row>();
        String[] terms = ArabicNormalize.terms(query);
        if (terms.length == 0) return out;
        String expr = ArabicNormalize.matchExpression(terms);
        if (expr.isEmpty()) return out;

        SQLiteDatabase db = null;
        try {
            db = open();
            boolean scoped = bookKey != null && bookKey.length() > 0;
            Cursor c = db.rawQuery("SELECT h.id,h.b,IFNULL(bk.name,h.bn),h.n,h.kn,h.t,h.g,h.ev,fts.norm"
                    + " FROM fts JOIN hadiths h ON h.id=fts.docid LEFT JOIN books bk ON bk.key=h.b"
                    + " WHERE fts MATCH ?" + (scoped ? " AND h.b=?" : "") + " LIMIT 600",
                    scoped ? new String[]{expr, bookKey} : new String[]{expr});
            while (c.moveToNext()) {
                Row r = new Row();
                r.id = c.getLong(0);
                r.bookKey = c.getString(1);
                r.bookName = c.getString(2);
                r.num = c.getInt(3);
                r.chapterName = c.getString(4);
                r.text = c.getString(5);
                r.gradesJson = c.getString(6);
                r.evidenceJson = c.isNull(7) ? null : c.getString(7);
                String norm = c.getString(8);
                int score = 0;
                for (String t : terms) score += countOccurrences(norm, t);
                r.score = score;
                out.add(r);
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }

        Collections.sort(out, new Comparator<Row>() {
            @Override
            public int compare(Row a, Row b) {
                if (a.score != b.score) return b.score - a.score;
                return Long.compare(a.id, b.id);
            }
        });
        if (out.size() > limit) return new ArrayList<Row>(out.subList(0, limit));
        return out;
    }

    private static int countOccurrences(String hay, String needle) {
        if (needle.isEmpty()) return 0;
        int n = 0;
        int i = 0;
        while ((i = hay.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }

    /** أسماء المحدّثين أو الأحكام من فهرس الملف. */
    public String[] indexArray(String key) {
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT v FROM meta WHERE k='index'", null);
            if (c.moveToFirst()) {
                JSONObject o = new JSONObject(c.getString(0));
                JSONArray arr = o.optJSONArray(key);
                c.close();
                if (arr == null) return new String[0];
                String[] out = new String[arr.length()];
                for (int i = 0; i < arr.length(); i++) out[i] = arr.optString(i);
                return out;
            }
            c.close();
        } catch (Throwable ignored) {
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
        return new String[0];
    }

    /** عدد النتائج الكلي للبحث، عشان نبيّن إن فيه نتايج أكتر من اللي معروضة. */
    public int countSearch(String query, String bookKey) {
        String[] terms = ArabicNormalize.terms(query);
        if (terms.length == 0) return 0;
        String expr = ArabicNormalize.matchExpression(terms);
        if (expr.isEmpty()) return 0;
        SQLiteDatabase db = null;
        Cursor c = null;
        try {
            db = open();
            boolean scoped = bookKey != null && bookKey.length() > 0;
            c = db.rawQuery("SELECT count(*) FROM fts JOIN hadiths h ON h.id=fts.docid"
                    + " WHERE fts MATCH ?" + (scoped ? " AND h.b=?" : ""),
                    scoped ? new String[]{expr, bookKey} : new String[]{expr});
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Throwable t) {
            return 0;
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) { }
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }

    public int count() {
        SQLiteDatabase db = null;
        try {
            db = open();
            Cursor c = db.rawQuery("SELECT COUNT(*) FROM hadiths", null);
            int n = c.moveToFirst() ? c.getInt(0) : 0;
            c.close();
            return n;
        } catch (Throwable t) {
            return 0;
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }
}
