package com.store.iman;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * فهرس واحد بيخدم الوجهتين: بالسورة أو بالجزء، قراءة أو استماع.
 * قراءة → شاشة السورة، استماع → المشغل من أول السورة/الجزء بالقارئ المختار.
 */
public class QuranIndexActivity extends BaseActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_BROWSE = "browse";

    public static final String MODE_READ = "read";
    public static final String MODE_LISTEN = "listen";

    public static final String BROWSE_SURAH = "surah";
    public static final String BROWSE_JUZ = "juz";

    private String mode;
    private String browse;
    private LinearLayout listBox;

    private void readIntent() {
        if (mode != null) return;
        mode = getIntent().getStringExtra(EXTRA_MODE);
        if (!MODE_LISTEN.equals(mode)) mode = MODE_READ;
        browse = getIntent().getStringExtra(EXTRA_BROWSE);
        if (!BROWSE_JUZ.equals(browse)) browse = BROWSE_SURAH;
    }

    @Override
    protected String screenTitle() {
        readIntent();
        boolean listen = MODE_LISTEN.equals(mode);
        boolean juz = BROWSE_JUZ.equals(browse);
        if (listen) return juz ? "اسمع جزء" : "اسمع سورة";
        return juz ? "الأجزاء" : "السور";
    }

    @Override
    protected void build(LinearLayout body) {
        readIntent();
        listBox = Ui.column(this);
        body.addView(listBox);

        if (MODE_LISTEN.equals(mode)) {
            body.addView(Ui.note(this, "التشغيل بالقارئ المختار. تقدر تغيّره من وجهة الاستماع."));
        }

        final QuranData data = QuranData.get();
        if (data != null && data.isLoaded()) {
            fill(data);
            return;
        }
        listBox.addView(Ui.note(this, "بجهّز الفهرس…"));
        QuranData.preload(this, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
                if (isFinishing() || listBox == null) return;
                listBox.removeAllViews();
                if (!ok || QuranData.get() == null) {
                    listBox.addView(Ui.note(QuranIndexActivity.this, "تعذر تحميل نص المصحف."));
                    return;
                }
                fill(QuranData.get());
            }
        });
    }

    private void fill(QuranData data) {
        if (BROWSE_JUZ.equals(browse)) {
            for (QuranData.Juz j : data.juzs()) {
                listBox.addView(row("الجزء " + Text.num(j.n),
                        (data.surah(j.surah) != null ? data.surah(j.surah).name : "") + " · آية " + Text.num(j.ayah),
                        Text.num(j.n), j.surah, j.ayah, j.n));
            }
        } else {
            for (QuranData.Surah s : data.surahs()) {
                listBox.addView(row("سورة " + s.name, s.type + " · " + Text.num(s.count) + " آية",
                        Text.num(s.n), s.n, 1, 0));
            }
        }
    }

    private View row(String title, String meta, String num, final int surah, final int ayah, final int juzNo) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, dp(10), 0, dp(10));

        TextView n = Ui.text(this, num, 14f, Ui.PRIMARY, true);
        n.setGravity(Gravity.CENTER);
        n.setMinWidth(dp(32));

        TextView name = Ui.text(this, title, 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView m = Ui.text(this, meta, 12f, Ui.MUTED, false);

        row.addView(n);
        row.addView(name);
        row.addView(m);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(surah, ayah, juzNo);
            }
        });
        return row;
    }

    private void open(int surah, int ayah, int juzNo) {
        Intent i;
        if (MODE_LISTEN.equals(mode)) {
            // الاستماع ليه شاشته: سورة كاملة أو جزء كامل بصوت متصل، مش آية آية.
            i = new Intent(this, QuranPlayerActivity.class);
            if (BROWSE_JUZ.equals(browse) && juzNo > 0) {
                i.putExtra(QuranPlayerActivity.EXTRA_JUZ, juzNo);
            } else {
                i.putExtra(QuranPlayerActivity.EXTRA_SURAH, surah);
            }
            startActivity(i);
            return;
        } else {
            // القراءة بتفتح المصحف نفسه على أول صفحة السورة أو الجزء
            i = new Intent(this, MushafActivity.class);
            int page = BROWSE_JUZ.equals(browse)
                    ? MushafActivity.pageOfJuz(this, juzNo)
                    : MushafActivity.pageOfSurah(this, surah);
            i.putExtra(MushafActivity.EXTRA_PAGE, page);
        }
        startActivity(i);
    }
}
