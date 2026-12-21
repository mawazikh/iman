package com.store.iman;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * قسم قصص الأنبياء: المحتوى كله في assets/qasas/content.json (مفيش نص في الكود).
 *
 * الشكل: chapterIndex (٢٥ باب) + chapters[] + appendices[] + appendixIndex.
 * كل عقدة (باب أو ملحق) فيها blocks بالترتيب: {"type":"heading"|"p","text":"..."}،
 * وبعض الأبواب ليها children (محمد ﷺ → ٥ أبواب فرعية، والغزوات → ٧ سنوات).
 *
 * التحميل بيحصل مرة واحدة على خيط خلفي (load)، وبعدها الشاشات بتقرأ من الذاكرة.
 */
public class QasasData {

    public static final String BOOK = "قصص الأنبياء";
    public static final String AUTHOR = "ابن كثير";
    public static final String ASSET = "qasas/content.json";

    /** بلوك واحد: عنوان أو فقرة. */
    public static class Block {
        public final boolean heading;
        public final String text;

        Block(boolean heading, String text) {
            this.heading = heading;
            this.text = text;
        }
    }

    /** باب أو ملحق أو باب فرعي. */
    public static class Node {
        public String id = "";
        public String title = "";
        public int words;
        public String source = "";
        public String note = "";
        public final List<Block> blocks = new ArrayList<Block>();
        public final List<Node> children = new ArrayList<Node>();
    }

    private static final List<Node> chapters = new ArrayList<Node>();
    private static final List<Node> appendices = new ArrayList<Node>();
    private static final Map<String, Node> byId = new LinkedHashMap<String, Node>();
    private static boolean loaded;
    public static String lastError = "";
    public static int lastCount = 0;

    public static synchronized boolean isLoaded() {
        return loaded;
    }

    public static synchronized List<Node> chapters() {
        return chapters;
    }

    public static synchronized List<Node> appendices() {
        return appendices;
    }

    public static synchronized Node node(String id) {
        return id == null ? null : byId.get(id);
    }

    /** قراءة المحتوى وتفكيكه — بتتنادى على خيط خلفي. */
    public static synchronized void load(Context c) {
        if (loaded) return;
        try {
            JSONObject root = new JSONObject(read(c, ASSET));
            JSONArray chs = root.optJSONArray("chapters");
            if (chs != null) {
                for (int i = 0; i < chs.length(); i++) {
                    Node n = parse(chs.optJSONObject(i));
                    if (n != null) {
                        chapters.add(n);
                        register(n);
                    }
                }
            }
            JSONArray apps = root.optJSONArray("appendices");
            if (apps != null) {
                for (int i = 0; i < apps.length(); i++) {
                    Node n = parse(apps.optJSONObject(i));
                    if (n != null) {
                        appendices.add(n);
                        register(n);
                    }
                }
            }
            lastCount = byId.size();
            loaded = true;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            loaded = false;
        }
    }

    private static void register(Node n) {
        byId.put(n.id, n);
        for (Node k : n.children) register(k);
    }

    private static Node parse(JSONObject o) {
        if (o == null) return null;
        Node n = new Node();
        n.id = o.optString("id", "");
        n.title = o.optString("title", "");
        n.words = o.optInt("words", 0);
        n.source = o.optString("source", "");
        n.note = o.optString("note", "");
        JSONArray blocks = o.optJSONArray("blocks");
        if (blocks != null) {
            for (int i = 0; i < blocks.length(); i++) {
                JSONObject b = blocks.optJSONObject(i);
                if (b == null) continue;
                String text = b.optString("text", "").trim();
                if (text.isEmpty()) continue;
                n.blocks.add(new Block("heading".equals(b.optString("type")), text));
            }
        }
        JSONArray kids = o.optJSONArray("children");
        if (kids != null) {
            for (int i = 0; i < kids.length(); i++) {
                Node k = parse(kids.optJSONObject(i));
                if (k != null) n.children.add(k);
            }
        }
        if (n.id.isEmpty()) return null;
        return n;
    }

    private static final Map<String, List<List<Block>>> pageCache = new LinkedHashMap<String, List<List<Block>>>();
    private static final int PAGE_CACHE = 2;

    /**
     * صفحات النص: كل صفحة قايمة بلوكات، ومفيش كلمة بتتقطع.
     * الصفحة بتتقفل لما توصل لحجم الصفحة، والعنوان بيفتح صفحة جديدة بس لو
     * الصفحة الحالية بقى فيها كلام كفاية (عشان مايبقاش عنوان لوحده).
     */
    public static synchronized List<List<Block>> pagesFor(Node node, int maxChars) {
        if (node == null) return new ArrayList<List<Block>>();
        List<List<Block>> cached = pageCache.get(node.id);
        if (cached != null) return cached;
        List<List<Block>> pages = new ArrayList<List<Block>>();
        List<Block> cur = new ArrayList<Block>();
        int size = 0;
        for (Block b : node.blocks) {
            if (b.heading && !cur.isEmpty() && size >= maxChars / 4) {
                pages.add(cur);
                cur = new ArrayList<Block>();
                size = 0;
            }
            for (String piece : splitLong(b.text, maxChars)) {
                cur.add(new Block(b.heading, piece));
                size += piece.length();
                if (size >= maxChars) {
                    pages.add(cur);
                    cur = new ArrayList<Block>();
                    size = 0;
                }
            }
        }
        if (!cur.isEmpty()) pages.add(cur);
        pageCache.put(node.id, pages);
        while (pageCache.size() > PAGE_CACHE) {
            String first = pageCache.keySet().iterator().next();
            pageCache.remove(first);
        }
        return pages;
    }

    /** فقرة أطول من الصفحة بتتقصّ على حدود الكلمات. */
    static List<String> splitLong(String p, int maxChars) {
        List<String> out = new ArrayList<String>();
        if (p == null) return out;
        String s = p.trim();
        while (s.length() > maxChars) {
            int cut = s.lastIndexOf(' ', maxChars);
            if (cut <= 0) cut = maxChars;
            out.add(s.substring(0, cut).trim());
            s = s.substring(cut).trim();
        }
        if (!s.isEmpty()) out.add(s);
        return out;
    }

    static String read(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    /** للاختبارات: تصفير الحالة. */
    static synchronized void resetForTests() {
        chapters.clear();
        appendices.clear();
        byId.clear();
        pageCache.clear();
        loaded = false;
        lastError = "";
        lastCount = 0;
    }
}
