package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.store.iman.sched.AlarmKind;
import com.store.iman.sched.AlarmPolicy;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** موثوقية الأذان: نافذة التأخير، خطوة الحماية على Honor، ومفتاح الحراسة. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AdhanReliabilityTest {

    /**
     * قرار المالك (v4.1): الأذان ٦٠ ثانية بس، والإقامة/الشروق/السحور ١٠ دقايق.
     * (كان الأذان ١٠ دقايق كمان قبل القرار ده.)
     */
    @Test
    public void adhanWindowIsTenMinutesNow() {
        // قرار المالك ٢٩ ديسمبر: الأذان بقى مسموع ١٠ دقايق زي الإقامة، لأن أول منبه
        // بعد سكون طويل بيتأخر من النظام، والسكوت أسوأ من التأخير المسجّل.
        assertEquals("نافذة الأذان ١٠ دقايق", 10L * 60_000L,
                AlarmPolicy.latePlayWindowMs(AlarmKind.ADHAN));
        assertEquals("الإقامة ١٠ دقايق", AlarmPolicy.ADHAN_LATE_MS,
                AlarmPolicy.latePlayWindowMs(AlarmKind.IQAMA));
        for (AlarmKind k : new AlarmKind[]{AlarmKind.IQAMA, AlarmKind.SUNRISE, AlarmKind.SUHOOR}) {
            assertEquals(k + " نافذته ١٠ دقايق", AlarmPolicy.ADHAN_LATE_MS,
                    AlarmPolicy.latePlayWindowMs(k));
        }
        // تأخير ٤٥ ثانية جوه نافذة الأذان
        assertEquals("٤٥ ثانية لسه بتضرب", AlarmPolicy.Decision.FIRE,
                AlarmPolicy.decide(AlarmKind.ADHAN, 1_000_000L, 1_045_000L));
        assertEquals("٤٥ ثانية لسه بتضرب — إقامة", AlarmPolicy.Decision.FIRE,
                AlarmPolicy.decide(AlarmKind.IQAMA, 1_000_000L, 1_045_000L));
        // أذان بعد ٦٠ ثانية = فات
        // النافذة بقت ١٠ دقايق: ٦١ ثانية جوه النافذة، فبيشتغل متأخر مش فايت.
        assertEquals("٦١ ثانية لسه بتضرب", AlarmPolicy.Decision.FIRE,
                AlarmPolicy.decide(AlarmKind.ADHAN, 1_000_000L, 1_061_000L));
        // وإقامة بعد ٦٠ لسه بتضرب
        assertEquals("٦١ ثانية إقامة لسه بتضرب", AlarmPolicy.Decision.FIRE,
                AlarmPolicy.decide(AlarmKind.IQAMA, 1_000_000L, 1_061_000L));
        // وفوق ١٠ دقايق فات للكل
        assertEquals("١١ دقيقة فات", AlarmPolicy.Decision.MISS,
                AlarmPolicy.decide(AlarmKind.ADHAN, 1_000_000L, 1_660_000L));
        // التذكيرات الصامتة زي ما هي
        assertEquals("التذكيرات على نافذتها القديمة", AlarmPolicy.AUDIBLE_GRACE_MS,
                AlarmPolicy.latePlayWindowMs(AlarmKind.ADHKAR));
        System.out.println("LATE|adhan=" + AlarmPolicy.latePlayWindowMs(AlarmKind.ADHAN)
                + "|reminder=" + AlarmPolicy.latePlayWindowMs(AlarmKind.ADHKAR));
    }

    /** على Honor الخطوة بتتطلب، وبعد ما تتسجّل ما تتطلبش تاني. */
    @Test
    public void honorGetsTheOemStepOnce() {
        Context c = RuntimeEnvironment.getApplication();
        {
            c.getSharedPreferences(PermsFlow.PREFS, Context.MODE_PRIVATE).edit()
                    .remove(PermsFlow.KEY_OEM_DONE).commit();
            assertTrue("الجهاز محتاج الخطوة", PermsFlow.oemNeedsStepFor("HONOR"));
            assertEquals("جهاز تاني مش محتاجها", false, PermsFlow.oemNeedsStepFor("Google"));
            // على جهاز مش من القايمة: الخطوة مش مطلوبة، فـhasOem بترجّع true.
            assertEquals("جهاز مش محتاج — مفيش طلب", true, PermsFlow.hasOem(c));
            c.getSharedPreferences(PermsFlow.PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(PermsFlow.KEY_OEM_DONE, true).commit();
            assertEquals("بعد العرض مفيش طلب تاني", true, PermsFlow.hasOem(c));
            // خطوة الحماية آخر الترتيب
            assertEquals(PermsFlow.STEP_OEM, PermsFlow.ORDER[PermsFlow.ORDER.length - 1]);
        }
    }

}
