package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** صفحة موضوع: العنوان والنص، وتنقل بين مواضيع الباب. */
public class FiqhTopicActivity extends BaseActivity {

    public static final String EXTRA_CHAPTER = "chapter";
    public static final String EXTRA_TOPIC = "topic";

    private int chapterIndex;
    private int topicIndex;
    private FiqhData.Chapter chapter;
    private FiqhData.Topic topic;

    @Override
    protected String screenTitle() {
        return "الفقه";
    }

    @Override
    protected void build(LinearLayout body) {
        chapterIndex = getIntent().getIntExtra(EXTRA_CHAPTER, 0);
        topicIndex = getIntent().getIntExtra(EXTRA_TOPIC, -1);
        chapter = FiqhData.chapter(this, chapterIndex);
        if (chapter == null) {
            body.addView(Ui.note(this, "مش قادر أحمّل الباب ده."));
            return;
        }
        boolean chapterOnly = topicIndex < 0 || chapter.topics.isEmpty();
        if (!chapterOnly) {
            topicIndex = Math.max(0, Math.min(topicIndex, chapter.topics.size() - 1));
            topic = chapter.topics.get(topicIndex);
        }

        LinearLayout head = Ui.card(this);
        head.addView(Ui.heading(this, chapterOnly ? chapter.name : topic.name));
        String crumb = chapterOnly ? "فقه السنة — السيد سابق"
                : chapter.name + " — " + Text.num(topicIndex + 1) + " من " + Text.num(chapter.topics.size());
        head.addView(Ui.note(this, crumb));
        body.addView(head);

        String text = chapterOnly ? chapter.text : topic.text;
        LinearLayout card = Ui.card(this);
        if (text == null || text.trim().length() == 0) {
            card.addView(Ui.note(this, "النص مش متاح للموضوع ده في النسخة المدمجة."));
        } else {
            for (String para : text.split("\n\n")) {
                if (para.trim().length() == 0) continue;
                card.addView(Ui.paragraph(this, para.trim()));
            }
        }
        if (!chapterOnly && !topic.subs.isEmpty()) {
            card.addView(Ui.divider(this));
            card.addView(Ui.note(this, "تحت الموضوع: " + join(topic.subs)));
        }
        body.addView(card);

        LinearLayout bar = Ui.row(this);
        Button back = Ui.button(this, "ارجع للباب");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(FiqhTopicActivity.this, FiqhTopicsActivity.class);
                i.putExtra(FiqhTopicsActivity.EXTRA_CHAPTER, chapterIndex);
                i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(i);
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (!chapterOnly && topicIndex > 0) {
            Button prev = Ui.button(this, "السابق");
            prev.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(topicIndex - 1);
                }
            });
            bar.addView(prev, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        if (!chapterOnly && topicIndex < chapter.topics.size() - 1) {
            Button next = Ui.button(this, "التالي");
            next.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(topicIndex + 1);
                }
            });
            bar.addView(next, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        body.addView(bar);
    }

    private void open(int index) {
        Intent i = new Intent(this, FiqhTopicActivity.class);
        i.putExtra(EXTRA_CHAPTER, chapterIndex);
        i.putExtra(EXTRA_TOPIC, index);
        startActivity(i);
        finish();
    }

    private String join(java.util.List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append("، ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }
}
