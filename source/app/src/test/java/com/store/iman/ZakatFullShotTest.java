package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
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
import java.util.ArrayList;
import java.util.List;

/**
 * لقطات حاسبة الزكاة (المرحلة الأولى): البوابة · شاشة المال · شاشة الذهب والعيار ·
 * النتيجة بالتفصيل — كل واحدة في صورة كاملة بمقاسها الطبيعي.
 *
 * <p>الشاشة القديمة (حقول النقد والذهب مع بعض) بقت بوابة بنوعين، فالتست بيوجّه
 * كل نوع لشاشته: ZakatMoneyActivity و ZakatGoldActivity.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ZakatFullShotTest {

    private static final String DIR = "/tmp/zakat/";
    private static final int W = 1080;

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

    /** صورة كاملة: شريط التطبيق فوق + محتوى الـScrollView بمقاسه الطبيعي. */
    private static void shotTall(Activity a, String name) throws Exception {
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
        assertTrue("الطول معقول: " + h, h > 800 && h < 30000);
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
        System.out.println("SHOT|" + f.getAbsolutePath() + "|" + f.length() + "|h=" + h);
    }

    @Test
    public void gatewayShowsBothKinds() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ZakatActivity a = Robolectric.buildActivity(ZakatActivity.class,
                new Intent(c, ZakatActivity.class)).setup().get();
        idle(200);
        View root = a.getWindow().getDecorView();
        System.out.println("GATEWAY_TEXTS=" + texts(root));
        shotTall(a, "1-gateway.png");
        assertTrue("البوابة فيها زكاة المال", contains(root, "المال"));
        assertTrue("البوابة فيها الذهب والفضة", contains(root, "الذهب"));
    }

    /** خانة الحول بتبدأ فاضية (قرار ٢٩ ديسمبر): مفيش تاريخ افتراضي. */
    @Test
    public void hawlStartsEmptyInBothScreens() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        new Prefs(c).setZakatHawl("");
        ZakatMoneyActivity money = Robolectric.buildActivity(ZakatMoneyActivity.class,
                new Intent(c, ZakatMoneyActivity.class)).setup().get();
        idle(300);
        View mr = money.getWindow().getDecorView();
        mr.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        mr.layout(0, 0, W, 1920);
        EditText mh = (EditText) byDesc(mr, "بداية الحول (هجري)");
        assertNotNull("خانة الحول موجودة", mh);
        assertEquals("خانة الحول فاضية في شاشة المال", "", mh.getText().toString());
        assertTrue("فيها سطر بيطلب تاريخ ملك النصاب",
                contains(mr, "ملكت فيه النصاب") || contains(mr, "تاريخ ملك النصاب"));
        // لقطة «أول فتح» من غير أي كتابة ولا لمس
        shotTall(money, "0-money-first-open.png");

        ZakatGoldActivity gold = Robolectric.buildActivity(ZakatGoldActivity.class,
                new Intent(c, ZakatGoldActivity.class)).setup().get();
        idle(300);
        View gr = gold.getWindow().getDecorView();
        gr.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        gr.layout(0, 0, W, 1920);
        EditText gh = (EditText) byDesc(gr, "بداية الحول (هجري)");
        assertNotNull("خانة الحول موجودة في الذهب", gh);
        assertEquals("خانة الحول فاضية في شاشة الذهب", "", gh.getText().toString());
        shotTall(gold, "0-gold-first-open.png");
    }

    @Test
    public void moneyScreenShowsDetailedResult() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ZakatMoneyActivity a = Robolectric.buildActivity(ZakatMoneyActivity.class,
                new Intent(c, ZakatMoneyActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, 1920);

        fill(root, "سعر جرام الذهب عيار ٢١", "4000");
        fill(root, "سعر جرام الفضة", "40");
        fill(root, "النقد والكاش (جنيه)", "50000");
        fill(root, "فلوس ليك عند الناس (جنيه)", "10000");
        fill(root, "ديون عليك حالة (جنيه)", "5000");
        fill(root, "بداية الحول (هجري)", "٢٠ رجب ١٤٤٧");
        idle(150);
        shotTall(a, "2-money-inputs.png");

        clickText(root, "احسب الزكاة");
        idle(300);
        System.out.println("MONEY_RESULT_TEXTS=" + texts(root));
        shotTall(a, "3-money-result.png");
        assertTrue("فيه نتيجة", contains(root, "جنيه"));
        assertTrue("الزكاة ١٣٧٥ (٥٥٠٠٠ × ٢٫٥٪)", contains(root, "١,٣٧٥") || contains(root, "1375"));
        assertTrue("مصدر السعر جوه النتيجة", contains(root, "مصدر السعر"));
        assertTrue("المنهج الشرعي جوه النتيجة", contains(root, "المنهج الشرعي"));
    }

    /** شاشة المال بحول فاضي: المبلغ ظاهر + سطر «الحول لسه ماكملش» (قرار ٢٩ ديسمبر). */
    @Test
    public void moneyScreenWithoutHawlShowsAmountAndWarning() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        new Prefs(c).setZakatHawl("");
        ZakatMoneyActivity a = Robolectric.buildActivity(ZakatMoneyActivity.class,
                new Intent(c, ZakatMoneyActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, 1920);

        fill(root, "سعر جرام الذهب عيار ٢١", "4000");
        fill(root, "سعر جرام الفضة", "40");
        fill(root, "النقد والكاش (جنيه)", "50000");
        fill(root, "فلوس ليك عند الناس (جنيه)", "10000");
        fill(root, "ديون عليك حالة (جنيه)", "5000");
        idle(150);
        clickText(root, "احسب الزكاة");
        idle(300);
        System.out.println("NO_HAWL_TEXTS=" + texts(root));
        shotTall(a, "6-money-no-hawl.png");
        assertTrue("المبلغ ظاهر (١٣٧٥)", contains(root, "١,٣٧٥") || contains(root, "1375"));
        assertTrue("سطر التحذير موجود",
                contains(root, "الحول لسه ماكملش — المبلغ ده لو الحول كمل، والزكاة لسه مش واجبة."));
        assertTrue("مفيش «لا تجب الزكاة الآن» لوحدها", !contains(root, "لا تجب الزكاة الآن"));
    }

    @Test
    public void goldScreenShowsKaratAndResult() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        ZakatGoldActivity a = Robolectric.buildActivity(ZakatGoldActivity.class,
                new Intent(c, ZakatGoldActivity.class)).setup().get();
        idle(300);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, 1920);

        fill(root, "سعر جرام الذهب عيار ٢١", "4000");
        fill(root, "سعر جرام الفضة", "40");
        fill(root, "الوزن (جرام)", "100");
        // حول قديم يعدّى، عشان النتيجة تبان بالرقم مش «لسه ماكملش».
        fill(root, "بداية الحول (هجري)", "٢٠ رجب ١٤٤٧");
        idle(150);
        System.out.println("GOLD_TEXTS=" + texts(root));
        shotTall(a, "4-gold-karat.png");

        clickText(root, "احسب الزكاة");
        idle(300);
        System.out.println("GOLD_RESULT_TEXTS=" + texts(root));
        shotTall(a, "5-gold-result.png");
        assertTrue("العيارات ظاهرة", contains(root, "٢١"));
        assertTrue("فيه نتيجة", contains(root, "جنيه"));
    }
}
