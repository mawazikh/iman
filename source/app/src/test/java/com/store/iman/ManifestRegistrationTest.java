package com.store.iman;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * كل شاشة في التطبيق لازم تكون مسجّلة في AndroidManifest.xml.
 * من غير التسجيل ده، فتح الشاشة بيرمي ActivityNotFoundException والتطبيق بيقفل —
 * وده بيحصل على الجهاز بس: تيستات Robolectric بتفتح الشاشة من الكلاس مباشرة
 * من غير ما تسأل المانيفست، فالباج بيمرّ من غير ما حد يشوفه.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class ManifestRegistrationTest {

    /**
     * أسماء كل الشاشات في الكود: بنقرا ملفات المصدر ونشوف اللي بيورّث Activity
     * (أو BaseActivity). القراءة من المصدر مباشرة أوضح من مسح الكلاسات المحمّلة.
     */
    private static List<String> screenClassNames() throws Exception {
        List<String> out = new ArrayList<>();
        File dir = new File("src/main/java/com/store/iman");
        if (!dir.isDirectory()) {
            dir = new File("app/src/main/java/com/store/iman");
        }
        assertTrue("مجلد المصدر مش موجود: " + dir.getAbsolutePath(), dir.isDirectory());
        File[] files = dir.listFiles();
        assertNotNull(files);
        for (File f : files) {
            String n = f.getName();
            if (!n.endsWith(".java")) continue;
            String src = new String(java.nio.file.Files.readAllBytes(f.toPath()),
                    java.nio.charset.StandardCharsets.UTF_8);
            boolean isActivity = src.contains("extends BaseActivity")
                    || src.contains("extends android.app.Activity")
                    || src.contains("extends Activity");
            if (!isActivity) continue;
            if (src.contains("abstract class ")) continue;
            out.add(n.substring(0, n.length() - 5));
        }
        return out;
    }

    @Test
    public void everyScreenIsRegisteredInTheManifest() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PackageManager pm = c.getPackageManager();
        List<String> all = screenClassNames();
        assertTrue("لقيت شاشات: " + all.size(), all.size() > 10);

        List<String> missing = new ArrayList<>();
        for (String name : all) {
            Class<?> a;
            try {
                a = Class.forName("com.store.iman." + name, false,
                        ManifestRegistrationTest.class.getClassLoader());
            } catch (Throwable t) {
                continue;
            }
            try {
                ActivityInfo info = pm.getActivityInfo(new ComponentName(c, a), 0);
                assertNotNull(name, info);
            } catch (PackageManager.NameNotFoundException e) {
                missing.add(name);
            }
        }
        if (!missing.isEmpty()) {
            fail("شاشات مش مسجّلة في AndroidManifest.xml (هتقفل التطبيق عند فتحها): " + missing);
        }
    }

    /** الشاشات اللي في القائمة الرئيسية بالتحديد — دي أول اللي المستخدم بيلمسها. */
    @Test
    public void everyMainMenuSectionOpensARegisteredScreen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        PackageManager pm = c.getPackageManager();
        MainActivity main = org.robolectric.Robolectric.buildActivity(MainActivity.class).setup().get();
        MainActivity.Section[] sections = main.sections();
        assertTrue("القائمة فيها أقسام", sections.length > 5);
        for (MainActivity.Section s : sections) {
            assertNotNull("قسم من غير شاشة: " + s.title, s.target);
            try {
                pm.getActivityInfo(new ComponentName(c, s.target), 0);
            } catch (PackageManager.NameNotFoundException e) {
                fail("قسم «" + s.title + "» بيفتح شاشة مش مسجّلة: " + s.target.getSimpleName());
            }
        }
    }
}
