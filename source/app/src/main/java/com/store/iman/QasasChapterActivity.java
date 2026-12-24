package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * شاشة باب (أو ملحق أو باب فرعي): النص بيتقسّم صفحات، وفيه شريط تقليب فوق
 * عشان مايحتاجش تمرير لآخر الصفحة، وبيبان أي أبواب فرعية جوه الباب.
 */
public class QasasChapterActivity extends BaseActivity {

    public static final String EXTRA_NODE = "node";
    /** حجم الصفحة بالحروف — قريب من صفحة كتاب. */
    static final int PAGE_CHARS = 900;

    private String nodeId;
    private int page;
    private List<List<QasasData.Block>> pages = new ArrayList<List<QasasData.Block>>();
    private LinearLayout content;
    private TextView indicator;
    private TextView pageLabel;
    private Button prev;
    private Button next;

    /** للاختبارات. */
    List<List<QasasData.Block>> pagesForTest() {
        return pages;
    }

    int pageForTest() {
        return page;
    }

    LinearLayout contentForTest() {
        return content;
    }

    @Override
    protected String screenTitle() {
        return QasasData.BOOK;
    }

    @Override
    protected void build(LinearLayout body) {
        nodeId = getIntent().getStringExtra(EXTRA_NODE);
        QasasData.Node n = QasasData.node(nodeId);

        LinearLayout head = Ui.card(this);
        head.addView(Ui.heading(this, n == null ? "" : n.title));
        head.addView(Ui.note(this, "من «" + QasasData.BOOK + "» — " + QasasData.AUTHOR));
        body.addView(head);

        if (n != null && !n.children.isEmpty()) {
            LinearLayout kids = Ui.card(this);
            kids.addView(Ui.note(this, "جوه الباب ده:"));
            for (final QasasData.Node k : n.children) {
                kids.addView(Ui.quietLink(this, k.title,
                        k.words > 0 ? Text.num(k.words) + " كلمة" : "",
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                Intent i = new Intent(QasasChapterActivity.this, QasasChapterActivity.class);
                                i.putExtra(EXTRA_NODE, k.id);
                                startActivity(i);
                            }
                        }));
            }
            body.addView(kids);
        }

        LinearLayout nav = Ui.row(this);
        prev = Ui.button(this, "السابق");
        next = Ui.button(this, "التالي");
        int gap = Ui.dp(this, 6);
        LinearLayout.LayoutParams lpPrev = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lpPrev.setMargins(0, 0, gap, 0);
        LinearLayout.LayoutParams lpNext = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lpNext.setMargins(gap, 0, 0, 0);
        prev.setLayoutParams(lpPrev);
        next.setLayoutParams(lpNext);
        nav.addView(prev);
        nav.addView(next);
        body.addView(nav);
        pageLabel = Ui.note(this, "");
        body.addView(pageLabel);

        indicator = Ui.note(this, "بيتحمّل…");
        body.addView(indicator);

        content = Ui.column(this);
        body.addView(content);

        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(page - 1);
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(page + 1);
            }
        });
        load();
    }

    private void load() {
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                QasasData.load(app);
                final QasasData.Node n = QasasData.node(nodeId);
                final List<List<QasasData.Block>> p = QasasData.pagesFor(n, PAGE_CHARS);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        pages = p;
                        if (p.isEmpty()) {
                            indicator.setText("مفيش نص في الباب ده.");
                            return;
                        }
                        indicator.setVisibility(View.GONE);
                        showPage(0);
                    }
                });
            }
        }, "qasas-chapter").start();
    }

    void showPage(int n) {
        if (pages.isEmpty()) return;
        page = Math.max(0, Math.min(pages.size() - 1, n));
        content.removeAllViews();
        for (QasasData.Block b : pages.get(page)) {
            content.addView(b.heading ? Ui.heading(this, b.text) : Ui.paragraph(this, b.text));
        }
        prev.setEnabled(page > 0);
        next.setEnabled(page < pages.size() - 1);
        pageLabel.setText("صفحة " + Text.num(page + 1) + " من " + Text.num(pages.size()));
    }

    @Override
    protected void goBack() {
        // الرجوع بيرجع لقايمة القصص على طول من أي صفحة،
        // التنقل بين الصفحات بالسابق والتالي بس.
        finish();
    }
}
