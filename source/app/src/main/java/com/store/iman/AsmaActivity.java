package com.store.iman;

import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * أسماء الله الحسنى التسعة والتسعون ومعانيها.
 * المصدر والتنبيه فوق الشاشة قبل الأسماء، والاسم في سطر والشرح تحته بخط عادي بيلف.
 */
public class AsmaActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "أسماء الله الحسنى";
    }

    @Override
    protected void build(LinearLayout body) {
        Asma.load(this);

        if (!Asma.isLoaded()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.note(this, "ملف الأسماء مش مقروء من التطبيق."));
            body.addView(card);
            return;
        }

        // المصدر والتنبيه: فوق كل حاجة، مش مدفونين في آخر الشاشة.
        Asma.Source src = Asma.source();
        if (src != null) {
            LinearLayout head = Ui.card(this);
            if (src.title.length() > 0) {
                head.addView(Ui.text(this, src.title, 15f, Ui.TEXT, true));
            }
            StringBuilder by = new StringBuilder();
            if (src.author.length() > 0) by.append(src.author);
            if (src.section.length() > 0) {
                if (by.length() > 0) by.append(" — ");
                by.append(src.section);
            }
            if (by.length() > 0) {
                TextView t = Ui.text(this, by.toString(), 12.5f, Ui.MUTED, false);
                t.setPadding(0, dp(4), 0, 0);
                head.addView(t);
            }
            if (src.note.length() > 0) {
                TextView note = Ui.note(this, src.note);
                note.setPadding(0, dp(8), 0, 0);
                head.addView(note);
            }
            body.addView(head);
        }

        TextView count = Ui.note(this, Text.num(Asma.names().size()) + " اسمًا، كل اسم بشرحه من الكتاب.");
        count.setPadding(0, dp(6), 0, dp(2));
        body.addView(count);

        List<Asma.Name> all = Asma.names();
        for (Asma.Name n : all) {
            body.addView(row(n));
        }
    }

    private LinearLayout row(Asma.Name n) {
        LinearLayout card = Ui.card(this);

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView num = Ui.text(this, Text.num(n.number), 13f, Ui.PRIMARY, true);
        num.setMinWidth(dp(28));
        head.addView(num);

        TextView name = Ui.text(this, n.name, 19f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        name.setPadding(dp(6), 0, 0, 0);
        head.addView(name);
        card.addView(head);

        if (n.meaning.length() > 0) {
            TextView meaning = Ui.text(this, n.meaning, 14f, Ui.MUTED, false);
            meaning.setPadding(0, dp(6), 0, 0);
            meaning.setLineSpacing(dp(4), 1f);
            card.addView(meaning);
        }
        return card;
    }
}
