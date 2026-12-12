package com.nammagamingtamil.droidlab.feature.filelab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArchiveDirectoryTest {
    private val entries = listOf(
        ArchiveItem("my notes/zero.txt", 0, false),
        ArchiveItem("my notes/nested/é.txt", 9, false),
        ArchiveItem("my notes/nested/", 0, true),
        ArchiveItem("empty/", 0, true),
        ArchiveItem("my notes backup/zero.txt", 12, false),
        ArchiveItem("root.txt", 5, false),
    )

    @Test fun rootContainsExplicitAndImplicitFoldersOnce() {
        val root = archiveChildren(entries, "")
        assertEquals(listOf("empty", "my notes", "my notes backup", "root.txt"), root.map { it.label })
        assertNull(root.first().entry)
        assertEquals(emptyList<ArchiveNode>(), archiveChildren(entries, "empty"))
    }

    @Test fun navigatingListsOnlyImmediateChildrenUnderTheExactPrefix() {
        val children = archiveChildren(entries, "my notes")
        assertEquals(listOf("nested", "zero.txt"), children.map { it.label })
        assertEquals("my notes/nested", children.first().path)
        assertNull(children.first().entry)
        assertEquals(0L, children.last().entry!!.size)
        assertEquals("my notes/nested/é.txt", archiveChildren(entries, children.first().path).single().entry!!.name)
    }

    @Test fun selectingInDifferentDirectoriesKeepsFullPaths() {
        val file = archiveChildren(entries, "my notes").last()
        val other = archiveChildren(entries, "my notes backup").single()
        val folder = archiveChildren(entries, "").first()
        val both = other.select(file.select(emptySet(), true), true)
        assertEquals(setOf("my notes/zero.txt", "my notes backup/zero.txt"), both)
        assertEquals(both, folder.select(both, true))
        assertEquals(setOf("my notes/zero.txt"), other.select(both, false))
    }
}
