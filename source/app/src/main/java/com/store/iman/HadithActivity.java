package com.store.iman;

import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** الأحاديث: الكتب ← أحاديث الكتاب ← الحديث كامل، ومعاهم بحث محلي بالكامل. */
public class HadithActivity extends BaseActivity {

    private static final int PAGE = 60;
    private static final int HIGHLIGHT = 0x55FFD54F;

    private HadithDb db;
    private EditText searchBox;
    private LinearLayout content;

    private String bookKey;
    private String bookName;
    private long chapterId;
    private String chapterName;
    private long detailId;
    private String[] terms = new String[0];
    private int offset;
    private String currentQuery = "";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Handler debounce = new Handler(Looper.getMainLooper());
    private boolean building;
    private int built;
    private int total;

    @Override
    protected String screenTitle() {
        return "الأحاديث";
    }

    @Override
    protected void build(LinearLayout body) {
        db = new HadithDb(this);

        searchBox = new EditText(this);
        searchBox.setHint("ابحث في الأحاديث…");
        searchBox.setSingleLine(true);
        searchBox.setTextSize(15f);
        searchBox.setTextColor(Ui.TEXT);
        searchBox.setHintTextColor(Ui.MUTED);
        searchBox.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 12f, this));
        int p = dp(12);
        searchBox.setPadding(p, dp(6), p, dp(6));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void afterTextChanged(Editable s) {
                if (quiet) return;
                final String q = s.toString().trim();
                debounce.removeCallbacksAndMessages(null);
                debounce.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        runSearch(q);
                    }
                }, 280);
            }
        });
        body.addView(searchBox);

        content = Ui.column(this);
        content.setPadding(0, dp(10), 0, 0);
        body.addView(content);

        if (db.isReady()) {
            showBooks();
        } else {
            startBuild();
        }
    }

    @Override
    protected void onDestroy() {
        debounce.removeCallbacksAndMessages(null);
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ---------------- بناء القاعدة أول مرة ----------------

    private void startBuild() {
        building = true;
        content.removeAllViews();
        content.addView(buildingCard());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    db.build(new HadithDb.Progress() {
                        @Override
                        public void onProgress(int done, int t) {
                            built = done;
                            total = t;
                            ui.post(updateBuilding);
                        }
                    });
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            building = false;
                            showBooks();
                        }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            building = false;
                            content.removeAllViews();
                            content.addView(Ui.note(HadithActivity.this, "تعذّر تجهيز الأحاديث: " + t.getMessage()));
                        }
                    });
                }
            }
        }, "hadith-build").start();
    }

    private final Runnable updateBuilding = new Runnable() {
        @Override
        public void run() {
            if (!building) return;
            content.removeAllViews();
            content.addView(buildingCard());
        }
    };

    private View buildingCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "بجهّز الأحاديث…"));
        String line = total > 0
                ? String.format(java.util.Locale.US, "%,d / %,d حديث", built, total)
                : String.format(java.util.Locale.US, "%,d حديث", built);
        card.addView(Ui.text(this, line, 15f, Ui.TEXT, false));
        card.addView(Ui.note(this, "بتتعمل مرة واحدة على الجهاز، وبعد كده البحث شغال بدون إنترنت."));
        return card;
    }

    // ---------------- التنقّل ----------------

    private static final int SCREEN_BOOKS = 0;
    private static final int SCREEN_CHAPTERS = 1;
    private static final int SCREEN_LIST = 2;
    private static final int SCREEN_DETAIL = 3;
    private static final int SCREEN_SEARCH = 4;

    /** خطوة في مسار التنقّل، ومعاها مكان التمرير بتاعها. */
    private static class Nav {
        int screen;
        String bookKey;
        String bookName;
        long chapterId;
        String chapterName;
        long detailId;
        int offset;
        String query;
        int scrollY;
    }

    private final java.util.ArrayList<Nav> navStack = new java.util.ArrayList<Nav>();
    private int screen = SCREEN_BOOKS;
    private int pendingScroll = -1;
    private boolean quiet;

    private void pushCurrent() {
        Nav n = new Nav();
        n.screen = screen;
        n.bookKey = bookKey;
        n.bookName = bookName;
        n.chapterId = chapterId;
        n.chapterName = chapterName;
        n.detailId = detailId;
        n.offset = offset;
        n.query = currentQuery;
        n.scrollY = scroll == null ? 0 : scroll.getScrollY();
        navStack.add(n);
        if (navStack.size() > 40) navStack.remove(0);
    }

    /** زر الرجوع فوق وزر أندرويد: خطوة واحدة لورا، مش لرئيسية التطبيق. */
    @Override
    protected void goBack() {
        if (navStack.isEmpty()) {
            finish();
            return;
        }
        Nav n = navStack.remove(navStack.size() - 1);
        screen = n.screen;
        bookKey = n.bookKey;
        bookName = n.bookName;
        chapterId = n.chapterId;
        chapterName = n.chapterName;
        detailId = n.detailId;
        offset = n.offset;
        currentQuery = n.query == null ? "" : n.query;
        setQuery(currentQuery);
        pendingScroll = n.scrollY;
        renderCurrent();
    }

    private void setQuery(String q) {
        if (searchBox == null) return;
        String cur = searchBox.getText() == null ? "" : searchBox.getText().toString();
        if (cur.contentEquals(q)) return;
        quiet = true;
        searchBox.setText(q);
        searchBox.setSelection(searchBox.getText().length());
        quiet = false;
    }

    private void renderCurrent() {
        switch (screen) {
            case SCREEN_CHAPTERS: renderChapters(); break;
            case SCREEN_LIST: renderList(); break;
            case SCREEN_DETAIL: openDetail(detailId); break;
            case SCREEN_SEARCH:
                if (currentQuery.isEmpty()) renderBooks(); else runSearch(currentQuery);
                break;
            default: renderBooks();
        }
    }

    private void applyPendingScroll() {
        if (pendingScroll < 0 || scroll == null) return;
        final int y = pendingScroll;
        pendingScroll = -1;
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.scrollTo(0, y);
            }
        });
    }

    // ---------------- الشاشات ----------------

    private void showBooks() {
        renderBooks();
    }

    private void renderBooks() {
        screen = SCREEN_BOOKS;
        bookKey = null;
        bookName = null;
        chapterId = 0;
        chapterName = null;
        detailId = 0;
        offset = 0;
        currentQuery = "";
        setQuery("");
        if (searchBox != null) searchBox.setHint("ابحث في كل الأحاديث…");
        content.removeAllViews();

        List<HadithDb.Book> books = db.books();
        if (books.isEmpty()) {
            content.addView(Ui.note(this, "مفيش كتب في القاعدة."));
            return;
        }
        int all = 0;
        for (HadithDb.Book b : books) all += b.count;
        content.addView(Ui.note(this, Text.num(all) + " حديث في " + Text.num(books.size())
                + " كتب — اكتب كلمة فوق للبحث."));

        for (final HadithDb.Book b : books) {
            LinearLayout row = Ui.card(this);
            LinearLayout head = Ui.row(this);
            TextView name = Ui.text(this, b.name, 16f, Ui.TEXT, true);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(name);
            head.addView(Ui.badge(this, Text.num(b.count), Ui.PRIMARY));
            row.addView(head);
            if (b.edition != null && !b.edition.trim().isEmpty()) {
                TextView ed = Ui.note(this, b.edition.trim());
                ed.setPadding(0, Ui.dp(this, 6), 0, 0);
                row.addView(ed);
            }
            if (b.sahih + b.hasan + b.daif + b.ungraded > 0) {
                StringBuilder sb = new StringBuilder();
                if (b.sahih > 0) sb.append("صحيح ").append(Text.num(b.sahih));
                if (b.hasan > 0) { if (sb.length() > 0) sb.append(" · "); sb.append("حسن ").append(Text.num(b.hasan)); }
                if (b.daif > 0) { if (sb.length() > 0) sb.append(" · "); sb.append("ضعيف ").append(Text.num(b.daif)); }
                if (b.ungraded > 0) { if (sb.length() > 0) sb.append(" · "); sb.append("بدون درجة ").append(Text.num(b.ungraded)); }
                TextView gb = Ui.note(this, sb.toString());
                gb.setPadding(0, Ui.dp(this, 2), 0, 0);
                row.addView(gb);
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openBook(b.key, b.name);
                }
            });
            content.addView(row);
        }
        applyPendingScroll();
    }

    private void openBook(String key, String name) {
        pushCurrent();
        bookKey = key;
        bookName = name;
        chapterId = 0;
        chapterName = null;
        detailId = 0;
        offset = 0;
        terms = new String[0];
        currentQuery = "";
        setQuery("");
        if (searchBox != null) searchBox.setHint("ابحث في «" + name + "»…");
        if (db.chapterCount(key) > 0) {
            screen = SCREEN_CHAPTERS;
            renderChapters();
        } else {
            screen = SCREEN_LIST;
            renderList();
        }
    }

    /** أبواب الكتاب زي ما هي في المصدر، من غير أي تسمية من عندنا. */
    private void renderChapters() {
        content.removeAllViews();
        content.addView(Ui.heading(this, bookName == null ? "" : bookName));
        int totalCh = db.chapterCount(bookKey);
        if (totalCh == 0) {
            content.addView(Ui.note(this, "الكتاب ده مش مقسّم أبواب في المصدر — بندخل على الأحاديث على طول."));
            return;
        }
        String unit = db.chapterUnit(bookKey);
        content.addView(Ui.note(this, Text.num(totalCh) + " " + unit
                + " — اختار " + unit + " تشوف أحاديثه."));
        List<HadithDb.Chapter> list = db.chapters(bookKey, PAGE, offset);
        for (final HadithDb.Chapter ch : list) {
            LinearLayout card = Ui.card(this);
            LinearLayout head = Ui.row(this);
            TextView name = Ui.text(this, ch.name, 15f, Ui.TEXT, false);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(name);
            head.addView(Ui.badge(this, String.valueOf(ch.count), Ui.PRIMARY));
            card.addView(head);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openChapter(ch.id, ch.name);
                }
            });
            content.addView(card);
        }
        if (list.size() == PAGE) {
            android.widget.Button more = Ui.button(this, "المزيد من الأبواب");
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    offset += PAGE;
                    renderChapters();
                }
            });
            content.addView(more);
        }
        applyPendingScroll();
    }

    private void openChapter(long id, String name) {
        pushCurrent();
        chapterId = id;
        chapterName = name;
        offset = 0;
        terms = new String[0];
        screen = SCREEN_LIST;
        renderList();
    }

    private void renderList() {
        content.removeAllViews();
        String head = bookName == null ? "" : bookName;
        if (chapterName != null && !chapterName.trim().isEmpty()) head = head + " — " + chapterName;
        content.addView(Ui.heading(this, head));

        List<HadithDb.Row> rows = chapterId != 0
                ? db.byChapter(chapterId, PAGE, offset)
                : db.byBook(bookKey, PAGE, offset);
        if (rows.isEmpty()) {
            content.addView(Ui.note(this, "مفيش أحاديث هنا."));
            return;
        }
        for (HadithDb.Row r : rows) content.addView(rowCard(r));

        if (rows.size() == PAGE) {
            android.widget.Button more = Ui.button(this, "المزيد");
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    offset += PAGE;
                    renderList();
                }
            });
            content.addView(more);
        }
        applyPendingScroll();
    }

    private View rowCard(final HadithDb.Row r) {
        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView num = Ui.text(this, "حديث " + r.num, 14f, Ui.PRIMARY, true);
        num.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(num);
        String verdict = listVerdict(r);
        if (!verdict.isEmpty()) head.addView(Ui.badge(this, verdict, verdictColor(verdict)));
        // علامة قصيرة لو فيه محدّث خالف الحكم — التفصيل في كارت الحديث.
        if (dissentOf(r) != null && !"مختلف عليه".equals(verdict)) {
            head.addView(Ui.badge(this, "مختلف عليه", verdictColor("مختلف عليه")));
        }
        card.addView(head);

        // في البحث من برّه بنبيّن الكتاب والقسم جنب كل نتيجة.
        if (screen == SCREEN_SEARCH) {
            String sub = r.bookName;
            if (r.chapterName != null && !r.chapterName.trim().isEmpty()) sub += " · " + r.chapterName;
            card.addView(Ui.note(this, sub));
        }

        TextView body = Ui.text(this, "", 15f, Ui.TEXT, false);
        body.setText(terms.length > 0 ? highlight(twoLines(r.text), terms) : twoLines(r.text));
        body.setLineSpacing(0, 1.35f);
        card.addView(body);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDetail(r.id);
            }
        });
        return card;
    }

    /**
     * الحكم بكلمة واحدة:
     * البخاري ومسلم ← صحيح. غير كده: لو أي محدّث ضعّف ← «مختلف عليه»،
     * وإلا لو فيه تصحيح ← «صحيح»، وإلا لو فيه تحسين ← «حسن»، وإلا «مش محدد».
     */
    static String verdictOf(String bookKey, String bookName, String gradesJson, String[] gradeNames) {
        if (isSahihBook(bookKey, bookName)) return "صحيح";
        String plain = gradesJson == null ? "" : gradesJson.trim();
        if (!plain.startsWith("[")) {
            // الدرجة بقت كلمة واحدة زي ما المصدر نشرها: صحيح / حسن / ضعيف / فاضية
            if (plain.contains("صحيح")) return "صحيح";
            if (plain.contains("حسن")) return "حسن";
            if (plain.contains("ضعيف")) return "ضعيف";
            return "بدون درجة";
        }
        boolean sahih = false;
        boolean hasan = false;
        boolean weak = false;
        try {
            JSONArray arr = new JSONArray(gradesJson == null ? "[]" : gradesJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONArray pair = arr.optJSONArray(i);
                if (pair == null || pair.length() < 2) continue;
                int gi = pair.optInt(1);
                if (gradeNames == null || gi < 0 || gi >= gradeNames.length) continue;
                String name = gradeNames[gi] == null ? "" : gradeNames[gi].toLowerCase(java.util.Locale.US);
                if (name.contains("sahih") || name.contains("صحيح")) sahih = true;
                else if (name.contains("hasan") || name.contains("حسن")) hasan = true;
                else weak = true;
            }
        } catch (Throwable ignored) {
        }
        if (weak) return "مختلف عليه";
        if (sahih) return "صحيح";
        if (hasan) return "حسن";
        return "مش محدد";
    }

    /** البخاري ومسلم: الكتاب كله صحيح. */
    static boolean isSahihBook(String bookKey, String bookName) {
        if ("bukhari".equals(bookKey) || "muslim".equals(bookKey)) return true;
        if (bookName == null) return false;
        return bookName.contains("البخاري") || bookName.contains("مسلم");
    }

    /** لون كلمة الحكم. */
    static int verdictColor(String verdict) {
        if ("صحيح".equals(verdict)) return 0xFF1B7F4B;
        if ("حسن".equals(verdict)) return 0xFFB4691F;
        if ("مختلف عليه".equals(verdict)) return 0xFFB00020;
        if ("ضعيف".equals(verdict)) return 0xFFB00020;
        return Ui.MUTED;
    }

    private void openDetail(long id) {
        HadithDb.Row r = db.byId(id);
        if (r == null) return;
        if (screen != SCREEN_DETAIL) pushCurrent();
        screen = SCREEN_DETAIL;
        detailId = id;
        content.removeAllViews();

        content.addView(Ui.heading(this, r.bookName + " — حديث " + r.num));
        if (r.chapterName != null && !r.chapterName.trim().isEmpty()) {
            content.addView(Ui.note(this, "الباب: " + r.chapterName));
        }

        LinearLayout card = Ui.card(this);
        TextView body = Ui.text(this, "", 17f, Ui.TEXT, false);
        body.setText(terms.length > 0 ? highlight(r.text, terms) : r.text);
        body.setLineSpacing(dp(6), 1.4f);
        card.addView(body);
        content.addView(card);

        LinearLayout verdictCard = Ui.card(this);
        verdictCard.addView(Ui.heading(this, "الحكم"));
        String verdict = verdictFor(r);
        TextView verdictWord = Ui.text(this, verdict, 28f, verdictColor(verdict), true);
        verdictWord.setPadding(0, dp(6), 0, dp(2));
        verdictCard.addView(verdictWord);
        if ("collection".equals(gradeScope(r))) {
            verdictCard.addView(Ui.note(this,
                    "الحكم ده للكتاب نفسه (البخاري ومسلم)، مش حكم محدّد على الحديث ده بعينه."));
        }
        JSONObject ev = evidenceOf(r);
        if (ev != null) {
            String kind = ev.optString("grader_kind", "").trim();
            String gname = ev.optString("grader_name", "").trim();
            String gnote = ev.optString("grader_note", "").trim();
            if (!gname.isEmpty()) {
                String label = "muhaddith".equals(kind) ? "المحدّث: "
                        : ("edition".equals(kind) ? "الطبعة: " : "الحكم عن: ");
                verdictCard.addView(Ui.note(this, label + gname));
            }
            // ملاحظة المصدر بتظهر للحكم المنسوب لمحدّث أو طبعة؛
            // في البخاري ومسلم عندنا سطر «الحكم للكتاب» فوق فمش محتاجين تكرار.
            boolean collectionScope = "collection".equals(gradeScope(r));
            if (!gnote.isEmpty() && !("sahihayn".equals(kind) && collectionScope)) {
                verdictCard.addView(Ui.note(this, gnote));
            }
            String sbook = ev.optString("source_book", "").trim();
            String sref = ev.optString("source_ref", "").trim();
            String surl = ev.optString("source_url", "").trim();
            String src = sbook;
            if (!sref.isEmpty()) src = src.isEmpty() ? sref : src + " — " + sref;
            if (!src.isEmpty()) {
                TextView st = Ui.note(this, "المصدر: " + src);
                if (!surl.isEmpty()) {
                    st.setTextColor(Ui.PRIMARY);
                    st.setPaintFlags(st.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                    final String url = surl;
                    st.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            try {
                                startActivity(new android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url)));
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
                verdictCard.addView(st);
            }
            JSONArray alsoIn = ev.optJSONArray("also_in");
            if (alsoIn != null && alsoIn.length() > 0) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < alsoIn.length(); i++) {
                    Object it = alsoIn.opt(i);
                    String part;
                    if (it instanceof JSONObject) {
                        JSONObject o = (JSONObject) it;
                        String bk = o.optString("book", "").trim();
                        String rf = o.optString("ref", "").trim();
                        String nt = o.optString("note", "").trim();
                        part = bk + (rf.isEmpty() ? "" : " " + rf);
                        if (!nt.isEmpty()) part += " (" + nt + ")";
                    } else {
                        part = String.valueOf(it);
                    }
                    if (part.trim().isEmpty()) continue;
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(part);
                }
                if (sb.length() > 0) verdictCard.addView(Ui.note(this, "موجود كمان في: " + sb));
            }
        }
        content.addView(verdictCard);

        JSONArray dis = dissentOf(r);
        if (dis != null) {
            LinearLayout dcard = Ui.card(this);
            TextView dh = Ui.heading(this, "مختلف عليه");
            dh.setTextColor(verdictColor("مختلف عليه"));
            dcard.addView(dh);
            for (int i = 0; i < dis.length(); i++) {
                String line = dissentLine(dis.opt(i));
                if (line.isEmpty()) continue;
                TextView t = Ui.text(this, line, 15f, Ui.TEXT, false);
                t.setPadding(0, dp(3), 0, dp(3));
                dcard.addView(t);
            }
            if (ev != null) {
                String dnote = ev.optString("dissent_note", "").trim();
                if (!dnote.isEmpty()) dcard.addView(Ui.note(this, dnote));
            }
            content.addView(dcard);
        }

        android.widget.Button back = Ui.button(this, "رجوع");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goBack();
            }
        });
        content.addView(back);
        applyPendingScroll();
    }

    // ---------------- البحث ----------------

    private void runSearch(final String q) {
        setQuery(q);
        if (!db.isReady()) return;
        if (q.isEmpty()) {
            if (screen == SCREEN_SEARCH) {
                goBack();
            } else if (screen == SCREEN_LIST) {
                renderList();
            } else if (screen == SCREEN_CHAPTERS) {
                renderChapters();
            } else {
                renderBooks();
            }
            return;
        }
        if (screen != SCREEN_SEARCH) pushCurrent();
        screen = SCREEN_SEARCH;
        currentQuery = q;
        final String[] qTerms = ArabicNormalize.terms(q);
        content.removeAllViews();
        content.addView(Ui.note(this, "بيدوّر…"));

        // البحث جوّه الكتاب المفتوح بس، أو في كل الكتب لو مفيش كتاب مفتوح.
        final String scope = bookKey;
        final String scopeName = bookName;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<HadithDb.Row> rows = db.search(q, 200, scope);
                final int total = db.countSearch(q, scope);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!currentQuery.equals(q)) return;
                        terms = qTerms;
                        content.removeAllViews();
                        String where = scope == null ? "في كل الكتب" : "في " + scopeName;
                        if (rows.isEmpty()) {
                            content.addView(Ui.note(HadithActivity.this,
                                    "مفيش نتائج لـ«" + q + "» " + where + "."));
                            return;
                        }
                        String head = total > rows.size()
                                ? "أول " + Text.num(rows.size()) + " من " + Text.num(total)
                                        + " نتيجة " + where + " — فيه نتايج أكتر، ضيّق البحث."
                                : Text.num(total) + " نتيجة " + where;
                        content.addView(Ui.note(HadithActivity.this, head + " — مرتبة بالأقرب."));
                        for (HadithDb.Row r : rows) content.addView(rowCard(r));
                        applyPendingScroll();
                    }
                });
            }
        }, "hadith-search").start();
    }

    // ---------------- أدوات ----------------

    private String twoLines(String text) {
        String t = text == null ? "" : text.trim();
        int cut = t.length();
        int nl = t.indexOf('\n');
        if (nl > 0) cut = Math.min(cut, nl);
        if (cut > 150) cut = 150;
        String out = t.substring(0, cut);
        if (cut < t.length()) out = out + "…";
        return out;
    }

    /**
     * نفس الحكم اللي بيتعرض في كارت الحديث بالظبط — القايمة والكارت مصدرهم واحد،
     * فمستحيل يختلفوا. مفيش قاعدة تانية للقايمة.
     */
    String listVerdict(HadithDb.Row r) {
        return verdictFor(r);
    }

    /** الحكم المعروض للحديث — نفس الحكم في القايمة وكارت الحديث. */
    String verdictFor(HadithDb.Row r) {
        // البخاري ومسلم: الحكم للكتاب نفسه.
        if (isSahihBook(r.bookKey, r.bookName)) return "صحيح";
        // غير كده: حكم الصف زي ما هو مكتوب في ملف التخريج، من غير ترقية ولا تغيير.
        // «مختلف عليه» علامة زيادة على الخلاف المسجّل، مش بديل عن الحكم.
        JSONObject ev = evidenceOf(r);
        if (ev != null) {
            String own = ev.optString("grade", "").trim();
            if (!own.isEmpty()) return own;
        }
        return verdictOf(r.bookKey, r.bookName, r.gradesJson, db.indexArray("grades"));
    }

    /** حقل الإثبات (ev) زي ما جه من ملف التخريج: المحدّث والمصدر والخلاف. */
    static JSONObject evidenceOf(HadithDb.Row r) {
        if (r == null || r.evidenceJson == null || r.evidenceJson.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(r.evidenceJson);
            return o.length() == 0 ? null : o;
        } catch (Throwable t) {
            return null;
        }
    }

    /** أسماء اللي خالفوا الحكم — فاضية لو محدش اختلف. */
    static JSONArray dissentOf(HadithDb.Row r) {
        JSONObject ev = evidenceOf(r);
        if (ev == null) return null;
        JSONArray d = ev.optJSONArray("dissent");
        return (d == null || d.length() == 0) ? null : d;
    }

    private static String dissentLine(Object item) {
        if (item == null) return "";
        if (item instanceof JSONObject) {
            JSONObject o = (JSONObject) item;
            String who = o.optString("scholar", o.optString("name", "")).trim();
            String gr = o.optString("grade", "").trim();
            String src = o.optString("source_book", "").trim();
            String ref = o.optString("source_ref", "").trim();
            String line = who.isEmpty() ? gr : (gr.isEmpty() ? who : who + ": " + gr);
            String tail = src.isEmpty() ? ref : (ref.isEmpty() ? src : src + " " + ref);
            if (!tail.isEmpty()) line += " — " + tail;
            return line;
        }
        return String.valueOf(item);
    }

    /**
     * مصدر الحكم: «collection» للبخاري ومسلم (الحكم للكتاب نفسه)،
     * و«hadith» لباقي الكتب (حكم محدّث على الحديث بعينه).
     */
    String gradeScope(HadithDb.Row r) {
        return isSahihBook(r.bookKey, r.bookName) ? "collection" : "hadith";
    }

    /** تظليل الكلمات في النص الأصلي (اللي فيه تشكيل) باستخدام خريطة التطبيع. */
    private CharSequence highlight(String text, String[] terms) {
        if (text == null || terms.length == 0) return text;
        int[] map = new int[text.length() + 1];
        String norm = ArabicNormalize.normalizeWithMap(text, map);
        SpannableString ss = new SpannableString(text);
        for (String t : terms) {
            int from = 0;
            int idx;
            while ((idx = norm.indexOf(t, from)) >= 0) {
                int start = map[idx];
                int lastNorm = Math.min(idx + t.length() - 1, norm.length() - 1);
                int end = Math.min(map[lastNorm] + 1, text.length());
                if (start >= 0 && start < end && end <= text.length()) {
                    ss.setSpan(new BackgroundColorSpan(HIGHLIGHT), start, end,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                from = idx + t.length();
            }
        }
        return ss;
    }
}
