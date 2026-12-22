package com.store.iman;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * شاشة الأذكار الرئيسية: ستة مربعات بس. كل مربع بيفتح صفحة القسم.
 * العدادات بتتصفّر عند الدخول على الشاشة دي.
 */
public class AdhkarActivity extends BaseActivity {

    @Override
    protected String screenTitle() {
        return "الأذكار";
    }

    /** ترويسة الأذكار: عنوان ذهبي بزخرفة على الجانبين، على نفس خلفية الصفحة الغامقة. */
    @Override
    protected View topBar() {
        FrameLayout bar = new FrameLayout(this);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF0A2822);
        int v = dp(10);
        bar.setPadding(dp(12), v, dp(12), v);

        TextView title = Ui.text(this, screenTitle(), 22f, 0xFFE6C98C, true);
        title.setGravity(android.view.Gravity.CENTER);
        bar.addView(title, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER));

        // زخرفة ذهبية على يمين وشمال العنوان: خط رفيع + معيّن
        for (int side = 0; side < 2; side++) {
            LinearLayout orn = new LinearLayout(this);
            orn.setOrientation(LinearLayout.HORIZONTAL);
            orn.setGravity(android.view.Gravity.CENTER_VERTICAL);
            View line = new View(this);
            line.setBackgroundColor(0xFF7A6A3E);
            orn.addView(line, new LinearLayout.LayoutParams(dp(26), Math.max(1, dp(1))));
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setColor(0xFFE6C98C);
            g.setCornerRadius(dp(3));
            dot.setBackground(g);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(5), dp(5));
            dlp.leftMargin = dp(4);
            dlp.rightMargin = dp(4);
            orn.addView(dot, dlp);
            View line2 = new View(this);
            line2.setBackgroundColor(0xFF7A6A3E);
            orn.addView(line2, new LinearLayout.LayoutParams(dp(26), Math.max(1, dp(1))));
            FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.CENTER_VERTICAL);
            olp.topMargin = dp(26);
            if (side == 0) olp.leftMargin = dp(14); else olp.rightMargin = dp(14);
            olp.gravity = (side == 0 ? android.view.Gravity.LEFT : android.view.Gravity.RIGHT)
                    | android.view.Gravity.TOP;
            bar.addView(orn, olp);
        }

        TextView back = Ui.text(this, "\u2192", 22f, 0xFFE6C98C, true);
        back.setPadding(dp(6), 0, dp(6), 0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { goBack(); }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        bar.addView(back, blp);
        return bar;
    }

    /** أيقونات مجسّمة بنفس ستايل الرئيسية (شمس/هلال/مسجد/وسادة/مصحف/ميدالية). */
    /** true = الصفوف تملأ الشاشة (بلاطات طويلة)، false = نِسَب الموكاب (بلاطات مربعة تقريبًا). */
    public static boolean TILES_FILL = true;

    private static final int[] TILE_ICONS = {
            R.drawable.hm_morning, R.drawable.hm_evening, R.drawable.hm_prayer_tile,
            R.drawable.hm_wake, R.drawable.hm_sleep, R.drawable.hm_quran,
            R.drawable.hm_ayah
    };
    /** صفوف الشبكة: الصلاة لوحدها في صف بعرض الشاشة، والباقي اتنين اتنين. */
    private static final int[][] ROWS = {{0, 1}, {2}, {3, 4}, {5, 6}};

    @Override
    protected void build(LinearLayout body) {
        Hisn.load(this);
        AdhkarSections.resetAll(prefs);
        body.setBackgroundColor(0xFF0A2822);
        // الشريط السفلي ثابت في كل الصفحات (زي صفحة القسم)
        android.view.ViewParent rp = scroll.getParent();
        if (rp instanceof LinearLayout) ((LinearLayout) rp).addView(bottomBar());

        // ٤ صفوف: (الصباح، المساء) / الصلاة بعرض الشاشة / (الاستيقاظ، النوم) / (الملك، الكرسي)
        int gap = dp(22);
        for (int r = 0; r < ROWS.length; r++) {
            int[] spec = ROWS[r];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            LinearLayout.LayoutParams rlp = TILES_FILL
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250));
            if (r > 0) rlp.topMargin = gap;
            row.setLayoutParams(rlp);
            for (int c = 0; c < spec.length; c++) {
                final int index = spec[c];
                View tile = sectionTile(index);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                int col = c;
                if (col > 0) tlp.setMarginStart(gap);
                tile.setLayoutParams(tlp);
                row.addView(tile);
            }
            body.addView(row);
        }
    }

    /** بلاطة قسم بنفس لغة الرئيسية: خلفية غامقة بإطار ذهبي + أيقونة مجسّمة + الاسم تحتها. */
    private View sectionTile(final int index) {
        FrameLayout t = new FrameLayout(this);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B4B41, 0xFF10302A});
        bg.setCornerRadius(dp(20));
        bg.setStroke(Math.max(1, dp(1)), 0xFF3A6B5F);
        t.setBackground(bg);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(android.view.Gravity.CENTER);
        inner.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ImageView iv = new ImageView(this);
        iv.setImageResource(TILE_ICONS[index]);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // عرض البلاطة العادية (عمودين) — البلاطة العريضة تاخد نفس مقاس الأيقونة
        int tileW = (getResources().getDisplayMetrics().widthPixels - 2 * dp(14) - dp(22)) / 2;
        int iconPx = (int) (tileW * 0.50f);
        inner.addView(iv, new LinearLayout.LayoutParams(iconPx, iconPx));

        TextView tv = Ui.text(this, AdhkarSections.LABELS[index], 16f, 0xFFE5DFB6, true);
        tv.setSingleLine(true);
        tv.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(10);
        inner.addView(tv, tp);
        t.addView(inner);

        t.setContentDescription(AdhkarSections.LABELS[index]);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSection(index);
            }
        });
        return t;
    }

    private void openSection(int index) {
        Intent in = new Intent(this, AdhkarSectionActivity.class);
        in.putExtra(AdhkarSectionActivity.EXTRA_SECTION, index);
        startActivity(in);
    }

    /** شريط سفلي ثابت زي صفحة القسم: الرئيسية / الإعدادات. */
    private View bottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackgroundColor(0xFF0F3431);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(57)));
        bar.addView(navTab("الرئيسية", R.drawable.hm_nav_home, 0xFFE5DFB6, false, MainActivity.class));
        bar.addView(navTab("الإعدادات", R.drawable.hm_nav_settings, 0x99E5DFB6, false, SettingsActivity.class));
        return bar;
    }

    private View navTab(String label, int icon, int color, boolean active, final Class<?> target) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        View ind = new View(this);
        ind.setBackgroundColor(active ? 0xFFD4CC9B : 0x00000000);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(51), dp(2));
        ip.topMargin = dp(1);
        col.addView(ind, ip);

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(dp(20), dp(21));
        ivp.topMargin = dp(6);
        col.addView(iv, ivp);

        TextView tv = Ui.text(this, label, 10f, color, active);
        tv.setGravity(android.view.Gravity.CENTER);
        tv.setPadding(0, dp(4), 0, 0);
        col.addView(tv);

        if (target != null) {
            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new android.content.Intent(AdhkarActivity.this, target));
                }
            });
        }
        return col;
    }
}
