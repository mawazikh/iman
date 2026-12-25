package com.store.iman;

import android.content.Context;
import android.view.View;

/**
 * الشاشة الكاملة: إخفاء أشرطة التطبيق وإرجاعها.
 * آلية واحدة يستخدمها المصحف والأذكار (صفحة الملك وآية الكرسي) — مش نسخة لكل شاشة.
 */
public final class Fullscreen {

    private Fullscreen() {
    }

    /** يخفي/يظهر مجموعة أشرطة. أي شريط null بيتخطّى. */
    public static void setChrome(boolean hidden, View... bars) {
        if (bars == null) return;
        int vis = hidden ? View.GONE : View.VISIBLE;
        for (View v : bars) {
            if (v != null) v.setVisibility(vis);
        }
    }

    /** ارتفاع الشاشة كامل بالبكسل — القياس اللي بتتحسب عليه الصفحة في الوضع الكامل. */
    public static int screenHeightPx(Context c) {
        return c.getResources().getDisplayMetrics().heightPixels;
    }

    /** عرض الشاشة كامل بالبكسل. */
    public static int screenWidthPx(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels;
    }
}
