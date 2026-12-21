package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** وجهة الاستماع: اختيار بالسورة أو بالجزء، وتغيير القارئ. */
public class QuranListenActivity extends BaseActivity {

    private TextView reciterValue;

    @Override
    protected String screenTitle() {
        return "الاستماع";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout row = Ui.row(this);

        row.addView(Ui.bigChoice(this, "سورة", null,
                R.drawable.ic_scroll, Ui.TILE_COLORS[0], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        open(QuranIndexActivity.MODE_LISTEN, QuranIndexActivity.BROWSE_SURAH);
                    }
                }));

        row.addView(Ui.bigChoice(this, "جزء", null,
                QuranArt.JUZ, Ui.TILE_COLORS[1], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        open(QuranIndexActivity.MODE_LISTEN, QuranIndexActivity.BROWSE_JUZ);
                    }
                }));

        body.addView(row);

        LinearLayout card = Ui.card(this);
        LinearLayout crow = Ui.row(this);
        TextView label = Ui.text(this, "القارئ", 15f, Ui.TEXT, true);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        reciterValue = Ui.text(this, "", 15f, Ui.MUTED, false);
        TextView change = Ui.text(this, "تغيير \u2039", 14f, Ui.PRIMARY, true);
        crow.addView(label);
        crow.addView(reciterValue);
        crow.addView(change);
        card.addView(crow);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuranListenActivity.this, RecitersActivity.class));
            }
        });
        body.addView(card);

        refreshReciter();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshReciter();
    }

    private void refreshReciter() {
        if (reciterValue == null) return;
        QuranData data = QuranData.get();
        QuranData.Reciter r = data == null ? null : data.reciter(prefs.getQuranReciter());
        reciterValue.setText(r != null ? r.name : "—");
    }

    private void open(String mode, String browse) {
        Intent i = new Intent(this, QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, mode);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        startActivity(i);
    }
}
