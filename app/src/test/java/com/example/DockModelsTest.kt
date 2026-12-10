package com.example

import com.example.model.DockAnimationPreset
import com.example.model.DockAppInfo
import com.example.model.DockPosition
import com.example.model.LandscapeDockMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockModelsTest {

    @Test
    fun `personal app key stays plain package name for backwards compatibility`() {
        val personal = DockAppInfo(
            packageName = "com.google.android.gm",
            label = "Gmail",
            icon = null,
            userSerialNumber = 0L,
            isWorkProfile = false
        )
        assertEquals("com.google.android.gm", personal.appKey)
    }

    @Test
    fun `work profile app key separates from personal copy of same package`() {
        val personal = DockAppInfo(
            packageName = "com.google.android.gm",
            label = "Gmail",
            icon = null,
            userSerialNumber = 0L,
            isWorkProfile = false
        )
        val work = DockAppInfo(
            packageName = "com.google.android.gm",
            label = "Gmail",
            icon = null,
            userSerialNumber = 10L,
            isWorkProfile = true
        )
        assertEquals("com.google.android.gm@10", work.appKey)
        assertNotEquals(personal.appKey, work.appKey)
    }

    @Test
    fun `dock position keys and sidebar flags round-trip safely`() {
        assertEquals(DockPosition.BOTTOM_HORIZONTAL, DockPosition.fromKey("bottom_horizontal"))
        assertEquals(DockPosition.RIGHT_VERTICAL, DockPosition.fromKey("right_vertical"))
        assertEquals(DockPosition.LEFT_VERTICAL, DockPosition.fromKey("left_vertical"))
        assertEquals(DockPosition.BOTTOM_HORIZONTAL, DockPosition.fromKey("unknown"))

        assertFalse(DockPosition.BOTTOM_HORIZONTAL.isVerticalSidebar)
        assertTrue(DockPosition.RIGHT_VERTICAL.isVerticalSidebar)
        assertTrue(DockPosition.LEFT_VERTICAL.isVerticalSidebar)
    }

    @Test
    fun `animation and landscape presets default safely on unknown keys`() {
        assertEquals(DockAnimationPreset.FLUID_WAVE, DockAnimationPreset.fromKey(null))
        assertEquals(DockAnimationPreset.SPRING_BOUNCE, DockAnimationPreset.fromKey("spring_bounce"))
        assertEquals(LandscapeDockMode.AUTO_HIDE, LandscapeDockMode.fromKey("invalid"))
        assertEquals(LandscapeDockMode.AUTO_HIDE, LandscapeDockMode.fromKey("auto_hide"))
        assertEquals(LandscapeDockMode.AUTO_TUCK, LandscapeDockMode.fromKey("auto_tuck"))
    }
}
