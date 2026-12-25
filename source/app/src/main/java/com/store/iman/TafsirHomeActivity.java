package com.store.iman;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * مدخل «المصحف المفسر»: كارتين زي شاشة الاستماع بالظبط — «سورة» و«جزء».
 * اختيار أي واحد يفتح فهرس السور أو الأجزاء، والاختيار منه يفتح صفحته في المصحف
 * المفسر بلوحة التفسير شغالة.
 */
public class TafsirHomeActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "المصحف المفسر";
    }

    /** نفس تدرّج شاشة الاستماع: #1B4B41 → #10302A، فريم #3A6B5F. */
    private GradientDrawable tileBg() {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        g.setCornerRadius(Ui.dp(this, 20));
        g.setStroke(Math.max(1, Ui.dp(this, 1)), 0xFF3A6B5F);
        return g;
    }

    private LinearLayout tile(int iconRes, String label) {
        LinearLayout t = Ui.column(this);
        t.setGravity(Gravity.CENTER);
        t.setBackground(tileBg());
        t.setClickable(true);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        t.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 50)));

        TextView l = Ui.text(this, label, 17f, 0xFFF3E9D2, true);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, Ui.dp(this, 10), 0, 0);
        t.addView(l);
        t.setContentDescription(label);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 150), 1f);
        lp.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        t.setLayoutParams(lp);
        return t;
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout row = Ui.row(this);

        LinearLayout surah = tile(R.drawable.iman_read_surah, "سورة");
        surah.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(QuranIndexActivity.BROWSE_SURAH);
            }
        });
        row.addView(surah);

        LinearLayout juz = tile(R.drawable.iman_read_juz2, "جزء");
        juz.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open(QuranIndexActivity.BROWSE_JUZ);
            }
        });
        row.addView(juz);

        body.addView(row);
    }

    private void open(String browse) {
        Intent i = new Intent(this, QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, QuranIndexActivity.MODE_TAFSIR);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        startActivity(i);
    }
}
