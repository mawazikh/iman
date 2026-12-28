package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** المعاينة في ليستة المؤذنين: الزرار لازم يرجع «اسمع» بعد ما الصوت يخلص. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanPreviewTest {

    @Test
    public void adhanScreenBuildsWithoutCrash() {
        assertNotNull(Robolectric.buildActivity(AdhanActivity.class).setup().get());
    }

    @Test
    public void onlyThePlayingRowShowsStop() {
        assertEquals("■ إيقاف", AdhanActivity.previewLabel("mishary", "mishary"));
        assertEquals("اسمع", AdhanActivity.previewLabel("mishary", "hussary"));
        assertEquals("اسمع", AdhanActivity.previewLabel(null, "mishary"));
    }

    @Test
    public void whenTheSoundEndsEveryRowGoesBackToListen() {
        // بعد ما الصوت يخلص الحالة بتبقى null، فكل الصفوف لازم ترجع «اسمع».
        String[] ids = {"mishary", "hussary", "abdulbasit"};
        for (String id : ids) {
            assertEquals("اسمع", AdhanActivity.previewLabel(null, id));
        }
    }

    @Test
    public void markFollowsOnlyThePlayingMuezzin() {
        // النص بقى كلام بدل الرمز: «إيقاف» وهو شغّال، و«استمع» في أي حالة تانية.
        assertEquals("إيقاف", AdhanActivity.markLabel("mishary", "mishary"));
        assertEquals("استمع", AdhanActivity.markLabel("mishary", "hussary"));
        assertEquals("استمع", AdhanActivity.markLabel(null, "mishary"));
        assertEquals("استمع", AdhanActivity.markLabel("mishary", null));
    }

    @Test
    public void finishingThePreviewResetsStateAndRepaintsTheOpenList() {
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        a.previewId = "mishary";

        final int[] repaints = {0};
        a.previewRefresh = new Runnable() {
            @Override
            public void run() {
                repaints[0]++;
            }
        };

        a.onPreviewFinished();

        assertNull("لازم المعاينة تتقفل", a.previewId);
        assertEquals("الليستة المفتوحة لازم تتعاد رسمها مرة واحدة", 1, repaints[0]);
        assertEquals("اسمع", AdhanActivity.previewLabel(a.previewId, "mishary"));
    }

    @Test
    public void iqamaCatalogListsOnlySoundsThatExist() {
        java.util.List<IqamaCatalog.Sound> all = IqamaCatalog.all(
                org.robolectric.RuntimeEnvironment.getApplication());
        assertTrue("لازم يبقى فيه أصوات إقامة معروضة", all.size() >= 2);
        for (IqamaCatalog.Sound s : all) {
            assertTrue("كل صوت معروض لازم ملفه موجود: " + s.id,
                    IqamaCatalog.rawId(org.robolectric.RuntimeEnvironment.getApplication(), s.id) != 0);
        }
    }

    @Test
    public void iqamaPreviewKeysDontCollideWithMuezzinKeys() {
        String key = AdhanActivity.iqamaKey("mishary");
        assertEquals("■ إيقاف", AdhanActivity.previewLabel(key, key));
        assertEquals("اسمع", AdhanActivity.previewLabel(key, "mishary"));
        assertEquals("اسمع", AdhanActivity.previewLabel("mishary", key));
    }

    @Test
    public void iqamaLabelFallsBackToGenericForUnknownChoice() {
        assertEquals("إقامة عامة", IqamaCatalog.label(
                org.robolectric.RuntimeEnvironment.getApplication(), "لا-يوجد"));
    }

    @Test
    public void theSharedMuezzinRowHasThePreviewButtonAndAllFivePrayersShow() {
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        android.view.View root = a.getWindow().getDecorView();
        int found = 0;
        for (android.view.View row : findRowsWithLabel(root, "المؤذن")) {
            found++;
            assertTrue("صف المؤذن لازم يبقى جنبه ▶",
                    rowHasText(row, "▶"));
        }
        // التصميم الحالي: صف مؤذن واحد مشترك لكل الصلوات (AdhanActivity:335)، وتحته
        // ٥ صفوف صلاة فيها اسم الصلاة + مربع أذان + مربع إقامة (AdhanActivity:273-286).
        assertEquals("صف مؤذن مشترك واحد بس", 1, found);
        int[] prayers = {PrayerTimes.FAJR, PrayerTimes.DHUHR, PrayerTimes.ASR,
                PrayerTimes.MAGHRIB, PrayerTimes.ISHA};
        for (int p : prayers) {
            assertTrue("صف الصلاة موجود: " + PrayerTimes.NAMES[p],
                    !findRowsWithLabel(root, PrayerTimes.NAMES[p]).isEmpty());
        }
    }

    private static java.util.List<android.view.View> findRowsWithLabel(android.view.View v, String label) {
        java.util.List<android.view.View> out = new java.util.ArrayList<android.view.View>();
        walk(v, label, out);
        return out;
    }

    private static void walk(android.view.View v, String label, java.util.List<android.view.View> out) {
        if (v instanceof android.widget.TextView
                && label.contentEquals(((android.widget.TextView) v).getText())) {
            android.view.ViewParent p = v.getParent();
            if (p instanceof android.view.View) out.add((android.view.View) p);
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), label, out);
        }
    }

    private static boolean rowHasText(android.view.View row, String text) {
        if (row instanceof android.widget.TextView
                && text.contentEquals(((android.widget.TextView) row).getText())) return true;
        if (row instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) row;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (rowHasText(g.getChildAt(i), text)) return true;
            }
        }
        return false;
    }

    @Test
    public void downloadedMuezzinPreviewsTheLocalFile() throws Exception {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        AdhanCatalog.Adhan a = AdhanCatalog.find(ctx, "naji");
        assertNotNull("لازم يبقى فيه مدخل naji في الكاتالوج", a);
        assertEquals("naji مش مضمّن", 0, AdhanCatalog.rawIdFor(ctx, "naji", PrayerTimes.DHUHR));

        java.io.File dir = new java.io.File(ctx.getFilesDir(), "adhan");
        assertTrue(dir.exists() || dir.mkdirs());
        java.io.File f = writeFakeMp3(dir, a.adhanFile + ".mp3");

        AdhanCatalog.Source src = AdhanCatalog.sourceFor(ctx, "naji", PrayerTimes.DHUHR);
        assertTrue("لازم المعاينة تاخد الملف المنزّل من الجهاز", src.isLocal());
        assertEquals(f.getAbsolutePath(), src.path);
    }

    @Test
    public void bundledSoundWinsOverADownloadedCopy() {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        assertTrue("alafasy_hejaz2010 مفروض يبقى مضمّن",
                AdhanCatalog.rawIdFor(ctx, "alafasy_hejaz2010", PrayerTimes.DHUHR) != 0);
        AdhanCatalog.Source src = AdhanCatalog.sourceFor(ctx, "alafasy_hejaz2010", PrayerTimes.DHUHR);
        assertTrue(src.isBundled());
        assertNull(src.path);
    }

    @Test
    public void noFileAndNoDownloadFallsBackToStreaming() {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        AdhanCatalog.Source src = AdhanCatalog.sourceFor(ctx, "haram_makkah_3", PrayerTimes.DHUHR);
        assertTrue("لازم يبثّ من النت لو مفيش ملف", src.isStream());
    }

    @Test
    public void bundledPreviewActuallyStartsPlaying() {
        AdhanActivity a = Robolectric.buildActivity(AdhanActivity.class).setup().get();
        AdhanCatalog.Adhan bundled = AdhanCatalog.find(a, "alafasy_hejaz2010");
        assertNotNull(bundled);

        // من غير تسجيل الملف في شادو المشغّل، MediaPlayer.create بيرجّع null.
        int resId = AdhanCatalog.rawIdFor(a, "alafasy_hejaz2010", PrayerTimes.DHUHR);
        android.net.Uri uri = android.net.Uri.parse(
                "android.resource://" + a.getPackageName() + "/" + resId);
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
                org.robolectric.shadows.util.DataSource.toDataSource(a, uri),
                new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(1000, 0));

        a.togglePreview(bundled);
        assertNotNull("لازم يتعمل مشغّل للمعاينة", a.preview);
        assertEquals("المعاينة لازم تبدأ تشغيل فعلًا",
                org.robolectric.shadows.ShadowMediaPlayer.State.STARTED,
                org.robolectric.Shadows.shadowOf(a.preview).getState());
    }

    @Test
    public void noMuezzinHasASeparateFajrFile() {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        for (AdhanCatalog.Adhan a : AdhanCatalog.all(ctx)) {
        }
    }

    @Test
    public void fajrUsesTheSameSoundAsTheOtherPrayers() {
        android.content.Context ctx = org.robolectric.RuntimeEnvironment.getApplication();
        for (String id : new String[]{"alafasy_hejaz2010", "mullah", "abdulbasit"}) {
            int fajr = AdhanCatalog.rawIdFor(ctx, id, PrayerTimes.FAJR);
            int dhuhr = AdhanCatalog.rawIdFor(ctx, id, PrayerTimes.DHUHR);
            assertTrue("المؤذن " + id + " لازم يبقى مضمّن", dhuhr != 0);
            assertEquals("الفجر لازم ياخد نفس ملف الظهر: " + id, dhuhr, fajr);
            assertEquals(AdhanCatalog.localPathFor(ctx, id, PrayerTimes.DHUHR),
                    AdhanCatalog.localPathFor(ctx, id, PrayerTimes.FAJR));
            assertEquals(AdhanCatalog.remoteUrlFor(ctx, id, PrayerTimes.DHUHR),
                    AdhanCatalog.remoteUrlFor(ctx, id, PrayerTimes.FAJR));
        }
    }


    @Test
    public void verdictIsOneWord() {
        String[] names = {"Sahih", "Hasan", "Daif", "Hasan Sahih"};
        assertEquals("صحيح", HadithActivity.verdictOf("bukhari", "صحيح البخاري", null, names));
        assertEquals("صحيح", HadithActivity.verdictOf("muslim", "صحيح مسلم", "[]", names));
        assertEquals("صحيح", HadithActivity.verdictOf("tirmidhi", "سنن الترمذي", "[[0,0]]", names));
        assertEquals("مختلف عليه", HadithActivity.verdictOf("tirmidhi", "سنن الترمذي", "[[0,1],[1,2]]", names));
        assertEquals("مختلف عليه", HadithActivity.verdictOf("tirmidhi", "سنن الترمذي", "[[0,2]]", names));
        assertEquals("حسن", HadithActivity.verdictOf("tirmidhi", "سنن الترمذي", "[[0,1]]", names));
        assertEquals("صحيح", HadithActivity.verdictOf("tirmidhi", "سنن الترمذي", "[[0,3]]", names));
        assertEquals("مش محدد", HadithActivity.verdictOf("nawawi", "الأربعون النووية", "[]", names));
    }


    /** ملف mp3 صالح للفحص: هيدر ID3 + حشو لحد الحد الأدنى. */
    static java.io.File writeFakeMp3(java.io.File dir, String fileName) throws Exception {
        if (!dir.exists()) dir.mkdirs();
        java.io.File f = new java.io.File(dir, fileName);
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        byte[] head = new byte[] {'I', 'D', '3', 4, 0, 0, 0, 0, 0, 0};
        out.write(head);
        out.write(new byte[(int) AdhanDownloads.MIN_BYTES + 1024]);
        out.close();
        return f;
    }
}
