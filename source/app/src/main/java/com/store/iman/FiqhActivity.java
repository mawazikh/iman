package com.store.iman;

import android.content.Intent;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** قسم الفقه: فهرس أبواب كتاب فقه السنة للسيد سابق. */
public class FiqhActivity extends BaseActivity {

    private EditText search;
    private LinearLayout results;
    private TextView resultsNote;
    private LinearLayout chaptersCard;

    /** للاختبارات: مربع البحث. */
    EditText searchForTest() {
        return search;
    }

    @Override
    protected String screenTitle() {
        return "الفقه";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "فقه السنة"));
        card.addView(Ui.note(this, "المحتوى والنصوص من كتاب فقه السنة — السيد سابق"));
        TextView link = Ui.text(this, "shamela.ws/book/9486", 13f, Ui.PRIMARY, false);
        link.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(FiqhData.URL)));
                } catch (Throwable ignored) {
                }
            }
        });
        card.addView(link);
        body.addView(card);

        // بحث شامل فوق الأبواب: في عنوان الموضوع ونصه مع بعض
        LinearLayout searchCard = Ui.card(this);
        searchCard.addView(Ui.heading(this, "دوّر في الفقه كله"));
        search = new EditText(this);
        search.setHint("اكتب كلمة أو جملة — العنوان والنص الاتنين");
        search.setSingleLine(true);
        search.setTextSize(16f);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        // مربع البحث لازم يبان: خلفية الصفحة + إطار، مش نفس لون الكارت
        search.setBackground(Ui.bgStroke(Ui.BG, Ui.DIVIDER, 12f, this));
        int sp = Ui.dp(this, 12);
        search.setPadding(sp, sp, sp, sp);
        search.setContentDescription("بحث في الفقه");
        searchCard.addView(search);
        resultsNote = Ui.note(this, "");
        resultsNote.setPadding(0, Ui.dp(this, 8), 0, 0);
        searchCard.addView(resultsNote);
        results = Ui.column(this);
        searchCard.addView(results);
        body.addView(searchCard);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                runSearch(s == null ? "" : s.toString());
            }
        });

        List<String[]> idx = FiqhData.index(this);
        LinearLayout list = Ui.card(this);
        chaptersCard = list;
        list.addView(Ui.heading(this, "الأبواب"));
        for (int i = 0; i < idx.size(); i++) {
            final int index = i;
            String[] row = idx.get(i);
            LinearLayout r = Ui.row(this);
            r.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            r.addView(Ui.text(this, Text.num(i + 1) + ". " + row[0], 15f, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            int count = Integer.parseInt(row[1]);
            r.addView(Ui.text(this, count > 0 ? Text.num(count) + " موضوع" : "باب", 12f, Ui.MUTED, false));
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(FiqhActivity.this, FiqhTopicsActivity.class);
                    i.putExtra(FiqhTopicsActivity.EXTRA_CHAPTER, index);
                    startActivity(i);
                }
            });
            list.addView(r);
            list.addView(Ui.divider(this));
        }
        body.addView(list);
    }

    /** البحث على خيط خلفي (قراءة الفهرس أول مرة)، والنتايج تترسم على الواجهة. */
    private void runSearch(final String query) {
        final String q = query == null ? "" : query.trim();
        if (q.length() == 0) {
            results.removeAllViews();
            resultsNote.setText("");
            chaptersCard.setVisibility(View.VISIBLE);
            return;
        }
        chaptersCard.setVisibility(View.GONE);
        resultsNote.setText("بيدوّر…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                FiqhSearch.load(FiqhActivity.this);
                final java.util.List<FiqhSearch.Match> found =
                        FiqhSearch.search(FiqhActivity.this, q, 50);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        showResults(found, q);
                    }
                });
            }
        }).start();
    }

    private void showResults(java.util.List<FiqhSearch.Match> found, String q) {
        if (results == null) return;
        results.removeAllViews();
        if (found.isEmpty()) {
            resultsNote.setText("مفيش نتايج لـ«" + q + "». جرّب كلمة واحدة أو كلمة أقصر.");
            return;
        }
        results.setContentDescription("نتايج البحث");
        if (FiqhSearch.lastQueryLoose) {
            // مفيش جملة بالحرف، بس فيه موضوعات فيها كل الكلمات — بنقولها صريحة
            resultsNote.setText("مفيش جملة «" + q + "» بالحرف — بس فيه "
                    + Text.num(found.size()) + " موضوع فيها الكلمات");
        } else {
            resultsNote.setText(Text.num(found.size()) + " موضوع"
                    + (found.size() == 1 ? "" : "ات") + " فيها «" + q + "»");
        }
        for (final FiqhSearch.Match m : found) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            LinearLayout text = Ui.column(this);
            text.addView(Ui.text(this, m.name, 15f, Ui.TEXT, true));
            text.addView(Ui.note(this, m.chapterName));
            row.addView(text, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.setContentDescription(m.name);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(FiqhActivity.this, FiqhTopicActivity.class);
                    i.putExtra(FiqhTopicActivity.EXTRA_CHAPTER, m.chapter);
                    i.putExtra(FiqhTopicActivity.EXTRA_TOPIC, m.topic);
                    startActivity(i);
                }
            });
            results.addView(row);
            results.addView(Ui.divider(this));
        }
    }
}
