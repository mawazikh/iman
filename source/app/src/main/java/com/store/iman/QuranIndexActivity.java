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
    /** فتح المصحف المفسر على أول صفحة السورة أو الجزء. */
    public static final String MODE_TAFSIR = "tafsir";

    public static final String BROWSE_SURAH = "surah";
    public static final String BROWSE_JUZ = "juz";

    private String mode;
    private String browse;
    private LinearLayout listBox;

    private void readIntent() {
        if (mode != null) return;
        mode = getIntent().getStringExtra(EXTRA_MODE);
        if (!MODE_LISTEN.equals(mode) && !MODE_TAFSIR.equals(mode)) mode = MODE_READ;
        browse = getIntent().getStringExtra(EXTRA_BROWSE);
        if (!BROWSE_JUZ.equals(browse)) browse = BROWSE_SURAH;
    }

    @Override
    protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        // نفس خلفية الرئيسية/الأذكار (#0A2822).
        android.view.ViewGroup content = (android.view.ViewGroup) findViewById(android.R.id.content);
        if (content != null && content.getChildCount() > 0) {
            content.getChildAt(0).setBackgroundColor(0xFF0A2822);
        }
        getWindow().getDecorView().setBackgroundColor(0xFF0A2822);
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
                listBox.addView(row("الجزء " + Text.num(j.n), null,
                        Text.num(j.n), j.surah, j.ayah, j.n));
            }
        } else {
            for (QuranData.Surah s : data.surahs()) {
                listBox.addView(row("سورة " + s.name, s.type + " · " + Text.num(s.count) + " آية",
                        Text.num(s.n), s.n, 1, 0));
            }
        }
    }

    /** سطر القائمة: كارت بتدرّج الأذكار وفريم #3A6B5F، ورقم السورة/الجزء في دايرة ذهبية. */
    private View row(String title, String meta, String num, final int surah, final int ayah, final int juzNo) {
        LinearLayout card = Ui.row(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        g.setCornerRadius(Ui.dp(this, 20));
        g.setStroke(Math.max(1, Ui.dp(this, 1)), 0xFF3A6B5F);
        card.setBackground(g);
        card.setClickable(true);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView n = Ui.text(this, num, 14f, Ui.PRIMARY, true);
        n.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
        ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ring.setColor(0x00000000);
        ring.setStroke(Math.max(1, Ui.dp(this, 1)), 0x66D9BA74);
        n.setBackground(ring);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(40), dp(40));
        np.leftMargin = dp(12);

        TextView name = Ui.text(this, title, 16f, Ui.TEXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView m = Ui.text(this, meta, 12f, Ui.MUTED, false);

        card.addView(n, np);
        card.addView(name);
        if (meta != null && meta.length() > 0) card.addView(m);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(surah, ayah, juzNo);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        return card;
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
        } else if (MODE_TAFSIR.equals(mode)) {
            // المفسر بيفتح على أول صفحة السورة أو الجزء، والتفسير شغال زي ما هو.
            int page = BROWSE_JUZ.equals(browse)
                    ? MushafActivity.pageOfJuz(this, juzNo)
                    : MushafActivity.pageOfSurah(this, surah);
            // المفسر بقى بالشكل المرجعي: صفحة المصحف كاملة في النص واللوحة جنبها،
            // بدل الشاشة القديمة اللي كانت بتعرض التفسير لوحده.
            i = new Intent(this, MushafActivity.class);
            i.putExtra(MushafActivity.EXTRA_PAGE, page);
            i.putExtra(MushafActivity.EXTRA_TAFSIR, true);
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
