package com.store.iman;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * آية وحديث اليوم: آية واحدة بتتغيّر كل يوم من مصحف التطبيق نفسه،
 * والحديث بيتضاف لما يخلص التحقق من نصه وتخريجه.
 */
public class DailyReminderActivity extends BaseActivity {

    private LinearLayout ayahCard;
    private TextView ayahText, ayahLabel, hadithText, hadithLabel, hadithTakhrij;

    @Override
    protected String screenTitle() {
        return "آية وحديث اليوم";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.heading(this, "آية اليوم"));
        ayahLabel = Ui.text(this, "", 13f, Ui.PRIMARY, true);
        ayahText = Ui.text(this, "بيتحمّل…", 19f, Ui.TEXT, false);
        ayahText.setLineSpacing(dp(10), 1.15f);
        ayahText.setPadding(dp(12), dp(12), dp(12), dp(12));
        ayahText.setBackground(Ui.bgStroke(Ui.BG, Ui.ACCENT, 10f, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        ayahText.setLayoutParams(lp);
        card.addView(ayahLabel);
        card.addView(ayahText);
        card.addView(Ui.note(this, "النص من مصحف التطبيق — رسم عثماني، المصدر: tanzil.net"));
        ayahCard = card;
        body.addView(card);

        LinearLayout hadith = Ui.card(this);
        hadith.addView(Ui.heading(this, "حديث اليوم"));
        hadithLabel = Ui.text(this, "", 13f, Ui.PRIMARY, true);
        hadithText = Ui.text(this, "بيتحمّل…", 16f, Ui.TEXT, false);
        hadithText.setLineSpacing(dp(8), 1.12f);
        hadithText.setPadding(dp(12), dp(12), dp(12), dp(12));
        hadithText.setBackground(Ui.bgStroke(Ui.BG, Ui.DIVIDER, 10f, this));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(8);
        hadithText.setLayoutParams(hlp);
        hadithTakhrij = Ui.note(this, "");
        hadith.addView(hadithLabel);
        hadith.addView(hadithText);
        hadith.addView(hadithTakhrij);
        body.addView(hadith);

        DailyHadith.load(this);
        paint();
        paintHadith();
        QuranData.preload(this, new QuranData.Ready() {
            @Override
            public void onReady(boolean ok) {
                paint();
            }
        });
    }

    private void paintHadith() {
        if (hadithText == null) return;
        DailyHadith.Item it = DailyHadith.today();
        if (it == null) {
            hadithText.setText("بيتحمّل…");
            return;
        }
        hadithLabel.setText(it.label());
        hadithText.setText(it.cardText());
        String takhrij = it.takhrij.length() > 0 ? it.takhrij : "";
        hadithTakhrij.setText(takhrij.length() > 0
                ? takhrij + " — النص من sunnah.com"
                : "النص من sunnah.com");
    }

    private void paint() {
        if (ayahText == null) return;
        int[] ref = DailyVerse.today();
        String text = DailyVerse.text(ref[0], ref[1]);
        if (text == null) {
            ayahText.setText("بيتحمّل…");
            ayahLabel.setText("");
            return;
        }
        ayahLabel.setText(DailyVerse.label(ref[0], ref[1]));
        ayahText.setText(text);
    }
}
