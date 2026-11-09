package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The native frame copy's answer, as jni_frame.cpp and jni_kegs.c pack it. */
class FrameCopyTest {
    private val size = FrameSize(704, 462)

    @Test
    fun aCopiedFrameSaysItsSize() {
        val copy = FrameCopy((704 shl 16) or 462)
        assertTrue(copy.copied)
        assertFalse(copy.wrongSize)
        assertEquals(size, copy.size)
        assertEquals(FrameCopy.copied(size), copy)
    }

    @Test
    fun aWrongSizedBitmapSaysTheFramesSize() {
        val copy = FrameCopy(-((704 shl 16) or 462))
        assertTrue(copy.wrongSize)
        assertFalse(copy.copied)
        assertEquals(size, copy.size)
        assertEquals(FrameCopy.wrongSize(size), copy)
    }

    @Test
    fun noFrameIsNeither() {
        assertFalse(FrameCopy.NONE.copied)
        assertFalse(FrameCopy.NONE.wrongSize)
        assertNull(FrameCopy.NONE.size)
    }
}
