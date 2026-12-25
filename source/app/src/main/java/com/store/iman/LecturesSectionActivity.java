package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** فيديوهات قسم موضوعي واحد. */
public class LecturesSectionActivity extends BaseActivity {

    public static final String EXTRA_SECTION = "section";
    public static final String EXTRA_NAME = "name";

    private String name = "قسم";

    @Override
    protected String screenTitle() {
        String n = getIntent().getStringExtra(EXTRA_NAME);
        if (n != null && !n.isEmpty()) name = n;
        return name;
    }

    @Override
    protected void build(LinearLayout body) {
        final int id = getIntent().getIntExtra(EXTRA_SECTION, 1);
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);
        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                List<LecturesDb.Video> list = new LecturesDb(LecturesSectionActivity.this)
                        .videosBySection(id, 2000);
                if (list.isEmpty()) {
                    TextView empty = Ui.text(LecturesSectionActivity.this, "لسه مفيش دروس في القسم ده.",
                            14f, Ui.MUTED, false);
                    empty.setPadding(0, dp(10), 0, 0);
                    holder.addView(empty);
                    return;
                }
                TextView count = Ui.text(LecturesSectionActivity.this,
                        Text.ar(String.valueOf(list.size())) + " فيديو", 13f, Ui.MUTED, false);
                count.setPadding(0, 0, 0, dp(8));
                holder.addView(count);
                for (LecturesDb.Video v : list) holder.addView(LecturesUi.videoRow(LecturesSectionActivity.this, v));
            }
        });
    }
}
