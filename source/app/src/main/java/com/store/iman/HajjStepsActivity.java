package com.store.iman;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * خطوات نسك واحد مرقّمة، وكل خطوة متوسّعة بنص فقه السنة زي ما هو (الباب والصفحة).
 * مفيش حرف واحد متألَّف: النص بيتقرأ من نفس ملفات الكتاب اللي جوه التطبيق.
 */
public class HajjStepsActivity extends BaseActivity {

    public static final String EXTRA_NASK = "nask";

    private static final int CHAPTER = 7; // باب الحج

    /** كل سطر = خطوة، وكل اسم بين الفواصل = موضوع من فقه السنة بيتعرض نصه كامل. */
    private static final String[] UMRAH_REFS = {
            "المواقيت المكانية|الإحرام|ثياب الإحرام",
            "التلبية",
            "الطواف|شروط الطواف",
            "سنن الطواف",
            "السعي بين الصفا والمروة",
            "الحلق أو التقصير"
    };

    private static final String[] HAJJ_REFS = {
            "يوم التروية",
            "الوقوف بعرفة",
            "الإفاضة من عرفة",
            "أعمال يوم النحر|رمي الجمار|الهدي|الحلق أو التقصير|طواف الإفاضة",
            "الرمي في الأيام الثلاثة|المبيت بمنى",
            "طواف الوداع"
    };

    private String key = "hajj";
    private FiqhData.Chapter chapter;

    @Override
    protected String screenTitle() {
        String k = getIntent().getStringExtra(EXTRA_NASK);
        if (k != null) key = k;
        return "umrah".equals(key) ? "خطوات العمرة" : "خطوات الحج";
    }

    @Override
    protected void build(LinearLayout body) {
        boolean umrah = "umrah".equals(key);
        String[] steps = umrah ? Content.UMRAH : Content.HAJJ_STEPS;
        String[] refs = umrah ? UMRAH_REFS : HAJJ_REFS;

        chapter = FiqhData.chapter(this, CHAPTER);
        if (chapter == null) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.note(this, "مش قادر أحمّل باب الحج من " + FiqhData.BOOK + "."));
            body.addView(card);
            return;
        }

        LinearLayout head = Ui.card(this);
        head.addView(Ui.heading(this, umrah ? "العمرة" : "الحج"));
        head.addView(Ui.note(this, "الخطوات بترتيبها، وتحت كل خطوة نص " + FiqhData.BOOK
                + " — " + FiqhData.AUTHOR + " زي ما هو، بالباب والصفحة."));
        body.addView(head);

        if (!umrah) {
            body.addView(topicCard("الصفة الكاملة للحج", "كيفية أداء الحج"));
        }

        for (int i = 0; i < steps.length; i++) {
            body.addView(stepCard(i + 1, steps[i], refs[i]));
        }

        LinearLayout src = Ui.card(this);
        src.addView(Ui.heading(this, "المصدر"));
        src.addView(Ui.note(this, FiqhData.BOOK + " — " + FiqhData.AUTHOR + "، باب الحج ص ٦١٦، "
                + "«كيفية أداء الحج» ص ٧٤٤، و«العمرة» ص ٧٣٩."));
        src.addView(Ui.note(this, "النص الكامل زي ما هو في الكتاب، من غير أي شرح مضاف."));
        Button open = Ui.button(this, "افتح الباب كامل في القارئ");
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(HajjStepsActivity.this, FiqhTopicsActivity.class);
                i.putExtra("chapter", CHAPTER);
                startActivity(i);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        src.addView(open, lp);
        body.addView(src);
    }

    /** كارت خطوة: رقم في عمود ثابت، والعنوان والنص جنبه، والكارت يطول على قد النص. */
    private LinearLayout stepCard(int n, String title, String refs) {
        LinearLayout card = Ui.card(this);
        card.addView(stepHeader(n, title));

        String[] names = refs.split("\\|");
        for (String name : names) {
            FiqhData.Topic t = topic(name.trim());
            if (t == null) continue;
            card.addView(topicBlock(t));
        }
        return card;
    }

    private LinearLayout topicCard(String title, String topicName) {
        LinearLayout card = Ui.card(this);
        card.addView(stepHeader(0, title));
        FiqhData.Topic t = topic(topicName);
        if (t != null) card.addView(topicBlock(t));
        return card;
    }

    /** صف العنوان: عمود الرقم عرضه ثابت ووسط، والنص جنبه بهامش — مش فوق بعض. */
    private LinearLayout stepHeader(int n, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        if (n > 0) {
            int d = dp(34);
            TextView num = Ui.text(this, Text.ar(String.valueOf(n)), 14f, Ui.PRIMARY, true);
            num.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
            ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            ring.setColor(0x00000000);
            ring.setStroke(Math.max(1, dp(1)), 0xFFD9BA74);
            num.setBackground(ring);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(d, d);
            np.setMarginEnd(dp(12));
            num.setLayoutParams(np);
            row.addView(num);
        }

        TextView t = Ui.text(this, title, 16f, Ui.TEXT, true);
        t.setLineSpacing(dp(4), 1f);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);
        return row;
    }

    /** نص موضوع من الكتاب: عنوان الباب، الصفحة، والنص كامل. */
    private LinearLayout topicBlock(FiqhData.Topic t) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        box.setLayoutParams(lp);

        TextView name = Ui.text(this, t.name, 14f, Ui.PRIMARY, true);
        box.addView(name);

        String page = t.page == null ? "" : t.page.trim();
        box.addView(Ui.note(this, "فقه السنة — " + (page.length() > 0 ? "ص " + Text.ar(page) : "باب الحج")));

        String text = t.text == null ? "" : t.text.trim();
        if (text.length() == 0) return box;
        for (String part : text.split("\n\n")) {
            String s = part.trim();
            if (s.length() == 0) continue;
            TextView p = Ui.text(this, s, 14f, Ui.TEXT, false);
            p.setLineSpacing(dp(5), 1f);
            p.setPadding(0, dp(6), 0, 0);
            box.addView(p);
        }
        return box;
    }

    private FiqhData.Topic topic(String name) {
        List<FiqhData.Topic> topics = chapter.topics;
        for (FiqhData.Topic t : topics) {
            if (t.name != null && t.name.trim().equals(name)) return t;
        }
        return null;
    }
}
