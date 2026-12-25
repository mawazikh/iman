package com.store.iman;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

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
import java.util.List;

/** لقطات من شاشات «خطب ودروس» الحقيقية. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LecturesScreensShotTest {

    private static void idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private static void shot(Activity a, String name) throws Exception {
        for (int k = 0; k < 8; k++) {
            idle();
            Thread.sleep(150);
            a.getWindow().getDecorView().measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            a.getWindow().getDecorView().layout(0, 0, 1080, 2400);
        }
        Bitmap bmp = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File("/tmp/lectures-shot/");
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        FileOutputStream fo = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        System.out.println("SHOT " + out.getAbsolutePath());
    }

    /** كل تيست بياخد مجلد بيانات لوحده، فبنبني الكتالوج جوه التيست نفسه. */
    private static void buildDb() throws Exception {
        LecturesDb db = new LecturesDb(RuntimeEnvironment.getApplication());
        if (!db.isReady()) db.build(null);
    }

    @Test
    public void lecturesSections() throws Exception {
        buildDb();
        Activity a = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        shot(a, "lectures-sections");
    }

    @Test
    public void lecturesSection() throws Exception {
        buildDb();
        Intent i = new Intent(RuntimeEnvironment.getApplication(), LecturesSectionActivity.class);
        i.putExtra(LecturesSectionActivity.EXTRA_SECTION, 1);
        i.putExtra(LecturesSectionActivity.EXTRA_NAME, "خطب الجمعة والخطب العامة");
        Activity a = Robolectric.buildActivity(LecturesSectionActivity.class, i).setup().get();
        shot(a, "lectures-section");
    }

    @Test
    public void lecturesSheikhs() throws Exception {
        buildDb();
        Activity a = Robolectric.buildActivity(LecturesSheikhsActivity.class).setup().get();
        shot(a, "lectures-sheikhs");
    }

    @Test
    public void lecturesSheikh() throws Exception {
        buildDb();
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        int id = 1;
        for (LecturesDb.Sheikh s : db.sheikhs()) if (s.count > 0) { id = s.id; break; }
        Intent i = new Intent(c, LecturesSheikhActivity.class);
        i.putExtra(LecturesSheikhActivity.EXTRA_SHEIKH, id);
        Activity a = Robolectric.buildActivity(LecturesSheikhActivity.class, i).setup().get();
        shot(a, "lectures-sheikh");
    }

    @Test
    public void lecturesSectionsBottom() throws Exception {
        buildDb();
        Activity a = Robolectric.buildActivity(LecturesActivity.class).setup().get();
        for (int k = 0; k < 4; k++) {
            idle();
            a.getWindow().getDecorView().measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            a.getWindow().getDecorView().layout(0, 0, 1080, 2400);
        }
        android.widget.ScrollView sv = find(a.getWindow().getDecorView(), android.widget.ScrollView.class);
        if (sv != null) sv.fullScroll(View.FOCUS_DOWN);
        shot(a, "lectures-sections-bottom");
    }

    @Test
    public void lecturesSearch() throws Exception {
        buildDb();
        Activity a = Robolectric.buildActivity(LecturesSearchActivity.class).setup().get();
        shot(a, "lectures-search-empty");
    }

    private static <T extends View> T find(View root, Class<T> type) {
        if (type.isInstance(root)) return type.cast(root);
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                T hit = find(g.getChildAt(i), type);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    @Test
    public void lecturesSearchResults() throws Exception {
        buildDb();
        Activity a = Robolectric.buildActivity(LecturesSearchActivity.class).setup().get();
        idle();
        android.widget.EditText input = find(a.getWindow().getDecorView(), android.widget.EditText.class);
        android.widget.Button go = find(a.getWindow().getDecorView(), android.widget.Button.class);
        input.setText("خطبة الجمعة");
        go.performClick();
        shot(a, "lectures-search-results");
    }

    @Test
    public void lecturesBigSection() throws Exception {
        buildDb();
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        int id = 9, n = 0;
        for (LecturesDb.Section s : db.sections()) if (s.count > n) { n = s.count; id = s.id; }
        Intent i = new Intent(c, LecturesSectionActivity.class);
        i.putExtra(LecturesSectionActivity.EXTRA_SECTION, id);
        Activity a = Robolectric.buildActivity(LecturesSectionActivity.class, i).setup().get();
        shot(a, "lectures-big-section");
    }

    @Test
    public void lecturesFavorites() throws Exception {
        buildDb();
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        // نضيف درس للمفضلة وواحد للسجل عشان الشاشة تبان ببيانات حقيقية
        LecturesDb.Video v = null;
        for (LecturesDb.Video x : db.videosBySection(1, 3)) { v = x; break; }
        if (v != null) { db.addFavorite(v.id, true); db.savePosition(v.id, 0); }
        Intent i = new Intent(c, LecturesListActivity.class);
        i.putExtra(LecturesListActivity.EXTRA_KIND, LecturesListActivity.KIND_FAVORITES);
        Activity a = Robolectric.buildActivity(LecturesListActivity.class, i).setup().get();
        shot(a, "lectures-favorites");
    }

    @Test
    public void lecturesHistory() throws Exception {
        buildDb();
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        for (LecturesDb.Video x : db.videosBySection(1, 3)) { db.savePosition(x.id, 0); }
        Intent i = new Intent(c, LecturesListActivity.class);
        i.putExtra(LecturesListActivity.EXTRA_KIND, LecturesListActivity.KIND_HISTORY);
        Activity a = Robolectric.buildActivity(LecturesListActivity.class, i).setup().get();
        shot(a, "lectures-history");
    }

    @Test
    public void lecturesSheikhInSection() throws Exception {
        buildDb();
        Context c = RuntimeEnvironment.getApplication();
        LecturesDb db = new LecturesDb(c);
        LecturesDb.Sheikh pick = null;
        for (LecturesDb.Sheikh s : db.sheikhsInSection(1)) {
            if (!"channel".equals(s.kind)) { pick = s; break; }
        }
        Intent i = new Intent(c, LecturesSheikhActivity.class);
        i.putExtra(LecturesSheikhActivity.EXTRA_SHEIKH, pick.id);
        i.putExtra(LecturesSheikhActivity.EXTRA_SECTION, 1);
        i.putExtra(LecturesSheikhActivity.EXTRA_NAME, pick.name);
        Activity a = Robolectric.buildActivity(LecturesSheikhActivity.class, i).setup().get();
        shot(a, "lectures-sheikh-in-section");
    }

    @Test
    public void lecturesChannel() throws Exception {
        buildDb();
        Intent i = new Intent(RuntimeEnvironment.getApplication(), LecturesSheikhActivity.class);
        i.putExtra(LecturesSheikhActivity.EXTRA_SLUG, "ch-dawleteltlawa");
        i.putExtra(LecturesSheikhActivity.EXTRA_NAME, "دولة التلاوة");
        Activity a = Robolectric.buildActivity(LecturesSheikhActivity.class, i).setup().get();
        shot(a, "lectures-channel");
    }

    @Test
    public void lecturesPlayer() throws Exception {
        buildDb();
        Intent i = new Intent(RuntimeEnvironment.getApplication(), LecturesPlayerActivity.class);
        i.putExtra(LecturesPlayerActivity.EXTRA_ID, "O6EoLrwoL-s");
        i.putExtra(LecturesPlayerActivity.EXTRA_TITLE, "خطبة الجمعة - لولا تسبحون");
        i.putExtra(LecturesPlayerActivity.EXTRA_SHEIKH, "عمر عبد الكافي");
        i.putExtra(LecturesPlayerActivity.EXTRA_URL, "https://www.youtube.com/watch?v=O6EoLrwoL-s");
        Activity a = Robolectric.buildActivity(LecturesPlayerActivity.class, i).setup().get();
        shot(a, "lectures-player");
    }
}
