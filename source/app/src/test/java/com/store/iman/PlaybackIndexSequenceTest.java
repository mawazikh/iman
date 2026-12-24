package com.store.iman;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * تسلسل رقم الآية اللي بيوصل لشاشة المصحف أثناء التلاوة.
 *
 * المشكلة اللي المستخدم شافها: التظليل بيمشي على الآية اللي بعد اللي بتتلا (واحد قدّام).
 * السبب كان حساب ayahNo = firstAyah + index - prepend بالطرح: أي اختلاف بين prepend
 * والطابور الحقيقي بيزيح التظليل آية كاملة. دلوقتي الرقم بياخده من خريطة الطابور نفسها
 * (ayahForIndex) — العنصر ٠ في ملف البسملة بيتسجل ٠، وكل آية بتتسجل برقمها.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PlaybackIndexSequenceTest {

    /** اللي الشاشة بتستقبله لكل خطوة، من الخريطة (زي الخدمة بالظبط). */
    private static List<Integer> walk(int[] map, int fallbackFirst, int urlsSize, int endAyah) {
        List<Integer> out = new ArrayList<Integer>();
        int index = 0;
        for (int step = 0; step < 10; step++) {
            int ayahNo = QuranPlaybackService.ayahForIndex(map, index,
                    fallbackFirst + index);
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
    public void pageWithSeparateBasmalaEmitsZeroThenOneTwoThree() {
        // صفحة ٧٧: بسملة منفصلة + الآيات ٤:١ … ٤:٦
        int[] map = new int[]{0, 1, 2, 3, 4, 5, 6};
        List<Integer> seq = walk(map, 1, map.length, 6);
        System.out.println("SEQ withBasmala=" + seq);
        assertEquals("البسملة مش آية: لازم ٠", Integer.valueOf(0), seq.get(0));
        for (int i = 1; i < seq.size(); i++) {
            assertEquals("الآية اللي وصلت للشاشة بعد " + seq.get(i - 1) + ": " + seq,
                    seq.get(i - 1) + 1, (int) seq.get(i));
        }
        assertEquals(Integer.valueOf(6), seq.get(seq.size() - 1));
    }

    @Test
    public void pageWithoutBasmalaEmitsOneTwoThree() {
        int[] map = new int[]{1, 2, 3, 4, 5, 6};
        List<Integer> seq = walk(map, 1, map.length, 6);
        System.out.println("SEQ withoutBasmala=" + seq);
        assertEquals(Integer.valueOf(1), seq.get(0));
        for (int i = 1; i < seq.size(); i++) {
            assertEquals("الآية اللي وصلت للشاشة بعد " + seq.get(i - 1) + ": " + seq,
                    seq.get(i - 1) + 1, (int) seq.get(i));
        }
    }

    @Test
    public void startingMidSurahKeepsTheRealAyahNumbers() {
        // تشغيل من ٤:٥ لحد ٤:٩ — مفيش بسملة، والأرقام تفضل أرقام السورة نفسها.
        int[] map = new int[]{5, 6, 7, 8, 9};
        List<Integer> seq = walk(map, 5, map.length, 9);
        System.out.println("SEQ midSurah=" + seq);
        assertEquals(java.util.Arrays.asList(5, 6, 7, 8, 9), seq);
    }
}
