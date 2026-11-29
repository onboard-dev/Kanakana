package me.zssu.ime.keyboard

/** Positions a neighbouring flick cell using the same pitch as the key layout. */
internal object GuideGeometry {
    data class Offset(val x: Float, val y: Float)
    /** A plain rectangle, so the geometry can be tested without Android's RectF. */
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
    }

    /** Practice mode letters are this fraction of the key's own letter size ("a little smaller"). */
    const val PRACTICE_SCALE = 0.6f

    /** How far from the key edge the centre of a practice letter sits, as a fraction of the key's size. */
    const val PRACTICE_INSET = 0.2f

    /**
     * Where the practice letter for [direction] is centred on a key: up and down on the vertical
     * axis, left and right on the horizontal one, each [PRACTICE_INSET] in from the matching edge.
     * [FlickDirection.CENTER] is the key's centre.
     */
    fun practiceCenter(key: Box, direction: FlickDirection): Offset {
        val cx = (key.left + key.right) / 2f
        val cy = (key.top + key.bottom) / 2f
        return when (direction) {
            FlickDirection.UP -> Offset(cx, key.top + key.height * PRACTICE_INSET)
            FlickDirection.DOWN -> Offset(cx, key.bottom - key.height * PRACTICE_INSET)
            FlickDirection.LEFT -> Offset(key.left + key.width * PRACTICE_INSET, cy)
            FlickDirection.RIGHT -> Offset(key.right - key.width * PRACTICE_INSET, cy)
            FlickDirection.CENTER -> Offset(cx, cy)
        }
    }

    fun offset(direction: FlickDirection, keyWidth: Float, keyHeight: Float, gap: Float): Offset {
        val pitchX = keyWidth + 2f * gap.coerceAtLeast(0f)
        val pitchY = keyHeight + 2f * gap.coerceAtLeast(0f)
        return when (direction) {
            FlickDirection.LEFT -> Offset(-pitchX, 0f)
            FlickDirection.RIGHT -> Offset(pitchX, 0f)
            FlickDirection.UP -> Offset(0f, -pitchY)
            FlickDirection.DOWN -> Offset(0f, pitchY)
            FlickDirection.CENTER -> Offset(0f, 0f)
        }
    }
}
