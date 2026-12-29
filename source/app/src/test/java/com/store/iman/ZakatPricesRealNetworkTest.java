package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * اتصال شبكة **حقيقي** بمصدري الأسعار اللي التطبيق بيستخدمهم
 * (`api.gold-api.com` و`open.er-api.com`) — من غير أي سيرفر محلي ولا حقن.
 *
 * <p>لو البيئة شبكتها مقفولة، التست بيفشل وبيقول السبب في الرسالة.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ZakatPricesRealNetworkTest {

    @Test
    public void realSourcesReturnALivePrice() throws Exception {
        ZakatPrices.setBaseUrlForTest(null);   // شبكة حقيقية، مفيش توجيه
        Context c = RuntimeEnvironment.getApplication();
        final ZakatPrices.Quote[] box = new ZakatPrices.Quote[1];
        final CountDownLatch done = new CountDownLatch(1);
        ZakatPrices.refresh(c, new ZakatPrices.Callback() {
            @Override
            public void onQuote(ZakatPrices.Quote q) {
                box[0] = q;
                done.countDown();
            }
        });
        assertTrue("الطلب ما خلصش في ٣٠ ثانية (شبكة مقفولة؟)", done.await(30, TimeUnit.SECONDS));
        ZakatPrices.Quote q = box[0];
        assertNotNull("فيه اقتباس", q);
        System.out.println("REAL_NETWORK gold21=" + q.gold21 + " silver=" + q.silver
                + " at=" + q.at + " known=" + q.known + " fromCache=" + q.fromCache
                + " note=" + q.note);
        assertTrue("السعر جاي من الشبكة فعلًا (known)", q.known);
        assertTrue("سعر الذهب عيار ٢١ موجب: " + q.gold21, q.gold21 > 0);
        assertTrue("سعر الفضة موجب: " + q.silver, q.silver > 0);
        assertTrue("مش من الكاش — ده جلب حي", !q.fromCache);
        assertTrue("مكتوب وقت التحديث", q.at > 0);
    }
}
