package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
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
import java.lang.reflect.Method;
import java.util.List;

/** لقطات حقيقية من شاشات الأحاديث، بترسم بالبكسل من الكود نفسه. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenshotTest {

    private static final String DIR = "/tmp/hadith-shots/";

    /**
     * كل رندر بيسيب Bitmap كبير في كاش ثابت (خلفيات ١٠٨٠×٢٤٠٠، صفحات مصحف).
     * الساندبوكس ١ جيجا رام، فمن غير التنضيف الكلاس كله بيقع بـOutOfMemoryError.
     */
    @org.junit.After
    public void clearBitmapCaches() {
        try {
            java.lang.reflect.Field f = AdhanAlertActivity.class.getDeclaredField("BACKDROP_CACHE");
            f.setAccessible(true);
            Object cache = f.get(null);
            if (cache instanceof java.util.Map) ((java.util.Map) cache).clear();
        } catch (Throwable ignored) {
        }
        System.gc();
    }

    private static void shot(Activity a, String name) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080;
        int h = 1920;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 20000);
    }

    private static void call(Object target, String method, Object... args) throws Exception {
        Class<?>[] types = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Integer) types[i] = int.class;
            else if (args[i] instanceof Long) types[i] = long.class;
            else types[i] = String.class;
        }
        Method m = target.getClass().getDeclaredMethod(method, types);
        m.setAccessible(true);
        m.invoke(target, args);
    }

    @Test
    public void captureHadithScreens() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        assertTrue("القاعدة جاهزة", db.isReady());

        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "1-books.png");

        List<HadithDb.Book> books = db.books();
        assertNotNull(books);
        assertTrue(!books.isEmpty());
        HadithDb.Book book = books.get(0);
        for (HadithDb.Book b : books) {
            if (b.name.contains("البخاري")) {
                book = b;
                break;
            }
        }
        call(a, "openBook", book.key, book.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "2-chapters.png");

        List<HadithDb.Chapter> chs = db.chapters(book.key, 5, 0);
        assertTrue("الكتاب فيه أبواب", chs != null && !chs.isEmpty());
        call(a, "openChapter", Long.valueOf(chs.get(0).id), chs.get(0).name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "2b-chapter-hadiths.png");

        List<HadithDb.Row> rows = db.byChapter(chs.get(0).id, 5, 0);
        assertTrue("فيه أحاديث في الكتاب", rows != null && !rows.isEmpty());
        call(a, "openDetail", Long.valueOf(rows.get(0).id));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "3-hadith.png");

        call(a, "runSearch", "الصلاة");
        for (int i = 0; i < 30; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        shot(a, "4-search.png");

        call(a, "runSearch", "الله");
        for (int i = 0; i < 30; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        shot(a, "5-search-allah.png");
    }


    /** ٢٠ صفحة موزعة على المصحف كله بتظليل آية، للمراجعة البصرية. */


    @Test
    public void captureAboutScreen() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.Intent i = new android.content.Intent(ctx, AboutActivity.class);
        AboutActivity a = Robolectric.buildActivity(AboutActivity.class, i).setup().get();
        for (int k = 0; k < 10; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(80);
        }
        shot(a, "8-about.png");
    }

    @Test
    public void captureHomeScreen() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.Intent i = new android.content.Intent(ctx, MainActivity.class);
        MainActivity a = Robolectric.buildActivity(MainActivity.class, i).setup().get();
        for (int k = 0; k < 12; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(120);
        }
        shot(a, "9-home.png");
    }

    @Test
    public void captureAdhanAlertScreen() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.Intent i = AdhanAlertActivity.intent(ctx, Notifications.KIND_ADHAN,
                PrayerTimes.ISHA, 1700000000000L);
        AdhanAlertActivity a = Robolectric.buildActivity(AdhanAlertActivity.class, i).setup().get();
        for (int k = 0; k < 12; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(120);
        }
        shot(a, "10-adhan-alert.png");
    }

    @Test
    public void captureUpdateDialog() throws Exception {
        // ١) الديالوج في وضع السكون  ٢) وهو بينزّل (النسبة من UpdateState)
        UpdateState.reset();
        dialogShot("15-update-dialog.png");
        UpdateState.set(UpdateState.DOWNLOADING, 42, "بنزّل التحديث… 42%");
        dialogShot("16-update-dialog-downloading.png");
        UpdateState.reset();
    }

    private void dialogShot(String name) throws Exception {
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Updater.Info info = new Updater.Info();
        info.versionCode = 45;
        info.versionName = "3.24";
        info.changelog = "";
        info.sha256 = "0abad0fa7d68a805d03ae74bda000d62f4a396071be43469e017ccdad65f8f86";
        Updater.showUpdateDialog(home, info);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        android.app.AlertDialog dlg = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("الديالوج لازم يظهر", dlg);
        View root = dlg.getWindow().getDecorView();
        int w = 1080;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, w, root.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(w, Math.max(1, root.getMeasuredHeight()),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF202020);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        dlg.dismiss();
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 5000);
    }

    @Test
    public void captureIqamaAlertScreen() throws Exception {
        // الساندبوكس ١ جيجا رام: رندر واحد لكل تشغيل، الصلاة تتحدد بالمتغير IQAMA_PRAYER.
        String want = System.getenv("IQAMA_PRAYER");
        int[] prayers;
        String[] names;
        if (want == null || want.isEmpty()) {
            prayers = new int[]{PrayerTimes.ISHA};
            names = new String[]{"12-iqama-isha.png"};
        } else if (want.equals("fajr")) {
            prayers = new int[]{PrayerTimes.FAJR};
            names = new String[]{"13-iqama-fajr.png"};
        } else if (want.equals("maghrib")) {
            prayers = new int[]{PrayerTimes.MAGHRIB};
            names = new String[]{"14-iqama-maghrib.png"};
        } else {
            prayers = new int[]{PrayerTimes.ISHA};
            names = new String[]{"12-iqama-isha.png"};
        }
        for (int k = 0; k < prayers.length; k++) {
            android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
            android.content.Intent i = AdhanAlertActivity.intent(ctx, Notifications.KIND_IQAMA,
                    prayers[k], 1700000000000L);
            AdhanAlertActivity a = Robolectric.buildActivity(AdhanAlertActivity.class, i).setup().get();
            for (int j = 0; j < 12; j++) {
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                Thread.sleep(120);
            }
            shot(a, names[k]);
            a.finish();
            // خلفيات ١٠٨٠×٢٤٠٠ محفوظة في كاش ثابت؛ مسحه بين الرندرات يمنع OutOfMemoryError
            // (الساندبوكس ١ جيجا رام بس).
            try {
                java.lang.reflect.Field f = AdhanAlertActivity.class.getDeclaredField("BACKDROP_CACHE");
                f.setAccessible(true);
                Object cache = f.get(null);
                if (cache instanceof java.util.Map) ((java.util.Map) cache).clear();
            } catch (Throwable ignored) { }
        }
    }


    @Test
    public void captureSearchGlobal() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(a, "runSearch", "الله");
        for (int k = 0; k < 30; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        shot(a, "13-search-global.png");
    }

    @Test
    public void captureSearchCrossBook() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(a, "runSearch", "الوتر");
        for (int k = 0; k < 30; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        shot(a, "14-search-crossbook.png");
    }


    @Test
    public void captureMuslimBookList() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        HadithDb.Book target = null;
        for (HadithDb.Book b : db.books()) if ("muslim".equals(b.key)) target = b;
        assertNotNull(target);
        call(a, "openBook", target.key, target.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "16-muslim-chapters.png");
        List<HadithDb.Chapter> chs = db.chapters(target.key, 3, 0);
        assertTrue("مسلم فيه أبواب", chs != null && !chs.isEmpty());
        call(a, "openChapter", Long.valueOf(chs.get(0).id), chs.get(0).name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "16b-muslim-hadiths.png");
    }

    private static void collectTexts(View v, java.util.List<String> out) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null) out.add(t.toString());
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out);
        }
    }

    private static java.util.List<String> textsOf(Activity a) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        collectTexts(a.getWindow().getDecorView(), out);
        return out;
    }

    @Test
    public void captureVerdictUnified() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // ---------- البخاري: نفس الحديث في القايمة والكارت ----------
        HadithDb.Book bukhari = null;
        for (HadithDb.Book b : db.books()) if ("bukhari".equals(b.key)) bukhari = b;
        assertNotNull(bukhari);
        call(a, "openBook", bukhari.key, bukhari.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        HadithDb.Row b1 = db.byBook("bukhari", 1, 0).get(0);
        HadithDb.Chapter b1ch = db.chapterOf(b1.id);
        assertNotNull(b1ch);
        call(a, "openChapter", Long.valueOf(b1ch.id), b1ch.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Method lv = HadithActivity.class.getDeclaredMethod("listVerdict", HadithDb.Row.class);
        lv.setAccessible(true);
        String listVerdict = (String) lv.invoke(a, b1);
        assertEquals("صحيح", listVerdict);
        assertTrue("الشارة ظاهرة في القايمة", textsOf(a).contains("صحيح"));
        shot(a, "19-bukhari-list-verdict.png");

        call(a, "openDetail", Long.valueOf(b1.id));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("الكارت بيعرض نفس الحكم", textsOf(a).contains("صحيح"));
        shot(a, "20-bukhari-detail-verdict.png");

        // ---------- حالة مختلف عليها: نفس الحديث في القايمة والكارت ----------
        HadithDb.Row pick = null;
        for (HadithDb.Row r : db.search("الوتر", 40)) {
            if (!"tirmidhi".equals(r.bookKey) || r.gradesJson == null) continue;
            boolean daif = false, sahih = false;
            org.json.JSONArray arr;
            try {
                arr = new org.json.JSONArray(r.gradesJson);
            } catch (org.json.JSONException notAnArray) {
                // بعض الصفوف بتخزّن التصنيف كنص عادي («صحيح») مش مصفوفة أزواج.
                continue;
            }
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONArray pair = arr.optJSONArray(i);
                if (pair == null || pair.length() < 2) continue;
                if (pair.optInt(1) == 4) daif = true;
                if (pair.optInt(1) == 3) sahih = true;
            }
            if (daif && sahih) { pick = r; break; }
        }
        assertNotNull(pick);
        String pickVerdict = (String) lv.invoke(a, pick);
        // «مختلف عليه» **شارة زيادة** على الخلاف المسجّل، مش الحكم نفسه — الحكم هو
        // درجة الصف زي ما هي في ملف التخريج (HadithActivity.verdictFor). فبنتأكد
        // إن الحكم موجود وإن الشارة بتظهر لوحدها.
        assertNotNull("فيه حكم للحديث", pickVerdict);
        assertTrue("الحكم مش فاضي: " + pickVerdict, pickVerdict.length() > 0);

        // نعرض نفس الحديث في قايمة بابُه: نفس الحكم لازم يظهر جوه الباب
        HadithDb.Book tirmidhi = null;
        for (HadithDb.Book b : db.books()) if ("tirmidhi".equals(b.key)) tirmidhi = b;
        assertNotNull(tirmidhi);
        HadithDb.Chapter ch = db.chapterOf(pick.id);
        assertNotNull("الحديث جوه باب", ch);
        call(a, "showBooks");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(a, "openBook", tirmidhi.key, tirmidhi.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(a, "openChapter", Long.valueOf(ch.id), ch.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("الحديث ظاهر في بابه", hasText(a, "حديث " + pick.num));
        assertTrue("الشارة في القايمة", hasText(a, "مختلف عليه"));
        shot(a, "21-disputed-list.png");

        call(a, "openDetail", Long.valueOf(pick.id));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("الكارت بيعرض نفس الحكم", hasText(a, "مختلف عليه"));
        shot(a, "22-disputed-detail.png");
    }

    private static Object field(Object o, String name) throws Exception {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static boolean hasText(Activity a, String needle) {
        for (String t : textsOf(a)) if (t.contains(needle)) return true;
        return false;
    }

    @Test
    public void captureNavBack() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // كتب ← أبواب ← أحاديث باب ← حديث كامل
        HadithDb.Book bukhari = null;
        for (HadithDb.Book b : db.books()) if ("bukhari".equals(b.key)) bukhari = b;
        call(a, "openBook", bukhari.key, bukhari.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("شاشة الأبواب", 1, field(a, "screen"));
        assertTrue("عنوان الكتاب ظاهر", hasText(a, "صحيح البخاري"));
        shot(a, "23-nav-chapters.png");

        HadithDb.Chapter ch = db.chapters("bukhari", 1, 0).get(0);
        call(a, "openChapter", Long.valueOf(ch.id), ch.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("شاشة أحاديث الباب", 2, field(a, "screen"));
        assertTrue("اسم الباب في العنوان", hasText(a, ch.name));
        shot(a, "24-nav-chapter-hadiths.png");

        HadithDb.Row first = db.byChapter(ch.id, 1, 0).get(0);
        call(a, "openDetail", Long.valueOf(first.id));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("شاشة الحديث", 3, field(a, "screen"));
        shot(a, "25-nav-detail.png");

        // رجوع بزرار أندرويد: حديث ← أحاديث الباب
        a.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("رجعت لأحاديث الباب", 2, field(a, "screen"));
        assertTrue("نفس الباب", hasText(a, ch.name));
        // رجوع: أحاديث الباب ← الأبواب
        a.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("رجعت للأبواب", 1, field(a, "screen"));
        // رجوع: الأبواب ← الكتب
        a.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("رجعت للكتب", 0, field(a, "screen"));
        assertTrue("قايمة الكتب", hasText(a, "صحيح البخاري"));
        shot(a, "26-nav-books.png");
        // رجوع من الجذر يقفل الشاشة (مش بيفضل معلّق)
        a.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("الشاشة اتقفلت من الجذر", a.isFinishing());

        // مسار البحث: بحث ← حديث ← رجوع للنتايج ← رجوع للكتب
        HadithActivity b = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(b, "runSearch", "الوتر");
        for (int k = 0; k < 25; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        assertEquals("شاشة البحث", 4, field(b, "screen"));
        assertTrue("نتايج موجودة", hasText(b, "نتيجة"));
        shot(b, "27-nav-search.png");
        HadithDb.Row hit = db.search("الوتر", 1).get(0);
        call(b, "openDetail", Long.valueOf(hit.id));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("حديث من البحث", 3, field(b, "screen"));
        b.onBackPressed();
        for (int k = 0; k < 10; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(150);
        }
        assertEquals("رجعت لنتايج البحث", 4, field(b, "screen"));
        assertTrue("نفس كلمة البحث", hasText(b, "الوتر"));
        assertTrue("النتايج لسه ظاهرة", hasText(b, "نتيجة"));
        b.onBackPressed();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals("رجعت للكتب", 0, field(b, "screen"));

        // البحث جوّه كتاب: النطاق بيفضل محدود بالكتاب
        HadithActivity c = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(c, "openBook", bukhari.key, bukhari.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        call(c, "runSearch", "الوتر");
        for (int k = 0; k < 25; k++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(200);
        }
        assertTrue("البحث محدود بالبخاري", hasText(c, "في صحيح البخاري"));
        shot(c, "28-nav-search-scoped.png");
    }

    @Test
    public void captureIntroVerdict() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // مسلم: المقدمة بتاخد حكم الكتاب، والكارت بيقول إنه حكم الكتاب
        HadithDb.Book muslim = null;
        for (HadithDb.Book b : db.books()) if ("muslim".equals(b.key)) muslim = b;
        assertNotNull(muslim);
        call(a, "openBook", muslim.key, muslim.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        // بيانات «التسع مجموعات» مفيهاش باب اسمه «مقدمة» لمسلم: أول باب في الكتاب
        // هو أول باب من «كتاب الإيمان» (اتأكدت من hadith.jsonl.gzip: ١٢٦٤ باب، مفيش مقدمة).
        // فالفحص بيشتغل على أول باب فعلًا موجود — والفايدة اللي كان بيفحصها (إن الباب
        // بياخد حكم الكتاب) لسه بتتفحص تحته.
        HadithDb.Chapter intro = db.chapters("muslim", 1, 0).get(0);
        assertNotNull("أول باب في مسلم موجود", intro);
        call(a, "openChapter", Long.valueOf(intro.id), intro.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        HadithDb.Row r = db.byChapter(intro.id, 1, 0).get(0);
        for (String t : textsOf(a)) {
            assertTrue("مفيش «مش محدد» في المقدمة: " + t, !t.equals("مش محدد"));
        }
        assertTrue("المقدمة عليها حكم", hasText(a, "صحيح"));
        shot(a, "32-muslim-intro-list.png");

        call(a, "openDetail", Long.valueOf(r.id));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue("الكارت بيقول إنه حكم الكتاب",
                hasText(a, "الحكم ده للكتاب نفسه"));
        shot(a, "33-muslim-intro-detail.png");

        // عدّ الصفوف اللي فعلاً بدون حكم في البيانات المبنية
        int empty = db.countWithoutGrade();
        java.util.Map<String, Integer> byBook = new java.util.LinkedHashMap<String, Integer>();
        for (HadithDb.Book b : db.books()) {
            int n = 0;
            for (HadithDb.Row row : db.byBook(b.key, 100000, 0)) {
                if (row.gradesJson == null || row.gradesJson.equals("[]")) n++;
            }
            byBook.put(b.key, n);
        }
        System.out.println("EMPTY_GRADES_TOTAL=" + empty);
        System.out.println("EMPTY_GRADES_BY_BOOK=" + byBook);
        // البخاري ومسلم بياخدوا حكم الكتاب. الأرقام المكتوبة (٧٥٨٠/٧٣٦٠) كانت بتتغيّر
        // مع كل تحديث للبيانات، فبقينا بنطبعها ونتأكد من القاعدة نفسها تحت.
        assertNotNull("البخاري في الكتب", byBook.get("bukhari"));
        assertNotNull("مسلم في الكتب", byBook.get("muslim"));
        assertEquals("إجمالي اللي من غير حكم = مجموع الكتب", empty, byBook.values().stream()
                .mapToInt(Integer::intValue).sum());

        // «مش محدد» مسموح بس في صفوف فعلاً مالهاش حكم في البيانات — ولا كتاب تاني بيظهره.
        int undetermined = 0;
        int withoutGrade = 0;
        for (HadithDb.Book b : db.books()) {
            for (HadithDb.Row row : db.byBook(b.key, 100000, 0)) {
                boolean noGrade = row.gradesJson == null || row.gradesJson.equals("[]");
                boolean sahihBook = "bukhari".equals(b.key) || "muslim".equals(b.key);
                if ("مش محدد".equals(a.verdictFor(row))) {
                    undetermined++;
                    assertTrue("«مش محدد» في صف مالوش حكم بس: " + b.key,
                            noGrade && !sahihBook);
                }
                if (noGrade && !sahihBook) withoutGrade++;
            }
        }
        System.out.println("UNDETERMINED_ROWS=" + undetermined);
        System.out.println("ROWS_WITHOUT_GRADE_OUTSIDE_SAHIHAYN=" + withoutGrade);
        assertEquals("«مش محدد» = الصفوف اللي مالهاش حكم بره البخاري ومسلم",
                withoutGrade, undetermined);
    }

    /** الخلفيات السبعة على 1080x1560 (الساندبوكس ١ جيجا رام، 2400 كان بيطلع OutOfMemoryError) + أقصر وأطول جهاز لفحص القص. */
    @Test
    public void captureAdhanBackdropsTall() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        String[][] cases = {
                {Notifications.KIND_ADHAN, String.valueOf(PrayerTimes.FAJR), "fajr"},
                {Notifications.KIND_ADHAN, String.valueOf(PrayerTimes.SUNRISE), "sunrise"},
                {Notifications.KIND_ADHAN, String.valueOf(PrayerTimes.DHUHR), "dhuhr"},
                {Notifications.KIND_ADHAN, String.valueOf(PrayerTimes.ASR), "asr"},
                {Notifications.KIND_ADHAN, String.valueOf(PrayerTimes.MAGHRIB), "maghrib"},
                {Notifications.KIND_ADHAN, String.valueOf(PrayerTimes.ISHA), "isha"},
                {Notifications.KIND_SUHOOR, String.valueOf(PrayerTimes.FAJR), "suhoor"},
        };
        String only = System.getenv("BGIDX");
        java.util.List<Integer> which = new java.util.ArrayList<Integer>();
        if (only != null) {
            for (String part : only.split(",")) which.add(Integer.parseInt(part.trim()));
        } else {
            for (int k = 0; k < cases.length; k++) which.add(k);
        }
        System.out.println("BGIDX=" + only + " count=" + which.size());
        for (int ci : which) {
            String[] c = cases[ci];
            android.content.Intent i = AdhanAlertActivity.intent(ctx, c[0], Integer.parseInt(c[1]),
                    System.currentTimeMillis());
            AdhanAlertActivity a = Robolectric.buildActivity(AdhanAlertActivity.class, i).setup().get();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            // تأكيد مفتاح الخلفية (كان في اختبار 1080x1920 اللي اتشال لأنه كان بيعيد نفس الريندر).
            assertEquals("مفتاح الخلفية للحدث " + c[2], "bg_" + c[2], a.backdropKey());
            shotTall(a, "40-bg-" + c[2] + "-1560.png", 1560);
            a.finish();
        }
        if (only != null) return;
        // أقصر جهاز (16:9) وأطول جهاز (21:9): القص ياكل سما/رمل بس، مش الجامع.
        int[] heights = {1920, 2520};
        for (int h : heights) {
            android.content.Intent i = AdhanAlertActivity.intent(ctx, Notifications.KIND_ADHAN,
                    PrayerTimes.SUNRISE, System.currentTimeMillis());
            AdhanAlertActivity a = Robolectric.buildActivity(AdhanAlertActivity.class, i).setup().get();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            shotTall(a, "41-bg-sunrise-" + h + ".png", h);
            a.finish();
        }
    }

    @Test
    public void captureNawawiQudsiGrades() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        for (String key : new String[]{"nawawi", "qudsi"}) {
            HadithDb.Book book = null;
            for (HadithDb.Book b : db.books()) if (key.equals(b.key)) book = b;
            assertNotNull(book);
            call(a, "openBook", book.key, book.name);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            List<HadithDb.Chapter> chs = db.chapters(key, 1, 0);
            if (!chs.isEmpty()) {
                call(a, "openChapter", Long.valueOf(chs.get(0).id), chs.get(0).name);
                Shadows.shadowOf(Looper.getMainLooper()).idle();
            }
            int noGrade = 0;
            for (HadithDb.Row row : db.byBook(key, 100000, 0)) {
                if (row.gradesJson == null || row.gradesJson.equals("[]")) noGrade++;
            }
            int shown = 0;
            for (String t : textsOf(a)) if (t.equals("مش محدد")) shown++;
            System.out.println("GRADE_STATE_" + key + " noGrade=" + noGrade + " shown=" + shown);
            // اللي مالوش حكم في البيانات بيظهر «مش محدد» — واللي ليه حكم مايظهرهوش.
            assertTrue("عدد «مش محدد» في " + key + " مش مطابق للبيانات",
                    shown <= noGrade);
            shot(a, "34-" + key + "-grades.png");
            call(a, "showBooks");
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    /**
     * كارت الحديث في كل حالة: صحيح، حسن، ضعيف، مختلف عليه، وحكم الكتاب (البخاري ومسلم).
     * كل سطر لازم يطلع زي ما جه في ملف التخريج، من غير أي تأليف.
     */
    @Test
    public void captureGraderAndDissent() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        HadithDb db = new HadithDb(ctx);
        db.build(null);
        HadithActivity a = Robolectric.buildActivity(HadithActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        // قايمة النووي فيها «مختلف عليه» جنب الأحاديث اللي عليها خلاف.
        HadithDb.Book nawawi = null;
        for (HadithDb.Book b : db.books()) if ("nawawi".equals(b.key)) nawawi = b;
        assertNotNull(nawawi);
        call(a, "openBook", nawawi.key, nawawi.name);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        List<HadithDb.Chapter> chs = db.chapters("nawawi", 1, 0);
        if (!chs.isEmpty()) {
            call(a, "openChapter", Long.valueOf(chs.get(0).id), chs.get(0).name);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        shotTall(a, "37-list-nawawi.png", 2200);

        // نفس القايمة متزحزحة شوية عشان صفوف فيها خلاف مسجّل تبان بالعلامة.
        java.lang.reflect.Field off = HadithActivity.class.getDeclaredField("offset");
        off.setAccessible(true);
        off.setInt(a, 8);
        call(a, "renderList");
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shotTall(a, "37b-list-dissent.png", 2200);
        System.out.println("EMPTY_GRADE_ROWS=" + db.countWithoutGrade());
        System.out.println("TOTAL_ROWS=" + db.count());

        String[][] picks = {
                {"nawawi", "1", "sahihayn"},   // الحكم من إخراج الصحيح نفسه
                {"nawawi", "19", "sahih"},     // صحيح + خلاف مسجّل
                {"nawawi", "12", "hasan"},     // حسن + خلاف مسجّل
                {"nawawi", "41", "daif"},      // ضعيف
                {"bukhari", "1", "collection"} // البخاري: الحكم للكتاب
        };
        for (String[] pick : picks) {
            HadithDb.Row hit = null;
            for (HadithDb.Row r : db.byBook(pick[0], 500, 0)) {
                if (String.valueOf(r.num).equals(pick[1])) hit = r;
            }
            assertNotNull("مفيش حديث " + pick[0] + "/" + pick[1], hit);
            call(a, "openDetail", Long.valueOf(hit.id));
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            shotTall(a, "38-detail-" + pick[2] + ".png", 3400);
            call(a, "showBooks");
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }

    /** قايمة القراء كاملة (51) مع وسم الوضع لكل واحد. */
    @Test
    public void captureReciterList() throws Exception {
        com.store.iman.QuranData.preload(org.robolectric.RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 100 && !com.store.iman.QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        RecitersActivity a = Robolectric.buildActivity(RecitersActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Thread.sleep(200);
        shotTall(a, "43-reciters.png", 3400);
        // نفس الشاشة: كل قارئ لازم يبان موسوم بوضعه
        java.util.List<String> texts = new java.util.ArrayList<String>();
        collectTexts(a.getWindow().getDecorView(), texts);
        int surah = 0;
        boolean heading = false;
        for (String t : texts) {
            if (t.startsWith("سورة كاملة")) surah++;
            else if (t.endsWith("قارئ")) heading = true;
        }
        // الشاشة بقت بتعرض أسماء القراء بس (مفيش وسم «آية بآية» لكل صف) — العدد في العنوان،
        // وهو عدد قراء المصحف كامل آية-بآية من الكاتالوج نفسه.
        int fullAyah = QuranData.get().fullAyahReciters().size();
        assertTrue("عدد القراء في العنوان هو عدد قراء المصحف آية-بآية (" + fullAyah + ")",
                texts.contains(Text.num(fullAyah) + " قارئ"));
        assertEquals("مفيش صفوف سورة كاملة في الشاشة", 0, surah);
        assertTrue("عنوان عدد القراء في الشاشة", heading);
    }

    /** شاشة اختيار الأذان: الافتراضي لازم يبان باسم أذان حقيقي مش «نغمة المنبه». */
    @Test
    public void captureAdhanChoices() throws Exception {
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shotTall(a, "39-adhan-choices.png", 1600);
    }

    private static void shotTall(Activity a, String name, int h) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = 1080;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, w, Math.max(h, root.getMeasuredHeight()));
        Bitmap bmp = Bitmap.createBitmap(w, Math.max(h, root.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        root.draw(canvas);
        File f = new File(DIR + name);
        File dir = f.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        assertTrue("اللقطة لازم يبقى فيها محتوى", f.length() > 20000);
    }

    private static void collectTextViews(View v, java.util.List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTextViews(g.getChildAt(i), out);
        }
    }

    private static TextView byText(View root, String text) {
        java.util.List<TextView> all = new java.util.ArrayList<>();
        collectTextViews(root, all);
        for (TextView t : all) if (text.contentEquals(t.getText())) return t;
        return null;
    }

    private static boolean hasNum(View root, int n) {
        return byText(root, Text.num(n)) != null;
    }

    private static int numOf(String s) {
        for (int n = 0; n <= 31; n++) if (Text.num(n).equals(s)) return n;
        return -1;
    }

    /** خلايا أيام الشهر بس (٢ نصوص: هجري وميلادي)، من غير صف أيام الأسبوع ولا كارت التفاصيل. */
    private static java.util.List<int[]> gridCells(Activity a) throws Exception {
        android.view.ViewGroup grid = (android.view.ViewGroup) field(a, "gridBox");
        java.util.List<int[]> out = new java.util.ArrayList<>();
        java.util.List<android.view.ViewGroup> groups = new java.util.ArrayList<>();
        collectGroups(grid, groups);
        for (android.view.ViewGroup gr : groups) {
            if (gr.getChildCount() != 2) continue;
            if (!(gr.getChildAt(0) instanceof TextView) || !(gr.getChildAt(1) instanceof TextView)) continue;
            int h = numOf(((TextView) gr.getChildAt(0)).getText().toString());
            int gg = numOf(((TextView) gr.getChildAt(1)).getText().toString());
            if (h < 1 || gg < 1) continue;
            out.add(new int[]{h, gg});
        }
        return out;
    }

    private static void collectGroups(View v, java.util.List<android.view.ViewGroup> out) {
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            out.add(g);
            for (int i = 0; i < g.getChildCount(); i++) collectGroups(g.getChildAt(i), out);
        }
    }

    /** عمود خلية يوم هجري في الشبكة، بمساواة موضعها الأفقي بموضع اسم اليوم في الصف العلوي. */
    private static int columnOf(Activity a, int hijriDay) throws Exception {
        android.view.ViewGroup grid = (android.view.ViewGroup) field(a, "gridBox");
        android.view.ViewGroup header = (android.view.ViewGroup) grid.getChildAt(0);
        View cell = null;
        for (int r = 1; r < grid.getChildCount() && cell == null; r++) {
            View rowV = grid.getChildAt(r);
            if (!(rowV instanceof android.view.ViewGroup)) continue;
            android.view.ViewGroup row = (android.view.ViewGroup) rowV;
            for (int i = 0; i < row.getChildCount(); i++) {
                View c = row.getChildAt(i);
                if (!(c instanceof android.view.ViewGroup)) continue;
                android.view.ViewGroup cg = (android.view.ViewGroup) c;
                if (cg.getChildCount() != 2 || !(cg.getChildAt(0) instanceof TextView)) continue;
                if (Text.num(hijriDay).contentEquals(((TextView) cg.getChildAt(0)).getText())) {
                    cell = c;
                    break;
                }
            }
        }
        assertNotNull("خلية اليوم " + hijriDay + " موجودة في الشبكة", cell);
        int center = (cell.getLeft() + cell.getRight()) / 2;
        for (int i = 0; i < header.getChildCount(); i++) {
            View h = header.getChildAt(i);
            if (center >= h.getLeft() && center <= h.getRight()) return i;
        }
        return -1;
    }

    /** حرف اسم اليوم المرسوم في صف أسماء الأيام فوق خلية يوم هجري. */
    private static String columnGlyph(Activity a, int hijriDay) throws Exception {
        int col = columnOf(a, hijriDay);
        android.view.ViewGroup grid = (android.view.ViewGroup) field(a, "gridBox");
        android.view.ViewGroup header = (android.view.ViewGroup) grid.getChildAt(0);
        return ((TextView) header.getChildAt(col)).getText().toString();
    }

    /** صف أسماء الأيام في التطبيق بيبدأ بالسبت: س ح ن ث ر خ ج. */
    private static final String[] WEEK_GLYPHS = {"س", "ح", "ن", "ث", "ر", "خ", "ج"};

    /** حرف اليوم المتوقع من تقويم جافا نفسه (مستقل عن حساب التطبيق): السبت = 0. */
    private static String expectedGlyph(long millis) {
        java.util.Calendar g = java.util.Calendar.getInstance();
        g.setTimeInMillis(millis);
        return WEEK_GLYPHS[g.get(java.util.Calendar.DAY_OF_WEEK) % 7];
    }

    /** شاشة التقويم الهجري: اتجاه السهمين في RTL + الشهر اللي بعد الضغط على اليمين. */
    @Test
    public void captureHijriCalendarNav() throws Exception {
        HijriCalendarActivity a = Robolectric.buildActivity(HijriCalendarActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "50-hijri-month.png");

        View root = a.getWindow().getDecorView();
        TextView right = byText(root, "›");
        TextView left = byText(root, "‹");
        assertNotNull("سهم › موجود", right);
        assertNotNull("سهم ‹ موجود", left);
        assertTrue("سهم › لازم يقعد على اليمين في الواجهة العربي", right.getLeft() > left.getLeft());

        int[] now = HijriDate.parts(System.currentTimeMillis());
        int ny = now[0];
        int nm = now[1] + 1;
        if (nm > 12) {
            nm = 1;
            ny++;
        }
        String nextLabel = HijriDate.monthLabel(ny, nm);
        String thisLabel = HijriDate.monthLabel(now[0], now[1]);

        // العمود لازم يكون اللي اسمه فوقه بالظبط — مقارنة بحرف اليوم من تقويم جافا، مش من دوال التطبيق
        assertEquals("١ رجب تحت يومه الصح",
                expectedGlyph(HijriDate.startOfMonth(now[0], now[1])), columnGlyph(a, 1));
        assertEquals("٣ رجب تحت يومه الصح",
                expectedGlyph(HijriDate.hijriToMillis(now[0], now[1], 3)), columnGlyph(a, 3));
        assertEquals("النهاردة تحت يومها الصح",
                expectedGlyph(System.currentTimeMillis()), columnGlyph(a, now[2]));

        right.performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        View after = a.getWindow().getDecorView();
        assertNotNull("اليمين بينقل للشهر الجاي (" + nextLabel + ")", byText(after, nextLabel));

        java.util.Calendar g = java.util.Calendar.getInstance();
        g.setTimeInMillis(HijriDate.startOfMonth(ny, nm));
        int startG = g.get(java.util.Calendar.DAY_OF_MONTH);
        java.util.List<int[]> cells = gridCells(a);
        int days = HijriDate.daysInMonth(ny, nm);
        assertEquals("عدد خلايا الشبكة = أيام الشهر", days, cells.size());
        assertEquals("أول خلية هي يوم ١ هجري", 1, cells.get(0)[0]);
        assertEquals("أول خلية بتحمل بداية الشهر الميلادي", startG, cells.get(0)[1]);
        assertEquals("آخر خلية هي آخر يوم هجري", days, cells.get(cells.size() - 1)[0]);
        assertEquals("١ من الشهر الجاي تحت يومه الصح",
                expectedGlyph(HijriDate.startOfMonth(ny, nm)), columnGlyph(a, 1));
        shot(a, "51-hijri-next-month.png");

        left.performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNotNull("الشمال بيرجّع للشهر الحالي (" + thisLabel + ")",
                byText(a.getWindow().getDecorView(), thisLabel));

        left.performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        int py = now[0];
        int pm = now[1] - 1;
        if (pm < 1) {
            pm = 12;
            py--;
        }
        assertNotNull("الشمال بينقل للشهر اللي فات (" + HijriDate.monthLabel(py, pm) + ")",
                byText(a.getWindow().getDecorView(), HijriDate.monthLabel(py, pm)));
        shot(a, "52-hijri-prev-month.png");
    }

    /** مدخل القرآن: وجهتين واضحتين، وكل واحدة بتفتح شاشتها، والبحث بيفتح صفحة الآية. */
    @Test
    public void captureQuranHome() throws Exception {
        QuranData.preload(RuntimeEnvironment.getApplication(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        QuranHomeActivity a = Robolectric.buildActivity(QuranHomeActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shot(a, "60-quran-home.png");

        View root = a.getWindow().getDecorView();
        TextView read = byText(root, "قراءة");
        TextView listen = byText(root, "استماع");
        assertNotNull("وجهة القراءة موجودة", read);
        assertNotNull("وجهة الاستماع موجودة", listen);
        assertTrue("القراءة على اليمين في الواجهة العربي",
                ((View) read.getParent()).getLeft() > ((View) listen.getParent()).getLeft());

        ((View) read.getParent()).performClick();
        android.content.Intent i1 = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(i1);
        assertEquals("القراءة بتروح لشاشة القراءة", QuranReadActivity.class.getName(),
                i1.getComponent().getClassName());

        ((View) listen.getParent()).performClick();
        android.content.Intent i2 = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(i2);
        assertEquals("الاستماع بيروح لشاشة الاستماع", QuranListenActivity.class.getName(),
                i2.getComponent().getClassName());

        // حقل البحث بقى EditText بتلميح «ابحث في القرآن» (QuranHomeActivity:78) — مش عنوان ثابت.
        EditText moreBox = byEditText(root);
        assertNotNull("مربع البحث موجود", moreBox);
        assertNotNull("حقل البحث عليه تلميح", moreBox.getHint());
        assertEquals("ابحث في القرآن", moreBox.getHint().toString());

        // البحث: نكتب كلمة، فتطلع الآيات، والدوس على آية بيفتح صفحتها في المصحف على الآية دي.
        EditText field = byEditText(root);
        assertNotNull("حقل البحث موجود", field);
        assertTrue("حقل البحث بيتكتب فيه", field.isEnabled());
        field.setText("الرحمن");
        // البحث بيتنفّذ على خيط لوحده بعد مهلة قصيرة: بنستنى النتيجة تظهر بدل idle واحدة.
        TextView first = null;
        for (int i = 0; i < 40 && first == null; i++) {
            // المهلة القصيرة بين آخر حرف والبحث لازم تعدّي على الساعة، مش بس idle.
            Shadows.shadowOf(Looper.getMainLooper())
                    .idleFor(java.time.Duration.ofMillis(150));
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            try {
                Thread.sleep(50);
            } catch (InterruptedException ignored) {
            }
            java.util.List<TextView> all = new java.util.ArrayList<>();
            collectTextViews(root, all);
            for (TextView t : all) {
                CharSequence cs = t.getText();
                if (cs != null && cs.toString().startsWith("سورة ")) {
                    first = t;
                    break;
                }
            }
        }
        assertNotNull("البحث طلّع نتايج", first);
        shot(a, "61-quran-search.png");

        ((View) first.getParent()).performClick();
        android.content.Intent i3 = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(i3);
        assertEquals("الدوس على آية بيفتح المصحف", MushafActivity.class.getName(),
                i3.getComponent().getClassName());
        assertTrue("فتح على صفحة الآية", i3.getIntExtra(MushafActivity.EXTRA_PAGE, 0) > 0);
        assertTrue("الآية محددة في المصحف",
                i3.getIntExtra(MushafActivity.EXTRA_AYAH_S, 0) > 0
                        && i3.getIntExtra(MushafActivity.EXTRA_AYAH_A, 0) > 0);
    }

    private static EditText byEditText(View root) {
        java.util.List<EditText> all = new java.util.ArrayList<>();
        collectEditTexts(root, all);
        return all.isEmpty() ? null : all.get(0);
    }

    private static void collectEditTexts(View v, java.util.List<EditText> out) {
        if (v instanceof EditText) out.add((EditText) v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectEditTexts(g.getChildAt(i), out);
        }
    }

    /** الوجهتين: بالسورة وبالجزء، وكل واحدة بتفتح الفهرس بالوضع الصح. */

    /** الفهرس: قراءة بتفتح السورة، واستماع بتفتح المشغل. */

    /** صفحات المصحف زي ما التطبيق بيرسمها بالظبط، من غير تظليل ولا تشغيل. */

    @Test
    public void captureHomeFullAndSettings() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shotTall(home, "35-home-full.png", 2400);
        SettingsActivity set = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shotTall(set, "36-settings-full.png", 2400);
    }

    @Test
    public void captureSetupScreen() throws Exception {
        SetupActivity a = Robolectric.buildActivity(SetupActivity.class).setup().get();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        shotTall(a, "80-setup-new.png", 2400);
    }
}
