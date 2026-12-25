package com.store.iman;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** اختيار القارئ. */
public class RecitersActivity extends BaseActivity {

    /** يعرض بس القراء اللي عندهم المصحف كامل آية بآية (مشغل المصحف). */
    public static final String EXTRA_ONLY_FULL = "only_full";

    private boolean onlyFull() {
        return getIntent().getBooleanExtra(EXTRA_ONLY_FULL, false);
    }

    @Override
    protected String screenTitle() {
        return onlyFull() ? "قارئ المصحف" : "اختيار القارئ";
    }

    private void askDownload(final QuranData.Reciter rec) {
        long estFull = estimateFull(rec);
        String[] items = {
                "القارئ كله (تقديري " + Text.num((int) (estFull / (1024 * 1024))) + " ميجا)",
                "سورة معينة",
                "إلغاء"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("تحميل تلاوات " + rec.name)
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        if (which == 0) {
                            if (!hasSpace(estimateFull(rec))) return;
                            QuranDownloads.start(RecitersActivity.this, rec.id, 0);
                        } else if (which == 1) {
                            pickSurah(rec);
                        }
                    }
                })
                .show();
    }

    private void pickSurah(final QuranData.Reciter rec) {
        final QuranData data = QuranData.get();
        final java.util.List<QuranData.Surah> available = new java.util.ArrayList<QuranData.Surah>();
        for (QuranData.Surah s : data.surahs()) {
            if (data.audioUrl(rec, s.n, 1) != null) available.add(s);
        }
        String[] labels = new String[available.size()];
        for (int i = 0; i < available.size(); i++) labels[i] = available.get(i).n + ". " + available.get(i).name;
        new android.app.AlertDialog.Builder(this)
                .setTitle("اختار سورة")
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        QuranData.Surah s = available.get(which);
                        long need = rec.isAyahMode() ? s.count * 140L * 1024 : 8L * 1024 * 1024;
                        if (!hasSpace(need)) return;
                        QuranDownloads.start(RecitersActivity.this, rec.id, s.n);
                    }
                })
                .show();
    }

    /** مساحة كافية؟ لو لأ، رسالة واضحة. */
    private boolean hasSpace(long needed) {
        try {
            android.os.StatFs stat = new android.os.StatFs(getFilesDir().getAbsolutePath());
            long free = stat.getAvailableBytes();
            if (free > needed + 50L * 1024 * 1024) return true;
            new android.app.AlertDialog.Builder(this)
                    .setTitle("المساحة مش كافية")
                    .setMessage("محتاج حوالي " + Text.num((int) (needed / (1024 * 1024)))
                            + " ميجا، والمتاح على الجهاز " + Text.num((int) (free / (1024 * 1024)))
                            + " ميجا. امسح حاجة الأول أو اختار سورة واحدة.")
                    .setPositiveButton("تمام", null)
                    .show();
            return false;
        } catch (Throwable t) {
            return true;
        }
    }

    /** تقدير الحجم: ~١٤٠ كيلو للآية في وضع الآيات، و~٨ ميجا للسورة الكاملة. */
    private long estimateFull(QuranData.Reciter rec) {
        if (!rec.isAyahMode()) return 8L * 1024 * 1024 * rec.surahs.size();
        return 6236L * 140 * 1024;
    }

    @Override
    protected void build(LinearLayout body) {
        final QuranData data = QuranData.get();

        LinearLayout card = Ui.card(this);
        if (!data.isLoaded()) {
            card.addView(Ui.note(this, "جارٍ التحميل…"));
            body.addView(card);
            QuranData.preload(this, new QuranData.Ready() {
                @Override
                public void onReady(boolean ok) {
                    if (!isFinishing()) recreate();
                }
            });
            return;
        }

        String current = onlyFull() ? prefs.getQuranReadReciter() : prefs.getQuranReciter();
        QuranData.Reciter cur = data.reciter(current);
        String currentId = cur != null ? cur.id : "";
        // قارئ المصحف: آية بآية بس (التزامن مع التظليل).
        // قارئ الاستماع: كل الكاتالوج، ومنهم السبعة «سورة كاملة» (ملف واحد للسورة).
        java.util.List<QuranData.Reciter> shown;
        if (onlyFull()) {
            shown = data.fullAyahReciters();
        } else {
            shown = new java.util.ArrayList<QuranData.Reciter>();
            for (QuranData.Reciter r : data.allReciters()) if (!r.isAyahMode()) shown.add(r);
            for (QuranData.Reciter r : data.reciters()) shown.add(r);
        }
        card.addView(Ui.heading(this, Text.num(shown.size()) + " قارئ"));
        LinearLayout searchBox = Ui.column(this);
        searchBox.setBackground(Ui.bgStroke(Ui.CARD, Ui.DIVIDER, 12f, this));
        searchBox.setPadding(dp(10), 0, dp(10), 0);
        final android.widget.EditText search = new android.widget.EditText(this);
        search.setHint("ابحث باسم القارئ");
        search.setSingleLine(true);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setTextSize(14f);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.MUTED);
        search.setBackgroundColor(0x00000000);
        search.setPadding(0, dp(8), 0, dp(8));
        searchBox.addView(search);
        card.addView(searchBox);

        final LinearLayout rowsBox = Ui.column(this);
        card.addView(rowsBox);
        final TextView empty = Ui.note(this, "مفيش قارئ بالاسم ده");
        empty.setVisibility(View.GONE);
        card.addView(empty);

        final String curId = currentId;
        final Runnable refill = new Runnable() {
            @Override
            public void run() {
                rowsBox.removeAllViews();
                String q = normArabic(search.getText() == null ? "" : search.getText().toString());
                int count = 0;
                for (QuranData.Reciter r : shown) {
                    if (q.length() > 0 && !normArabic(r.name).contains(q)) continue;
                    rowsBox.addView(rowFor(r, curId));
                    rowsBox.addView(Ui.divider(RecitersActivity.this));
                    count++;
                }
                empty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
            }
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                refill.run();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });
        refill.run();
        body.addView(card);
    }

    /** صف قارئ واحد: الاسم + زرار التحميل + علامة الاختيار. */
    private LinearLayout rowFor(final QuranData.Reciter r, String currentId) {
        final boolean selected = r.id.equals(currentId);
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(11), 0, dp(11));
        LinearLayout col = Ui.column(this);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, r.name, 15f, selected ? Ui.PRIMARY : Ui.TEXT, selected));
        row.addView(col);

        Integer prog = QuranDownloads.progress.get(QuranDownloads.key(r.id, 0));
        TextView dl = Ui.text(this, "\u2B07", 17f, Ui.PRIMARY, true);
        dl.setPadding(dp(10), dp(6), dp(10), dp(6));
        dl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askDownload(r);
            }
        });
        row.addView(dl);
        if (prog != null && prog >= 0 && prog < 100) {
            row.addView(Ui.badge(this, Text.num(prog) + "\u066A", Ui.ACCENT));
        } else if (selected) row.addView(Ui.badge(this, "\u2713", Ui.PRIMARY));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onlyFull()) prefs.setQuranReadReciter(r.id);
                else {
                    prefs.setQuranReciter(r.id);
                    // في تلاوة شغالة؟ تتغير للقارئ الجديد على طول، في نفس الشاشة،
                    // من غير ما المستخدم يفتح شاشة استماع تانية.
                    if (QuranPlaybackService.active) QuranPlaybackService.setReciter(RecitersActivity.this, r.id);
                }
                finish();
            }
        });
        return row;
    }

    /** تطبيع عربي للبحث: شيل التشكيل والتطويل، ووحّد الهمزات والياء والتاء المربوطة. */
    static String normArabic(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x064B && c <= 0x0652) continue;
            if (c == 0x0640 || c == 0x0670 || c == 0x0653 || c == 0x0654 || c == 0x0655) continue;
            if (c == '\u0623' || c == '\u0625' || c == '\u0622' || c == '\u0671') c = '\u0627';
            else if (c == '\u0649' || c == '\u0626') c = '\u064A';
            else if (c == '\u0629') c = '\u0647';
            else if (c == '\u0624') c = '\u0648';
            b.append(c);
        }
        return b.toString().trim().toLowerCase(java.util.Locale.ROOT);
    }
}
