package com.znk.offvocal.data.library

import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract

object FolderPathMatcher {
    fun normalize(path: String): String {
        val trimmed = path.trim()
        return if (trimmed.length > 1) trimmed.trimEnd('/') else trimmed
    }

    /**
     * Returns true if [folderPath] equals any selected root folder OR is inside any subfolder of it.
     */
    fun isInsideAnyRoot(folderPath: String, selectedRoots: Set<String>): Boolean {
        if (selectedRoots.isEmpty()) return false
        val normFolder = normalize(folderPath)
        return selectedRoots.any { rawRoot ->
            val root = normalize(rawRoot)
            if (root.isEmpty()) return@any false
            if (root == "/") true
            else normFolder == root || normFolder.startsWith("$root/")
        }
    }

    /**
     * Converts a Storage Access Framework tree document ID (e.g. "primary:Music/Rock" or "1234-5678:Audio")
     * into a normalized filesystem path for MediaStore recursive filtering.
     */
    fun docIdToFilesystemPath(
        docId: String,
        primaryRoot: String = "/storage/emulated/0"
    ): String? {
        val colonIdx = docId.indexOf(':')
        if (colonIdx < 0) return null
        val volume = docId.substring(0, colonIdx)
        val relative = docId.substring(colonIdx + 1).trim('/')
        val base = if (volume.equals("primary", ignoreCase = true)) {
            normalize(primaryRoot)
        } else {
            "/storage/$volume"
        }
        return if (relative.isEmpty()) base else "$base/$relative"
    }
}

object FolderUriResolver {
    fun resolveTreeUriToPath(treeUri: Uri): String? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return null
        val primaryRoot = runCatching {
            Environment.getExternalStorageDirectory().absolutePath
        }.getOrDefault("/storage/emulated/0")
        return FolderPathMatcher.docIdToFilesystemPath(docId, primaryRoot)
    }
}
