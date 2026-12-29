package com.store.iman;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشة واحدة للصلاحيات الثلاث: كل بند بسطر حالته وزراره.
 * المفعّل يبان بعلامة صح ويختفي زرّه، والمرفوض يفضل ظاهر بزرّه.
 * لما الثلاثة تُفعّل تُغلق الشاشة تلقائيًا.
 */
public class PermsIntroActivity extends BaseActivity {

    public static final String EXTRA_STEP = "step";
    public static final String EXTRA_FORCE = "force_all";

    private boolean forceAll;

    @Override
    protected String screenTitle() {
        return "قبل أن نبدأ";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        forceAll = getIntent() != null && getIntent().getBooleanExtra(EXTRA_FORCE, false);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void build(LinearLayout body) {
        for (String step : PermsFlow.ORDER) body.addView(row(step));

        LinearLayout foot = Ui.row(this);
        foot.setPadding(0, dp(10), 0, 0);
        Button done = Ui.button(this, "متابعة");
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        foot.addView(done, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(foot);

        // خطوة مكتوبة بس: قفل التطبيق في قائمة التطبيقات الأخيرة مستحيل يتفتح بالكود.
        LinearLayout lock = Ui.card(this);
        lock.addView(Ui.text(this, "خطوة أخيرة بإيدك: قفل التطبيق في «التطبيقات الأخيرة»", 15f, Ui.TEXT, true));
        lock.addView(Ui.note(this, "افتح قائمة التطبيقات الأخيرة (زرار المربع) → اسحب كارت «إيمان» لتحت أو اضغط القفل "
                + "→ «قفل». ده مش ممكن نعمله من جوه التطبيق، وبيحمي الأذان من الإغلاق."));
        body.addView(lock);

        TextView later = Ui.text(this, "لاحقاً", 14f, Ui.MUTED, false);
        later.setGravity(android.view.Gravity.CENTER);
        later.setPadding(0, dp(14), 0, dp(8));
        later.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        body.addView(later);
    }

    /** بند واحد: العنوان + الحالة + الشرح + زرّه (أو علامة صح). */
    private View row(final String step) {
        LinearLayout card = Ui.card(this);

        LinearLayout head = Ui.row(this);
        TextView title = Ui.text(this, PermsFlow.title(step), 16f, Ui.TEXT, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(title);
        boolean on = forceAll || PermsFlow.has(this, step);
        TextView state = Ui.text(this, on ? "✓ تم" : "لسه", 14f,
                on ? 0xFF7BD88F : Ui.MUTED, on);
        head.addView(state);
        card.addView(head);

        // بند حماية الإغلاق: لو التطبيق مش لاقي شاشة الشركة، النص بيطلب التأكد بنفسه —
        // ومفيش «تم» من عندنا في أي حال.
        String whyText = PermsFlow.reason(step);
        if (PermsFlow.STEP_OEM.equals(step) && PermsFlow.oemIntent(this) == null) {
            whyText = "اتأكد إن التطبيق مسموح له يشتغل في الخلفية.";
        }
        TextView why = Ui.text(this, whyText, 13f, Ui.MUTED, false);
        why.setPadding(0, dp(6), 0, dp(4));
        card.addView(why);

        if (!on) {
            String label = PermsFlow.confirmLabel(step);
            if (PermsFlow.STEP_OEM.equals(step) && PermsFlow.oemIntent(this) == null) {
                label = "فتح إعدادات التطبيق";
            }
            Button b = Ui.button(this, label);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    PermsFlow.current = step;
                    PermsFlow.request(PermsIntroActivity.this, step);
                }
            });
            card.addView(b);
        }
        return card;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // رجع من شاشة النظام: نعيد بناء الشاشة بحالة كل بند، ونقفل لو الثلاثة خلصوا.
        rebuild();
        if (!forceAll && PermsFlow.allGranted(this)) {
            PermsFlow.finished(this);
            finish();
        }
    }

    /** رجوع من حوار صلاحية الإشعارات (صلاحية وقت التشغيل): نكمّل من غير انتظار onResume. */
    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 8) {
            rebuild();
            if (!forceAll && PermsFlow.allGranted(this)) {
                PermsFlow.finished(this);
                finish();
            }
        }
    }

    private void rebuild() {
        if (body == null) return;
        body.removeAllViews();
        build(body);
    }
}
