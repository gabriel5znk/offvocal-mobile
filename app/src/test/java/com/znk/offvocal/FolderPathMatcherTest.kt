package com.znk.offvocal

import com.znk.offvocal.data.library.FolderPathMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderPathMatcherTest {
    @Test
    fun isInsideAnyRoot_matchesExactAndNestedSubfoldersOnly() {
        val roots = setOf("/storage/emulated/0/Music/")
        assertTrue(FolderPathMatcher.isInsideAnyRoot("/storage/emulated/0/Music", roots))
        assertTrue(FolderPathMatcher.isInsideAnyRoot("/storage/emulated/0/Music/Rock", roots))
        assertTrue(FolderPathMatcher.isInsideAnyRoot("/storage/emulated/0/Music/Rock/2025", roots))
        assertFalse(FolderPathMatcher.isInsideAnyRoot("/storage/emulated/0/Music2", roots))
        assertFalse(FolderPathMatcher.isInsideAnyRoot("/storage/emulated/0/WhatsApp/Media", roots))
    }

    @Test
    fun docIdToFilesystemPath_resolvesPrimaryAndSdCardVolumes() {
        assertEquals(
            "/storage/emulated/0/Music/Karaoke",
            FolderPathMatcher.docIdToFilesystemPath("primary:Music/Karaoke")
        )
        assertEquals(
            "/storage/emulated/0",
            FolderPathMatcher.docIdToFilesystemPath("primary:")
        )
        assertEquals(
            "/storage/1234-ABCD/Musica",
            FolderPathMatcher.docIdToFilesystemPath("1234-ABCD:Musica")
        )
    }
}
