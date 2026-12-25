package com.store.iman;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

/**
 * المصحف المفسر: مش شاشة تانية — دي بوّابة بتفتح شاشة المصحف نفسها في وضع المفسر.
 * الرسم والقص والهيدر والشريط والسحب كلهم من {@link MushafActivity} بالحرف،
 * والتفسير بيظهر على الضغط على الآية. مفيش نسخة تانية من الصفحة هنا.
 */
public class TafsirActivity extends BaseActivity {

    public static final String EXTRA_PAGE = "page";
    public static final String EXTRA_SURAH = "surah";
    public static final String EXTRA_AYAH = "ayah";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent in = getIntent();
        Intent out = new Intent(this, MushafActivity.class);
        out.putExtra(MushafActivity.EXTRA_TAFSIR, true);
        out.putExtra(MushafActivity.EXTRA_PAGE, in.getIntExtra(EXTRA_PAGE, 1));
        int s = in.getIntExtra(EXTRA_SURAH, 0);
        int a = in.getIntExtra(EXTRA_AYAH, 0);
        if (s > 0) {
            out.putExtra(MushafActivity.EXTRA_AYAH_S, s);
            out.putExtra(MushafActivity.EXTRA_AYAH_A, a);
        }
        startActivity(out);
        finish();
    }

    @Override
    protected String screenTitle() {
        return "المصحف المفسر";
    }

    @Override
    protected void build(LinearLayout body) {
    }
}
