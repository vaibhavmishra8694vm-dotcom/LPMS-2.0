package com.lpms.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class OcrRunSummary(
    val pageCount: Int,
    val totalChars: Int,
    val hasText: Boolean,
)

/**
 * On-device OCR engine backed by ML Kit Devanagari text recognition (recognises both Hindi & English).
 * Processes strictly one page/image bitmap at a time (~2000 px longest side) and recycles every
 * bitmap immediately before moving to the next page.
 */
object OcrEngine {

    private const val TARGET_LONGEST_SIDE_PX = 2000
    private const val MAX_RENDER_SCALE = 4.0f

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    suspend fun ocrPdfPageByPage(
        pdfFile: File,
        onPageStarted: (currentPage: Int, totalPages: Int) -> Unit,
        onPageRecognized: suspend (pageNumber: Int, totalPages: Int, pageText: String) -> Unit,
    ): OcrRunSummary = withContext(Dispatchers.Default) {
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            throw IOException("PDF file is missing or cannot be opened for OCR.")
        }

        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
            val renderer = PdfRenderer(descriptor)
            renderer.use { pdfRenderer ->
                val totalPages = pdfRenderer.pageCount
                if (totalPages <= 0) {
                    return@withContext OcrRunSummary(pageCount = 0, totalChars = 0, hasText = false)
                }

                var totalChars = 0
                var nonWhitespaceChars = 0

                for (pageIndex in 0 until totalPages) {
                    currentCoroutineContext().ensureActive()
                    val pageNumber = pageIndex + 1
                    onPageStarted(pageNumber, totalPages)

                    val bitmap = renderPdfPageToBitmap(pdfRenderer, pageIndex)
                    val recognizedText = try {
                        currentCoroutineContext().ensureActive()
                        val inputImage = InputImage.fromBitmap(bitmap, 0)
                        val result = recognizer.process(inputImage).awaitCancellable()
                        formatMlKitResult(result)
                    } finally {
                        if (!bitmap.isRecycled) {
                            bitmap.recycle()
                        }
                    }

                    currentCoroutineContext().ensureActive()
                    totalChars += recognizedText.length
                    nonWhitespaceChars += recognizedText.count { !it.isWhitespace() }
                    onPageRecognized(pageNumber, totalPages, recognizedText)
                }

                OcrRunSummary(
                    pageCount = totalPages,
                    totalChars = totalChars,
                    hasText = nonWhitespaceChars >= 3,
                )
            }
        }
    }

    suspend fun ocrImages(
        imageFiles: List<File>,
        onPageStarted: (currentPage: Int, totalPages: Int) -> Unit,
        onPageRecognized: suspend (pageNumber: Int, totalPages: Int, pageText: String) -> Unit,
    ): OcrRunSummary = withContext(Dispatchers.Default) {
        if (imageFiles.isEmpty()) {
            throw IOException("No images found to scan.")
        }

        val totalPages = imageFiles.size
        var totalChars = 0
        var nonWhitespaceChars = 0

        for ((index, file) in imageFiles.withIndex()) {
            currentCoroutineContext().ensureActive()
            val pageNumber = index + 1
            onPageStarted(pageNumber, totalPages)

            val bitmap = decodeDownsampledImage(file)
            val recognizedText = try {
                currentCoroutineContext().ensureActive()
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                val result = recognizer.process(inputImage).awaitCancellable()
                formatMlKitResult(result)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }

            currentCoroutineContext().ensureActive()
            totalChars += recognizedText.length
            nonWhitespaceChars += recognizedText.count { !it.isWhitespace() }
            onPageRecognized(pageNumber, totalPages, recognizedText)
        }

        OcrRunSummary(
            pageCount = totalPages,
            totalChars = totalChars,
            hasText = nonWhitespaceChars >= 3,
        )
    }

    private fun renderPdfPageToBitmap(renderer: PdfRenderer, pageIndex: Int): Bitmap {
        val page = renderer.openPage(pageIndex)
        return page.use { pdfPage ->
            val srcW = pdfPage.width.coerceAtLeast(1)
            val srcH = pdfPage.height.coerceAtLeast(1)
            val longest = max(srcW, srcH).toFloat()
            val scale = (TARGET_LONGEST_SIDE_PX.toFloat() / longest).coerceIn(0.5f, MAX_RENDER_SCALE)
            val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
            val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(Color.WHITE)
            pdfPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            bitmap
        }
    }

    private fun decodeDownsampledImage(file: File): Bitmap {
        if (!file.exists() || file.length() == 0L) {
            throw IOException("Image file could not be read.")
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) {
            throw IOException("Unsupported or corrupted image file.")
        }

        var sampleSize = 1
        var longest = max(rawW, rawH)
        while (longest / 2 >= TARGET_LONGEST_SIDE_PX) {
            sampleSize *= 2
            longest /= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: throw IOException("Could not decode image for OCR.")

        val oriented = applyExifOrientation(decoded, file)
        val curLongest = max(oriented.width, oriented.height)
        if (curLongest <= TARGET_LONGEST_SIDE_PX) {
            return oriented
        }

        val scale = TARGET_LONGEST_SIDE_PX.toFloat() / curLongest.toFloat()
        val dstW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
        val dstH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, dstW, dstH, true)
        if (scaled !== oriented && !oriented.isRecycled) {
            oriented.recycle()
        }
        return scaled
    }

    private fun applyExifOrientation(bitmap: Bitmap, file: File): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return rotated
    }

    private fun formatMlKitResult(result: Text): String {
        val blocks = result.textBlocks
        if (blocks.isEmpty()) return ""

        val sortedBlocks = blocks.sortedWith(
            Comparator { a, b ->
                val ra = a.boundingBox
                val rb = b.boundingBox
                if (ra == null || rb == null) return@Comparator 0
                val minHeight = min(ra.height(), rb.height()).coerceAtLeast(1)
                val sameRowBand = kotlin.math.abs(ra.top - rb.top) < (minHeight * 0.45f)
                if (sameRowBand) {
                    ra.left.compareTo(rb.left)
                } else {
                    ra.top.compareTo(rb.top)
                }
            },
        )

        return sortedBlocks
            .mapNotNull { block ->
                val sortedLines = block.lines.sortedWith(
                    Comparator { a, b ->
                        val ra = a.boundingBox
                        val rb = b.boundingBox
                        if (ra == null || rb == null) return@Comparator 0
                        val minHeight = min(ra.height(), rb.height()).coerceAtLeast(1)
                        if (kotlin.math.abs(ra.top - rb.top) < (minHeight * 0.5f)) {
                            ra.left.compareTo(rb.left)
                        } else {
                            ra.top.compareTo(rb.top)
                        }
                    },
                )
                val joined = sortedLines
                    .map { it.text.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                joined.ifEmpty { null }
            }
            .joinToString("\n\n")
            .trim()
    }

    private suspend fun <T> Task<T>.awaitCancellable(): T {
        return suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value ->
                if (continuation.isActive) {
                    continuation.resume(value)
                }
            }
            addOnFailureListener { exception ->
                if (continuation.isActive) {
                    continuation.resumeWithException(exception)
                }
            }
            addOnCanceledListener {
                if (continuation.isActive) {
                    continuation.cancel(CancellationException("OCR task cancelled."))
                }
            }
        }
    }
}
