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

    /**
     * الاسم كامل دايمًا: بنقيس عرض النص بالمقاس الأصلي، ولو مش داخل بنصغّر لحد ما يدخل
     * في سطر واحد، ولو لسه مش داخل بننزّله سطرين. مفيش قص ومفيش «…» في أي اسم.
     */
    public static void autoFit(final TextView tv, final float maxSp, final int maxLines) {
        tv.setSingleLine(maxLines == 1);
        tv.setMaxLines(maxLines);
        tv.setEllipsize(null);
        tv.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                int avail = tv.getWidth() - tv.getPaddingLeft() - tv.getPaddingRight();
                if (avail > 0) fit(tv, maxSp, avail, maxLines);
            }
        });
    }

    private static void fit(TextView tv, float maxSp, int availPx, int maxLines) {
        CharSequence txt = tv.getText();
        if (txt == null || txt.length() == 0) return;
        float density = tv.getResources().getDisplayMetrics().density;
        android.text.TextPaint p = new android.text.TextPaint(tv.getPaint());
        final float minSp = Math.max(6f, maxSp * 0.5f);
        float chosen = -1f;
        for (float sp = maxSp; sp >= minSp; sp -= 0.5f) {
            p.setTextSize(sp * density);
            if (p.measureText(txt, 0, txt.length()) * 1.35f <= availPx) { chosen = sp; break; }
        }
        if (chosen > 0f) {
            tv.setSingleLine(true);
            tv.setMaxLines(1);
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, chosen);
            return;
        }
        if (maxLines < 2) { // مفيش سطر تاني مسموح — أصغر مقاس ممكن
            tv.setSingleLine(true);
            tv.setMaxLines(1);
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, minSp);
            return;
        }
        // مش داخل في سطر: ننزله سطرين، ونكبره على قد ما السطرين يستحملوا
        tv.setSingleLine(false);
        tv.setMaxLines(2);
        float two = minSp;
        for (float sp = maxSp; sp >= minSp; sp -= 0.5f) {
            p.setTextSize(sp * density);
            if (p.measureText(txt, 0, txt.length()) * 1.35f <= availPx * 1.9f) { two = sp; break; }
        }
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, two);
    }

    /** نص بيقيس نفسه وقت القياس نفسه: يدخل في سطر واحد بأكبر مقاس، ولو مش داخل ينزل سطرين. */
    public static class FitText extends TextView {
        float maxSp;
        int fitLines = 1;

        public FitText(Context c) { super(c); }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            if (maxSp > 0f && w > 0) {
                int avail = w - getPaddingLeft() - getPaddingRight();
                if (avail > 0) fit(this, maxSp, avail, fitLines);
            }
            super.onMeasure(wSpec, hSpec);
        }
    }

    /** البلاطة نفسها: بتدّي النص عرضه الحقيقي قبل القياس، عشان التصغير واللف يحسبوا على المساحة الصح. */
    public static class TileBox extends FrameLayout {
        TextView label;
        int sideMarginPx;

        public TileBox(Context c) { super(c); }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            if (label != null && w > 0 && label.getLayoutParams() != null) {
                int avail = Math.max(1, w - 2 * sideMarginPx);
                label.getLayoutParams().width = avail;
                int lh = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                label.measure(MeasureSpec.makeMeasureSpec(avail, MeasureSpec.EXACTLY), lh);
            }
            super.onMeasure(wSpec, hSpec);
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

    /**
     * بلاطة بعرض الصف كله (زي بلاطة الصلاة في الأذكار): الأيقونة والاسم ورا بعض
     * في نص البلاطة بالظبط، بنفس مقاسات أي بلاطة تانية.
     */
    public static View tileWide(Context c, String label, int icon, float labelPx, int height,
                                int iconBoxDp, View.OnClickListener click) {
        TileBox t = new TileBox(c);
        t.setClipChildren(false);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setBackground(bg(c));

        final float k = iconBoxDp / 61f;
        final int textGap = Math.round(10f * k);
        final int edge = Math.round(14f * k);

        android.graphics.drawable.Drawable dr = c.getResources().getDrawable(icon);
        int srcW = Math.max(1, dr.getIntrinsicWidth());
        int srcH = Math.max(1, dr.getIntrinsicHeight());
        float fit = Math.min(dpx(c, iconBoxDp) / (float) srcW, dpx(c, iconBoxDp) / (float) srcH);
        final int drawW = Math.round(srcW * fit);
        final int drawH = Math.round(srcH * fit);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dpx(c, edge), 0, dpx(c, edge), 0);

        ImageView iv = new ImageView(c);
        iv.setImageResource(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(drawW, drawH);
        Integer vs = ICON_VSHIFT.get(icon);
        if (vs != null) ip.topMargin = dpx(c, vs);
        ip.setMarginEnd(dpx(c, textGap));
        row.addView(iv, ip);

        FitText tv = new FitText(c);
        tv.setText(label);
        tv.setTextSize(sp(c, labelPx));
        tv.setTextColor(0xFFE5DFB6);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.maxSp = sp(c, labelPx);
        plex(c, tv, 600);
        tv.setSingleLine(true);
        tv.setMaxLines(1);
        tv.fitLines = 1;
        tv.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        t.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // مش بنسلّم النص لـ TileBox: ده بيمدّد عرضه على البلاطة كلها (عشان أيقونة على جنب
        // واسم على الجنب التاني)، وهنا عايزين الأيقونة والاسم مجموعة واحدة في النص.
        t.label = null;
        t.sideMarginPx = dpx(c, edge);

        if (click != null) t.setOnClickListener(click);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1f));
        return t;
    }

    /** بلاطة قسم: أيقونة على اليمين والنص على شمالها (RTL)، أو أيقونة فوق والنص تحتها. */
    public static View tile(Context c, String label, int icon, float labelPx, int height,
                            boolean vertical, boolean pinOnIcon, View.OnClickListener click) {
        return tile(c, label, icon, labelPx, height, vertical, pinOnIcon, ICON_BOX, click);
    }

    /** نفس البلاطة بمربع أيقونة أكبر؛ الهامش والفراغ بيتكبّروا معاه بنفس النسبة. */
    public static View tile(Context c, String label, int icon, float labelPx, int height,
                            boolean vertical, boolean pinOnIcon, int iconBoxDp,
                            View.OnClickListener click) {
        TileBox t = new TileBox(c);
        t.setClipChildren(false);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setBackground(bg(c));

        // الرئيسية هي الأساس: مربع ٦١ ← هامش ١٨، فراغ ١٠، حد ١٠. أي مربع أكبر بيكبّرهم بنفس النسبة.
        final float k = iconBoxDp / 61f;
        final int iconEdge = Math.round(18f * k);
        final int textGap = Math.round(10f * k);
        final int textEdge = Math.round(10f * k);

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

        FitText tv = new FitText(c);
        tv.setText(label);
        tv.setTextSize(sp(c, labelPx));
        tv.setTextColor(0xFFE5DFB6);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.maxSp = sp(c, labelPx);
        plex(c, tv, 600);
        FrameLayout.LayoutParams tp;
        if (vertical) {
            tv.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            tp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dpx(c, 16) + drawH + dpx(c, 4);
            tp.leftMargin = dpx(c, 6);
            tp.rightMargin = dpx(c, 6);
            tv.fitLines = 2;
            tv.setMaxLines(2);
        } else {
            // الاسم في سطر واحد: لو ضاق المكان بيصغر شوية بدل ما يتقطع سطرين
            tv.setSingleLine(true);
            tv.setMaxLines(1);
            tv.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            tp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            tp.rightMargin = dpx(c, iconEdge) + drawW + dpx(c, textGap);
            tp.leftMargin = dpx(c, textEdge);
            tv.fitLines = 1;
            tv.setMaxLines(1);
        }
        t.addView(tv, tp);
        t.label = tv;
        t.sideMarginPx = vertical ? dpx(c, 6) : dpx(c, textEdge);

        if (click != null) t.setOnClickListener(click);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1f));
        return t;
    }

}
