package com.nammagamingtamil.droidlab.core.designsystem

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.core.model.modules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LabIconsTest {

    private val allIcons: List<Pair<String, ImageVector>> = listOf(
        "NotiFlow" to LabIcons.NotiFlow,
        "FocusOS" to LabIcons.FocusOS,
        "ArchLink" to LabIcons.ArchLink,
        "AudioScope" to LabIcons.AudioScope,
        "FileLab" to LabIcons.FileLab,
        "SystemLab" to LabIcons.SystemLab,
        "Palette" to LabIcons.Palette,
        "Effects" to LabIcons.Effects,
        "QuickAction" to LabIcons.QuickAction,
        "ChevronRight" to LabIcons.ChevronRight,
        "Shield" to LabIcons.Shield,
        "CheckCircle" to LabIcons.CheckCircle,
        "Warning" to LabIcons.Warning,
        "Pause" to LabIcons.Pause,
        "Play" to LabIcons.Play,
        "Link" to LabIcons.Link,
        "Inbox" to LabIcons.Inbox,
        "Rules" to LabIcons.Rules,
        "Insights" to LabIcons.Insights,
        "Suggestions" to LabIcons.Suggestions,
        "Usage" to LabIcons.Usage,
        "History" to LabIcons.History,
        "Folder" to LabIcons.Folder,
        "Archive" to LabIcons.Archive,
        "Devices" to LabIcons.Devices,
        "Monitor" to LabIcons.Monitor,
        "Network" to LabIcons.Network,
        "Tune" to LabIcons.Tune,
    )

    @Test fun allIconsHaveUniform24dpBoundsAndNonEmptyGeometry() {
        allIcons.forEach { (label, icon) ->
            assertEquals("$label defaultWidth", 24.dp, icon.defaultWidth)
            assertEquals("$label defaultHeight", 24.dp, icon.defaultHeight)
            assertEquals("$label viewportWidth", 24f, icon.viewportWidth, 0.001f)
            assertEquals("$label viewportHeight", 24f, icon.viewportHeight, 0.001f)
            assertTrue("$label root should not be empty", icon.root.size > 0)

            val paths = collectPaths(icon.root)
            assertTrue("$label should contain at least one VectorPath", paths.isNotEmpty())
            paths.forEachIndexed { index, path ->
                assertTrue("$label path[$index] has empty pathData", path.pathData.isNotEmpty())
                assertTrue(
                    "$label path[$index] must specify fill or stroke",
                    path.fill != null || path.stroke != null,
                )
                assertPathWithinViewport(label, index, path.pathData)
            }
        }
    }

    @Test fun allIconsHaveDistinctVectorIdentitiesAndGeometry() {
        val icons = allIcons.map { it.second }
        assertEquals(allIcons.size, icons.toSet().size)
        assertEquals(allIcons.size, icons.map { it.name }.toSet().size)
        assertEquals(allIcons.size, icons.map { it.root }.toSet().size)

        assertSame(LabIcons.NotiFlow, LabIcons.NotiFlow)
        assertSame(LabIcons.SystemLab, LabIcons.SystemLab)
        assertTrue(LabIcons.ChevronRight.autoMirror)
        assertFalse(LabIcons.Play.autoMirror)
    }

    @Test fun moduleIconMapsAllSixModulesDistinctlyAndHandlesFallback() {
        val expected = mapOf(
            "notiflow" to LabIcons.NotiFlow,
            "focusos" to LabIcons.FocusOS,
            "archlink" to LabIcons.ArchLink,
            "audioscope" to LabIcons.AudioScope,
            "filelab" to LabIcons.FileLab,
            "systemlab" to LabIcons.SystemLab,
        )

        assertEquals(expected.keys, modules.map { it.id }.toSet())

        val mapped = expected.keys.map { id ->
            val icon = LabIcons.moduleIcon(id)
            assertSame("Expected canonical icon for $id", expected[id], icon)
            assertEquals(24f, icon.viewportWidth, 0.001f)
            assertEquals(24f, icon.viewportHeight, 0.001f)
            icon
        }
        assertEquals(6, mapped.toSet().size)

        assertSame(LabIcons.NotiFlow, LabIcons.moduleIcon("  NotiFlow "))
        val fallback = LabIcons.moduleIcon("unknown-module")
        assertNotNull(fallback)
        assertSame(LabIcons.SystemLab, fallback)
        assertSame(LabIcons.SystemLab, LabIcons.moduleIcon(""))
    }

    private fun collectPaths(group: VectorGroup): List<VectorPath> =
        buildList {
            for (node in group) {
                when (node) {
                    is VectorPath -> add(node)
                    is VectorGroup -> addAll(collectPaths(node))
                }
            }
        }

    private fun assertPathWithinViewport(label: String, pathIndex: Int, nodes: List<PathNode>) {
        nodes.forEach { node ->
            when (node) {
                is PathNode.MoveTo -> assertPoint(label, pathIndex, node.x, node.y)
                is PathNode.LineTo -> assertPoint(label, pathIndex, node.x, node.y)
                is PathNode.HorizontalTo -> assertCoord(label, pathIndex, "x", node.x)
                is PathNode.VerticalTo -> assertCoord(label, pathIndex, "y", node.y)
                is PathNode.QuadTo -> {
                    assertPoint(label, pathIndex, node.x1, node.y1)
                    assertPoint(label, pathIndex, node.x2, node.y2)
                }
                is PathNode.CurveTo -> {
                    assertPoint(label, pathIndex, node.x1, node.y1)
                    assertPoint(label, pathIndex, node.x2, node.y2)
                    assertPoint(label, pathIndex, node.x3, node.y3)
                }
                is PathNode.ArcTo -> assertPoint(label, pathIndex, node.arcStartX, node.arcStartY)
                PathNode.Close -> Unit
                else -> Unit
            }
        }
    }

    private fun assertPoint(label: String, pathIndex: Int, x: Float, y: Float) {
        assertCoord(label, pathIndex, "x", x)
        assertCoord(label, pathIndex, "y", y)
    }

    private fun assertCoord(label: String, pathIndex: Int, axis: String, value: Float) {
        assertTrue(
            "$label path[$pathIndex] $axis=$value out of 0..24 viewport",
            value in 0f..24f,
        )
    }
}
