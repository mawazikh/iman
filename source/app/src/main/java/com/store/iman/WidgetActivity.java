package com.store.iman;

import android.widget.LinearLayout;

/** شرح إضافة ودجت المواقيت. */
public class WidgetActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "ودجت المواقيت";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.badge(this, "جاهز", Ui.PRIMARY));
        card.addView(Ui.heading(this, "إزاي تضيفه"));
        card.addView(Ui.paragraph(this, "١. اضغط مطوّل على مكان فاضي في شاشة الهوم."));
        card.addView(Ui.paragraph(this, "٢. اختَر «الودجات» (Widgets)."));
        card.addView(Ui.paragraph(this, "٣. دوّر على «إسلامي» أو «مواقيت الصلاة» واسحبه للشاشة."));
        body.addView(card);

        LinearLayout info = Ui.card(this);
        info.addView(Ui.heading(this, "بيعرض إيه"));
        info.addView(Ui.paragraph(this, "الصلاة القادمة ووقتها، التاريخ الهجري والميلادي، والموقع، "
                + "وكل مواقيت اليوم في سطر واحد. والضغط عليه بيفتح التطبيق."));
        body.addView(info);

        LinearLayout limit = Ui.card(this);
        limit.addView(Ui.heading(this, "حدود لازم تعرفها"));
        limit.addView(Ui.paragraph(this,
                "النظام بيسمح بتحديث الودجت كل ٣٠ دقيقة على الأقل، فمش ممكن يعدّ تنازليًا بالثانية زي الشاشة. "
                + "الوقت المعروض دايمًا صح، بس ممكن يفضل شايف «الصلاة القادمة» القديمة لحد ٣٠ دقيقة بعد ما تدخل. "
                + "بعض التليفونات (شاومي، أوبو، سامسونج) بتوقف تحديث الودجات لما توفر بطارية."));
        body.addView(limit);
    }
}
