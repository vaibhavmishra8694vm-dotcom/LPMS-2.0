package com.lpms.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

object TextExtractionLimits {
    const val MAX_PDF_SIZE_BYTES = 50L * 1024L * 1024L // 50 MB
    const val MAX_TEXT_FILE_SIZE_BYTES = 20L * 1024L * 1024L // 20 MB
    const val MAX_IMAGE_FILE_SIZE_BYTES = 25L * 1024L * 1024L // 25 MB per image
    const val MAX_LINK_RESPONSE_BYTES = 5 * 1024 * 1024 // 5 MB HTML response cap
    const val PDF_TOO_LARGE_MESSAGE =
        "PDF exceeds the 50 MB limit. Please choose a smaller file."
    const val SOURCES_DIR_NAME = "research_sources"
}

class FileTooLargeException(message: String) : IOException(message)

data class CopiedLocalFile(
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
)

data class PdfExtractionSummary(
    val pageCount: Int,
    val totalChars: Int,
    val hasExtractableText: Boolean,
)

data class LinkExtractionResult(
    val title: String,
    val finalUrl: String,
    val text: String,
)

object LocalSourceFileStorage {

    fun getSourcesDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, TextExtractionLimits.SOURCES_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
        val resolver = context.contentResolver
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)?.trim()
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        val segment = uri.lastPathSegment?.substringAfterLast('/')?.trim()
        return if (!segment.isNullOrBlank()) segment else fallback
    }

    fun resolveReportedFileSize(context: Context, uri: Uri): Long? {
        val resolver = context.contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        cursor.getLong(idx)
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun copyUriToInternalStorage(
        context: Context,
        uri: Uri,
        extension: String,
        maxSizeBytes: Long,
        fallbackName: String,
    ): CopiedLocalFile {
        val displayName = resolveDisplayName(context, uri, fallbackName)
        val reportedSize = resolveReportedFileSize(context, uri)
        if (reportedSize != null && reportedSize > maxSizeBytes) {
            throw FileTooLargeException(
                if (maxSizeBytes == TextExtractionLimits.MAX_PDF_SIZE_BYTES) {
                    TextExtractionLimits.PDF_TOO_LARGE_MESSAGE
                } else {
                    "File exceeds the maximum allowed size."
                },
            )
        }

        val dir = getSourcesDir(context)
        val safeExt = extension.trimStart('.').lowercase().replace(Regex("[^a-z0-9]"), "").take(8).ifBlank { "bin" }
        val destFile = File(dir, "src_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$safeExt")

        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open the selected file.")

        var totalBytes = 0L
        try {
            input.use { inStream ->
                FileOutputStream(destFile).use { outStream ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > maxSizeBytes) {
                            throw FileTooLargeException(
                                if (maxSizeBytes == TextExtractionLimits.MAX_PDF_SIZE_BYTES) {
                                    TextExtractionLimits.PDF_TOO_LARGE_MESSAGE
                                } else {
                                    "File exceeds the maximum allowed size."
                                },
                            )
                        }
                        outStream.write(buffer, 0, read)
                    }
                }
            }
        } catch (t: Throwable) {
            destFile.delete()
            throw t
        }

        return CopiedLocalFile(
            file = destFile,
            displayName = displayName,
            sizeBytes = totalBytes,
        )
    }

    fun copyLocalFileToInternalStorage(
        context: Context,
        sourceFile: File,
        extension: String,
        maxSizeBytes: Long,
        displayName: String,
    ): CopiedLocalFile {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            throw IOException("Document file is missing on device.")
        }
        val fileLength = sourceFile.length()
        if (fileLength > maxSizeBytes) {
            throw FileTooLargeException(
                if (maxSizeBytes == TextExtractionLimits.MAX_PDF_SIZE_BYTES) {
                    TextExtractionLimits.PDF_TOO_LARGE_MESSAGE
                } else {
                    "File exceeds the maximum allowed size."
                },
            )
        }

        val dir = getSourcesDir(context)
        val safeExt = extension.trimStart('.').lowercase().replace(Regex("[^a-z0-9]"), "").take(8).ifBlank { "bin" }
        val destFile = File(dir, "src_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$safeExt")

        var totalBytes = 0L
        try {
            sourceFile.inputStream().use { inStream ->
                FileOutputStream(destFile).use { outStream ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > maxSizeBytes) {
                            throw FileTooLargeException(
                                if (maxSizeBytes == TextExtractionLimits.MAX_PDF_SIZE_BYTES) {
                                    TextExtractionLimits.PDF_TOO_LARGE_MESSAGE
                                } else {
                                    "File exceeds the maximum allowed size."
                                },
                            )
                        }
                        outStream.write(buffer, 0, read)
                    }
                }
            }
        } catch (t: Throwable) {
            destFile.delete()
            throw t
        }

        return CopiedLocalFile(
            file = destFile,
            displayName = displayName,
            sizeBytes = totalBytes,
        )
    }

    fun deleteFileIfManaged(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        val dir = getSourcesDir(context)
        val dirCanonical = runCatching { dir.canonicalPath + File.separator }.getOrNull() ?: return
        path.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { singlePath ->
                val file = File(singlePath)
                runCatching {
                    if (file.exists() && file.canonicalPath.startsWith(dirCanonical)) {
                        file.delete()
                    }
                }
            }
    }

    fun deleteAllManagedFiles(context: Context) {
        val dir = getSourcesDir(context)
        runCatching {
            dir.listFiles()?.forEach { it.delete() }
        }
    }
}

/**
 * Extracts text page-by-page from PDFs using PdfBox-Android with disk-backed memory usage
 * so even 500-page PDFs are processed cleanly without crashing.
 */
object PdfTextExtractor {

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                PDFBoxResourceLoader.init(context.applicationContext)
                initialized = true
            }
        }
    }

    suspend fun extractPageByPage(
        context: Context,
        pdfFile: File,
        onPageExtracted: suspend (pageNumber: Int, totalPages: Int, pageText: String) -> Unit,
    ): PdfExtractionSummary {
        ensureInitialized(context)
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            throw IOException("PDF file is missing or empty.")
        }
        if (pdfFile.length() > TextExtractionLimits.MAX_PDF_SIZE_BYTES) {
            throw FileTooLargeException(TextExtractionLimits.PDF_TOO_LARGE_MESSAGE)
        }

        val document = PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly())
        document.use { doc ->
            val totalPages = doc.numberOfPages
            if (totalPages <= 0) {
                return PdfExtractionSummary(pageCount = 0, totalChars = 0, hasExtractableText = false)
            }

            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                addMoreFormatting = false
            }

            var totalNonWhitespaceChars = 0
            var totalChars = 0

            for (pageNumber in 1..totalPages) {
                currentCoroutineContext().ensureActive()
                stripper.startPage = pageNumber
                stripper.endPage = pageNumber
                val rawPageText = stripper.getText(doc).orEmpty()
                val cleaned = rawPageText
                    .replace("\uFEFF", "")
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .trim()

                totalChars += cleaned.length
                totalNonWhitespaceChars += cleaned.count { !it.isWhitespace() }
                onPageExtracted(pageNumber, totalPages, cleaned)
            }

            return PdfExtractionSummary(
                pageCount = totalPages,
                totalChars = totalChars,
                hasExtractableText = totalNonWhitespaceChars >= 10,
            )
        }
    }
}

/**
 * Extracts UTF-8 text from typed/pasted Notes and plain .txt files.
 */
object NoteTextExtractor {

    fun cleanText(rawText: String): String {
        return rawText
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
    }

    fun readUtf8File(file: File): String {
        if (!file.exists()) {
            throw IOException("Text file could not be found on device.")
        }
        val bytes = file.readBytes()
        return cleanText(String(bytes, StandardCharsets.UTF_8))
    }
}

/**
 * Downloads a web page via HttpURLConnection (sending no user data) and uses Jsoup to strip
 * scripts, navigation menus, and footers, keeping the main readable text and page title.
 */
object LinkTextExtractor {

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 5
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private const val NOISE_SELECTORS =
        "script, style, noscript, iframe, svg, canvas, nav, header, footer, aside, form, " +
            "button, input, select, textarea, [role=navigation], [role=banner], [role=contentinfo], " +
            "[role=complementary], [aria-hidden=true], .nav, .navbar, .menu, .navigation, " +
            ".footer, .site-footer, .header, .site-header, .sidebar, .breadcrumb, .breadcrumbs, " +
            ".cookie, .cookie-banner, .consent, .advertisement, .ads, .ad, .social-share, .share-buttons"

    fun normalizeUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank() && host.contains('.')) {
                uri.toASCIIString()
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun extractFromUrl(rawUrl: String): LinkExtractionResult {
        val normalizedUrl = normalizeUrl(rawUrl)
            ?: throw IOException("Please enter a valid web address (starting with https://).")

        val (finalUrl, html) = downloadHtml(normalizedUrl)
        currentCoroutineContext().ensureActive()

        val document = Jsoup.parse(html, finalUrl)
        val extracted = extractReadableContent(document, finalUrl)
        if (extracted.text.length < 20) {
            throw IOException("No readable text could be extracted from this web page.")
        }
        return extracted
    }

    internal fun extractReadableContent(document: Document, finalUrl: String): LinkExtractionResult {
        val pageTitle = document.title().trim()
            .ifEmpty { document.selectFirst("meta[property=og:title]")?.attr("content")?.trim().orEmpty() }
            .ifEmpty { document.selectFirst("h1")?.text()?.trim().orEmpty() }
            .ifEmpty {
                runCatching { URI(finalUrl).host.orEmpty().removePrefix("www.") }.getOrDefault(finalUrl)
            }

        document.select(NOISE_SELECTORS).remove()

        val articleCandidate = document.selectFirst("article")
        val mainCandidate = document.selectFirst("main, [role=main]")
        val contentRoot: Element = when {
            articleCandidate != null && articleCandidate.text().trim().length >= 200 -> articleCandidate
            mainCandidate != null && mainCandidate.text().trim().length >= 200 -> mainCandidate
            document.body() != null -> document.body()
            else -> document
        }

        val text = extractParagraphText(contentRoot)
        return LinkExtractionResult(
            title = pageTitle,
            finalUrl = finalUrl,
            text = text,
        )
    }

    private fun extractParagraphText(root: Element): String {
        val clone = root.clone()
        clone.select("br").after("\\n")
        clone.select("p, h1, h2, h3, h4, h5, h6, li, blockquote, pre, tr, section, article, div")
            .after("\\n\\n")

        val raw = clone.text()
            .replace("\\n", "\n")
            .replace("\u00A0", " ")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex(" ?\\n ?"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        return raw
    }

    private fun assertPublicUrl(urlString: String, requireHttps: Boolean = false) {
        val uri = runCatching { URI(urlString) }.getOrNull()
            ?: throw IOException("Invalid web address.")
        val scheme = uri.scheme?.lowercase()
        if (requireHttps && scheme != "https") {
            throw IOException("Blocked insecure redirect to non-HTTPS URL.")
        }
        if (scheme != "http" && scheme != "https") {
            throw IOException("Unsupported URL scheme.")
        }
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) {
            throw IOException("Invalid host in web address.")
        }
        if (host.equals("localhost", ignoreCase = true) ||
            host.endsWith(".local", ignoreCase = true) ||
            host.endsWith(".internal", ignoreCase = true)
        ) {
            throw IOException("Access to local or private addresses is not allowed.")
        }
        val addresses = runCatching { java.net.InetAddress.getAllByName(host) }.getOrNull()
            ?: throw IOException("Could not resolve host.")
        for (addr in addresses) {
            if (addr.isLoopbackAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress ||
                addr.isAnyLocalAddress ||
                addr.isMulticastAddress
            ) {
                throw IOException("Access to private or local network addresses is not allowed.")
            }
        }
    }

    private suspend fun downloadHtml(startUrl: String): Pair<String, String> {
        var currentUrl = startUrl
        var wasHttps = currentUrl.startsWith("https://", ignoreCase = true)
        var redirects = 0

        while (redirects <= MAX_REDIRECTS) {
            currentCoroutineContext().ensureActive()
            assertPublicUrl(currentUrl, requireHttps = wasHttps)
            if (currentUrl.startsWith("https://", ignoreCase = true)) {
                wasHttps = true
            }
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-IN,en;q=0.9,hi;q=0.8")
            }

            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank()) {
                        throw IOException("Redirect location missing (HTTP $code).")
                    }
                    val resolved = URL(URL(currentUrl), location).toString()
                    assertPublicUrl(resolved, requireHttps = wasHttps)
                    currentUrl = resolved
                    redirects++
                    continue
                }

                if (code !in 200..299) {
                    throw IOException("Could not load web page (HTTP $code).")
                }

                val contentType = connection.contentType.orEmpty()
                if (contentType.isNotBlank() &&
                    !contentType.contains("text/", ignoreCase = true) &&
                    !contentType.contains("html", ignoreCase = true) &&
                    !contentType.contains("xml", ignoreCase = true)
                ) {
                    throw IOException("This link does not point to a readable web page.")
                }

                val charset = parseCharset(contentType)
                val bytes = connection.inputStream.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = stream.read(buf)
                        if (read < 0) break
                        total += read
                        if (total > TextExtractionLimits.MAX_LINK_RESPONSE_BYTES) {
                            throw IOException("This web page is too large to import safely.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                return currentUrl to String(bytes, charset)
            } finally {
                connection.disconnect()
            }
        }

        throw IOException("Too many redirects while loading this web page.")
    }

    private fun parseCharset(contentType: String): Charset {
        val match = Regex("charset=([A-Za-z0-9._-]+)", RegexOption.IGNORE_CASE).find(contentType)
        val name = match?.groupValues?.getOrNull(1)?.trim()
        if (!name.isNullOrBlank()) {
            runCatching { return Charset.forName(name) }
        }
        return StandardCharsets.UTF_8
    }
}
