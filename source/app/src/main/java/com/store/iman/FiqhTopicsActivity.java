package com.store.iman;

import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

/** مواضيع باب واحد، مع بحث بالكلمة في عناوين مواضيع الباب. */
public class FiqhTopicsActivity extends BaseActivity {

    public static final String EXTRA_CHAPTER = "chapter";

    private int chapterIndex;
    private LinearLayout list;
    private FiqhData.Chapter chapter;

    @Override
    protected String screenTitle() {
        return "الفقه";
    }

    @Override
    protected void build(LinearLayout body) {
        chapterIndex = getIntent().getIntExtra(EXTRA_CHAPTER, 0);
        chapter = FiqhData.chapter(this, chapterIndex);
        if (chapter == null) {
            body.addView(Ui.note(this, "مش قادر أحمّل الباب ده."));
            return;
        }
        if (chapter.topics.isEmpty()) {
            Intent i = new Intent(this, FiqhTopicActivity.class);
            i.putExtra(FiqhTopicActivity.EXTRA_CHAPTER, chapterIndex);
            i.putExtra(FiqhTopicActivity.EXTRA_TOPIC, -1);
            startActivity(i);
            finish();
            return;
        }

        LinearLayout head = Ui.card(this);
        head.addView(Ui.heading(this, chapter.name));
        head.addView(Ui.note(this, Text.num(chapter.topics.size()) + " موضوع — من كتاب فقه السنة للسيد سابق"));
        body.addView(head);

        final EditText search = new EditText(this);
        search.setHint("دوّر في مواضيع الباب");
        search.setTextSize(14f);
        search.setSingleLine(true);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.bottomMargin = Ui.dp(this, 10);
        body.addView(search, sp);

        list = Ui.card(this);
        body.addView(list);
        fill("");

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                fill(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void fill(String query) {
        list.removeAllViews();
        String q = QuranData.norm(query).trim();
        int shown = 0;
        for (int i = 0; i < chapter.topics.size(); i++) {
            final FiqhData.Topic t = chapter.topics.get(i);
            if (q.length() > 0 && !QuranData.norm(t.name).contains(q)) continue;
            shown++;
            final int index = i;
            LinearLayout r = Ui.row(this);
            r.setPadding(0, Ui.dp(this, 11), 0, Ui.dp(this, 11));
            r.addView(Ui.text(this, Text.num(i + 1) + ". " + t.name, 15f, Ui.TEXT, false),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(FiqhTopicsActivity.this, FiqhTopicActivity.class);
                    i.putExtra(FiqhTopicActivity.EXTRA_CHAPTER, chapterIndex);
                    i.putExtra(FiqhTopicActivity.EXTRA_TOPIC, index);
                    startActivity(i);
                }
            });
            list.addView(r);
            list.addView(Ui.divider(this));
        }
        if (shown == 0) list.addView(Ui.note(this, "مفيش موضوع بالاسم ده في الباب."));
    }
}
