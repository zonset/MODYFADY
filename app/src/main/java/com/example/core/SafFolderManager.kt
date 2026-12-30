package com.example.core

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

data class SafFileInfo(
    val documentId: String,
    val documentUri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
)

class SafFolderManager(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun hasPersistedPermission(treeUriString: String): Boolean {
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return resolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }
    }

    fun getRootDocumentUri(treeUri: Uri): Uri {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
    }

    fun getDisplayName(treeUri: Uri): String {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val raw = docId.substringAfter(':', docId).trimEnd('/')
        return raw.substringAfterLast('/').ifBlank { "Selected Folder" }
    }

    fun getReadablePath(treeUriString: String): String {
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return treeUriString
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return treeUriString
        val parts = docId.split(':', limit = 2)
        return if (parts.size == 2) {
            val volume = if (parts[0].equals("primary", ignoreCase = true)) "Internal Storage" else parts[0]
            "$volume/${parts[1]}"
        } else {
            docId
        }
    }

    suspend fun detectFolderRole(treeUri: Uri): String = withContext(Dispatchers.IO) {
        val name = getDisplayName(treeUri).lowercase()
        val children = runCatching { listChildren(treeUri, getRootDocumentUri(treeUri)) }.getOrDefault(emptyList())
        val dirNames = children.filter { it.isDirectory }.map { it.name.lowercase() }.toSet()
        when {
            dirNames.contains("mods") || dirNames.contains("resourcepacks") || dirNames.contains("shaderpacks") ||
                name == ".minecraft" || name == "minecraft" -> "INSTANCE_ROOT"
            name == "mods" -> "MODS_ONLY"
            name == "resourcepacks" -> "RESOURCEPACKS_ONLY"
            name == "shaderpacks" -> "SHADERPACKS_ONLY"
            else -> "INSTANCE_ROOT"
        }
    }

    suspend fun listChildren(treeUri: Uri, parentDocUri: Uri): List<SafFileInfo> = withContext(Dispatchers.IO) {
        val parentDocId = DocumentsContract.getDocumentId(parentDocUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val result = mutableListOf<SafFileInfo>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                val size = if (cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx)
                val lastMod = if (cursor.isNull(modIdx)) 0L else cursor.getLong(modIdx)
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                result.add(
                    SafFileInfo(
                        documentId = docId,
                        documentUri = docUri,
                        name = name,
                        mimeType = mime,
                        sizeBytes = size,
                        lastModified = lastMod,
                        isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                    ),
                )
            }
        }
        result
    }

    suspend fun findChild(treeUri: Uri, parentDocUri: Uri, name: String): SafFileInfo? =
        listChildren(treeUri, parentDocUri).firstOrNull { it.name.equals(name, ignoreCase = true) }

    suspend fun getOrCreateSubdirectory(
        treeUri: Uri,
        parentDocUri: Uri,
        dirName: String,
    ): Uri = withContext(Dispatchers.IO) {
        val safeName = sanitizeSegment(dirName)
            ?: throw IllegalArgumentException("Invalid folder name: $dirName")
        val existing = findChild(treeUri, parentDocUri, safeName)
        if (existing != null && existing.isDirectory) {
            return@withContext existing.documentUri
        }
        DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            safeName,
        ) ?: throw IllegalStateException("Could not create folder '$safeName'")
    }

    suspend fun ensureDirectoryPath(
        treeUri: Uri,
        relativeSegments: List<String>,
        cache: MutableMap<String, Uri>? = null,
    ): Uri = withContext(Dispatchers.IO) {
        var current = getRootDocumentUri(treeUri)
        val built = StringBuilder()
        for (rawSegment in relativeSegments) {
            val segment = sanitizeSegment(rawSegment)
                ?: throw IllegalArgumentException("Unsafe path segment rejected: $rawSegment")
            if (built.isNotEmpty()) built.append('/')
            built.append(segment)
            val key = built.toString()
            val cached = cache?.get(key)
            current = if (cached != null) {
                cached
            } else {
                getOrCreateSubdirectory(treeUri, current, segment).also { created ->
                    cache?.put(key, created)
                }
            }
        }
        current
    }

    suspend fun createOrReplaceFile(
        treeUri: Uri,
        parentDocUri: Uri,
        fileName: String,
        mimeType: String,
    ): Uri = withContext(Dispatchers.IO) {
        val safeName = sanitizeSegment(fileName)
            ?: throw IllegalArgumentException("Unsafe file name rejected: $fileName")
        val existing = findChild(treeUri, parentDocUri, safeName)
        if (existing != null && !existing.isDirectory) {
            return@withContext existing.documentUri
        }
        DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            mimeType,
            safeName,
        ) ?: throw IllegalStateException("Could not create file '$safeName'")
    }

    fun openOutputStream(docUri: Uri): OutputStream =
        resolver.openOutputStream(docUri, "wt")
            ?: throw IllegalStateException("Cannot open output stream for $docUri")

    fun openInputStream(docUri: Uri): InputStream =
        resolver.openInputStream(docUri)
            ?: throw IllegalStateException("Cannot open input stream for $docUri")

    suspend fun renameDocument(docUri: Uri, newName: String): Uri = withContext(Dispatchers.IO) {
        val safeName = sanitizeSegment(newName)
            ?: throw IllegalArgumentException("Invalid file name: $newName")
        DocumentsContract.renameDocument(resolver, docUri, safeName)
            ?: throw IllegalStateException("Failed to rename file to $safeName")
    }

    suspend fun deleteDocument(docUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(resolver, docUri) }.getOrDefault(false)
    }

    suspend fun computeSha1(docUri: Uri): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-1")
        val buffer = ByteArray(16 * 1024)
        openInputStream(docUri).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().toHex()
    }

    companion object {
        val MOJO_DEFAULT_INITIAL_URI: Uri?
            get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Uri.parse(
                    "content://com.android.externalstorage.documents/document/" +
                        "primary%3AAndroid%2Fdata%2Fgit.artdeell.mjlaunch%2Ffiles%2F.minecraft",
                )
            } else {
                null
            }

        fun sanitizeRelativePath(rawPath: String): List<String>? {
            val normalized = rawPath.replace('\\', '/').trim().trimStart('/')
            if (normalized.isEmpty() || normalized.contains('\u0000')) return null
            val parts = normalized.split('/').filter { it.isNotEmpty() }
            if (parts.isEmpty()) return null
            for (p in parts) {
                if (p == "." || p == ".." || p.contains(':') || p.contains('\u0000')) return null
            }
            return parts
        }

        fun sanitizeSegment(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") return null
            if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) return null
            return trimmed
        }

        fun guessMimeType(fileName: String): String {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".jar") -> "application/java-archive"
                lower.endsWith(".zip") || lower.endsWith(".mrpack") -> "application/zip"
                lower.endsWith(".json") -> "application/json"
                lower.endsWith(".toml") || lower.endsWith(".cfg") || lower.endsWith(".properties") || lower.endsWith(".txt") -> "text/plain"
                else -> "application/octet-stream"
            }
        }

        fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    }
}
