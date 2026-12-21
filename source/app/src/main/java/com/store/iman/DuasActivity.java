package com.store.iman;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * الأدعية: فهرس حصن المسلم كامل (١٣٣ باب) وكل باب بيفتح أذكاره/أدعيته.
 * كان فهرس في شاشة الأذكار — اتنقل هنا في 3.90 بقرار المستخدم.
 */
public class DuasActivity extends BaseActivity {

    private LinearLayout listBox;
    private TextView listTitle, progress;
    private Hisn.Chapter openChapter;

    @Override
    protected String screenTitle() {
        return "الأدعية";
    }

    @Override
    protected void build(LinearLayout body) {
        Hisn.load(this);
        listTitle = Ui.heading(this, "أبواب الأدعية والأذكار");
        body.addView(listTitle);
        progress = Ui.note(this, "");
        body.addView(progress);
        listBox = Ui.column(this);
        body.addView(listBox);
        showIndex();
    }

    private void showIndex() {
        openChapter = null;
        listBox.removeAllViews();
        listTitle.setText("أبواب الأدعية والأذكار");
        if (!Hisn.isLoaded()) {
            progress.setText("");
            listBox.addView(Ui.note(this, "ملف الأذكار مش مقروء من التطبيق."));
            return;
        }
        List<Hisn.Chapter> all = Hisn.chapters();
        progress.setText(Text.num(all.size()) + " باب و" + Text.num(Hisn.totalAdhkar())
                + " ذكر. دوس على الباب تشوف أذكاره.");
        for (Hisn.Chapter c : all) listBox.addView(indexRow(c));
    }

    private View indexRow(final Hisn.Chapter c) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 12f, this));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        row.setLayoutParams(lp);

        TextView num = Ui.text(this, Text.num(c.number), 13f, Ui.PRIMARY, true);
        num.setGravity(Gravity.CENTER);
        num.setMinWidth(dp(30));
        row.addView(num);

        TextView title = Ui.text(this, Text.ar(c.title), 15f, Ui.TEXT, false);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        title.setPadding(dp(8), 0, dp(8), 0);
        row.addView(title);

        TextView count = Ui.text(this, Text.num(c.adhkar.size()) + " ذكر", 12f, Ui.MUTED, false);
        row.addView(count);

        TextView arrow = Ui.text(this, "\u2039", 18f, Ui.PRIMARY, true);
        arrow.setPadding(dp(8), 0, 0, 0);
        row.addView(arrow);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showChapter(c);
            }
        });
        return row;
    }

    private void showChapter(final Hisn.Chapter c) {
        openChapter = c;
        listBox.removeAllViews();
        listTitle.setText(Text.ar(c.title));
        progress.setText("باب " + Text.num(c.number) + " — " + Text.num(c.adhkar.size()) + " ذكر.");

        TextView back = Ui.text(this, "\u2192 رجوع للأبواب", 13.5f, Ui.PRIMARY, true);
        back.setPadding(0, dp(4), 0, dp(10));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showIndex();
            }
        });
        listBox.addView(back);

        for (int i = 0; i < c.adhkar.size(); i++) {
            listBox.addView(card(c.adhkar.get(i), i));
        }
    }

    /** كارت ذكر للقراءة بس (مفيش عدّاد هنا — العدّاد في شاشة الأذكار). */
    private View card(Hisn.Dhikr item, int index) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.numberedRow(this, Text.num(index + 1), item.text));
        if (item.reference != null && item.reference.length() > 0) {
            TextView ref = Ui.text(this, Text.ar(item.reference), 11.5f, Ui.MUTED, false);
            ref.setPadding(0, dp(6), 0, 0);
            card.addView(ref);
        }
        if (item.repeat > 1) {
            TextView rep = Ui.text(this, item.repeatLabel(), 12f, Ui.MUTED, false);
            rep.setPadding(0, dp(6), 0, 0);
            card.addView(rep);
        }
        return card;
    }

    @Override
    public void onBackPressed() {
        if (openChapter != null) {
            showIndex();
            return;
        }
        super.onBackPressed();
    }
}
