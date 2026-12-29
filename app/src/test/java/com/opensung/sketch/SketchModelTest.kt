package com.opensung.sketch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SketchModelTest {

    @Test fun interpolationConnectsDistantSamples() {
        val a = SketchPoint(0.1f, 0.1f, 0.2f, 0f)
        val b = SketchPoint(0.9f, 0.1f, 0.9f, 0f)
        val pts = SketchMath.interpolate(a, b, 1000f, 600f)
        assertTrue(pts.size > 10)
        assertEquals(b.nx, pts.last().nx, 0.0001f)
        assertEquals(b.pressure, pts.last().pressure, 0.0001f)
        for (i in 1 until pts.size) {
            assertTrue(pts[i].pressure >= pts[i - 1].pressure - 0.0001f)
            assertTrue(pts[i].nx >= pts[i - 1].nx - 0.0001f)
        }
    }

    @Test fun closeSamplesAreNotInterpolated() {
        val a = SketchPoint(0.5f, 0.5f, 0.5f)
        val b = SketchPoint(0.5005f, 0.5f, 0.6f)
        assertEquals(listOf(b), SketchMath.interpolate(a, b, 1000f, 1000f))
    }

    @Test fun pressureChangesWidth() {
        val soft = SketchMath.widthFactor(BrushTool.INK, 0.05f, true)
        val hard = SketchMath.widthFactor(BrushTool.INK, 1f, true)
        assertTrue(hard > soft)
        assertEquals(SketchMath.widthFactor(BrushTool.HIGHLIGHTER, 0.05f, true),
            SketchMath.widthFactor(BrushTool.HIGHLIGHTER, 1f, true))
        assertEquals(
            SketchMath.widthFactor(BrushTool.PENCIL, 0.2f, false),
            SketchMath.widthFactor(BrushTool.PENCIL, 0.9f, false),
        )
    }

    @Test fun calligraphyWidthFollowsDirection() {
        val across = SketchMath.calligraphyFactor(10f, 0f, 0f)
        val down = SketchMath.calligraphyFactor(0f, 10f, 0f)
        val diagonal = SketchMath.calligraphyFactor(10f, 10f, 0f)
        assertTrue(across in 0.2f..1.05f)
        assertTrue(down > across)
        assertTrue(diagonal < across)
        assertTrue(across != down)
    }

    @Test fun jitterStaysInUnitRangeAndIsDeterministic() {
        for (k in 0..20) {
            val v = SketchMath.jitter(0.37f, k)
            assertTrue(v in -1.0001f..1.0001f)
            assertEquals(v, SketchMath.jitter(0.37f, k), 0.000001f)
        }
    }

    @Test fun brushListCoversEraserAndTenMedia() {
        assertEquals(11, BrushTool.entries.size)
        assertEquals(1, BrushTool.entries.count { it.isEraser })
        assertEquals(8, SketchPaper.entries.size)
        assertTrue(SketchPaper.GALAXY.dark)
        assertTrue(!SketchPaper.WHITE.dark)
    }
}
