package com.antigravity.note.inkengine.canvas

import org.junit.Assert.assertEquals
import org.junit.Test

class NotebookTransformTest {

    @Test
    fun a4DimensionsFollowIsoRatio() {
        assertEquals(2100f, PaperBackgroundRenderer.A4_WIDTH, 0.01f)
        assertEquals(2970f, PaperBackgroundRenderer.A4_HEIGHT, 0.01f)
    }

    @Test
    fun canvasTransformPermitsA4FitZoomOutScale() {
        val transform = CanvasTransform()
        transform.setTransform(0.35f, 120f, 40f)
        assertEquals(0.35f, transform.scale, 0.001f)

        transform.setTransform(0.10f, 0f, 0f)
        assertEquals(transform.minScale, transform.scale, 0.001f)
        assertEquals(0.25f, transform.minScale, 0.001f)
    }
}
