package com.store.iman;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * نموذج للرندر بس — شاشة القرآن بلغة الرئيسية. مش جزء من التطبيق ومش بيتحط في الـAPK،
 * عايش في مجلد التستات عشان يترسم بأصول التطبيق الحقيقية (الخطوط والأيقونات والألوان)
 * ويتصوّر للمراجعة. مفيش أي منطق تشغيل هنا.
 */
public class QuranRedesignProtoActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "القرآن الكريم";
    }

    @Override
    protected void build(LinearLayout body) {
        android.view.ViewGroup content = (android.view.ViewGroup) findViewById(android.R.id.content);
        android.graphics.Bitmap full = android.graphics.BitmapFactory.decodeResource(
                getResources(), R.drawable.bg_home);
        if (content != null && content.getChildCount() > 0) {
            // باترن الرئيسية نفسه مكرّر على طول الشاشة تحت الترويسة
            android.graphics.Bitmap pat = android.graphics.Bitmap.createBitmap(full, 4, 4, 96, 96);
            android.graphics.drawable.BitmapDrawable pbd =
                    new android.graphics.drawable.BitmapDrawable(getResources(), pat);
            pbd.setTileModeXY(android.graphics.Shader.TileMode.REPEAT,
                    android.graphics.Shader.TileMode.REPEAT);
            content.getChildAt(0).setBackground(pbd);
        }
        // ترويسة المحراب من صورة الرئيسية نفسها (قصّة من أعلى الصورة، من غير أي تمديد)
        android.graphics.Bitmap src = android.graphics.BitmapFactory.decodeResource(
                getResources(), R.drawable.bg_home);
        int cut = Math.min(src.getHeight(), Math.round(src.getWidth() * 402f / 672f));
        ImageView hero = new ImageView(this);
        hero.setImageBitmap(android.graphics.Bitmap.createBitmap(src, 0, 0, src.getWidth(), cut));
        hero.setScaleType(ImageView.ScaleType.FIT_XY);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(1080f * cut / src.getWidth()));
        body.addView(hero, hlp);

        // شريط البحث بنفس شكل شريط الإذاعة في الرئيسية: كارت مدوّر بحد رفيع.
        LinearLayout search = Ui.card(this);
        search.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout sr = Ui.row(this);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        TextView hint = Ui.text(this, "ابحث في القرآن", 15f, Ui.MUTED, false);
        hint.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sr.addView(hint);
        sr.addView(Ui.text(this, "⌕", 20f, Ui.PRIMARY, true));
        search.addView(sr);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        // الكارت بيركب على حرف الترويسة شوية، زي كارت الصلاة فوق قاعدة المحراب في الرئيسية
        slp.topMargin = -dp(30);
        slp.bottomMargin = dp(14);
        search.setLayoutParams(slp);
        body.addView(search);

        // صف بلاطات واحد بنفس إيقاع الرئيسية: أيقونة ثلاثية الأبعاد فوق والنص تحتها.
        body.addView(row(dp(108), dp(13),
                tile("قراءة", R.drawable.iman_read_icon),
                tile("استماع", R.drawable.iman_listen),
                tile("المصحف المفسر", R.drawable.iman_tafsir)));
    }

    /** إطار ذهبي زي كروت الرئيسية: تعبئة غامقة + فريم التصميم فوقها. */
    private android.graphics.drawable.Drawable framed(int frameRes, int fill) {
        android.graphics.Bitmap f = android.graphics.BitmapFactory.decodeResource(getResources(), frameRes);
        android.graphics.drawable.BitmapDrawable fw = new android.graphics.drawable.BitmapDrawable(getResources(), f);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(11));
        return new LayerDrawable2(new android.graphics.drawable.Drawable[]{bg, fw});
    }

    /** نفس هندسة بلاطة الرئيسية: خلفية 0xFF123C35، ركن ١١، حد 0xFF325F56. */
    private View tile(String label, int icon) {
        LinearLayout t = Ui.column(this);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0xFF123C35);
        g.setCornerRadius(dp(11));
        g.setStroke(Math.max(1, dp(1)), 0xFF325F56);
        t.setBackground(g);
        t.setPadding(dp(6), dp(12), dp(6), dp(10));

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        t.addView(iv, new LinearLayout.LayoutParams(dp(64), dp(64)));

        TextView tv = Ui.text(this, label, 13.5f, 0xFFE5DFB6, true);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER_HORIZONTAL);
        tv.setPadding(0, dp(6), 0, 0);
        t.addView(tv);
        return t;
    }

    /** صف بلاطات بعرض متساوي ومسافة بينها زي الرئيسية. */
    private LinearLayout row(int height, int gap, View... views) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        r.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height));
        for (int i = 0; i < views.length; i++) {
            if (i > 0) {
                View sp = new View(this);
                r.addView(sp, new LinearLayout.LayoutParams(gap, 1));
            }
            r.addView(views[i], new LinearLayout.LayoutParams(0, height, 1f));
        }
        return r;
    }

    /** طبقتين فوق بعض — نفس فكرة FrameLayer بتاعة الرئيسية. */
    static class LayerDrawable2 extends android.graphics.drawable.LayerDrawable {
        LayerDrawable2(android.graphics.drawable.Drawable[] layers) {
            super(layers);
        }
    }
}
