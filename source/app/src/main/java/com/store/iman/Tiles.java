package com.store.iman;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;

/**
 * بلاطات الرئيسية — مكوّن واحد بيستخدمه الرئيسية وشاشة الأذكار،
 * عشان الشاشات الداخلية تبقى بنفس لغة الرئيسية بالحرف: نفس المقاسات والهوامش
 * وتصحيح كل أيقونة. أي تعديل هنا بيسري على الاتنين.
 */
public class Tiles {

    /** مقياس التصميم المعتمد: عرض الصورة 672 بكسل = عرض الشاشة. */
    public static float designScale(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels / 672f;
    }

    public static int dpx(Context c, float designPx) {
        return Math.round(designPx * designScale(c));
    }

    /** مقاس خط بالتصميم (بكسل على أساس 672) محوّل لـ sp على الجهاز. */
    public static float sp(Context c, float designPx) {
        return designPx * designScale(c) / c.getResources().getDisplayMetrics().density;
    }

    /** خلفية البلاطة: لون واحد + إطار رفيع + نفس الاستدارة. */
    public static GradientDrawable bg(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF123C35);
        g.setCornerRadius(dpx(c, 11));
        g.setStroke(Math.max(1, dpx(c, 1)), 0xFF325F56);
        return g;
    }

    /** خط التصميم. */
    public static void plex(Context c, TextView t, int weight) {
        if (t == null) return;
        try {
            t.setTypeface(c.getResources().getFont(weight == 600 ? R.font.noto_cond_semibold
                    : (weight == 500 ? R.font.noto_cond_medium : R.font.noto_cond_regular)));
        } catch (Throwable ignored) {
        }
    }

    /** أكبر مقاس يدخل في المساحة المحجوزة للنص — يصغر درجة درجة بدل ما يدخل على الأيقونة. */
    public static void autoFit(TextView tv, float maxSp, int maxLines) {
        tv.setMaxLines(maxLines);
        int hi = Math.max(6, Math.round(maxSp));
        int lo = Math.max(5, Math.round(maxSp * 0.72f));
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            tv.setAutoSizeTextTypeUniformWithConfiguration(
                    lo, hi, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        }
    }

    /** تصحيح بصري لكل أيقونة بالبكسل */
    private static final java.util.HashMap<Integer, Integer> ICON_SHIFT = new java.util.HashMap<>();
    static {
        ICON_SHIFT.put(R.drawable.hm_adhkar, 3);
        ICON_SHIFT.put(R.drawable.hm_calendar, 5);
        ICON_SHIFT.put(R.drawable.hm_duas, 6);
        ICON_SHIFT.put(R.drawable.hm_fasting, 4);
        ICON_SHIFT.put(R.drawable.hm_fiqh, 0);
        ICON_SHIFT.put(R.drawable.hm_hadith, 0);
        ICON_SHIFT.put(R.drawable.hm_hajj, 5);
        ICON_SHIFT.put(R.drawable.hm_khutbas, 0);
        ICON_SHIFT.put(R.drawable.hm_mosques, 12);
        ICON_SHIFT.put(R.drawable.hm_names, 0);
        ICON_SHIFT.put(R.drawable.hm_occasions, 3);
        ICON_SHIFT.put(R.drawable.hm_prayer, 12);
        ICON_SHIFT.put(R.drawable.hm_prophets, 0);
        ICON_SHIFT.put(R.drawable.hm_qibla, 5);
        ICON_SHIFT.put(R.drawable.hm_ramadan, 5);
        ICON_SHIFT.put(R.drawable.hm_ruqyah, 13);
        ICON_SHIFT.put(R.drawable.hm_tasbih, 7);
        ICON_SHIFT.put(R.drawable.hm_zakat, 4);
    }

    /** تصحيح رأسي بالبكسل */
    private static final java.util.HashMap<Integer, Integer> ICON_VSHIFT = new java.util.HashMap<>();
    static {
        ICON_VSHIFT.put(R.drawable.hm_adhkar, 1);
        ICON_VSHIFT.put(R.drawable.hm_duas, -2);
        ICON_VSHIFT.put(R.drawable.hm_fasting, 7);
        ICON_VSHIFT.put(R.drawable.hm_hajj, -2);
        ICON_VSHIFT.put(R.drawable.hm_mosques, 4);
        ICON_VSHIFT.put(R.drawable.hm_prayer, -1);
        ICON_VSHIFT.put(R.drawable.hm_ramadan, 4);
        ICON_VSHIFT.put(R.drawable.hm_tasbih, -2);
        ICON_VSHIFT.put(R.drawable.hm_zakat, -1);
    }


        private static final int ICON_BOX = 61;

    /** بلاطة قسم: أيقونة على اليمين والنص على شمالها (RTL)، أو أيقونة فوق والنص تحتها. */
    public static View tile(Context c, String label, int icon, float labelPx, int height,
                            boolean vertical, boolean pinOnIcon, View.OnClickListener click) {
        return tile(c, label, icon, labelPx, height, vertical, pinOnIcon, ICON_BOX, click);
    }

    /** نفس البلاطة بمربع أيقونة أكبر — للشاشات اللي بلاطاتها أطول من بلاطات الرئيسية. */
    public static View tile(Context c, String label, int icon, float labelPx, int height,
                            boolean vertical, boolean pinOnIcon, int iconBoxDp,
                            View.OnClickListener click) {
        return tile(c, label, icon, labelPx, height, vertical, pinOnIcon, iconBoxDp, false, click);
    }

    /** نفس البلاطة، والنص في وسط المساحة الفاضية (للبلاطات العريضة زي بلاطة القرآن في الرئيسية). */
    public static View tile(Context c, String label, int icon, float labelPx, int height,
                            boolean vertical, boolean pinOnIcon, int iconBoxDp, boolean centerLabel,
                            View.OnClickListener click) {
        if (centerLabel) return centeredGroup(c, label, icon, labelPx, height, iconBoxDp, click);
        FrameLayout t = new FrameLayout(c);
        t.setClipChildren(false);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setBackground(bg(c));

        final int iconEdge = 18, textGap = 10, textEdge = 10;

        android.graphics.drawable.Drawable dr = c.getResources().getDrawable(icon);
        int srcW = Math.max(1, dr.getIntrinsicWidth());
        int srcH = Math.max(1, dr.getIntrinsicHeight());
        float fit = Math.min(dpx(c, iconBoxDp) / (float) srcW, dpx(c, iconBoxDp) / (float) srcH);
        final int drawW = Math.round(srcW * fit);
        final int drawH = Math.round(srcH * fit);

        ImageView iv = new ImageView(c);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        FrameLayout.LayoutParams ip;
        if (vertical) {
            ip = new FrameLayout.LayoutParams(drawW, drawH,
                    Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            ip.topMargin = dpx(c, 16);
        } else {
            ip = new FrameLayout.LayoutParams(drawW, drawH,
                    Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            Integer sh = ICON_SHIFT.get(icon);
            ip.rightMargin = dpx(c, iconEdge) + (sh != null ? sh : 0);
            Integer vs = ICON_VSHIFT.get(icon);
            ip.topMargin = (vs != null ? dpx(c, vs) : 0);
        }
        if (pinOnIcon) {
            FrameLayout iconBox = new FrameLayout(c);
            iconBox.setClipChildren(false);
            iconBox.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ImageView pin2 = new ImageView(c);
            pin2.setImageResource(R.drawable.pin_location);
            pin2.setScaleType(ImageView.ScaleType.FIT_XY);
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dpx(c, 15), dpx(c, 19),
                    Gravity.TOP | Gravity.RIGHT);
            plp.topMargin = -dpx(c, 6);
            iconBox.addView(pin2, plp);
            t.addView(iconBox, ip);
        } else {
            t.addView(iv, ip);
        }

        TextView tv = Ui.text(c, label, sp(c, labelPx), 0xFFE5DFB6, true);
        plex(c, tv, 600);
        FrameLayout.LayoutParams tp;
        if (vertical) {
            tv.setSingleLine(true);
            tv.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            tp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dpx(c, 16) + drawH + dpx(c, 4);
            tp.leftMargin = dpx(c, 6);
            tp.rightMargin = dpx(c, 6);
            autoFit(tv, sp(c, labelPx), 1);
        } else {
            tv.setSingleLine(false);
            tv.setMaxLines(2);
            tv.setGravity((centerLabel ? Gravity.CENTER : Gravity.RIGHT) | Gravity.CENTER_VERTICAL);
            tp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            tp.rightMargin = dpx(c, iconEdge) + drawW + dpx(c, textGap);
            tp.leftMargin = dpx(c, textEdge);
            autoFit(tv, sp(c, labelPx), 2);
        }
        t.addView(tv, tp);

        if (click != null) t.setOnClickListener(click);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1f));
        return t;
    }

    /**
     * بلاطة عريضة: الأيقونة والاسم لازقين في بعض كمجموعة واحدة في وسط البلاطة —
     * نفس علاقة الاسم بالأيقونة في الرئيسية، من غير الفراغ اللي كان في النص.
     */
    static View centeredGroup(Context c, String label, int icon, float labelPx, int height,
                              int iconBoxDp, View.OnClickListener click) {
        FrameLayout t = new FrameLayout(c);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setBackground(bg(c));

        LinearLayout group = new LinearLayout(c);
        group.setOrientation(LinearLayout.HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        // الأيقونة على حرف البلاطة اليمين والاسم لازق فيها — بالحرف زي الرئيسية
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        glp.rightMargin = dpx(c, 18);
        group.setLayoutParams(glp);

        android.graphics.drawable.Drawable dr = c.getResources().getDrawable(icon);
        int srcW = Math.max(1, dr.getIntrinsicWidth());
        int srcH = Math.max(1, dr.getIntrinsicHeight());
        float fit = Math.min(dpx(c, iconBoxDp) / (float) srcW, dpx(c, iconBoxDp) / (float) srcH);
        ImageView iv = new ImageView(c);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        group.addView(iv, new LinearLayout.LayoutParams(Math.round(srcW * fit), Math.round(srcH * fit)));

        TextView tv = Ui.text(c, label, sp(c, labelPx), 0xFFE5DFB6, true);
        plex(c, tv, 600);
        tv.setSingleLine(true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.rightMargin = dpx(c, 10);
        group.addView(tv, tp);

        t.addView(group);
        if (click != null) t.setOnClickListener(click);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1f));
        return t;
    }
}
