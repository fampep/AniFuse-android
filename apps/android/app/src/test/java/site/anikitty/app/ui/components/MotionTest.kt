// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test
    fun zeroScaleMeansStill() {
        assertFalse(Motion.animationsAllowed(0f))
    }

    @Test
    fun negativeScaleIsAlsoStill() {
        assertFalse(Motion.animationsAllowed(-1f))
    }

    @Test
    fun defaultScaleAnimates() {
        assertTrue(Motion.animationsAllowed(1f))
    }

    @Test
    fun halfScaleStillAnimates() {
        assertTrue(Motion.animationsAllowed(0.5f))
    }
}
