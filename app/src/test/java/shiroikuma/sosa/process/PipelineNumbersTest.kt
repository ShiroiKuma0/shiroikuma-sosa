package shiroikuma.sosa.process

import org.json.JSONArray
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PipelineNumbersTest {
    @Test fun aCurveIsFoundAgainFromItsPoints() {
        val x = DoubleArray(40) { 1000.0 + 50 * it }
        val fit = Num.polyfit(x, DoubleArray(40) { 3e-5 * x[it] * x[it] - 0.2 * x[it] + 700 }, 2)
        for (v in listOf(1000.0, 2222.0, 2950.0)) assertEquals(3e-5 * v * v - 0.2 * v + 700, fit.at(v), 1e-6)
        assertEquals(fit.at(1500.0) + 4, fit.plus(4.0).at(1500.0), 1e-9)
    }

    @Test fun aFitLeavesOutThePointsFarOff() {
        val x = DoubleArray(100) { it.toDouble() }
        val y = DoubleArray(100) { 2 * x[it] + 5 + if (it == 50) 40.0 else 0.0 }
        assertEquals(65.0, Num.robustFit(x, y, 1).at(30.0), 1e-6)
        assertTrue(Num.polyfit(x, y, 1).at(30.0) > 65.2)
    }

    @Test fun theEnvelopeOfARimRunsAcrossItsBites() {
        // a lower rim at 1000 that a finger bites into by 80 between the columns 40 and 60, and that is a little uneven elsewhere
        val rim = IntArray(101) { if (it in 40..60) 920 else 1000 - it % 3 }
        val xs = (0..100 step 4).toList()
        val out = Num.envelope(xs, rim, 1)
        for ((i, x) in xs.withIndex()) { assertTrue(out[i] >= rim[x] - 1e-9); assertTrue(out[i] <= 1000.0 + 1e-9) }
        assertEquals(1000.0, out[xs.indexOf(48)], 2.5)
        // an upper rim is the same upside down
        val top = IntArray(101) { if (it in 40..60) 180 else 100 + it % 3 }
        val up = Num.envelope(xs, top, -1)
        for ((i, x) in xs.withIndex()) assertTrue(up[i] <= top[x] + 1e-9)
        assertEquals(100.0, up[xs.indexOf(48)], 2.5)
    }

    @Test fun percentilesAreNumPys() {
        assertEquals(2.5, Num.median(doubleArrayOf(4.0, 1.0, 3.0, 2.0)), 1e-12)
        assertEquals(3.7, Num.percentile(doubleArrayOf(1.0, 2.0, 3.0, 4.0), 90.0), 1e-12)
        val hist = IntArray(256); hist[10] = 2; hist[20] = 1; hist[30] = 1      // 10, 10, 20, 30
        assertEquals(15.0, Num.percentile(hist, 50.0), 1e-12)
        assertEquals(Num.percentile(doubleArrayOf(10.0, 10.0, 20.0, 30.0), 85.0), Num.percentile(hist, 85.0), 1e-12)
        assertEquals(-2, Num.round(-2.5)); assertEquals(4, Num.round(3.5))
    }

    @Test fun leastSquaresWeighsItsRows() {
        val a = arrayOf(doubleArrayOf(1.0), doubleArrayOf(1.0))
        assertEquals(2.0, Num.lstsq(a, doubleArrayOf(1.0, 3.0))[0], 1e-9)
        assertEquals(2.8, Num.lstsq(a, doubleArrayOf(1.0, 3.0), doubleArrayOf(1.0, 3.0))[0], 1e-9)      // weights count squared
    }

    @Test fun theRecordsComeBackAsWritten() {
        val page = PageRecord("L", intArrayOf(1, 2, 3, 4), 0.02, colour = false, local = true, done = true, page = intArrayOf(5, 6, 700, 900), box = intArrayOf(50, 60, 600, 800),
            scale = 0.4, trim = intArrayOf(3, 300), bottomKind = "number", bottomRow = 280, file = "0001_L.png", cut = intArrayOf(40, 50, 610, 810), kept = intArrayOf(50, 60, 600, 780), how = Cut.TIGHT, leftOut = true)
        val shot = ShotRecord("0001.jpg", 77, true, DoubleArray(8) { it * 10.0 }, 3000, 2000, 1490, listOf(page, PageRecord("R", intArrayOf(9, 9, 9, 9), 0.5, error = "x")))
        val back = RecordsJson.decode(JSONArray(RecordsJson.encode(listOf(shot, ShotRecord("0002.jpg", 78, false))).toString()))
        assertEquals(2, back.size); assertEquals("0001", back[0].name); assertTrue(back[0].found); assertTrue(!back[1].found)
        assertArrayEquals(shot.quad, back[0].quad, 0.0); assertEquals(1490, back[0].fold)
        val p = back[0].pages[0]
        assertArrayEquals(page.cut, p.cut); assertArrayEquals(page.kept, p.kept); assertArrayEquals(page.trim, p.trim); assertArrayEquals(page.box, p.box)
        assertEquals("number", p.bottomKind); assertEquals(280, p.bottomRow); assertEquals("", p.topKind); assertTrue(p.leftOut && p.done)
        assertEquals(null, back[0].pages[1].cut); assertEquals("x", back[0].pages[1].error)
    }

    @Test fun aRecordThatNamesAPathIsNotTrusted() {
        assertTrue(RecordsJson.decode(JSONArray("""[{"shot":"../x.jpg","time":1,"found":false}]""")).isEmpty())
    }
}
