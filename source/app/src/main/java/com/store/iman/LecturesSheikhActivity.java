package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** صفحة الشيخ: كل دروسه، والسلاسل بعنوانها. */
public class LecturesSheikhActivity extends BaseActivity {

    public static final String EXTRA_SHEIKH = "sheikh";
    public static final String EXTRA_NAME = "name";

    private String name = "الشيخ";

    @Override
    protected String screenTitle() {
        String n = getIntent().getStringExtra(EXTRA_NAME);
        if (n != null && !n.isEmpty()) name = n;
        return name;
    }

    @Override
    protected void build(LinearLayout body) {
        final int id = getIntent().getIntExtra(EXTRA_SHEIKH, 1);
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);
        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                List<LecturesDb.Video> list = new LecturesDb(LecturesSheikhActivity.this)
                        .videosBySheikh(id, 2000);
                if (list.isEmpty()) {
                    holder.addView(Ui.text(LecturesSheikhActivity.this, "لسه مفيش دروس.", 14f, Ui.MUTED, false));
                    return;
                }
                TextView count = Ui.text(LecturesSheikhActivity.this,
                        Text.ar(String.valueOf(list.size())) + " فيديو", 13f, Ui.MUTED, false);
                count.setPadding(0, 0, 0, dp(8));
                holder.addView(count);
                for (LecturesDb.Video v : list) holder.addView(LecturesUi.videoRow(LecturesSheikhActivity.this, v));
            }
        });
    }
}
