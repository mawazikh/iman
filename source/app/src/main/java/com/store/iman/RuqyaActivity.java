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

        // كل قسم في كارت واحد: العنوان ونصوصه جوّاه. «طريقة الرقية» بيقفل كارت القسم
        // بسطر المصدر بتاعه (القرآن والتخريج) — المستخدم طلب القسم بمصدره.
        List<Ruqya.Group> groups = Ruqya.groups();
        for (Ruqya.Group g : groups) {
            LinearLayout card = Ui.card(this);
            String label = "method".equals(g.id) ? "طريقة الرقية" : g.label;
            card.addView(Ui.heading(this, label + " — " + Text.num(g.items.size())));
            for (Ruqya.Item it : g.items) {
                card.addView(block(it));
            }
            if ("method".equals(g.id)) {
                String src = Ruqya.hadithSource();
                if (src.length() > 0) card.addView(Ui.note(this, "المصدر: " + src));
                String qs = Ruqya.quranSource();
                if (qs.length() > 0) card.addView(Ui.note(this, "النص القرآني: " + qs));
            }
            body.addView(card);
        }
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
