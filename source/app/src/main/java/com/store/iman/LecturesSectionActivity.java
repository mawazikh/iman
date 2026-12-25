package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** شيوخ قسم واحد: بس اللي ليهم فيديوهات فيه، وكل واحد بعدد فيديوهاته في القسم ده. */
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
                List<LecturesDb.Sheikh> list = new LecturesDb(LecturesSectionActivity.this).sheikhsInSection(id);
                if (list.isEmpty()) {
                    TextView empty = Ui.text(LecturesSectionActivity.this, "لسه مفيش دروس في القسم ده.",
                            14f, Ui.MUTED, false);
                    empty.setPadding(0, dp(10), 0, 0);
                    holder.addView(empty);
                    return;
                }
                for (final LecturesDb.Sheikh s : list) {
                    android.view.View row = LecturesUi.linkRow(LecturesSectionActivity.this, s.name,
                            Text.ar(String.valueOf(s.count)) + " فيديو", LecturesSheikhActivity.class,
                            LecturesSheikhActivity.EXTRA_SHEIKH, String.valueOf(s.id));
                    // القسم بيتبعت مع الشيخ كمان، عشان صفحته تعرض فيديوهاته في القسم ده بس.
                    row.setOnClickListener(new android.view.View.OnClickListener() {
                        @Override public void onClick(android.view.View v) {
                            android.content.Intent i = new android.content.Intent(LecturesSectionActivity.this,
                                    LecturesSheikhActivity.class);
                            i.putExtra(LecturesSheikhActivity.EXTRA_SHEIKH, s.id);
                            i.putExtra(LecturesSheikhActivity.EXTRA_SECTION, id);
                            i.putExtra(LecturesSheikhActivity.EXTRA_NAME, s.name);
                            startActivity(i);
                        }
                    });
                    holder.addView(row);
                }
            }
        });
    }
}
