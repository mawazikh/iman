package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * تسلسل رقم الآية اللي بيوصل لشاشة المصحف أثناء التلاوة.
 *
 * السؤال: هل الشاشة بتستقبل ١،٢،٣،٤… (سليم) ولا ١،٣،٥،٧… (بتنطّ آية)؟
 * المعادلة اللي بيستخدمها الخدمة: ayahNo = firstAyah + index - prepend،
 * حيث prepend = ١ لو في ملف بسملة منفصل في أول الطابور (العنصر ٠).
 * الاختبار بيمشي على نفس الطابور اللي بيتبني لصفحة ٧٧: بسملة + الآيات ١..٦.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PlaybackIndexSequenceTest {

    /** يمشي الطابور زي advance() بالظبط ويرجّع أرقام الآيات اللي الشاشة بتستقبلها. */
    private static List<Integer> walk(int firstAyah, int prepend, int urlsSize, int endAyah) {
        List<Integer> out = new ArrayList<Integer>();
        int index = 0;
        for (int step = 0; step < 10; step++) {
            int ayahNo = firstAyah + index - prepend;   // نفس سطر onPrepared
            out.add(ayahNo);
            int kind = QuranPlaybackService.stepKind(index, urlsSize, 4, ayahNo, 4, endAyah, true);
            System.out.println("SEQ step=" + step + " index=" + index
                    + " ayahNo=" + ayahNo + " kind=" + kind);
            if (kind != QuranPlaybackService.STEP_ADVANCE) break;
            index++;
        }
        return out;
    }

    @Test
    public void withBasmalaPrependTheAyahsAreConsecutive() {
        // صفحة ٧٧: بسملة + ٦ آيات (٤:١ … ٤:٦)
        List<Integer> seq = walk(1, 1, 7, 6);
        System.out.println("SEQ withBasmala=" + seq);
        // العنصر ٠ هو ملف البسملة: مش آية، فبيطلع ٠ (ومفيش تظليل ليه).
        assertEquals(Integer.valueOf(0), seq.get(0));
        List<Integer> ayahs = seq.subList(1, seq.size());
        for (int i = 1; i < ayahs.size(); i++) {
            assertEquals("الآية بعد " + ayahs.get(i - 1) + " مش اللي بعدها: " + ayahs,
                    ayahs.get(i - 1) + 1, (int) ayahs.get(i));
        }
        assertTrue("التسلسل قصير: " + ayahs, ayahs.size() >= 6);
    }

    @Test
    public void withoutBasmalaTheAyahsAreConsecutive() {
        List<Integer> seq = walk(1, 0, 6, 6);
        System.out.println("SEQ withoutBasmala=" + seq);
        for (int i = 1; i < seq.size(); i++) {
            assertEquals("الآية بعد " + seq.get(i - 1) + " مش اللي بعدها: " + seq,
                    seq.get(i - 1) + 1, (int) seq.get(i));
        }
    }
}
