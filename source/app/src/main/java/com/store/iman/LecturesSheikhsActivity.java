package com.store.iman;

import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** الشيوخ اللي ليهم محتوى. اللي حالتهم no_content مش بيظهروا في القوايم. */
public class LecturesSheikhsActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "الشيوخ";
    }

    @Override
    protected void build(LinearLayout body) {
        final LinearLayout holder = Ui.column(this);
        body.addView(holder);
        LecturesUi.ensureReady(this, holder, new Runnable() {
            @Override public void run() {
                holder.removeAllViews();
                List<LecturesDb.Sheikh> all = new LecturesDb(LecturesSheikhsActivity.this).sheikhs();
                int shown = 0;
                for (LecturesDb.Sheikh s : all) {
                    if (s.count <= 0) continue;
                    shown++;
                    holder.addView(LecturesUi.linkRow(LecturesSheikhsActivity.this, s.name,
                            Text.ar(String.valueOf(s.count)) + " فيديو",
                            LecturesSheikhActivity.class, LecturesSheikhActivity.EXTRA_SHEIKH,
                            String.valueOf(s.id)));
                }
                if (shown == 0) {
                    TextView empty = Ui.text(LecturesSheikhsActivity.this, "لسه مفيش دروس.", 14f, Ui.MUTED, false);
                    holder.addView(empty);
                }
            }
        });
    }
}
