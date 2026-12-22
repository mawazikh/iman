package com.store.iman;

import android.content.Intent;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** قسم القرآن: السور، اختيار القارئ، والبحث في النص. */
public class QuranActivity extends BaseActivity {

    private static final int SEARCH_LIMIT = 60;

    private QuranData data;
    private TextView reciterValue;
    private TextView chipSurah;
    private TextView chipJuz;
    private TextView resumeValue;
    private LinearLayout surahBox;
    private LinearLayout resultBox;
    private TextView resultCount;

    @Override
    protected String screenTitle() {
        return "القرآن الكريم";
    }

    @Override
    protected void build(LinearLayout body) {
        data = QuranData.get();


        LinearLayout reciterCard = Ui.card(this);
        reciterCard.addView(Ui.heading(this, "القارئ"));
        LinearLayout rrow = Ui.row(this);
        reciterValue = Ui.text(this, "", 15f, Ui.TEXT, false);
        reciterValue.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView change = Ui.text(this, "تغيير ‹", 14f, Ui.PRIMARY, true);
        rrow.addView(reciterValue);
        rrow.addView(change);
        reciterCard.addView(rrow);
        reciterCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuranActivity.this, RecitersActivity.class));
            }
        });
        body.addView(reciterCard);

        // آخر قراءة: زرار يرجّعك للسورة والآية اللي وقفت عندها
        LinearLayout resumeCard = Ui.card(this);
        resumeCard.addView(Ui.heading(this, "آخر قراءة"));
        resumeValue = Ui.text(this, "—", 15f, Ui.TEXT, false);
        resumeCard.addView(resumeValue);
        resumeCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSurah(prefs.getQuranSurah(), prefs.getQuranAyah());
            }
        });
        body.addView(resumeCard);

        // البحث في نص المصحف
        LinearLayout searchCard = Ui.card(this);
        searchCard.addView(Ui.heading(this, "ابحث في القرآن"));
        EditText search = new EditText(this);
        search.setHint("اكتب كلمتين على الأقل");
        search.setTextSize(15f);
        search.setTextColor(Ui.TEXT);
        search.setSingleLine(true);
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
        searchCard.addView(search);
        resultCount = Ui.note(this, "");
        searchCard.addView(resultCount);
        resultBox = Ui.column(this);
        searchCard.addView(resultBox);
        body.addView(searchCard);

        // فهرس السور والأجزاء
        LinearLayout browseCard = Ui.card(this);
        LinearLayout chips = Ui.row(this);
        chipSurah = Ui.text(this, "السور", 14f, Ui.TEXT, true);
        chipJuz = Ui.text(this, "الأجزاء", 14f, Ui.TEXT, true);
        chips.addView(chip(chipSurah, true));
        chips.addView(chip(chipJuz, false));
        chipSurah.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setQuranBrowse("surah");
                styleChips();
                fillSurahs();
                refreshHeader();
            }
        });
        chipJuz.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setQuranBrowse("juz");
                styleChips();
                fillSurahs();
            }
        });
        browseCard.addView(chips);
        surahBox = Ui.column(this);
        browseCard.addView(surahBox);
        body.addView(browseCard);
        styleChips();
        QuranData.preload(this, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
                if (isFinishing()) return;
                if (!ok) {
                    if (surahBox != null) {
                        surahBox.addView(Ui.note(QuranActivity.this, "تعذر تحميل نص المصحف."));
                    }
                    return;
                }
                fillSurahs();
            }
        });


        LinearLayout downloadsCard = Ui.card(this);
        downloadsCard.addView(Ui.heading(this, "التحميلات"));
        downloadsCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuranActivity.this, DownloadsActivity.class));
            }
        });
        body.addView(downloadsCard);



        LinearLayout credit = Ui.card(this);
        credit.addView(Ui.heading(this, "المصدر"));
        credit.addView(Ui.note(this, "نص المصحف: مشروع تنزيل (Tanzil)، النسخة العثمانية ١.١. مسموح بالنسخ الحرفي مع ذكر المصدر، والتعديل ممنوع."));
        TextView link = Ui.text(this, "tanzil.net", 14f, Ui.PRIMARY, true);
        link.setPadding(0, dp(6), 0, dp(4));
        link.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://tanzil.net")));
                } catch (Throwable ignored) {
                }
            }
        });
        credit.addView(link);
        credit.addView(Ui.note(this, "التلاوات: everyayah.com. الصوت بيتشغّل من الإنترنت آية بآية."));
        body.addView(credit);

        refreshHeader();

    }

    @Override
    protected void onResume() {
        super.onResume();
        if (data != null && data.isLoaded()) refreshHeader();
    }

    private void refreshHeader() {
        if (reciterValue != null && data != null) {
            QuranData.Reciter r = data.reciter(prefs.getQuranReciter());
            reciterValue.setText(r != null ? r.name : "—");
        }
        if (resumeValue != null && data != null && data.isLoaded()) {
            QuranData.Surah s = data.surah(prefs.getQuranSurah());
            int a = prefs.getQuranAyah();
            resumeValue.setText(s == null ? "—" : "سورة " + s.name + " · آية " + Text.num(Math.max(1, a)));
        }
    }

    private View chip(TextView t, boolean first) {
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (!first) lp.leftMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    private void styleChips() {
        if (chipSurah == null || chipJuz == null) return;
        boolean surahMode = !"juz".equals(prefs.getQuranBrowse());
        chipSurah.setBackground(Ui.bg(surahMode ? Ui.PRIMARY : Ui.DIVIDER, 10f, this));
        chipSurah.setTextColor(surahMode ? 0xFFE5DFB6 : Ui.TEXT);
        chipJuz.setBackground(Ui.bg(surahMode ? Ui.DIVIDER : Ui.PRIMARY, 10f, this));
        chipJuz.setTextColor(surahMode ? Ui.TEXT : 0xFFE5DFB6);
    }

    private void fillSurahs() {
        if (surahBox == null || data == null || !data.isLoaded()) return;
        surahBox.removeAllViews();
        if ("juz".equals(prefs.getQuranBrowse())) {
            for (QuranData.Juz j : data.juzs()) {
                surahBox.addView(juzRow(j));
            }
        } else {
            for (QuranData.Surah s : data.surahs()) {
                surahBox.addView(surahRow(s));
            }
        }
    }

    private View juzRow(final QuranData.Juz j) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(10), 0, dp(10));

        TextView num = Ui.text(this, Text.num(j.n), 14f, Ui.PRIMARY, true);
        num.setGravity(Gravity.CENTER);
        num.setMinWidth(dp(32));

        QuranData.Surah s = data.surah(j.surah);
        TextView name = Ui.text(this, "الجزء " + Text.num(j.n), 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView meta = Ui.text(this, (s != null ? s.name : "") + " · آية " + Text.num(j.ayah),
                12f, Ui.MUTED, false);

        row.addView(num);
        row.addView(name);
        row.addView(meta);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSurah(j.surah, j.ayah);
            }
        });
        return row;
    }

    private View surahRow(final QuranData.Surah s) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(10), 0, dp(10));

        TextView num = Ui.text(this, Text.num(s.n), 14f, Ui.PRIMARY, true);
        num.setGravity(Gravity.CENTER);
        num.setMinWidth(dp(32));
        num.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView name = Ui.text(this, "سورة " + s.name, 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView meta = Ui.text(this, s.type + " · " + Text.num(s.count), 12f, Ui.MUTED, false);

        row.addView(num);
        row.addView(name);
        row.addView(meta);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSurah(s.n, 1);
            }
        });
        return row;
    }

    private void runSearch(String q) {
        if (resultBox == null || resultCount == null) return;
        resultBox.removeAllViews();
        String query = q == null ? "" : q.trim();
        if (query.length() < 2) {
            resultCount.setText("");
            return;
        }
        if (data == null || !data.isLoaded()) {
            resultCount.setText("النص لسه بيتحمّل…");
            return;
        }
        List<QuranData.Hit> hits = data.search(query, SEARCH_LIMIT);
        resultCount.setText(hits.isEmpty()
                ? "مفيش نتائج"
                : Text.num(hits.size()) + (hits.size() >= SEARCH_LIMIT ? "+ نتيجة (أول " + Text.num(SEARCH_LIMIT) + ")" : " نتيجة"));
        for (final QuranData.Hit h : hits) {
            LinearLayout row = Ui.column(this);
            row.setPadding(0, dp(8), 0, dp(8));
            QuranData.Surah s = data.surah(h.surah);
            row.addView(Ui.text(this, "سورة " + (s != null ? s.name : "") + " · آية " + Text.num(h.ayah),
                    12.5f, Ui.PRIMARY, true));
            String snippet = h.text.length() > 140 ? h.text.substring(0, 140) + "…" : h.text;
            TextView t = Ui.text(this, snippet, 15f, Ui.TEXT, false);
            t.setLineSpacing(dp(4), 1f);
            t.setPadding(0, dp(4), 0, 0);
            row.addView(t);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openSurah(h.surah, h.ayah);
                }
            });
            resultBox.addView(row);
            resultBox.addView(Ui.divider(this));
        }
    }

    private void openSurah(int surah, int ayah) {
        int a = Math.max(1, ayah);
        int page = MushafActivity.pageForAyah(this, surah, a);
        if (page <= 0) page = MushafActivity.pageOfSurah(this, surah);
        Intent i = new Intent(this, MushafActivity.class);
        i.putExtra(MushafActivity.EXTRA_PAGE, page);
        startActivity(i);
    }
}
