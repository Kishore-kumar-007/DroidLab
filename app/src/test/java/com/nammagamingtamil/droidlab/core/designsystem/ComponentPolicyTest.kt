package com.nammagamingtamil.droidlab.core.designsystem

import com.nammagamingtamil.droidlab.core.model.modules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentPolicyTest {

    @Test fun touchTargetsAndLayoutBreakpointsMeetPolicy() {
        assertTrue(ComponentPolicy.MIN_TOUCH_TARGET_DP >= 48f)
        assertTrue(ComponentPolicy.SWITCH_ROW_MIN_HEIGHT_DP >= 56f)
        assertEquals(840f, ComponentPolicy.MAX_CONTENT_WIDTH_DP, 0.001f)

        assertEquals(1, ComponentPolicy.columnsForWidth(320f))
        assertEquals(1, ComponentPolicy.columnsForWidth(499f))
        assertEquals(2, ComponentPolicy.columnsForWidth(500f))
        assertEquals(2, ComponentPolicy.columnsForWidth(900f))

        assertFalse(ComponentPolicy.useNavigationRail(599f))
        assertTrue(ComponentPolicy.useNavigationRail(600f))
        assertTrue(ComponentPolicy.useNavigationRail(840f))

        assertEquals(16f, ComponentPolicy.horizontalPagePaddingDp(360f), 0.001f)
        assertEquals(16f, ComponentPolicy.horizontalPagePaddingDp(599f), 0.001f)
        assertEquals(24f, ComponentPolicy.horizontalPagePaddingDp(600f), 0.001f)

        assertFalse(ComponentPolicy.prefersSegmentedControls(0))
        assertTrue(ComponentPolicy.prefersSegmentedControls(1))
        assertTrue(ComponentPolicy.prefersSegmentedControls(3))
        assertTrue(ComponentPolicy.prefersSegmentedControls(4))
        assertFalse(ComponentPolicy.prefersSegmentedControls(5))
    }

    @Test fun badgeTonesStateKindsAndModuleIconsAreComplete() {
        assertEquals(5, LabBadgeTone.entries.size)
        assertEquals(4, LabStateKind.entries.size)

        val resolvedIcons = modules.map { module ->
            val icon = LabIcons.moduleIcon(module.id)
            assertNotNull("Expected glyph for ${module.id}", icon)
            assertEquals(24f, icon.viewportWidth, 0.001f)
            assertEquals(24f, icon.viewportHeight, 0.001f)
            icon
        }
        assertEquals(modules.size, resolvedIcons.toSet().size)
    }
}
