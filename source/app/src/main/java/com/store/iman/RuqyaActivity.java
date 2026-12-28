package com.store.iman;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * الرقية الشرعية: آيات قرآنية، أذكار نبوية، وصفة الرقية — كل نص بتخريجه،
 * من غير أي شرح مضاف. النصوص بتلف كاملة من غير قص.
 */
public class RuqyaActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "الرقية الشرعية";
    }

    @Override
    protected void build(LinearLayout body) {
        Ruqya.load(this);
        if (!Ruqya.isLoaded()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.note(this, "ملف الرقية مش مقروء من التطبيق."));
            body.addView(card);
            return;
        }

        // المالك: «الرقية تبقى طريقة مرتبة — خطوات مرقّمة، وفي كل خطوة أقول إيه».
        // كل ذكر بقى كارت مستقل برقمه (١، ٢، ٣…) والنص الشرعي زي ما هو والمصدر تحته.
        List<Ruqya.Group> groups = Ruqya.groups();
        for (Ruqya.Group g : groups) {
            // الترقيم بيبدأ من ١ في كل قسم — خطوات صفة الرقية لازم تبقى ١..٧.
            int step = 0;
            // عنوان القسم من الملف، والافتراضي لصفة الرقية لو الملف مسمّاهاش.
            String label = g.label == null || g.label.length() == 0
                    ? ("method".equals(g.id) ? "صفة الرقية" : "") : g.label;
            TextView head = Ui.heading(this, label);
            head.setPadding(0, dp(14), 0, dp(6));
            body.addView(head);
            if (g.source != null && g.source.length() > 0) {
                body.addView(Ui.note(this, "المصدر: " + g.source));
            }
            for (Ruqya.Item it : g.items) {
                step++;
                body.addView(stepCard(step, it));
            }
            if ("method".equals(g.id)) {
                String src = Ruqya.hadithSource();
                String qs = Ruqya.quranSource();
                if (src.length() > 0 || qs.length() > 0) {
                    LinearLayout card = Ui.card(this);
                    if (src.length() > 0) card.addView(Ui.note(this, "المصدر: " + src));
                    if (qs.length() > 0) card.addView(Ui.note(this, "النص القرآني: " + qs));
                    body.addView(card);
                }
            }
        }
    }

    /** كارت خطوة واحدة: رقمها في دايرة دهبي على اليمين، وتحتها النص والمصدر. */
    private LinearLayout stepCard(int n, Ruqya.Item it) {
        LinearLayout card = Ui.card(this);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);

        TextView num = Ui.text(this, Text.ar(String.valueOf(n)), 14f, Ui.PRIMARY, true);
        num.setGravity(android.view.Gravity.CENTER);
        int d = dp(30);
        android.graphics.drawable.GradientDrawable ring = new android.graphics.drawable.GradientDrawable();
        ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        ring.setColor(0x00000000);
        ring.setStroke(Math.max(1, dp(1)), 0xFFD9BA74);
        num.setBackground(ring);
        num.setLayoutParams(new LinearLayout.LayoutParams(d, d));
        head.addView(num);

        if (it.title.length() > 0) {
            TextView t = Ui.text(this, it.title, 15f, Ui.PRIMARY, true);
            t.setPadding(dp(10), 0, 0, 0);
            t.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(t);
        }
        card.addView(head);

        if (it.text.length() > 0) {
            TextView text = Ui.text(this, it.text, 17f, Ui.TEXT, false);
            text.setLineSpacing(dp(8), 1.1f);
            text.setPadding(0, dp(10), 0, dp(6));
            card.addView(text);
        } else if (it.linkTo.length() > 0) {
            // الخطوة بتشاور على النص اللي في قسم «آيات قرآنية» بدل ما تكرره.
            TextView go = Ui.note(this, "النص كامل في قسم «آيات قرآنية» — " + it.linkTo);
            go.setPadding(0, dp(8), 0, dp(2));
            card.addView(go);
        }

        StringBuilder meta = new StringBuilder();
        if (it.repeat.length() > 0) meta.append(it.repeat);
        if (it.usage.length() > 0) {
            if (meta.length() > 0) meta.append(" — ");
            meta.append(it.usage);
        }
        if (meta.length() > 0) card.addView(Ui.note(this, meta.toString()));

        if (it.reference.length() > 0) {
            TextView ref = Ui.text(this, fixReference(it.reference), 12f, Ui.MUTED, false);
            ref.setPadding(0, dp(4), 0, 0);
            card.addView(ref);
        }
        if (it.chapter.length() > 0) card.addView(Ui.note(this, it.chapter));
        return card;
    }

    /**
     * «سورة الفاتحة 1-7» بتطلع في RTL مقلوبة (٧-١). بنكتبها «سورة الفاتحة ١ إلى ٧»
     * وبعدها بنحوّل كل الأرقام لعربية-هندية عشان تبان زي باقي التطبيق.
     */
    private String fixReference(String raw) {
        String s = raw.replaceAll("(\\d+)\\s*[-–]\\s*(\\d+)", "$1 إلى $2");
        return Text.ar(s);
    }

    private LinearLayout block(Ruqya.Item it) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(0, dp(6), 0, dp(10));
        if (it.title.length() > 0) {
            card.addView(Ui.text(this, it.title, 15f, Ui.PRIMARY, true));
        }
        TextView text = Ui.text(this, it.text, 17f, Ui.TEXT, false);
        text.setLineSpacing(dp(8), 1.1f);
        text.setPadding(0, dp(8), 0, dp(6));
        card.addView(text);

        StringBuilder meta = new StringBuilder();
        if (it.repeat.length() > 0) meta.append(it.repeat);
        if (it.usage.length() > 0) {
            if (meta.length() > 0) meta.append(" — ");
            meta.append(it.usage);
        }
        if (meta.length() > 0) card.addView(Ui.note(this, meta.toString()));

        if (it.reference.length() > 0) {
            TextView ref = Ui.text(this, fixReference(it.reference), 12f, Ui.MUTED, false);
            ref.setPadding(0, dp(4), 0, 0);
            card.addView(ref);
        }
        if (it.chapter.length() > 0) {
            card.addView(Ui.note(this, it.chapter));
        }
        return card;
    }
}
