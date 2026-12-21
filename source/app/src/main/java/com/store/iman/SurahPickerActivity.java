package com.store.iman;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشة الإضافة: كل السور الـ١١٤ بمربع بحث فوق، وقُدّام كل سورة «+» بيضيفها
 * من غير ما الشاشة تقفل — تقدر تضيف كام سورة ورا بعض. السورة اللي اتضافت
 * بتتحول «✓» ومبتتضافش تاني. الرجوع بيرجّع لقائمة التشغيل وهي متحدّثة.
 */
public class SurahPickerActivity extends BaseActivity {

    private EditText search;
    private LinearLayout list;
    private TextView empty;
    private TextView count;

    @Override
    protected String screenTitle() {
        return "أضف سور";
    }

    @Override
    protected void build(LinearLayout body) {
        count = Ui.note(this, "");
        body.addView(count);

        search = new EditText(this);
        search.setHint("\u0627\u0628\u062d\u062b \u0628\u0623\u0648\u0644 \u0627\u0644\u062d\u0631\u0648\u0641");
        search.setSingleLine(true);
        search.setTextSize(16f);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setBackground(Ui.bg(Ui.CARD, 12f, this));
        int p = Ui.dp(this, 12);
        search.setPadding(p, p, p, p);
        search.setContentDescription("\u0628\u062d\u062b \u0641\u064a \u0627\u0644\u0633\u0648\u0631");
        body.addView(search);

        empty = Ui.note(this, "\u0645\u0641\u064a\u0634 \u0633\u0648\u0631\u0629 \u0628\u0627\u0644\u0627\u0633\u0645 \u062f\u0647");
        empty.setVisibility(View.GONE);
        body.addView(empty);

        list = Ui.column(this);
        body.addView(list);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                fill(s == null ? "" : s.toString());
            }
        });
        fill("");
    }

    /** مطابقة بأول الحروف ومن غير تشكيل: «كهف» تلاقي «الكهف»، و«ال» تتشال من الأول. */
    private static boolean matches(String name, String q) {
        if (q.length() == 0) return true;
        String n = ArabicNormalize.normalize(name);
        String nn = n.startsWith("\u0627\u0644") ? n.substring(2) : n;
        return n.startsWith(q) || nn.startsWith(q) || n.contains(q);
    }

    private void fill(String query) {
        if (list == null) return;
        list.removeAllViews();
        QuranData data = QuranData.get();
        if (data == null || !data.isLoaded()) {
            empty.setVisibility(View.VISIBLE);
            empty.setText("\u0628\u064a\u0627\u0646\u0627\u062a \u0627\u0644\u0642\u0631\u0622\u0646 "
                    + "\u0644\u0633\u0647 \u0628\u062a\u062a\u062d\u0645\u0651\u0644\u2026");
            return;
        }
        String q = ArabicNormalize.normalize(query == null ? "" : query).trim();
        int shown = 0;
        for (int i = 1; i <= 114; i++) {
            QuranData.Surah s = data.surah(i);
            String name = s != null ? s.name : ("\u0633\u0648\u0631\u0629 " + i);
            if (!matches(name, q) && !String.valueOf(i).equals(q)) continue;
            shown++;
            final int surah = i;
            final boolean already = Playlist.has(this, i);

            TextView row = Ui.text(this, ArabicNum.of(i) + ". " + name, 15f, Ui.TEXT, false);
            int rp = Ui.dp(this, 12);
            row.setPadding(rp, rp, rp, rp);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setContentDescription(name);

            final TextView plus = Ui.text(this, already ? "\u2713" : "\uFF0B", 17f,
                    already ? Ui.MUTED : Ui.PRIMARY, true);
            plus.setPadding(rp, rp, rp, rp);
            plus.setContentDescription(already
                    ? name + " \u0645\u062a\u0636\u0627\u0641\u0629"
                    : "\u0623\u0636\u0641 " + name);
            if (!already) {
                plus.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Playlist.add(SurahPickerActivity.this, surah);
                        fill(search.getText() == null ? "" : search.getText().toString());
                    }
                });
            }

            LinearLayout line = Ui.row(this);
            line.addView(row);
            line.addView(plus);
            list.addView(line);
            list.addView(Ui.divider(this));
        }
        empty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
        if (shown == 0) {
            empty.setText("\u0645\u0641\u064a\u0634 \u0633\u0648\u0631\u0629 \u0628\u0627\u0644\u0627\u0633\u0645 \u062f\u0647");
        }
        int n = Playlist.list(this).length;
        count.setText(n == 0
                ? "\u0642\u0627\u0626\u0645\u062a\u0643 \u0641\u0627\u0636\u064a\u0629 \u2014 \u062f\u0648\u0633 \uFF0B "
                  + "\u0642\u062f\u0651\u0627\u0645 \u0627\u0644\u0633\u0648\u0631\u0629 \u0639\u0634\u0627\u0646 \u062a\u0636\u064a\u0641\u0647\u0627"
                : "\u0641\u064a \u0642\u0627\u0626\u0645\u062a\u0643 " + ArabicNum.of(n) + " \u0633\u0648\u0631\u0629");
    }
}
