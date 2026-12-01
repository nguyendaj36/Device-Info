package com.example.data.collector

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import com.example.data.model.AnalyzedFileItem
import com.example.data.model.DuplicateFileGroup
import com.example.data.model.FileCategory
import com.example.data.model.StorageAnalysisResult
import com.example.data.model.StorageCategorySummary
import com.example.data.model.StorageVolumeInfo
import java.io.File
import java.security.MessageDigest

class StorageAnalyzer(private val context: Context) {

    fun collectVolumeStats(): Pair<StorageVolumeInfo, StorageVolumeInfo?> {
        val dataDir = Environment.getDataDirectory()
        val internal = statFsVolume(dataDir)

        val externalDir = context.getExternalFilesDir(null)
        val external = if (externalDir != null &&
            externalDir.absolutePath != dataDir.absolutePath &&
            Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED
        ) {
            val extVol = statFsVolume(externalDir)
            if (extVol.totalBytes != internal.totalBytes) extVol else null
        } else {
            null
        }
        return internal to external
    }

    private fun statFsVolume(dir: File): StorageVolumeInfo {
        val stat = StatFs(dir.absolutePath)
        val total = stat.totalBytes.coerceAtLeast(1L)
        val free = stat.availableBytes.coerceIn(0L, total)
        val used = (total - free).coerceAtLeast(0L)
        val pct = (used.toFloat() / total.toFloat()) * 100f
        return StorageVolumeInfo(
            totalBytes = total,
            usedBytes = used,
            freeBytes = free,
            usedPercent = pct,
            path = dir.absolutePath
        )
    }

    fun analyzeStorage(treeUri: Uri?): StorageAnalysisResult {
        val (internal, external) = collectVolumeStats()
        val scannedItems = mutableListOf<AnalyzedFileItem>()
        var folderLabel: String? = null

        if (treeUri != null) {
            folderLabel = DocumentsContract.getTreeDocumentId(treeUri)
                ?.substringAfter(':', "")
                ?.ifBlank { "Thư mục đã chọn" }
            scanDocumentTree(treeUri, scannedItems)
        } else {
            // Scan app-accessible cache & external files cleanly without broad permissions
            folderLabel = "Bộ nhớ ứng dụng & bộ đệm nội bộ"
            scanLocalDirectory(context.cacheDir, "cache", scannedItems)
            context.externalCacheDir?.let { scanLocalDirectory(it, "external_cache", scannedItems) }
            context.getExternalFilesDir(null)?.let { scanLocalDirectory(it, "app_files", scannedItems) }
        }

        val nowMs = System.currentTimeMillis()
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        val tenMbBytes = 10L * 1024L * 1024L

        val categoryMap = FileCategory.entries.associateWith { mutableListOf<AnalyzedFileItem>() }
        scannedItems.forEach { item ->
            categoryMap[item.category]?.add(item)
        }

        val categories = FileCategory.entries.map { cat ->
            val items = categoryMap[cat].orEmpty()
            StorageCategorySummary(
                category = cat,
                totalBytes = items.sumOf { it.sizeBytes },
                fileCount = items.size
            )
        }

        val largeFiles = scannedItems
            .filter { it.sizeBytes >= tenMbBytes }
            .sortedByDescending { it.sizeBytes }

        val recentFiles = scannedItems
            .filter { it.lastModifiedMs > 0L && (nowMs - it.lastModifiedMs) <= sevenDaysMs }
            .sortedByDescending { it.lastModifiedMs }

        val redundantFiles = scannedItems
            .filter { it.isRedundant }
            .sortedByDescending { it.sizeBytes }

        val duplicates = findDuplicatesByContentHash(scannedItems)

        return StorageAnalysisResult(
            internalVolume = internal,
            externalVolume = external,
            scannedFolderName = folderLabel,
            isScanning = false,
            categories = categories,
            largeFiles = largeFiles,
            recentFiles = recentFiles,
            redundantFiles = redundantFiles,
            duplicateGroups = duplicates,
            totalScannedBytes = scannedItems.sumOf { it.sizeBytes },
            totalScannedCount = scannedItems.size
        )
    }

    fun deleteFileItem(item: AnalyzedFileItem): Boolean {
        return runCatching {
            val uri = Uri.parse(item.uriString)
            if (uri.scheme == "file") {
                val f = File(uri.path ?: return false)
                f.delete()
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }.getOrDefault(false)
    }

    private fun scanLocalDirectory(
        dir: File,
        prefix: String,
        out: MutableList<AnalyzedFileItem>,
        depth: Int = 0
    ) {
        if (depth > 5 || out.size >= 1500) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (out.size >= 1500) break
            val relPath = "$prefix/${child.name}"
            if (child.isDirectory) {
                val sub = child.listFiles()
                if (sub != null && sub.isEmpty()) {
                    out.add(
                        AnalyzedFileItem(
                            uriString = Uri.fromFile(child).toString(),
                            name = child.name,
                            relativePath = relPath,
                            sizeBytes = 0L,
                            mimeType = "inode/directory",
                            lastModifiedMs = child.lastModified(),
                            category = FileCategory.OTHERS,
                            isRedundant = true,
                            redundantReason = "Thư mục rỗng"
                        )
                    )
                } else {
                    scanLocalDirectory(child, relPath, out, depth + 1)
                }
            } else {
                val category = classifyFile(child.name, "")
                val redundantReason = detectRedundantReason(child.name, child.length())
                out.add(
                    AnalyzedFileItem(
                        uriString = Uri.fromFile(child).toString(),
                        name = child.name,
                        relativePath = relPath,
                        sizeBytes = child.length(),
                        mimeType = guessMimeFromName(child.name),
                        lastModifiedMs = child.lastModified(),
                        category = category,
                        isRedundant = redundantReason != null,
                        redundantReason = redundantReason
                    )
                )
            }
        }
    }

    private fun scanDocumentTree(treeUri: Uri, out: MutableList<AnalyzedFileItem>) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri) ?: return
        val queue = ArrayDeque<Pair<String, String>>()
        queue.add(rootDocId to "")

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )

        while (queue.isNotEmpty() && out.size < 1500) {
            val (parentDocId, parentPath) = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            var cursor: Cursor? = null
            try {
                cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                if (cursor == null) continue
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagsIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)

                while (cursor.moveToNext() && out.size < 1500) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "Không tên" else "Không tên"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val flags = if (flagsIdx >= 0 && !cursor.isNull(flagsIdx)) cursor.getInt(flagsIdx) else 0
                    val canDelete = (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    val relPath = if (parentPath.isEmpty()) name else "$parentPath/$name"

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!name.startsWith(".")) {
                            queue.add(docId to relPath)
                        }
                    } else {
                        val category = classifyFile(name, mime)
                        val redundantReason = detectRedundantReason(name, size)
                        out.add(
                            AnalyzedFileItem(
                                uriString = docUri.toString(),
                                name = name,
                                relativePath = relPath,
                                sizeBytes = size,
                                mimeType = mime,
                                lastModifiedMs = modified,
                                category = category,
                                isRedundant = redundantReason != null,
                                redundantReason = redundantReason,
                                canDelete = canDelete
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Skip inaccessible folders gracefully
            } finally {
                cursor?.close()
            }
        }
    }

    private fun findDuplicatesByContentHash(items: List<AnalyzedFileItem>): List<DuplicateFileGroup> {
        val candidates = items
            .filter { it.sizeBytes > 0L && it.mimeType != "inode/directory" }
            .groupBy { it.sizeBytes }
            .filter { (_, list) -> list.size >= 2 }

        val result = mutableListOf<DuplicateFileGroup>()
        for ((size, groupItems) in candidates) {
            // Limit heavy hashing to files <= 64MB per item so UI stays fast
            if (size > 64L * 1024L * 1024L) continue
            val byHash = mutableMapOf<String, MutableList<AnalyzedFileItem>>()
            for (item in groupItems) {
                val hash = computeSha256(Uri.parse(item.uriString)) ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(item)
            }
            byHash.forEach { (hash, matched) ->
                if (matched.size >= 2) {
                    result.add(
                        DuplicateFileGroup(
                            hashHex = hash.take(12),
                            sizeBytes = size,
                            files = matched
                        )
                    )
                }
            }
        }
        return result.sortedByDescending { it.sizeBytes * it.files.size }
    }

    private fun computeSha256(uri: Uri): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val stream = if (uri.scheme == "file") {
                File(uri.path ?: return null).inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            } ?: return null

            stream.use { input ->
                val buffer = ByteArray(16 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    private fun detectRedundantReason(name: String, size: Long): String? {
        val lower = name.lowercase()
        return when {
            size == 0L -> "Tệp rỗng (0 B)"
            lower.endsWith(".tmp") || lower.endsWith(".temp") -> "Tệp tạm (.tmp)"
            lower.endsWith(".log") -> "Tệp nhật ký (.log)"
            lower.endsWith(".bak") || lower.endsWith(".cache") -> "Tệp bộ đệm / sao lưu cũ"
            else -> null
        }
    }

    private fun classifyFile(name: String, mime: String): FileCategory {
        val lower = name.lowercase()
        val mimeLower = mime.lowercase()
        return when {
            mimeLower.startsWith("image/") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") ||
                lower.endsWith(".heic") -> FileCategory.IMAGES
            mimeLower.startsWith("video/") || lower.endsWith(".mp4") || lower.endsWith(".mkv") ||
                lower.endsWith(".mov") || lower.endsWith(".avi") || lower.endsWith(".webm") -> FileCategory.VIDEOS
            mimeLower.startsWith("audio/") || lower.endsWith(".mp3") || lower.endsWith(".wav") ||
                lower.endsWith(".aac") || lower.endsWith(".flac") || lower.endsWith(".m4a") ||
                lower.endsWith(".ogg") -> FileCategory.AUDIO
            lower.endsWith(".apk") || mimeLower == "application/vnd.android.package-archive" -> FileCategory.APK
            mimeLower.startsWith("text/") || mimeLower.contains("pdf") || mimeLower.contains("document") ||
                mimeLower.contains("spreadsheet") || mimeLower.contains("presentation") ||
                lower.endsWith(".pdf") || lower.endsWith(".doc") || lower.endsWith(".docx") ||
                lower.endsWith(".xls") || lower.endsWith(".xlsx") || lower.endsWith(".ppt") ||
                lower.endsWith(".pptx") || lower.endsWith(".txt") || lower.endsWith(".csv") ||
                lower.endsWith(".json") -> FileCategory.DOCUMENTS
            else -> FileCategory.OTHERS
        }
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "txt", "log" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}
