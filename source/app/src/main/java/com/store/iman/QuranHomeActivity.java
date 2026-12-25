package com.store.iman;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * مدخل قسم القرآن: وجهتين واضحتين — قراءة واستماع — ومربع بحث.
 * البحث بيشتغل هنا نفسه: تكتب فتطلعلك الآيات، والدوس على آية بيفتح صفحتها في المصحف على الآية دي.
 */
public class QuranHomeActivity extends BaseActivity {

    private static final int SEARCH_LIMIT = 60;
    /** مهلة قصيرة بين آخر حرف والبحث: أقل من ١٠٠ مللي، فالنتايج بتظهر قبل ٣٠٠ مللي. */
    private static final int DEBOUNCE_MS = 90;

    private QuranData data;
    private EditText field;
    private LinearLayout resultBox;

    /** البحث بيتنفّذ على خيط لوحده؛ الـUI بيرسم النتيجة بس. */
    private final ExecutorService scanner = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    /** رقم آخر طلب بحث: أي نتيجة بترجع برقم قديم بتتشال ومبتترسمش. */
    private int searchSeq;
    private String lastQuery = "";
    private boolean indexReady;
    private Runnable pendingDebounce;

    @Override
    protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        // نفس خلفية الرئيسية بالظبط (#0A2822) — مش لون الصفحة العام.
        android.view.ViewGroup content =
                (android.view.ViewGroup) findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0) {
            content.getChildAt(0).setBackgroundColor(0xFF0A2822);
        }
        getWindow().getDecorView().setBackgroundColor(0xFF0A2822);
    }

    @Override
    protected String screenTitle() {
        return "القرآن الكريم";
    }

    private View searchCard() {
        // حقل بحث سطر واحد بارتفاع ٤٨dp زي الموكاب، والنتايج بتظهر تحته.
        LinearLayout col = Ui.column(this);

        LinearLayout box = Ui.column(this);
        android.graphics.drawable.GradientDrawable sgb = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        sgb.setCornerRadius(Ui.dp(this, 20));
        sgb.setStroke(Math.max(1, Ui.dp(this, 1)), 0xFF3A6B5F);
        box.setBackground(sgb);
        box.setGravity(android.view.Gravity.CENTER_VERTICAL);
        box.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        field = new EditText(this);
        field.setHint("ابحث في القرآن");
        field.setHintTextColor(Ui.MUTED);
        field.setTextColor(Ui.TEXT);
        field.setTextSize(15f);
        field.setSingleLine(true);
        field.setBackgroundColor(0x00000000);
        field.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        int hp = Ui.dp(this, 14);
        field.setPadding(hp, 0, hp, 0);
        box.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));
        col.addView(box);

        resultBox = Ui.column(this);
        col.addView(resultBox);

        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                queueSearch(s == null ? "" : s.toString());
            }
        });

        // «تم» على الكيبورد بيدوّر فورًا من غير مهلة.
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent e) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || actionId == EditorInfo.IME_ACTION_DONE
                        || (e != null && e.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                    cancelDebounce();
                    executeSearch(lastQuery);
                    return true;
                }
                return false;
            }
        });
        return col;
    }

    private void cancelDebounce() {
        if (pendingDebounce != null) {
            ui.removeCallbacks(pendingDebounce);
            pendingDebounce = null;
        }
    }

    /** كل تغيير في الحقل بيلغي أي بحث معلّق وبيبدأ واحد جديد على آخر نص. */
    private void queueSearch(String text) {
        lastQuery = text == null ? "" : text;
        cancelDebounce();
        final String q = lastQuery;
        pendingDebounce = new Runnable() {
            @Override
            public void run() {
                pendingDebounce = null;
                executeSearch(q);
            }
        };
        ui.postDelayed(pendingDebounce, DEBOUNCE_MS);
    }

    private void executeSearch(String q) {
        if (resultBox == null) return;
        final int seq = ++searchSeq;
        final String query = q == null ? "" : q.trim();
        resultBox.removeAllViews();
        if (query.length() < 2) return;
        if (data == null) data = QuranData.get();
        if (!indexReady && !data.isLoaded()) {
            resultBox.addView(Ui.text(this, "بيبحث…", 13f, Ui.MUTED, false));
            return; // أول ما الفهرس يجهز، onReady بيعيد آخر بحث لوحده
        }
        indexReady = true;
        scanner.execute(new Runnable() {
            @Override
            public void run() {
                final List<QuranData.Hit> hits = data.searchAll(query);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (seq != searchSeq) return;                 // طلب قديم — بيتشال
                        String now = field == null || field.getText() == null
                                ? "" : field.getText().toString().trim();
                        if (!now.equals(query)) return;               // النص اتغير — مش بنرسم
                        render(hits);
                    }
                });
            }
        });
    }

    /** كل نتايج البحث الحالي، وعدد اللي اتعرض منها لحد دلوقتي (النتايج بتتضاف على صفحات). */
    private List<QuranData.Hit> allHits;
    private int shownHits;

    private void render(List<QuranData.Hit> hits) {
        if (resultBox == null) return;
        resultBox.removeAllViews();
        allHits = hits;
        shownHits = 0;
        if (hits == null || hits.isEmpty()) {
            resultBox.addView(Ui.text(this, "مفيش نتايج", 13.5f, Ui.MUTED, false));
            return;
        }
        // العدد الحقيقي للنتايج: البحث ما بيقصّش النتايج، والقايمة بتتحمّل على صفحات.
        resultBox.addView(Ui.text(this, Text.num(hits.size()) + " نتيجة", 13f, Ui.MUTED, false));
        appendPage();
    }

    /** يضيف الصفحة اللي بعدها من النتايج (٦٠ صف) + زر «المزيد» لو فيه باقي. */
    private void appendPage() {
        if (resultBox == null || allHits == null) return;
        // زر «المزيد» القديم بيتشال قبل ما نضيف الجديد.
        if (moreRow != null) {
            resultBox.removeView(moreRow);
            moreRow = null;
        }
        int end = Math.min(allHits.size(), shownHits + SEARCH_LIMIT);
        for (int i = shownHits; i < end; i++) {
            final QuranData.Hit h = allHits.get(i);
            LinearLayout row = Ui.column(this);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            QuranData.Surah s = data.surah(h.surah);
            row.addView(Ui.text(this, "سورة " + (s != null ? s.name : "") + " · آية " + Text.num(h.ayah),
                    12.5f, Ui.PRIMARY, true));
            String snippet = h.text.length() > 140 ? h.text.substring(0, 140) + "…" : h.text;
            TextView t = Ui.text(this, snippet, 15f, Ui.TEXT, false);
            t.setLineSpacing(Ui.dp(this, 4), 1f);
            t.setPadding(0, Ui.dp(this, 4), 0, 0);
            row.addView(t);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAyah(h);
                }
            });
            resultBox.addView(row);
            resultBox.addView(Ui.divider(this));
        }
        shownHits = end;
        if (shownHits < allHits.size()) {
            final TextView more = Ui.text(this, "المزيد (" + Text.num(allHits.size() - shownHits) + ")",
                    14f, Ui.PRIMARY, true);
            more.setGravity(android.view.Gravity.CENTER);
            more.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            more.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    appendPage();
                }
            });
            moreRow = more;
            resultBox.addView(more);
        }
    }

    /** زر «المزيد» الحالي — بيتشال ويتحط من جديد مع كل صفحة. */
    private TextView moreRow;

    /** يفتح صفحة الآية في المصحف، والكلمة اللي اتبحث عنها هي اللي بتتظلل. */
    private void openAyah(QuranData.Hit hit) {
        int surah = hit.surah;
        int ayah = hit.ayah;
        int a = Math.max(1, ayah);
        int page = MushafActivity.pageForAyah(this, surah, a);
        if (page <= 0) page = MushafActivity.pageOfSurah(this, surah);
        if (page <= 0) return;
        Intent i = new Intent(this, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        i.putExtra(MushafActivity.EXTRA_AYAH_S, surah);
        i.putExtra(MushafActivity.EXTRA_AYAH_A, a);
        // نص البحث + نص الآية: المصحف بيحدد الكلمة جوه السطر ويظلل مكانها بس.
        i.putExtra(MushafActivity.EXTRA_SEARCH_TERM, lastQuery);
        i.putExtra(MushafActivity.EXTRA_SEARCH_TEXT, hit.text == null ? "" : hit.text);
        startActivity(i);
    }

    @Override
    protected void build(LinearLayout body) {
        data = QuranData.get();

        // الفهرس بيتبني في الخلفية أول ما الشاشة تفتح — مش أول ما يكتب.
        QuranData.preload(this, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
                indexReady = ok;
                if (ok) executeSearch(lastQuery);
            }
        });

        // مقاسات الموكاب اللي المستخدم قاسها: هامش ٢٣dp، مربعات ١٥٠dp، المفسر ١٤٣dp،
        // ١٢dp بين المربعات، ٤٩dp قبل البحث، وحقل بحث ٤٨dp.
        int edge = Ui.dp(this, 9);   // ٩ + ١٤ بتاعة الصفحة = ٢٣dp من حرف الشاشة

        LinearLayout row = Ui.row(this);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150));
        rowLp.setMargins(edge, 0, edge, 0);
        row.setLayoutParams(rowLp);
        row.addView(goldTile("قراءة", R.drawable.iman_read_icon, 150, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(QuranHomeActivity.this, QuranReadActivity.class));
            }
        }));
        View gap = new View(this);
        row.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 12), 1));
        row.addView(goldTile("استماع", R.drawable.iman_listen, 150, new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(QuranHomeActivity.this, QuranListenActivity.class));
            }
        }));
        body.addView(row);

        View tafsir = goldTile("المصحف المفسر", R.drawable.iman_tafsir, 143,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(QuranHomeActivity.this, TafsirHomeActivity.class));
                    }
                });
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 143));
        wlp.setMargins(edge, Ui.dp(this, 12), edge, 0);
        tafsir.setLayoutParams(wlp);
        body.addView(tafsir);

        View search = searchCard();
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(edge, Ui.dp(this, 49), edge, 0);
        search.setLayoutParams(slp);
        body.addView(search);
    }

    /** مربع زي الموكاب: أيقونة ذهبية كبيرة في النص فوق، والنص الكريمي تحتها في النص. */
    private View goldTile(String label, int icon, int heightDp, View.OnClickListener click) {
        LinearLayout t = Ui.column(this);
        t.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        // نفس بلاطة شاشة الأذكار بالحرف: تدرّج #1B4B41 → #10302A، ركن ٢٠dp، حد ١dp #3A6B5F.
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        g.setCornerRadius(Ui.dp(this, 20));
        g.setStroke(Math.max(1, Ui.dp(this, 1)), 0xFF3A6B5F);
        t.setBackground(g);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10));

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        t.addView(iv, new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72)));

        TextView tv = Ui.text(this, label, 16f, 0xFFE5DFB6, true);
        tv.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = Ui.dp(this, 8);
        t.addView(tv, tp);

        if (click != null) t.setOnClickListener(click);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, heightDp), 1f));
        return t;
    }

}
