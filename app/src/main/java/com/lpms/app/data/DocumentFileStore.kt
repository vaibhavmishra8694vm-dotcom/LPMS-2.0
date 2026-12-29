package com.lpms.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

object DocumentFileStore {

    const val MAX_FILE_SIZE_BYTES = 50L * 1024L * 1024L

    private const val ROOT_FOLDER = "case_documents"
    private const val SCAN_TEMP_FOLDER = "case_doc_scans"
    private const val CAMERA_FOLDER = "camera_photos"
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842
    private const val A4_MARGIN_PT = 20f

    class FileTooLargeException : IllegalArgumentException("File exceeds the 50 MB size limit.")

    data class StoredFileResult(
        val filePath: String,
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val pageCount: Int?,
    )

    fun caseDir(context: Context, caseId: Long): File {
        return File(File(context.filesDir, ROOT_FOLDER), "case_$caseId").apply { mkdirs() }
    }

    fun createTempCameraPhotoUri(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, CAMERA_FOLDER).apply { mkdirs() }
        val photoFile = File(dir, "case_doc_cam_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile,
        )
        return photoFile to uri
    }

    fun copyUriToScanTemp(context: Context, uri: Uri): File {
        val scanDir = File(context.cacheDir, SCAN_TEMP_FOLDER).apply { mkdirs() }
        val tempFile = File(scanDir, "scan_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        val reportedSize = queryUriSize(context, uri)
        if (reportedSize != null && reportedSize > MAX_FILE_SIZE_BYTES) {
            throw FileTooLargeException()
        }
        copyStreamWithLimit(context, uri, tempFile)
        return tempFile
    }

    fun copyUriToCaseDir(
        context: Context,
        caseId: Long,
        uri: Uri,
    ): StoredFileResult {
        val displayName = queryDisplayName(context, uri)
            ?.takeIf { it.isNotBlank() }
            ?: "Document_${System.currentTimeMillis()}"
        val reportedSize = queryUriSize(context, uri)
        if (reportedSize != null && reportedSize > MAX_FILE_SIZE_BYTES) {
            throw FileTooLargeException()
        }
        val mimeType = resolveMimeType(context, uri, displayName)
        val extension = resolveExtension(displayName, mimeType)
        val destFile = buildUniqueTargetFile(
            dir = caseDir(context, caseId),
            baseName = stripExtension(displayName),
            extension = extension,
        )
        val sizeBytes = try {
            copyStreamWithLimit(context, uri, destFile)
        } catch (t: Throwable) {
            destFile.delete()
            throw t
        }
        val pageCount = if (mimeType == "application/pdf") {
            countPdfPages(destFile)
        } else {
            null
        }
        return StoredFileResult(
            filePath = destFile.absolutePath,
            displayName = stripExtension(displayName).ifBlank { "Document" },
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            pageCount = pageCount,
        )
    }

    fun copyFileToCaseDir(
        context: Context,
        caseId: Long,
        sourceFile: File,
        suggestedTitle: String,
        mimeType: String = "image/jpeg",
        deleteSource: Boolean = true,
    ): StoredFileResult {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) {
            throw IllegalStateException("Source file is missing or empty.")
        }
        if (sourceFile.length() > MAX_FILE_SIZE_BYTES) {
            throw FileTooLargeException()
        }
        val ext = resolveExtension(sourceFile.name, mimeType)
        val destFile = buildUniqueTargetFile(
            dir = caseDir(context, caseId),
            baseName = suggestedTitle.ifBlank { "Photo_${System.currentTimeMillis()}" },
            extension = ext,
        )
        sourceFile.inputStream().use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
        if (deleteSource) {
            sourceFile.delete()
        }
        return StoredFileResult(
            filePath = destFile.absolutePath,
            displayName = suggestedTitle,
            mimeType = mimeType,
            sizeBytes = destFile.length(),
            pageCount = null,
        )
    }

    fun combineImagesToPdf(
        context: Context,
        caseId: Long,
        imageFiles: List<File>,
        title: String,
    ): StoredFileResult {
        val validFiles = imageFiles.filter { it.exists() && it.length() > 0L }
        require(validFiles.isNotEmpty()) { "No images selected for PDF scan." }

        val destFile = buildUniqueTargetFile(
            dir = caseDir(context, caseId),
            baseName = title.ifBlank { "Scanned_Document" },
            extension = "pdf",
        )

        val pdfDocument = PdfDocument()
        val whitePaint = Paint().apply { color = Color.WHITE }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var renderedPages = 0

        try {
            validFiles.forEachIndexed { index, file ->
                val bitmap = decodeOrientedSampledBitmap(file.absolutePath, maxDimension = 1600)
                    ?: return@forEachIndexed
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(
                        A4_WIDTH_PT,
                        A4_HEIGHT_PT,
                        renderedPages + 1,
                    ).create()
                    val page = pdfDocument.startPage(pageInfo)
                    val canvas: Canvas = page.canvas
                    canvas.drawRect(0f, 0f, A4_WIDTH_PT.toFloat(), A4_HEIGHT_PT.toFloat(), whitePaint)

                    val availW = A4_WIDTH_PT - A4_MARGIN_PT * 2f
                    val availH = A4_HEIGHT_PT - A4_MARGIN_PT * 2f
                    val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
                    val drawW = bitmap.width * scale
                    val drawH = bitmap.height * scale
                    val left = (A4_WIDTH_PT - drawW) / 2f
                    val top = (A4_HEIGHT_PT - drawH) / 2f
                    val destRect = RectF(left, top, left + drawW, top + drawH)
                    canvas.drawBitmap(bitmap, null, destRect, bitmapPaint)

                    pdfDocument.finishPage(page)
                    renderedPages++
                } finally {
                    bitmap.recycle()
                }
            }

            if (renderedPages == 0) {
                throw IllegalStateException("Could not decode any selected photos.")
            }

            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
        } catch (t: Throwable) {
            destFile.delete()
            throw t
        } finally {
            pdfDocument.close()
        }

        val sizeBytes = destFile.length()
        if (sizeBytes > MAX_FILE_SIZE_BYTES) {
            destFile.delete()
            throw FileTooLargeException()
        }

        return StoredFileResult(
            filePath = destFile.absolutePath,
            displayName = title.ifBlank { "Scanned Document" },
            mimeType = "application/pdf",
            sizeBytes = sizeBytes,
            pageCount = renderedPages,
        )
    }

    fun countPdfPages(file: File): Int? {
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    renderer.pageCount.takeIf { it > 0 }
                }
            }
        }.getOrNull()
    }

    fun decodeOrientedSampledBitmap(filePath: String, maxDimension: Int = 2048): Bitmap? {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var inSampleSize = 1
            val longest = max(srcW, srcH)
            while (longest / inSampleSize > maxDimension) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return null
            val matrix = readExifMatrix(filePath)
            if (matrix == null) {
                rawBitmap
            } else {
                try {
                    val rotated = Bitmap.createBitmap(
                        rawBitmap,
                        0,
                        0,
                        rawBitmap.width,
                        rawBitmap.height,
                        matrix,
                        true,
                    )
                    if (rotated !== rawBitmap) rawBitmap.recycle()
                    rotated
                } catch (t: Throwable) {
                    if (!rawBitmap.isRecycled) rawBitmap.recycle()
                    throw t
                }
            }
        }.getOrNull()
    }

    private fun readExifMatrix(filePath: String): Matrix? {
        return runCatching {
            val exif = ExifInterface(filePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { postRotate(90f) }
                ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { postRotate(180f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { postRotate(270f) }
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { postScale(1f, -1f) }
                ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply {
                    postScale(-1f, 1f)
                    postRotate(270f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply {
                    postScale(-1f, 1f)
                    postRotate(90f)
                }
                else -> null
            }
        }.getOrNull()
    }

    fun isPathInsideCaseDocuments(context: Context, filePath: String?): Boolean {
        if (filePath.isNullOrBlank()) return false
        return runCatching {
            val rootCanonical = File(context.filesDir, ROOT_FOLDER).canonicalPath + File.separator
            val fileCanonical = File(filePath).canonicalPath
            fileCanonical.startsWith(rootCanonical)
        }.getOrDefault(false)
    }

    fun getContentUri(context: Context, filePath: String): Uri? {
        if (!isPathInsideCaseDocuments(context, filePath)) return null
        val file = File(filePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        }.getOrNull()
    }

    fun openDocumentExternally(context: Context, document: CaseDocument): Boolean {
        val uri = getContentUri(context, document.filePath) ?: return false
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, document.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun shareDocument(context: Context, document: CaseDocument): Boolean {
        val uri = getContentUri(context, document.filePath) ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = document.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(
                Intent.createChooser(
                    intent,
                    context.getString(R.string.case_doc_share_chooser_title),
                )
            )
            true
        }.getOrDefault(false)
    }

    fun deleteFileSafe(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        runCatching {
            val file = File(filePath)
            val canonical = file.canonicalPath
            val marker = "${File.separator}$ROOT_FOLDER${File.separator}"
            if (!canonical.contains(marker)) return
            if (file.exists()) file.delete()
        }
    }

    fun deleteFileSafe(context: Context, filePath: String?) {
        if (!isPathInsideCaseDocuments(context, filePath)) return
        runCatching {
            val file = File(filePath!!)
            if (file.exists()) file.delete()
        }
    }

    fun deleteCaseDirectory(context: Context?, caseId: Long) {
        if (context == null) return
        runCatching {
            val dir = File(File(context.filesDir, ROOT_FOLDER), "case_$caseId")
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    fun deleteAllCaseDirectories(context: Context) {
        runCatching {
            val root = File(context.filesDir, ROOT_FOLDER)
            if (root.exists()) root.deleteRecursively()
            val scanTemp = File(context.cacheDir, SCAN_TEMP_FOLDER)
            if (scanTemp.exists()) scanTemp.deleteRecursively()
        }
    }

    fun formatFileSize(sizeBytes: Long): String {
        if (sizeBytes < 1024L) return "$sizeBytes B"
        val kb = sizeBytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private fun copyStreamWithLimit(context: Context, uri: Uri, destFile: File): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not open selected file.")
        var totalBytes = 0L
        input.use { stream ->
            FileOutputStream(destFile).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    totalBytes += read
                    if (totalBytes > MAX_FILE_SIZE_BYTES) {
                        throw FileTooLargeException()
                    }
                    output.write(buffer, 0, read)
                }
            }
        }
        return totalBytes
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun queryUriSize(context: Context, uri: Uri): Long? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
    }

    private fun resolveMimeType(context: Context, uri: Uri, displayName: String): String {
        val fromResolver = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        if (!fromResolver.isNullOrBlank() && fromResolver != "application/octet-stream") {
            return fromResolver
        }
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "txt" -> "text/plain"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: fromResolver
                ?: "application/octet-stream"
        }
    }

    private val blockedExtensions = setOf("apk", "dex", "html", "htm", "xhtml", "svg", "js", "mjs", "sh")

    private fun resolveExtension(fileName: String, mimeType: String): String {
        val existing = fileName.substringAfterLast('.', "")
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]"), "")
            .take(8)
        if (existing.isNotEmpty() && fileName.contains('.') && existing !in blockedExtensions) {
            return existing
        }
        return when {
            mimeType == "application/pdf" -> "pdf"
            mimeType == "image/png" -> "png"
            mimeType == "image/webp" -> "webp"
            mimeType.startsWith("image/") -> "jpg"
            mimeType == "text/plain" -> "txt"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                ?.takeIf { it !in blockedExtensions }
                ?: "bin"
        }
    }

    private fun stripExtension(name: String): String {
        val dotIndex = name.lastIndexOf('.')
        return if (dotIndex > 0) name.substring(0, dotIndex) else name
    }

    private fun buildUniqueTargetFile(dir: File, baseName: String, extension: String): File {
        val safeBase = baseName
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "doc" }
            .take(48)
        val timestamp = System.currentTimeMillis()
        var candidate = File(dir, "${safeBase}_$timestamp.$extension")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${safeBase}_${timestamp}_$counter.$extension")
            counter++
        }
        return candidate
    }
}
