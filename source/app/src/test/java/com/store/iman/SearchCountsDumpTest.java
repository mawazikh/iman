package com.store.iman;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * تفريغ أرقام البحث لكلمات قصيرة وطويلة — للتشخيص، مش تأكيد سلوك.
 * بيمشي على نفس الكود اللي الشاشة بتستخدمه (QuranData.searchAll) فالأرقام هي
 * اللي المستخدم شايفها بالظبط، وبتتقارن بعدد «الكلمة المستقلة» في نص المصحف.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h640dp-xxhdpi")
public class SearchCountsDumpTest {

    private static final String[] WORDS = {
            "من", "ما", "مع", "في", "لا", "هو",
            "الله", "الصلاة", "الرحمن", "الجنة"
    };

    @Test
    public void dumpCounts() {
        Context ctx = RuntimeEnvironment.getApplication();
        final java.util.concurrent.CountDownLatch latch =
                new java.util.concurrent.CountDownLatch(1);
        QuranData.preload(ctx, new QuranData.Ready() {
            @Override public void onReady(boolean ok) { latch.countDown(); }
        });
        try {
            latch.await(20, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
        QuranData d = QuranData.get();
        StringBuilder sb = new StringBuilder();
        for (String w : WORDS) {
            List<QuranData.Hit> hits = d.searchAll(w);
            sb.append("SEARCH|").append(w).append("|").append(hits.size());
            if (!hits.isEmpty()) {
                QuranData.Hit h = hits.get(0);
                sb.append("|first=").append(h.surah).append(":").append(h.ayah);
            }
            sb.append("\n");
        }
        System.out.println(sb);
    }
}
