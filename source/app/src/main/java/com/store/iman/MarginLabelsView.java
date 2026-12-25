package com.store.iman;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * شرايط هامش صفحة المصحف في وضع «النص فقط»: اسم السورة يسار فوق، الجزء يمين فوق،
 * ورقم الصفحة في نص الشريط اللي تحت — بخط المصحف وبنفس الذهبي.
 *
 * بترسم على الكانفس مباشرة (مش TextViews): الشرائط بتقع في الفراغ اللي برّه
 * الصفحة المقصوصة، والرسم المباشر بيضمن إنها تطلع في مكانها بالبكسل.
 */
public class MarginLabelsView extends View {

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap surah;
    private Bitmap juz;
    private Bitmap number;
    /** ارتفاع الشريط العلوي (من أول الشاشة لبداية الصفحة). */
    private int topBand;
    private int pageTop;
    private int pageBottom;
    private int sidePad;
    /** مقاس بكسل الصفحة على الشاشة (نفس مقاس الصفحة المعروضة). */
    private float pageScale;

    public MarginLabelsView(Context c) {
        super(c);
    }

    /** الشرايط المقصوصة من الصفحة نفسها (مش مكتوبة عندنا). */
    void setMarks(Bitmap surah, Bitmap juz, Bitmap number) {
        this.surah = surah;
        this.juz = juz;
        this.number = number;
        invalidate();
    }

    void setBands(int topBand, int pageTop, int pageBottom, int sidePad, float pageScale) {
        this.topBand = topBand;
        this.pageTop = pageTop;
        this.pageBottom = pageBottom;
        this.sidePad = sidePad;
        this.pageScale = pageScale;
        invalidate();
    }

    /** نسبة التصغير لو الشريط مش مكفّي المقاس الأصلي. */
    private float fit(Bitmap b, int bandH) {
        if (b == null || b.getHeight() <= 0 || bandH <= 0) return 0f;
        float k = pageScale > 0f ? pageScale : 1f;
        float h = b.getHeight() * k;
        float max = bandH * 0.92f;
        return h > max ? max / b.getHeight() : k;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (pageScale <= 0f) return;
        // فوق: الجزء على اليمين واسم السورة على الشمال، في نص الشريط رأسيًا.
        if (topBand > 0) {
            float k = fit(surah, topBand);
            if (surah != null && k > 0f) {
                int w = Math.round(surah.getWidth() * k), h = Math.round(surah.getHeight() * k);
                int t = (topBand - h) / 2;
                c.drawBitmap(surah, null, new android.graphics.Rect(sidePad, t, sidePad + w, t + h), paint);
            }
            float kj = fit(juz, topBand);
            if (juz != null && kj > 0f) {
                int w = Math.round(juz.getWidth() * kj), h = Math.round(juz.getHeight() * kj);
                int t = (topBand - h) / 2;
                int right = getWidth() - sidePad;
                c.drawBitmap(juz, null, new android.graphics.Rect(right - w, t, right, t + h), paint);
            }
        }
        // تحت: رقم الصفحة في النص.
        int botBand = getHeight() - pageBottom;
        if (number != null && botBand > 0) {
            float k = fit(number, botBand);
            if (k > 0f) {
                int w = Math.round(number.getWidth() * k), h = Math.round(number.getHeight() * k);
                int t = pageBottom + (botBand - h) / 2;
                int l = (getWidth() - w) / 2;
                c.drawBitmap(number, null, new android.graphics.Rect(l, t, l + w, t + h), paint);
            }
        }
    }
}
