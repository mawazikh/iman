package com.store.iman;

import android.widget.LinearLayout;

/**
 * خطب ودروس — شاشة فاضية بالكامل.
 * المالك طلب مسح كل اللي كان مبني في القسم والبدء من الأول:
 * مفيش محتوى، ولا قوايم، ولا بيانات، ولا أقسام متثبتة.
 * الشاشة دي هي اللي بتتفتح من كارت «دولة التلاوة» على الرئيسية،
 * وباقية فاضية لحد ما المالك يوافق على خطة القسم الجديد.
 */
public class LecturesActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "خطب ودروس";
    }

    @Override
    protected void build(LinearLayout body) {
        // فاضية بقصد. أي حاجة بتتحط هنا لازم موافقة المالك الأول.
    }
}
