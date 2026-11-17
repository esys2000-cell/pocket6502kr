package com.rainbowdev.pocket.core

/**
 * The size of the frames an engine draws, in pixels. Their shape on screen
 * is the [PictureShape]'s: a machine's pixels needn't be square.
 */
data class FrameSize(val width: Int, val height: Int)
