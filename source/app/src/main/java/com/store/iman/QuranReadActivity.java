package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;

/** وجهة القراءة: اختيار بالسورة أو بالجزء، والمصحف من آخر صفحة. */
public class QuranReadActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "القراءة";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout row = Ui.row(this);

        row.addView(Ui.bigChoice(this, "سورة", null,
                R.drawable.ic_scroll, Ui.TILE_COLORS[0], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        open(QuranIndexActivity.MODE_READ, QuranIndexActivity.BROWSE_SURAH);
                    }
                }));

        row.addView(Ui.bigChoice(this, "جزء", null,
                QuranArt.JUZ, Ui.TILE_COLORS[1], new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        open(QuranIndexActivity.MODE_READ, QuranIndexActivity.BROWSE_JUZ);
                    }
                }));

        body.addView(row);

        body.addView(Ui.quietLink(this, "المصحف", "يفتح على آخر صفحة وقفت عندها.",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        // من غير EXTRA_PAGE: المصحف بيرجع لآخر صفحة محفوظة
                        startActivity(new Intent(QuranReadActivity.this, MushafActivity.class));
                    }
                }));
    }

    private void open(String mode, String browse) {
        Intent i = new Intent(this, QuranIndexActivity.class);
        i.putExtra(QuranIndexActivity.EXTRA_MODE, mode);
        i.putExtra(QuranIndexActivity.EXTRA_BROWSE, browse);
        startActivity(i);
    }
}
