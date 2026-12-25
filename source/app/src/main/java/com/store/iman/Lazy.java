package com.store.iman;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * قائمة بتحمّل على دفعات جوّه الـScrollView العادي (من غير RecyclerView).
 * أول دفعة بس بتترسم، وكل مرة التمرير يقرّب من آخر الشاشة بنضيف الدفعة اللي بعدها،
 * فقايمة فيها ٨٣٥ صف بتفتح زي قايمة فيها ١٢.
 */
public class Lazy {

    /** يبني صف واحد برقمه في القايمة. */
    public interface Row {
        View make(int index);
    }

    private final ScrollView scroll;
    private final LinearLayout body;
    private final Row row;
    private final int total;
    private final int batch;
    private int shown;

    public Lazy(ScrollView scroll, LinearLayout body, int total, int batch, Row row) {
        this.scroll = scroll;
        this.body = body;
        this.total = total;
        this.batch = Math.max(1, batch);
        this.row = row;
    }

    /** بيرسم أول دفعة ويظبّط التحميل على التمرير. */
    public void start() {
        if (total <= 0) return;
        addBatch();
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
                int room = body.getHeight() - (y + scroll.getHeight());
                if (room < Ui.dp(scroll.getContext(), 400)) addBatch();
            }
        });
    }

    private void addBatch() {
        if (shown >= total) return;
        int end = Math.min(total, shown + batch);
        for (int i = shown; i < end; i++) body.addView(row.make(i));
        shown = end;
        if (shown < total) body.post(new Runnable() {
            public void run() {
                // لو الشاشة أطول من الدفعة، نكمّل لحد ما يبقى فيه تمرير
                if (body.getHeight() <= scroll.getHeight()) addBatch();
            }
        });
    }
}
