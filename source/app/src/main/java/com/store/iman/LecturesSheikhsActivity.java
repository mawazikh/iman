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
                // كل الـ33 بترتيبهم المعتمد، واللي لسه مفيش له محتوى بيبان بحالته
                // بدل ما يتشال من القايمة (القوايم بتاعة الدروس هي اللي بتخفي اللي مالوش محتوى).
                for (LecturesDb.Sheikh s : all) {
                    String sub = s.count > 0 ? Text.ar(String.valueOf(s.count)) + " فيديو"
                            : "لسه مفيش دروس";
                    holder.addView(LecturesUi.linkRow(LecturesSheikhsActivity.this, s.name, sub,
                            LecturesSheikhActivity.class, LecturesSheikhActivity.EXTRA_SHEIKH,
                            String.valueOf(s.id)));
                }
                if (all.isEmpty()) {
                    TextView empty = Ui.text(LecturesSheikhsActivity.this, "لسه مفيش دروس.", 14f, Ui.MUTED, false);
                    holder.addView(empty);
                }
            }
        });
    }
}
