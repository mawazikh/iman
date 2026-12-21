package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

/** شاشة نصوص إرشادية (تعليم الصلاة والحج). */
public class TextScreenActivity extends BaseActivity {

    private String title = "";

    @Override
    protected String screenTitle() {
        String t = getIntent().getStringExtra(PlaceholderActivity.EXTRA_TITLE);
        if (t != null) title = t;
        return title;
    }

    @Override
    protected void build(LinearLayout body) {
        String key = getIntent().getStringExtra(PlaceholderActivity.EXTRA_NOTE);
        String[] lines = Content.guide(key);

        LinearLayout card = Ui.card(this);
        for (String line : lines) {
            if (line == null) continue;
            if (line.isEmpty()) {
                card.addView(new TextView(this));
                continue;
            }
            boolean isHeading = line.startsWith("الوضوء") || line.startsWith("الصلاة")
                    || line.startsWith("ملاحظة") || line.startsWith("العمرة")
                    || line.startsWith("الحج") || line.startsWith("أيام التشريق");
            if (isHeading) {
                card.addView(Ui.heading(this, line));
            } else {
                int dot = line.indexOf('.');
                if (dot > 0 && dot <= 3 && digits(line.substring(0, dot))) {
                    card.addView(Ui.numberedRow(this,
                            line.substring(0, dot),
                            line.substring(dot + 1).trim()));
                } else {
                    card.addView(Ui.paragraph(this, line));
                }
            }
        }
        body.addView(card);
    }

    private boolean digits(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < '\u0660' || ch > '\u0669') return false;
        }
        return true;
    }
}
