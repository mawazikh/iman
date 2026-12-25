package com.store.iman;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/**
 * شرايط هامش صفحة المصحف في وضع «النص فقط»: اسم السورة يسار فوق، الجزء يمين فوق،
 * ورقم الصفحة في نص الشريط اللي تحت — بخط المصحف وبنفس الذهبي.
 *
 * بترسم على الكانفس مباشرة (مش TextViews): الشرائط بتقع في الفراغ اللي برّه
 * الصفحة المقصوصة، والرسم المباشر بيضمن إنها تطلع في مكانها بالبكسل.
 */
public class MarginLabelsView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String surah = "";
    private String juz = "";
    private String number = "";
    /** ارتفاع الشريط العلوي (من أول الشاشة لبداية الصفحة). */
    private int topBand;
    private int pageTop;
    private int pageBottom;
    private int sidePad;
    private float textSize;

    public MarginLabelsView(Context c) {
        super(c);
        paint.setColor(0xFFD9BA74);   // GOLD_INK
        try {
            Typeface tf = c.getResources().getFont(R.font.naskh_regular);
            if (tf != null) paint.setTypeface(tf);
        } catch (Throwable ignored) {
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }

    void set(String surah, String juz, String number) {
        this.surah = surah == null ? "" : surah;
        this.juz = juz == null ? "" : juz;
        this.number = number == null ? "" : number;
        invalidate();
    }

    void setBands(int topBand, int pageTop, int pageBottom, int sidePad, float textSize) {
        this.topBand = topBand;
        this.pageTop = pageTop;
        this.pageBottom = pageBottom;
        this.sidePad = sidePad;
        this.textSize = textSize;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (textSize <= 0f) return;
        paint.setTextSize(textSize);
        float mid = (paint.ascent() + paint.descent()) / 2f;
        // فوق: الجزء على اليمين واسم السورة على الشمال، في نص الشريط رأسيًا.
        float y = topBand / 2f - mid;
        paint.setTextAlign(Paint.Align.LEFT);
        c.drawText(surah, sidePad, y, paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        c.drawText(juz, getWidth() - sidePad, y, paint);
        // تحت: رقم الصفحة في النص.
        int botBand = getHeight() - pageBottom;
        if (botBand > 0) {
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(number, getWidth() / 2f, pageBottom + botBand / 2f - mid, paint);
        }
    }
}
