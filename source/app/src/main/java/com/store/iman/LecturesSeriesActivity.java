package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** حلقات سلسلة واحدة بترتيبها. */
public class LecturesSeriesActivity extends BaseActivity {

    public static final String EXTRA_SERIES = "series";
    public static final String EXTRA_NAME = "name";

    private String name = "سلسلة";

    @Override
    protected String screenTitle() {
        String n = getIntent().getStringExtra(EXTRA_NAME);
        if (n != null && !n.isEmpty()) name = n;
        return name;
    }

    @Override
    protected void build(LinearLayout body) {
        final int id = getIntent().getIntExtra(EXTRA_SERIES, 0);
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);
        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                List<LecturesDb.Video> list = new LecturesDb(LecturesSeriesActivity.this).videosBySeries(id, 1000);
                if (list.isEmpty()) {
                    holder.addView(Ui.text(LecturesSeriesActivity.this, "لسه مفيش حلقات.", 14f, Ui.MUTED, false));
                    return;
                }
                holder.addView(Ui.text(LecturesSeriesActivity.this,
                        Text.ar(String.valueOf(list.size())) + " حلقة", 13f, Ui.MUTED, false));
                for (LecturesDb.Video v : list) holder.addView(LecturesUi.videoRow(LecturesSeriesActivity.this, v));
            }
        });
    }
}
