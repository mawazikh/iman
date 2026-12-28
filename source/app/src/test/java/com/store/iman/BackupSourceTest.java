package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Looper;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowMediaPlayer;
import org.robolectric.shadows.util.DataSource;

import java.util.List;

/**
 * المصادر البديلة للقراء: القايمة متحققة (verified_live) ومربوطة بكل قارئ بمعرّفه،
 * والروابط بتتحسب لنفس السورة والآية بالظبط، ولو المصدر الأساسي فشل الخدمة بتحوّل
 * للبديل الأول وبعده التاني بنفس القارئ — ومفيش تبديل لقارئ تاني.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class BackupSourceTest {

    private static final String DIR = "/tmp/backup-test/";

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static void idle(int rounds) throws Exception {
        for (int i = 0; i < rounds; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(30);
        }
    }

    private static QuranData load() throws Exception {
        QuranData.preload(ctx(), null);
        for (int i = 0; i < 200 && !QuranData.get().isLoaded(); i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(50);
        }
        assertTrue("الكاتالوج لازم يتحمّل", QuranData.get().isLoaded());
        return QuranData.get();
    }

    private static void media(String url) {
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(ctx(), Uri.parse(url)),
                new ShadowMediaPlayer.MediaInfo(1000, 0));
    }

    /** رقم الآية في المصحف كله — أساس مصدر {globalAyah}. */
    @Test
    public void globalAyahNumberingIsExact() throws Exception {
        QuranData d = load();
        assertEquals("الفاتحة ١:١", 1, d.globalAyah(1, 1));
        assertEquals("البقرة ٢:١", 8, d.globalAyah(2, 1));
        assertEquals("البقرة ٢:٢٥٥ (آية الكرسي)", 262, d.globalAyah(2, 255));
        assertEquals("الكهف ١٨:١", 2141, d.globalAyah(18, 1));
        assertEquals("آخر آية في المصحف ١١٤:٦", 6236, d.globalAyah(114, 6));
    }

    /** كل قارئ عنده بدائل: الأرقام + إن كل رابط بيتحسب لنفس (سورة، آية) من غير { }. */
    @Test
    public void everyReciterBackupResolvesToItsOwnAyah() throws Exception {
        QuranData d = load();
        int withSurah = 0, withAyah = 0, checked = 0, bad = 0;
        StringBuilder firstBad = new StringBuilder();
        int[][] samples = {{1, 1}, {2, 255}, {18, 10}, {55, 1}, {114, 6}};
        for (QuranData.Reciter r : d.allReciters()) {
            if (d.backupCount(r, true) > 0) withSurah++;
            if (d.backupCount(r, false) > 0) withAyah++;
            for (int k = 0; k < d.backupCount(r, false); k++) {
                for (int[] sa : samples) {
                    String u = d.backupUrl(r, sa[0], sa[1], k, false);
                    checked++;
                    if (u == null || u.indexOf('{') >= 0 || !u.startsWith("http")) {
                        bad++;
                        if (firstBad.length() == 0) firstBad.append(r.id).append(" ").append(u);
                    }
                }
            }
            for (int k = 0; k < d.backupCount(r, true); k++) {
                String u = d.backupUrl(r, 50, 1, k, true);
                checked++;
                if (u == null || u.indexOf('{') >= 0 || !u.startsWith("http")) {
                    bad++;
                    if (firstBad.length() == 0) firstBad.append(r.id).append(" سورة ").append(u);
                }
            }
        }
        System.out.println("BACKUPS reciters=" + d.allReciters().length
                + " withSurahBackup=" + withSurah + " withAyahBackup=" + withAyah
                + " urlsChecked=" + checked);
        // الأعداد بتكبر مع الكاتالوج، فالمهم إنها موجودة ومش صفر — والقيمة الحقيقية بتتطبع.
        assertTrue("فيه قراء عندهم بديل سورة كاملة: " + withSurah, withSurah >= 40);
        assertTrue("فيه قراء عندهم بديل آية بآية: " + withAyah, withAyah >= 40);
        assertEquals("روابط مشوهة: " + firstBad, 0, bad);
    }

    /**
     * المحاكاة: المصدر الأساسي بيرمي استثناء (زي مهلة/HTTP/صيغة)، والخدمة لازم تشغّل
     * البديل الأول لنفس القارئ ونفس الآية، ورقم الآية اللي بيتظلل ما يتغيّرش.
     */
    @Test
    public void primaryFailureFallsBackToFirstBackupSameAyah() throws Exception {
        QuranData d = load();
        QuranData.Reciter rec = d.reciter("Alafasy_128kbps");
        String primary = d.audioUrl(rec, 1, 1);
        String backup1 = d.backupUrl(rec, 1, 1, 0, false);
        String backup2 = d.backupUrl(rec, 1, 1, 1, false);
        assertNotNull("فيه بديل أول", backup1);
        assertNotNull("فيه بديل تاني", backup2);
        assertTrue("البديل مختلف عن الأساسي", !backup1.equals(primary));

        QuranPlaybackService.FAIL_URLS_FOR_TEST.add(primary);
        media(backup1);
        media(backup2);
        SourceStats.resetForTest();

        Intent i = new Intent(ctx(), QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_PLAY)
                .putExtra("surah", 1)
                .putExtra("ayah", 1)
                .putExtra("end_surah", 1)
                .putExtra("end_ayah", 7)
                .putExtra("reciter", "Alafasy_128kbps");
        org.robolectric.android.controller.ServiceController<QuranPlaybackService> ctl =
                Robolectric.buildService(QuranPlaybackService.class, i).create();
        QuranPlaybackService svc = ctl.startCommand(0, 0).get();
        idle(40);

        List<String> urls = svc.urlsForTest();
        System.out.println("FALLBACK primary=" + primary);
        System.out.println("FALLBACK urls[0]=" + (urls.isEmpty() ? "-" : urls.get(0)));
        System.out.println("FALLBACK sourceIndex=" + svc.sourceIndexOfForTest(0)
                + " surah=" + QuranPlaybackService.surahNo + " ayah=" + QuranPlaybackService.ayahNo
                + " stats=" + SourceStats.summary());

        assertEquals("العنصر الأول بقى البديل الأول", backup1, urls.get(0));
        assertEquals("مصدر العنصر الأول = بديل رقم ١", 1, svc.sourceIndexOfForTest(0));
        assertEquals("نفس السورة", 1, QuranPlaybackService.surahNo);
        assertEquals("نفس الآية (التظليل ما اتحركش)", 1, QuranPlaybackService.ayahNo);
        assertEquals("المحاولة اتحسبت على الأساسي", 1, SourceStats.get(SourceStats.PRIMARY)[0]);
        assertEquals("المحاولة اتحسبت على البديل", 1, SourceStats.get(
                d.backupLabel(rec, false, 0))[0]);

        // سطر السجل بيقول السبب والمصدر البديل
        String log = AlarmLog.dump(ctx());
        System.out.println("LOG|" + log.replace("\n", " | "));
        assertTrue("السجل فيه سبب الفشل", log.contains("محاكاة فشل المصدر الأساسي"));
        assertTrue("السجل فيه اسم المصدر البديل", log.contains(d.backupLabel(rec, false, 0)));
        QuranPlaybackService.FAIL_URLS_FOR_TEST.clear();
        ctl.destroy();
    }

    /**
     * نفس الفكرة لكن من غير أي تدخّل: المصدر الأساسي مش موجود في بيئة الاختبار،
     * فالخدمة بتاخد استثناء حقيقي من setDataSource وتحوّل للبديل.
     */
    @Test
    public void realPlayerExceptionFallsBackToo() throws Exception {
        QuranData d = load();
        QuranData.Reciter rec = d.reciter("Husary_128kbps");
        String primary = d.audioUrl(rec, 2, 255);
        String backup1 = d.backupUrl(rec, 2, 255, 0, false);
        assertNotNull(backup1);
        media(backup1);
        SourceStats.resetForTest();

        Intent i = new Intent(ctx(), QuranPlaybackService.class)
                .setAction(QuranPlaybackService.ACTION_PLAY)
                .putExtra("surah", 2)
                .putExtra("ayah", 255)
                .putExtra("end_surah", 2)
                .putExtra("end_ayah", 257)
                .putExtra("reciter", "Husary_128kbps");
        org.robolectric.android.controller.ServiceController<QuranPlaybackService> ctl =
                Robolectric.buildService(QuranPlaybackService.class, i).create();
        QuranPlaybackService svc = ctl.startCommand(0, 0).get();
        idle(40);

        List<String> urls = svc.urlsForTest();
        System.out.println("REALFAIL primary=" + primary + " urls[0]=" + (urls.isEmpty() ? "-" : urls.get(0))
                + " ayah=" + QuranPlaybackService.ayahNo + " stats=" + SourceStats.summary());
        assertEquals("العنصر الأول بقى البديل الأول", backup1, urls.get(0));
        assertEquals("نفس الآية", 255, QuranPlaybackService.ayahNo);
        assertEquals("نفس السورة", 2, QuranPlaybackService.surahNo);
        String log = AlarmLog.dump(ctx());
        assertTrue("السجل فيه سطر التحويل للبديل", log.contains(d.backupLabel(rec, false, 0)));
        ctl.destroy();
    }
}
