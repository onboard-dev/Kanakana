package me.zssu.ime.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class GuideGeometryTest {
    @Test fun practiceLettersSitInsideTheKeyOnEachSide() {
        val key = GuideGeometry.Box(100f, 300f, 200f, 400f) // 100 x 100, centre (150, 350)
        assertEquals(GuideGeometry.Offset(150f, 320f), GuideGeometry.practiceCenter(key, FlickDirection.UP))
        assertEquals(GuideGeometry.Offset(150f, 380f), GuideGeometry.practiceCenter(key, FlickDirection.DOWN))
        assertEquals(GuideGeometry.Offset(120f, 350f), GuideGeometry.practiceCenter(key, FlickDirection.LEFT))
        assertEquals(GuideGeometry.Offset(180f, 350f), GuideGeometry.practiceCenter(key, FlickDirection.RIGHT))
        assertEquals(GuideGeometry.Offset(150f, 350f), GuideGeometry.practiceCenter(key, FlickDirection.CENTER))
    }

    @Test fun neighboringCellsFollowTheActualKeyPitch() {
        assertEquals(GuideGeometry.Offset(0f, 0f), GuideGeometry.offset(FlickDirection.CENTER, 96f, 76f, 2f))
        assertEquals(GuideGeometry.Offset(-100f, 0f), GuideGeometry.offset(FlickDirection.LEFT, 96f, 76f, 2f))
        assertEquals(GuideGeometry.Offset(100f, 0f), GuideGeometry.offset(FlickDirection.RIGHT, 96f, 76f, 2f))
        assertEquals(GuideGeometry.Offset(0f, -80f), GuideGeometry.offset(FlickDirection.UP, 96f, 76f, 2f))
        assertEquals(GuideGeometry.Offset(0f, 80f), GuideGeometry.offset(FlickDirection.DOWN, 96f, 76f, 2f))
    }
}
