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
    protected String screenTitle() {
        return "القرآن الكريم";
    }

    private View searchCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "ابحث في القرآن", 16f, Ui.TEXT, true));

        field = new EditText(this);
        // placeholder جوه الحقل بس («اكتب») — مفيش أي نص تحت المربع.
        field.setHint("اكتب");
        field.setHintTextColor(Ui.MUTED);
        field.setTextColor(Ui.TEXT);
        field.setTextSize(15f);
        field.setSingleLine(true);
        field.setBackgroundColor(0x00000000);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 6);
        card.addView(field, flp);
        card.addView(Ui.divider(this));

        // نتايج البحث بتظهر جوه نفس الكارت، تحت الحقل — من غير شاشة ولا زرار جديد.
        resultBox = Ui.column(this);
        card.addView(resultBox);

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
        return card;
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
                final List<QuranData.Hit> hits = data.search(query, SEARCH_LIMIT);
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

    private void render(List<QuranData.Hit> hits) {
        if (resultBox == null) return;
        resultBox.removeAllViews();
        if (hits == null || hits.isEmpty()) {
            resultBox.addView(Ui.text(this, "مفيش نتايج", 13.5f, Ui.MUTED, false));
            return;
        }
        for (final QuranData.Hit h : hits) {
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
    }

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

        LinearLayout row = Ui.row(this);

        row.addView(Ui.bigChoice(this, "قراءة", null,
                R.drawable.ic_book, Ui.TILE_COLORS[0], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(QuranHomeActivity.this, QuranReadActivity.class));
                    }
                }));

        row.addView(Ui.bigChoice(this, "استماع", null,
                QuranArt.LISTEN, Ui.TILE_COLORS[1], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(QuranHomeActivity.this, QuranListenActivity.class));
                    }
                }));

        body.addView(row);

        body.addView(searchCard());
    }
}
