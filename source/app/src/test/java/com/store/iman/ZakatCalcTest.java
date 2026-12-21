package com.store.iman;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** أرقام الزكاة نفسها: النصاب، الصافي، النسبة، والتقريب لفوق. */
public class ZakatCalcTest {

    private static final double EPS = 0.001;

    @Test
    public void belowNisabMeansNoZakat() {
        // فضة بـ٤٠ للجرام → النصاب ٥٩٥ × ٤٠ = ٢٣٨٠٠
        ZakatCalc.Result r = ZakatCalc.compute(20000, 0, 0, 0, 0, 40, 0, ZakatCalc.Basis.SILVER);
        assertTrue(r.nisabKnown);
        assertEquals(23800, r.nisab, EPS);
        assertFalse("أقل من النصاب", r.due);
        assertEquals(0, r.zakat, EPS);
        assertNull(r.problem);
    }

    @Test
    public void reachingNisabGivesTwoAndHalfPercentRoundedUp() {
        ZakatCalc.Result r = ZakatCalc.compute(100000, 0, 0, 0, 0, 40, 0, ZakatCalc.Basis.SILVER);
        assertTrue(r.due);
        assertEquals(2500, r.zakat, EPS);

        // ١٠٠١ جنيه → ٢٥٫٠٢٥ → ٢٦ (لفوق مش لتحت)
        ZakatCalc.Result r2 = ZakatCalc.compute(24000, 0, 0, 0, 0, 40, 0, ZakatCalc.Basis.SILVER);
        assertEquals(24000, r2.total, EPS);
        assertEquals(600, r2.zakat, EPS);
        ZakatCalc.Result r3 = ZakatCalc.compute(23801, 0, 0, 0, 0, 40, 0, ZakatCalc.Basis.SILVER);
        assertEquals(596, r3.zakat, EPS); // ٥٩٥٫٠٢٥ → ٥٩٦
    }

    @Test
    public void goldIsValuedByWeightTimesPrice() {
        // ٥٠ جرام ذهب × ٤٠٠٠ = ٢٠٠٠٠٠، والنصاب بالذهب ٨٥ × ٤٠٠٠ = ٣٤٠٠٠٠
        ZakatCalc.Result r = ZakatCalc.compute(0, 0, 50, 4000, 0, 0, 0, ZakatCalc.Basis.GOLD);
        assertEquals(200000, r.goldValue, EPS);
        assertEquals(340000, r.nisab, EPS);
        assertFalse("٥٠ جرام مش نصاب", r.due);

        ZakatCalc.Result r2 = ZakatCalc.compute(0, 0, 85, 4000, 0, 0, 0, ZakatCalc.Basis.GOLD);
        assertTrue("٨٥ جرام نصاب", r2.due);
        assertEquals(8500, r2.zakat, EPS); // ٣٤٠٠٠٠ × ٢٫٥٪
    }

    @Test
    public void silverBasisIsLowerThanGoldBasis() {
        double gold = 4000, silver = 40;
        ZakatCalc.Result g = ZakatCalc.compute(50000, 0, 0, gold, 0, silver, 0, ZakatCalc.Basis.GOLD);
        ZakatCalc.Result s = ZakatCalc.compute(50000, 0, 0, gold, 0, silver, 0, ZakatCalc.Basis.SILVER);
        assertEquals(340000, g.nisab, EPS);
        assertEquals(23800, s.nisab, EPS);
        assertFalse("بالذهب مش واجبة", g.due);
        assertTrue("بالفضة واجبة", s.due);
    }

    @Test
    public void receivablesAddAndDueDebtsSubtract() {
        ZakatCalc.Result r = ZakatCalc.compute(30000, 20000, 0, 0, 0, 40, 25000, ZakatCalc.Basis.SILVER);
        assertEquals(25000, r.total, EPS); // ٣٠+٢٠−٢٥
        assertTrue(r.due);
        assertEquals(625, r.zakat, EPS);
    }

    @Test
    public void debtsBiggerThanWealthExplainsItself() {
        ZakatCalc.Result r = ZakatCalc.compute(10000, 0, 0, 0, 0, 40, 30000, ZakatCalc.Basis.SILVER);
        assertFalse(r.due);
        assertEquals(0, r.zakat, EPS);
        assertNotNull("فيه سبب واضح", r.problem);
        assertTrue(r.problem, r.problem.contains("الديون"));
    }

    @Test
    public void missingPriceSaysWhatToType() {
        ZakatCalc.Result r = ZakatCalc.compute(100000, 0, 0, 0, 0, 0, 0, ZakatCalc.Basis.SILVER);
        assertFalse(r.nisabKnown);
        assertFalse(r.due);
        assertTrue(r.problem, r.problem.contains("سعر جرام الفضة"));

        ZakatCalc.Result g = ZakatCalc.compute(100000, 0, 0, 0, 0, 40, 0, ZakatCalc.Basis.GOLD);
        assertFalse(g.nisabKnown);
        assertTrue(g.problem, g.problem.contains("سعر جرام الذهب"));
    }
}
