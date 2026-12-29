package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;

/**
 * الزكاة: بوابة القسم. فيها النوعين الشغالين دلوقتي بس — زكاة المال، والذهب والفضة.
 * الأنواع التانية (تجارة · أسهم · زروع · أنعام) بتتضاف في مراحلها، ومش بتتعرض ناقصة هنا.
 */
public class ZakatActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "الزكاة";
    }

    @Override
    protected void build(LinearLayout body) {
        LinearLayout intro = Ui.card(this);
        intro.addView(Ui.heading(this, "حاسبة الزكاة"));
        intro.addView(Ui.paragraph(this,
                "الزكاة ربع العشر ٢٫٥٪ في المال اللي بلغ النصاب وحال عليه الحول. النصاب ٨٥ جرامًا من الذهب عيار ٢١ أو ٥٩٥ جرامًا من الفضة."));
        intro.addView(Ui.note(this,
                "النصاب والنسبة: دار الإفتاء المصرية (فتوى ١٦٨٢٧ و٢٢٤٨٤) · إسلام ويب (٢٠٥٥) · وزارة الأوقاف."));
        intro.addView(Ui.note(this,
                "الحاسبة أداة مساعدة للتقدير، ولا تُغني عن سؤال أهل العلم في الحالات المعقدة."));
        body.addView(intro);

        LinearLayout money = Ui.quietLink(this, "زكاة المال",
                "نقد وأرصدة بنكية ومحافظ إلكترونية وودائع، وفلوس ليك عند الناس، وديون عليك.",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(ZakatActivity.this, ZakatMoneyActivity.class));
                    }
                });
        body.addView(money);

        LinearLayout gold = Ui.quietLink(this, "الذهب والفضة",
                "الوزن والعيار (٢٤ / ٢٢ / ٢١ / ١٨ / ١٤) ونسبة نقاء الفضة، والفرق بين ذهب الادخار والحُلي.",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        startActivity(new Intent(ZakatActivity.this, ZakatGoldActivity.class));
                    }
                });
        body.addView(gold);
    }
}
