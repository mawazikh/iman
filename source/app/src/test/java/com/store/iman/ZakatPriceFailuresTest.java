package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * حالات فشل مصدر الأسعار (طلب المهندس): المصدرين فشلوا · رجوع للكاش بتاريخه ·
 * سعر يدوي. كل حالة بدليلها من `ZakatPrices` نفسه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ZakatPriceFailuresTest {

    /** سيرفر محلي بيردّ بكل حاجة بنفس الحالة/الجسم — عشان نتحكم في الفشل. */
    private static class Fake implements AutoCloseable {
        private final ServerSocket ss;
        private volatile boolean run = true;
        final int port;
        private final int code;
        private final String body;

        Fake(int code, String body) throws Exception {
            this.code = code;
            this.body = body;
            ss = new ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"));
            port = ss.getLocalPort();
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    while (run) {
                        Socket s = null;
                        try {
                            s = ss.accept();
                            java.io.BufferedReader in = new java.io.BufferedReader(
                                    new java.io.InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                            in.readLine();
                            byte[] b = Fake.this.body.getBytes(StandardCharsets.UTF_8);
                            OutputStream os = s.getOutputStream();
                            os.write(("HTTP/1.1 " + Fake.this.code + " X\r\nContent-Type: application/json\r\n"
                                    + "Content-Length: " + b.length + "\r\nConnection: close\r\n\r\n")
                                    .getBytes(StandardCharsets.UTF_8));
                            os.write(b);
                            os.flush();
                        } catch (Exception ignored) {
                        } finally {
                            if (s != null) try { s.close(); } catch (Exception ignored) { }
                        }
                    }
                }
            }, "fake-fail-server");
            t.setDaemon(true);
            t.start();
        }

        @Override
        public void close() throws Exception {
            run = false;
            ss.close();
        }
    }

    private static ZakatPrices.Quote fetch() throws Exception {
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
        assertTrue("الطلب ما خلصش", done.await(30, TimeUnit.SECONDS));
        assertNotNull(box[0]);
        return box[0];
    }

    /** المصدرين فشلوا ومفيش كاش → مفيش سعر، ومفيش اختلاق رقم. */
    @Test
    public void bothSourcesFailWithNoCacheGivesNoPrice() throws Exception {
        Fake f = new Fake(500, "{\"error\":\"boom\"}");
        ZakatPrices.setBaseUrlForTest("http://127.0.0.1:" + f.port);
        try {
            ZakatPrices.Quote q = fetch();
            System.out.println("BOTH_FAIL known=" + q.known + " gold21=" + q.gold21 + " note=" + q.note);
            assertTrue("مفيش سعر (known=false)", !q.known);
            assertTrue("السعر صفر مش مخترع: " + q.gold21, q.gold21 <= 0);
            // الرسالة اللي المستخدم بيشوفها بتيجي من سطر الأسعار في الشاشة (مش من note).
            String line = ZakatUi.priceLine(q);
            System.out.println("BOTH_FAIL_LINE=" + line);
            assertTrue("فيه رسالة واضحة للمستخدم: " + line,
                    line.contains("مفيش سعر متاح") && line.contains("اكتب سعر الجرام"));
        } finally {
            ZakatPrices.setBaseUrlForTest(null);
            f.close();
        }
    }

    /** المصدر ردّ ٢٠٠ بس بقيم صفر → يعتبره فشل، مش سعر. */
    @Test
    public void zeroPricesFromSourceAreTreatedAsFailure() throws Exception {
        Fake f = new Fake(200, "{\"price\":0}");
        ZakatPrices.setBaseUrlForTest("http://127.0.0.1:" + f.port);
        try {
            ZakatPrices.Quote q = fetch();
            System.out.println("ZERO_PRICE known=" + q.known + " gold21=" + q.gold21);
            assertTrue("صفر مش سعر", !q.known);
        } finally {
            ZakatPrices.setBaseUrlForTest(null);
            f.close();
        }
    }

    /** جلب ناجح، وبعدها المصدر بيفشل → بيرجع للكاش **بتاريخه** وبيعلّمه قديم. */
    @Test
    public void cacheIsUsedWhenTheSourceFailsAfterwards() throws Exception {
        Fake good = new Fake(200, "{\"price\":3000.0,\"rates\":{\"EGP\":50.0}}");
        ZakatPrices.setBaseUrlForTest("http://127.0.0.1:" + good.port);
        ZakatPrices.Quote first = fetch();
        System.out.println("FIRST known=" + first.known + " gold21=" + first.gold21 + " at=" + first.at);
        assertTrue("الجلب الأول نجح", first.known);
        assertTrue("اتحفظ وقت", first.at > 0);
        good.close();

        Fake bad = new Fake(500, "{\"error\":\"down\"}");
        ZakatPrices.setBaseUrlForTest("http://127.0.0.1:" + bad.port);
        try {
            ZakatPrices.Quote q = fetch();
            System.out.println("CACHED known=" + q.known + " gold21=" + q.gold21
                    + " fromCache=" + q.fromCache + " stale=" + q.stale + " at=" + q.at);
            assertTrue("فيه سعر من الكاش", q.known);
            assertTrue("معروف إنه من الكاش", q.fromCache);
            assertTrue("معروف إنه قديم", q.stale);
            assertTrue("بتاريخه", q.at > 0);
        } finally {
            ZakatPrices.setBaseUrlForTest(null);
            bad.close();
        }
    }
}
