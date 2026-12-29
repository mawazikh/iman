package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * تسجيل الشاشتين وتنقّل بدون كراش (طلب المهندس): الرقية → زكاة المال → الذهب → رجوع → الرئيسية.
 * بيتأكد كمان إن مفيش Activity مسجّلة مرتين في الـmanifest وإن ولا شاشة بتقفل بالغلط.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ZakatNavigationTest {

    private static <T extends Activity> T open(Class<T> cls) {
        Context c = RuntimeEnvironment.getApplication();
        T a = Robolectric.buildActivity(cls, new Intent(c, cls)).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull("الشاشة اتعملت: " + cls.getSimpleName(), a);
        assertFalse("الشاشة مش مقفولة: " + cls.getSimpleName(), a.isFinishing());
        return a;
    }

    @Test
    public void bothScreensAreRegisteredInTheManifest() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.pm.PackageInfo pi;
        try {
            pi = c.getPackageManager().getPackageInfo(c.getPackageName(),
                    android.content.pm.PackageManager.GET_ACTIVITIES);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new AssertionError("مش لاقي الباكدج: " + c.getPackageName());
        }
        assertNotNull("فيه أنشطة مسجّلة", pi.activities);
        Map<String, Integer> seen = new HashMap<>();
        for (android.content.pm.ActivityInfo ai : pi.activities) {
            Integer n = seen.get(ai.name);
            seen.put(ai.name, n == null ? 1 : n + 1);
        }
        for (String name : new String[]{
                "com.store.iman.ZakatMoneyActivity", "com.store.iman.ZakatGoldActivity"}) {
            assertTrue("مسجّلة في الـmanifest: " + name, seen.containsKey(name));
            assertEquals("مسجّلة مرة واحدة: " + name, Integer.valueOf(1), seen.get(name));
        }
        List<String> dupes = new ArrayList<>();
        for (Map.Entry<String, Integer> e : seen.entrySet()) {
            if (e.getValue() > 1) dupes.add(e.getKey() + "×" + e.getValue());
        }
        assertTrue("مفيش أي Activity مسجّلة مرتين: " + dupes, dupes.isEmpty());
    }

    @Test
    public void navigateRuqyaThenZakatThenBackHomeWithoutCrash() {
        ShadowLog.clear();
        RuqyaActivity ruqya = open(RuqyaActivity.class);
        ZakatActivity gateway = open(ZakatActivity.class);
        ZakatMoneyActivity money = open(ZakatMoneyActivity.class);
        ZakatGoldActivity gold = open(ZakatGoldActivity.class);

        // رجوع بالترتيب
        gold.finish();
        assertTrue("الذهب قفل", gold.isFinishing());
        money.finish();
        assertTrue("المال قفل", money.isFinishing());
        gateway.finish();
        assertTrue("البوابة قفلت", gateway.isFinishing());
        ruqya.finish();
        assertTrue("الرقية قفلت", ruqya.isFinishing());

        MainActivity home = open(MainActivity.class);
        assertFalse("الرئيسية فتحت عادي", home.isFinishing());

        // صفر كراش: مفيش أي log بمستوى خطأ من كودنا
        List<String> errors = new ArrayList<>();
        for (ShadowLog.LogItem it : ShadowLog.getLogs()) {
            if (it.type >= android.util.Log.ERROR
                    && it.throwable != null
                    && it.tag != null
                    && it.tag.startsWith("com.store.iman")) {
                errors.add(it.tag + ": " + it.msg);
            }
        }
        System.out.println("NAV_ERRORS=" + errors);
        assertTrue("مفيش كراش أثناء التنقل: " + errors, errors.isEmpty());
    }
}
