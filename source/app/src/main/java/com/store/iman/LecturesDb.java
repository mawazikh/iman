package com.store.iman;

import android.content.ContentValues;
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
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * كتالوج «خطب ودروس»: بيتبني مرة واحدة من ملف gzip في assets إلى SQLite + FTS4،
 * وبعد كده كل التصفح والبحث بيحصلوا محليًا بدون إنترنت. الفيديو نفسه بس اللي بيتشغّل من النت.
 *
 * مفيش أي محتوى بيتولّد هنا: كل صف جاي من ملف الكتالوج اللي في الريبو بالحرف.
 */
public class LecturesDb {

    public static final String ASSET = "lectures/catalog.json.gzip";
    private static final String FILE = "lectures.db";
    private static final int VERSION = 3;

    public static class Section {
        public int id;
        public String slug;
        public String name;
        public int count;
    }

    public static class Sheikh {
        public int id;
        public String slug;
        public String name;
        public String status;
        /** scholar أو channel — القناة كيان زي الشيخ في القوايم. */
        public String kind;
        public String note;
        public String channelName;
        public String channelUrl;
        public boolean channelVerified;
        public String channelSubs;
        public String channelEvidence;
        public int count;
    }

    public static class Video {
        public long id;
        public String vid;
        public String title;
        public String url;
        public String sheikh;
        public String section;
        public String channel;
        public String channelUrl;
        public String series;
        public int episode;
        public int duration;
        public String published;
        /** مصدر التاريخ: title / title-year / upload. */
        public String dateSrc;
        public String platform;
        public int srcOk;
        public int linkOk;
        public int complete;
        /** حالة السماح بالتضمين زي ما هي في المصدر: allowed / blocked / unknown. */
        public String embed;
        public String notes;
    }

    public interface Progress {
        void onProgress(int done, int total);
    }

    private final Context ctx;

    public LecturesDb(Context c) {
        ctx = c.getApplicationContext();
    }

    private File file() {
        return ctx.getDatabasePath(FILE);
    }

    /** بصمة المحتوى اللي في الملف اللي في الـassets — بتتغيّر مع أي قسم جديد. */
    public static String assetBuild(android.content.Context c) {
        java.io.InputStream raw = null;
        try {
            raw = c.getAssets().open(ASSET);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(new GZIPInputStream(new BufferedInputStream(raw, 8192)), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = in.readLine()) != null) sb.append(line);
            in.close();
            return new JSONObject(sb.toString()).optString("build");
        } catch (Throwable t) {
            return "";
        } finally {
            if (raw != null) try { raw.close(); } catch (Throwable ignored) { }
        }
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
            if (ok) {
                Cursor b = db.rawQuery("SELECT v FROM meta WHERE k='build'", null);
                String have = b.moveToFirst() ? b.getString(0) : "";
                b.close();
                String want = RemoteCatalog.build(ctx);
                ok = want.isEmpty() || want.equals(have);
            }
            return ok;
        } catch (Throwable t) {
            return false;
        } finally {
            if (db != null) try { db.close(); } catch (Throwable ignored) { }
        }
    }

    /** الكاتالوج الريموت اتغيّر: القاعدة المحلية بتتبني تاني من الملف الجديد. */
    public static void markStale(Context c) {
        File f = c.getApplicationContext().getDatabasePath(FILE);
        if (f != null && f.exists()) f.delete();
    }

    private SQLiteDatabase open() {
        return SQLiteDatabase.openDatabase(file().getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
    }

    /** يبني القاعدة من ملف الكتالوج. بيتنادى من ثريد خلفي. */
    public void build(Progress progress) throws Exception {
        File target = file();
        File dir = target.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        File tmp = new File(target.getAbsolutePath() + ".tmp");
        if (tmp.exists()) tmp.delete();

        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(tmp, null);
        try {
            try { db.rawQuery("PRAGMA journal_mode=OFF", null).close(); } catch (Throwable ignored) { }
            db.execSQL("PRAGMA synchronous=OFF");
            db.execSQL("CREATE TABLE meta (k TEXT PRIMARY KEY, v TEXT)");

            // الأقسام الموضوعية الخمسة عشر بترتيبها المعتمد.
            db.execSQL("CREATE TABLE sections (id INTEGER PRIMARY KEY, slug TEXT UNIQUE, name TEXT, ord INTEGER)");
            // الشيوخ: كلهم مسجلين، واللي مالهوش محتوى حالته no_content — مش بيتشال.
            db.execSQL("CREATE TABLE sheikhs (id INTEGER PRIMARY KEY, slug TEXT UNIQUE, name TEXT,"
                    + " ord INTEGER, status TEXT, kind TEXT, note TEXT, channel_name TEXT, channel_url TEXT,"
                    + " channel_verified INTEGER, channel_subs TEXT, channel_evidence TEXT)");
            db.execSQL("CREATE TABLE series (id INTEGER PRIMARY KEY, sheikh_id INTEGER, name TEXT)");
            db.execSQL("CREATE INDEX series_sheikh ON series(sheikh_id)");

            // سجل الفيديو: كل فيديو صف واحد بس، وحقول المواصفة الستاشر.
            db.execSQL("CREATE TABLE videos (id INTEGER PRIMARY KEY, vid TEXT UNIQUE, title TEXT, url TEXT,"
                    + " sheikh_id INTEGER, section_id INTEGER, channel TEXT, channel_url TEXT,"
                    + " series_id INTEGER, episode INTEGER, duration INTEGER, published TEXT, date_src TEXT, platform TEXT,"
                    + " src_ok INTEGER, link_ok INTEGER, complete INTEGER, embed TEXT, notes TEXT)");
            db.execSQL("CREATE INDEX videos_sheikh ON videos(sheikh_id)");
            db.execSQL("CREATE INDEX videos_section ON videos(section_id)");
            db.execSQL("CREATE INDEX videos_series ON videos(series_id)");

            // الربط المتعدد: الفيديو الواحد ممكن يكون في أكتر من قسم، وسجله واحد.
            db.execSQL("CREATE TABLE video_sections (video_id INTEGER, section_id INTEGER,"
                    + " PRIMARY KEY(video_id, section_id))");
            db.execSQL("CREATE INDEX video_sections_sec ON video_sections(section_id)");

            // المفضلة وسجل المشاهدة — محليين على الجهاز.
            db.execSQL("CREATE TABLE favorites (video_id INTEGER PRIMARY KEY, added_at INTEGER)");
            db.execSQL("CREATE TABLE history (video_id INTEGER PRIMARY KEY, position INTEGER, updated_at INTEGER)");

            db.execSQL("CREATE VIRTUAL TABLE video_fts USING fts4(norm)");

            // الكاتالوج بييجي من الملفات النازلة لو موجودة، وإلا من الـassets.
            // (RemoteCatalog بيتولّى الترتيب والتحقق والرجوع للنسخة السليمة.)
            JSONObject root = RemoteCatalog.lecturesRoot(ctx);

            JSONArray sections = root.optJSONArray("sections");
            JSONArray sheikhs = root.optJSONArray("sheikhs");
            JSONArray series = root.optJSONArray("series");
            JSONArray videos = root.optJSONArray("videos");
            int total = videos == null ? 0 : videos.length();

            db.beginTransaction();
            try {
                db.execSQL("INSERT INTO meta(k,v) VALUES('build',?)",
                        new Object[]{root.optString("build")});
                db.execSQL("INSERT INTO meta(k,v) VALUES('generated',?)",
                        new Object[]{root.optString("generated")});
                db.execSQL("INSERT INTO meta(k,v) VALUES('source',?)",
                        new Object[]{root.optString("source")});

                if (sections != null) {
                    for (int i = 0; i < sections.length(); i++) {
                        JSONObject o = sections.getJSONObject(i);
                        db.execSQL("INSERT INTO sections(id,slug,name,ord) VALUES(?,?,?,?)",
                                new Object[]{o.optInt("id", i + 1), o.optString("slug"),
                                        o.optString("name"), o.optInt("ord", i + 1)});
                    }
                }
                if (sheikhs != null) {
                    for (int i = 0; i < sheikhs.length(); i++) {
                        JSONObject o = sheikhs.getJSONObject(i);
                        db.execSQL("INSERT INTO sheikhs(id,slug,name,ord,status,kind,note,channel_name,"
                                        + "channel_url,channel_verified,channel_subs,channel_evidence)"
                                        + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                                new Object[]{o.optInt("id", i + 1), o.optString("slug"), o.optString("name"),
                                        o.optInt("ord", i + 1), o.optString("status", "no_content"),
                                        o.optString("kind", "scholar"),
                                        o.optString("note"), o.optString("channel_name"),
                                        o.optString("channel_url"), o.optInt("channel_verified", 0),
                                        o.optString("channel_subs"), o.optString("channel_evidence")});
                    }
                }
                if (series != null) {
                    for (int i = 0; i < series.length(); i++) {
                        JSONObject o = series.getJSONObject(i);
                        db.execSQL("INSERT INTO series(id,sheikh_id,name) VALUES(?,?,?)",
                                new Object[]{o.optInt("id", i + 1), o.optInt("sheikh_id"), o.optString("name")});
                    }
                }

                SQLiteStatement vs = db.compileStatement(
                        "INSERT INTO videos(id,vid,title,url,sheikh_id,section_id,channel,channel_url,"
                                + "series_id,episode,duration,published,date_src,platform,src_ok,link_ok,complete,embed,notes)"
                                + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
                SQLiteStatement vsec = db.compileStatement(
                        "INSERT OR IGNORE INTO video_sections(video_id,section_id) VALUES(?,?)");
                SQLiteStatement fs = db.compileStatement("INSERT INTO video_fts(docid,norm) VALUES(?,?)");

                if (videos != null) {
                    for (int i = 0; i < videos.length(); i++) {
                        JSONObject o = videos.getJSONObject(i);
                        long id = i + 1;
                        String title = o.optString("title");
                        vs.clearBindings();
                        vs.bindLong(1, id);
                        vs.bindString(2, o.optString("vid"));
                        vs.bindString(3, title);
                        vs.bindString(4, o.optString("url"));
                        vs.bindLong(5, o.optInt("sheikh_id", 0));
                        vs.bindLong(6, o.optInt("section_id", 0));
                        vs.bindString(7, o.optString("channel"));
                        vs.bindString(8, o.optString("channel_url"));
                        vs.bindLong(9, o.optInt("series_id", 0));
                        vs.bindLong(10, o.optInt("episode", 0));
                        vs.bindLong(11, o.optInt("duration", 0));
                        vs.bindString(12, o.optString("published"));
                        vs.bindString(13, o.optString("date_src", "upload"));
                        vs.bindString(14, o.optString("platform", "youtube"));
                        vs.bindLong(15, o.optInt("src_ok", 0));
                        vs.bindLong(16, o.optInt("link_ok", 0));
                        vs.bindLong(17, o.optInt("complete", 0));
                        vs.bindString(18, o.optString("embed", "unknown"));
                        vs.bindString(19, o.optString("notes"));
                        vs.executeInsert();

                        vsec.bindLong(1, id);
                        vsec.bindLong(2, o.optInt("section_id", 0));
                        vsec.executeInsert();
                        JSONArray extra = o.optJSONArray("sections");
                        if (extra != null) {
                            for (int k = 0; k < extra.length(); k++) {
                                int sec = extra.optInt(k, 0);
                                if (sec > 0 && sec != o.optInt("section_id", 0)) {
                                    vsec.clearBindings();
                                    vsec.bindLong(1, id);
                                    vsec.bindLong(2, sec);
                                    vsec.executeInsert();
                                }
                            }
                        }

                        fs.bindLong(1, id);
                        fs.bindString(2, ArabicNormalize.normalize(title));
                        fs.executeInsert();

                        if (progress != null && (i % 200 == 0 || i == total - 1)) {
                            progress.onProgress(i + 1, total);
                        }
                    }
                }
                db.execSQL("INSERT INTO meta(k,v) VALUES('ready',?)", new Object[]{String.valueOf(VERSION)});
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            db.close();
        }
        if (target.exists()) target.delete();
        if (!tmp.renameTo(target)) throw new java.io.IOException("rename failed");
    }

    /** عدد الصفوف في كل جدول — للتحقق. */
    public String counts() {
        SQLiteDatabase db = open();
        try {
            StringBuilder sb = new StringBuilder();
            String[] tables = {"sections", "sheikhs", "series", "videos", "video_sections", "video_fts"};
            for (String t : tables) {
                Cursor c = db.rawQuery("SELECT count(*) FROM " + t, null);
                c.moveToFirst();
                if (sb.length() > 0) sb.append(" · ");
                sb.append(t).append('=').append(c.getInt(0));
                c.close();
            }
            return sb.toString();
        } finally {
            db.close();
        }
    }

    public int count(String table) {
        SQLiteDatabase db = open();
        try {
            Cursor c = db.rawQuery("SELECT count(*) FROM " + table, null);
            int n = c.moveToFirst() ? c.getInt(0) : 0;
            c.close();
            return n;
        } finally {
            db.close();
        }
    }

    public List<Section> sections() {
        SQLiteDatabase db = open();
        List<Section> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery("SELECT s.id,s.slug,s.name,"
                    + " (SELECT count(*) FROM video_sections vs WHERE vs.section_id=s.id) AS n"
                    + " FROM sections s ORDER BY s.ord", null);
            while (c.moveToNext()) {
                Section s = new Section();
                s.id = c.getInt(0);
                s.slug = c.getString(1);
                s.name = c.getString(2);
                s.count = c.getInt(3);
                out.add(s);
            }
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    /** الشيخ أو القناة بالـslug بتاعها. */
    public Sheikh sheikhBySlug(String slug) {
        if (slug == null || slug.isEmpty()) return null;
        for (Sheikh s : sheikhs()) if (slug.equals(s.slug)) return s;
        return null;
    }

    public List<Sheikh> sheikhs() {
        SQLiteDatabase db = open();
        List<Sheikh> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery("SELECT s.id,s.slug,s.name,s.status,s.kind,s.note,s.channel_name,"
                    + " s.channel_url,s.channel_verified,s.channel_subs,s.channel_evidence,"
                    + " (SELECT count(*) FROM videos v WHERE v.sheikh_id=s.id) AS n"
                    + " FROM sheikhs s ORDER BY s.ord", null);
            while (c.moveToNext()) {
                Sheikh s = new Sheikh();
                s.id = c.getInt(0);
                s.slug = c.getString(1);
                s.name = c.getString(2);
                s.status = c.getString(3);
                s.kind = c.getString(4);
                s.note = c.getString(5);
                s.channelName = c.getString(6);
                s.channelUrl = c.getString(7);
                s.channelVerified = c.getInt(8) == 1;
                s.channelSubs = c.getString(9);
                s.channelEvidence = c.getString(10);
                s.count = c.getInt(11);
                out.add(s);
            }
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    /** معرّف قناة «دولة التلاوة» في الفهرس — قسم مستقل، مش جزء من خطب ودروس. */
    private static final String TILAWA_SLUG = "ch-dawleteltlawa";

    private static final String SELECT_VIDEO =
            "SELECT v.id,v.vid,v.title,v.url,IFNULL(sh.name,''),IFNULL(se.name,''),v.channel,v.channel_url,"
                    + " IFNULL(sr.name,''),v.episode,v.duration,v.published,v.date_src,v.platform,"
                    + " v.src_ok,v.link_ok,v.complete,v.embed,v.notes"
                    + " FROM videos v"
                    + " LEFT JOIN sheikhs sh ON sh.id=v.sheikh_id"
                    + " LEFT JOIN sections se ON se.id=v.section_id"
                    + " LEFT JOIN series sr ON sr.id=v.series_id";

    private static Video row(Cursor c) {
        Video v = new Video();
        v.id = c.getLong(0);
        v.vid = c.getString(1);
        v.title = c.getString(2);
        v.url = c.getString(3);
        v.sheikh = c.getString(4);
        v.section = c.getString(5);
        v.channel = c.getString(6);
        v.channelUrl = c.getString(7);
        v.series = c.getString(8);
        v.episode = c.getInt(9);
        v.duration = c.getInt(10);
        v.published = c.getString(11);
        v.dateSrc = c.getString(12);
        v.platform = c.getString(13);
        v.srcOk = c.getInt(14);
        v.linkOk = c.getInt(15);
        v.complete = c.getInt(16);
        v.embed = c.getString(17);
        v.notes = c.getString(18);
        return v;
    }

    /** الفيديو بمعرّفه على يوتيوب — بيرجّع null لو مش موجود. */
    public Video byVid(String vid) {
        if (vid == null || vid.isEmpty()) return null;
        SQLiteDatabase db = open();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " WHERE v.vid=? LIMIT 1", new String[]{vid});
            Video v = c.moveToFirst() ? row(c) : null;
            c.close();
            return v;
        } finally {
            db.close();
        }
    }

    public List<Video> videosBySection(int sectionId, int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO
                    + " JOIN video_sections vs ON vs.video_id=v.id WHERE vs.section_id=?"
                    + " ORDER BY v.published DESC, v.id DESC LIMIT ?",
                    new String[]{String.valueOf(sectionId), String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    /** الشيوخ اللي ليهم فيديوهات في قسم معيّن، بعدد فيديوهاتهم في القسم ده بس. */
    public List<Sheikh> sheikhsInSection(int sectionId) {
        SQLiteDatabase db = open();
        List<Sheikh> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery("SELECT s.id,s.slug,s.name,s.status,s.kind,s.note,s.channel_name,"
                    + " s.channel_url,s.channel_verified,s.channel_subs,s.channel_evidence,"
                    + " count(v.id) AS n FROM sheikhs s"
                    + " JOIN videos v ON v.sheikh_id=s.id"
                    + " JOIN video_sections vs ON vs.video_id=v.id AND vs.section_id=?"
                    + " GROUP BY s.id HAVING n>0 ORDER BY s.ord",
                    new String[]{String.valueOf(sectionId)});
            while (c.moveToNext()) {
                Sheikh s = new Sheikh();
                s.id = c.getInt(0);
                s.slug = c.getString(1);
                s.name = c.getString(2);
                s.status = c.getString(3);
                s.kind = c.getString(4);
                s.note = c.getString(5);
                s.channelName = c.getString(6);
                s.channelUrl = c.getString(7);
                s.channelVerified = c.getInt(8) == 1;
                s.channelSubs = c.getString(9);
                s.channelEvidence = c.getString(10);
                s.count = c.getInt(11);
                out.add(s);
            }
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    /** فيديوهات شيخ في قسم واحد. */
    public List<Video> videosBySheikhInSection(int sheikhId, int sectionId, int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " JOIN video_sections vs ON vs.video_id=v.id"
                            + " WHERE v.sheikh_id=? AND vs.section_id=?"
                            + " ORDER BY v.published DESC, v.id DESC LIMIT ?",
                    new String[]{String.valueOf(sheikhId), String.valueOf(sectionId), String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public List<Video> videosBySheikh(int sheikhId, int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " WHERE v.sheikh_id=?"
                            + " ORDER BY v.published DESC, v.id DESC LIMIT ?",
                    new String[]{String.valueOf(sheikhId), String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    /**
     * بحث في عناوين الفيديو: النص بيتطبع بنفس قواعد الـFTS (ArabicNormalize)،
     * وكل كلمة بتتطلب كبادئة عشان «خطب» تلاقي «خطبة» و«الخطبة».
     */
    public List<Video> search(String query, int limit) {
        String norm = ArabicNormalize.normalize(query == null ? "" : query).trim();
        if (norm.isEmpty()) return new ArrayList<>();
        // صيغة FTS4: كلمة ورا كلمة = AND ضمني. كلمة «AND» المكتوبة صريحة بتتعامل
        // ككلمة بحث على SQLite بتاع أندرويد، فمابنستخدمهاش. كل كلمة بادئة عشان
        // «خطب» تلاقي «خطبة» و«الخطبة».
        StringBuilder match = new StringBuilder();
        for (String w : norm.split(" ")) {
            String clean = w.replace("\"", "").replace("*", "").replace("-", "")
                    .replace("(", "").replace(")", "").replace(":", "").replace("^", "");
            if (clean.isEmpty()) continue;
            if (match.length() > 0) match.append(' ');
            match.append(clean).append('*');
        }
        if (match.length() == 0) return new ArrayList<>();
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            // «دولة التلاوة» ليها قسمها وقايمتها لوحدها — ممنوع تظهر في بحث خطب ودروس.
            // الفلتر بالـslug مش بالـid عشان يفضل صح لو الفهرس اتبني من جديد.
            Cursor c = db.rawQuery(SELECT_VIDEO
                            + " JOIN video_fts f ON f.docid=v.id WHERE video_fts MATCH ?"
                            + " AND IFNULL(sh.slug,'')<>'" + TILAWA_SLUG + "'"
                            + " ORDER BY v.published DESC, v.id DESC LIMIT ?",
                    new String[]{match.toString(), String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public static class SeriesRow {
        public int id;
        public String name;
        public int count;
    }

    public List<SeriesRow> seriesBySheikh(int sheikhId) {
        SQLiteDatabase db = open();
        List<SeriesRow> out = new ArrayList<>();
        try {
            // السلسلة الحقيقية = أكتر من حلقة. اللي عليها اسم سلسلة وحلقة واحدة بس
            // بترجع لدروس متفرقة، لأن المصدر بيستخدم حقل السلسلة كوسم واسع كتير.
            Cursor c = db.rawQuery("SELECT s.id,s.name,count(v.id) AS n FROM series s"
                    + " JOIN videos v ON v.series_id=s.id WHERE s.sheikh_id=?"
                    + " GROUP BY s.id HAVING n>=2 ORDER BY n DESC, s.name",
                    new String[]{String.valueOf(sheikhId)});
            while (c.moveToNext()) {
                SeriesRow r = new SeriesRow();
                r.id = c.getInt(0);
                r.name = c.getString(1);
                r.count = c.getInt(2);
                out.add(r);
            }
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public List<Video> videosBySeries(int seriesId, int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " WHERE v.series_id=?"
                            + " ORDER BY v.episode ASC, v.published ASC, v.id ASC LIMIT ?",
                    new String[]{String.valueOf(seriesId), String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public List<Video> videosWithoutSeries(int sheikhId, int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " WHERE v.sheikh_id=?"
                            + " AND (v.series_id IS NULL OR v.series_id=0 OR v.series_id IN"
                            + " (SELECT series_id FROM videos WHERE series_id IS NOT NULL AND series_id>0"
                            + " GROUP BY series_id HAVING count(*)<2))"
                            + " ORDER BY v.published DESC, v.id DESC LIMIT ?",
                    new String[]{String.valueOf(sheikhId), String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public List<Video> favorites(int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " JOIN favorites f ON f.video_id=v.id"
                    + " ORDER BY f.added_at DESC LIMIT ?", new String[]{String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public List<Video> history(int limit) {
        SQLiteDatabase db = open();
        List<Video> out = new ArrayList<>();
        try {
            Cursor c = db.rawQuery(SELECT_VIDEO + " JOIN history h ON h.video_id=v.id"
                    + " ORDER BY h.updated_at DESC LIMIT ?", new String[]{String.valueOf(limit)});
            while (c.moveToNext()) out.add(row(c));
            c.close();
        } finally {
            db.close();
        }
        return out;
    }

    public void addFavorite(long videoId, boolean on) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(file().getAbsolutePath(), null,
                SQLiteDatabase.OPEN_READWRITE);
        try {
            if (on) {
                ContentValues cv = new ContentValues();
                cv.put("video_id", videoId);
                cv.put("added_at", System.currentTimeMillis());
                db.insertWithOnConflict("favorites", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            } else {
                db.delete("favorites", "video_id=?", new String[]{String.valueOf(videoId)});
            }
        } finally {
            db.close();
        }
    }

    public boolean isFavorite(long videoId) {
        SQLiteDatabase db = open();
        try {
            Cursor c = db.rawQuery("SELECT 1 FROM favorites WHERE video_id=?",
                    new String[]{String.valueOf(videoId)});
            boolean on = c.moveToFirst();
            c.close();
            return on;
        } finally {
            db.close();
        }
    }

    public void savePosition(long videoId, int positionMs) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(file().getAbsolutePath(), null,
                SQLiteDatabase.OPEN_READWRITE);
        try {
            ContentValues cv = new ContentValues();
            cv.put("video_id", videoId);
            cv.put("position", positionMs);
            cv.put("updated_at", System.currentTimeMillis());
            db.insertWithOnConflict("history", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        } finally {
            db.close();
        }
    }

    public int position(long videoId) {
        SQLiteDatabase db = open();
        try {
            Cursor c = db.rawQuery("SELECT position FROM history WHERE video_id=?",
                    new String[]{String.valueOf(videoId)});
            int p = c.moveToFirst() ? c.getInt(0) : 0;
            c.close();
            return p;
        } finally {
            db.close();
        }
    }
}
