package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** قسم قصص الأنبياء: فهرس الأبواب والملاحق من assets/qasas/content.json. */
public class QasasActivity extends BaseActivity {

    private LinearLayout list;
    private TextView note;

    /** للاختبارات. */
    LinearLayout listForTest() {
        return list;
    }

    TextView noteForTest() {
        return note;
    }

    @Override
    protected String screenTitle() {
        return QasasData.BOOK;
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout head = Ui.card(this);
        head.addView(Ui.heading(this, QasasData.BOOK));
        head.addView(Ui.note(this, "من «" + QasasData.BOOK + "» و«السيرة النبوية» — " + QasasData.AUTHOR));
        body.addView(head);

        note = Ui.note(this, "بيتحمّل…");
        body.addView(note);

        list = Ui.column(this);
        body.addView(list);
        load();
    }

    /** التحميل في الخلفية، والفهرس بيتبني على المين ثريد. */
    private void load() {
        if (QasasData.isLoaded()) {
            fill();
            return;
        }
        final android.content.Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                QasasData.load(app);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        fill();
                    }
                });
            }
        }, "qasas-load").start();
    }

    void fill() {
        list.removeAllViews();
        List<QasasData.Node> chapters = QasasData.chapters();
        if (chapters.isEmpty()) {
            note.setText("مش قادر أحمّل المحتوى" + (QasasData.lastError.isEmpty() ? "." : ": " + QasasData.lastError));
            return;
        }
        note.setText(Text.num(chapters.size()) + " باب — " + Text.num(QasasData.appendices().size()) + " ملحق");
        list.addView(Ui.heading(this, "الأبواب"));
        for (QasasData.Node n : chapters) list.addView(row(n));
        List<QasasData.Node> apps = QasasData.appendices();
        if (!apps.isEmpty()) {
            list.addView(Ui.divider(this));
            list.addView(Ui.heading(this, "ملاحق"));
            for (QasasData.Node n : apps) list.addView(row(n));
        }
    }

    private View row(final QasasData.Node n) {
        String sub = n.words > 0 ? Text.num(n.words) + " كلمة" : "";
        if (!n.children.isEmpty()) {
            sub = (sub.isEmpty() ? "" : sub + " — ") + Text.num(n.children.size()) + " باب فرعي";
        }
        return Ui.quietLink(this, n.title, sub, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(n.id);
            }
        });
    }

    void open(String id) {
        Intent i = new Intent(this, QasasChapterActivity.class);
        i.putExtra(QasasChapterActivity.EXTRA_NODE, id);
        startActivity(i);
    }
}
