package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * أسعار الزكاة جوه الشاشة نفسها (طلب المهندس): جلب حي من سيرفر HTTP محلي،
 * ثم كاش بتاريخه لما السيرفر يقفل، ثم سعر يدوي بيغلب الجلب.
 *
 * <p>السيرفر هنا {@code com.sun.net.httpserver} (موجود في الـJDK) — سيرفر محلي
 * في التست، مش شبكة حقيقية. بنوجّه الطلبات ليه بنقطة الحقن
 * {@code ZakatPrices.setBaseUrlForTest} (مش مستخدمة في الإنتاج).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ZakatPriceScreensTest {

    private static final String DIR = "/tmp/zakat/";
    private static final int W = 1080;

    // القيم اللي السيرفر بيردّها: أونصة الذهب بالدولار، أونصة الفضة، ودولار/جنيه.
    /** سعر أونصة الذهب اللي السيرفر بيردّ بيه — بنغيّره عشان نثبت إن الشاشة بتتحدّث. */
    private static volatile double xauPrice = 3000.0;
    private static final double XAG = 28.0;
    private static final double USD_EGP = 50.0;

    private static void idle(long ms) {
        org.robolectric.shadows.ShadowLooper sl = Shadows.shadowOf(Looper.getMainLooper());
        sl.idleFor(java.time.Duration.ofMillis(ms));
        sl.idle();
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View byDesc(View root, String desc) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().equals(desc)) return v;
        }
        return null;
    }

    private static void fill(View root, String desc, String value) {
        View v = byDesc(root, desc);
        assertNotNull("حقل: " + desc, v);
        ((EditText) v).setText(value);
    }

    private static List<String> texts(View root) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        List<String> out = new ArrayList<>();
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.length() > 0) out.add(t.toString());
            }
        }
        return out;
    }

    private static boolean contains(View root, String part) {
        for (String t : texts(root)) if (t.contains(part)) return true;
        return false;
    }

    /** سطر الأسعار اللي فوق في الشاشة (بيبدأ بـ«سعر جرام عيار ٢١»). */
    private static String priceLine(View root) {
        for (String t : texts(root)) if (t.startsWith("سعر جرام عيار ٢١")) return t;
        return "";
    }

    private static void clickText(View root, String label) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && t.toString().equals(label)) {
                    v.performClick();
                    return;
                }
            }
        }
        throw new AssertionError("مفيش زرار بالاسم: " + label);
    }

    private static void waitFor(View root, String part, int seconds) throws Exception {
        long deadline = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            idle(120);
            Thread.sleep(40L);
            if (contains(root, part)) return;
        }
        throw new AssertionError("مستنيت «" + part + "» ومالقيهوش. السطر الحالي: " + priceLine(root));
    }

    private static void shotTall(android.app.Activity a, String name) throws Exception {
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, 1920);
        idle(100);
        List<View> all = new ArrayList<>();
        collect(decor, all);
        ScrollView sv = null;
        for (View v : all) if (v instanceof ScrollView) sv = (ScrollView) v;
        assertNotNull("فيه ScrollView", sv);
        View content = sv.getChildAt(0);
        content.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = content.getMeasuredHeight();
        content.layout(0, 0, W, h);
        idle(150);
        int topH = Math.max(0, decor.getHeight() - sv.getHeight());
        Bitmap bmp = Bitmap.createBitmap(W, h + topH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Ui.BG);
        canvas.save();
        canvas.clipRect(0, 0, W, topH);
        decor.draw(canvas);
        canvas.restore();
        canvas.translate(0, topH);
        content.draw(canvas);
        File f = new File(DIR + name);
        File d = f.getParentFile();
        if (d != null && !d.exists()) d.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("SHOT|" + f.getAbsolutePath() + "|" + f.length());
    }

    // سيرفر HTTP صغير بـServerSocket (java.net بس — متاح في التست زي الإنتاج).
    private static volatile boolean serverRunning;
    private static ServerSocket serverSocket;

    private static int startServer() throws Exception {
        serverSocket = new ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"));
        serverRunning = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                while (serverRunning) {
                    Socket sock = null;
                    try {
                        sock = serverSocket.accept();
                        java.io.BufferedReader in = new java.io.BufferedReader(
                                new java.io.InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
                        String line = in.readLine();
                        String body = "{}";
                        if (line != null) {
                            if (line.contains("/price/XAU")) {
                                body = "{\"price\":" + xauPrice + "}";
                            } else if (line.contains("/price/XAG")) {
                                body = "{\"price\":" + XAG + "}";
                            } else if (line.contains("/v6/latest/USD")) {
                                body = "{\"rates\":{\"EGP\":" + USD_EGP + "}}";
                            } else if (line.contains("bboquotes")) {
                                body = "[{\"spreadProfilePrices\":[{\"bid\":" + xauPrice + "}]}]";
                            }
                        }
                        byte[] b = body.getBytes(StandardCharsets.UTF_8);
                        OutputStream os = sock.getOutputStream();
                        os.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                                + b.length + "\r\nConnection: close\r\n\r\n")
                                .getBytes(StandardCharsets.UTF_8));
                        os.write(b);
                        os.flush();
                    } catch (Exception ignored) {
                        // السوكيت اتقفل وقت الإيقاف
                    } finally {
                        if (sock != null) try { sock.close(); } catch (Exception ignored) { }
                    }
                }
            }
        }, "fake-price-server");
        t.setDaemon(true);
        t.start();
        return serverSocket.getLocalPort();
    }

    private static void stopServer() {
        serverRunning = false;
        try { serverSocket.close(); } catch (Exception ignored) { }
    }

    private static ZakatMoneyActivity openMoney() {
        Context c = RuntimeEnvironment.getApplication();
        ZakatMoneyActivity a = Robolectric.buildActivity(ZakatMoneyActivity.class,
                new Intent(c, ZakatMoneyActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, 1920);
        return a;
    }

    @Test
    public void liveThenCachedThenManual() throws Exception {
        int port = startServer();
        ZakatPrices.setBaseUrlForTest("http://127.0.0.1:" + port);
        System.out.println("TEST_SERVER_PORT=" + port);
        try {
            ZakatMoneyActivity a = openMoney();
            View root = a.getWindow().getDecorView();
            String before = priceLine(root);
            System.out.println("BEFORE=" + before);
            // الشاشة جابت السعر من السيرفر أول ما فتحت: ٣٠٠٠/٣١٫١٠٣٥×٥٠ = ٤٨٢٢٫٦ (٢٤) → ٤٢١٩٫٨ (٢١)
            assertTrue("السعر الأول جاي من السيرفر: " + before,
                    before.contains("٤,٢٢٠") || before.contains("4,220"));

            // (أ) جلب حي: السيرفر بقى بيردّ بسعر تاني (٣٢٠٠) → الشاشة لازم تتغيّر
            xauPrice = 3200.0;
            clickText(root, "تحديث الأسعار");
            waitFor(root, "٤,٥٠١", 20);
            String live = priceLine(root);
            System.out.println("LIVE=" + live);
            assertTrue("السطر اتغيّر بعد الجلب الحي: قبل=" + before + " بعد=" + live,
                    !live.equals(before));
            shotTall(a, "9-price-live.png");

            // (ب) السيرفر قفل → آخر سعر محفوظ بتاريخه
            stopServer();
            clickText(root, "تحديث الأسعار");
            waitFor(root, "آخر سعر محفوظ", 20);
            String cached = priceLine(root);
            System.out.println("CACHED=" + cached);
            assertTrue("السطر بيقول إنه محفوظ ومكتوب تاريخه: " + cached,
                    cached.contains("آخر سعر محفوظ") && cached.contains("بتاريخ"));
            shotTall(a, "10-price-cached.png");

            // (ج) سعر يدوي بيغلب الجلب والكاش والنتيجة بتتغيّر
            fill(root, "النقد والكاش (جنيه)", "50000");
            fill(root, "سعر جرام الذهب عيار ٢١", "4000");
            fill(root, "سعر جرام الفضة", "40");
            fill(root, "بداية الحول (هجري)", "٢٠ رجب ١٤٤٧");
            clickText(root, "احسب الزكاة");
            idle(300);
            String manualLine = priceLine(root);
            System.out.println("MANUAL_LINE=" + manualLine);
            shotTall(a, "11-price-manual.png");
            assertTrue("السعر اليدوي غالب: " + manualLine, manualLine.contains("سعر يدوي"));
            assertTrue("النتيجة اتغيّرت مع السعر اليدوي",
                    contains(root, "١,٢٥٠") || contains(root, "1250"));
        } finally {
            ZakatPrices.setBaseUrlForTest(null);
            stopServer();
        }
    }
}
