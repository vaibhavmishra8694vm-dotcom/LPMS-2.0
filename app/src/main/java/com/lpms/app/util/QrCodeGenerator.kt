package com.lpms.app.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.lpms.app.data.AdvocateProfileEntity
import java.net.URLEncoder

data class QrMatrix(
    val size: Int,
    val modules: BooleanArray,
) {
    fun get(row: Int, col: Int): Boolean = modules[row * size + col]
}

object QrCodeGenerator {

    private val UPI_ID_REGEX = Regex("^[a-zA-Z0-9._-]{2,}@[a-zA-Z0-9.-]{2,}$")

    fun isValidUpiId(upiId: String): Boolean {
        val trimmed = upiId.trim()
        return trimmed.isNotEmpty() && UPI_ID_REGEX.matches(trimmed)
    }

    fun buildUpiUri(upiId: String, payeeName: String): String {
        val cleanPa = upiId.trim()
        val cleanPn = payeeName.trim()
        val sb = StringBuilder("upi://pay?pa=").append(cleanPa)
        if (cleanPn.isNotEmpty()) {
            val encodedName = URLEncoder.encode(cleanPn, "UTF-8").replace("+", "%20")
            sb.append("&pn=").append(encodedName)
        }
        sb.append("&cu=INR")
        return sb.toString()
    }

    /**
     * Renders a QrMatrix onto a crisp square white-background Bitmap with standard quiet zone.
     */
    fun renderToBitmap(
        matrix: QrMatrix,
        sizePx: Int = 1024,
        quietZoneModules: Int = 4,
    ): Bitmap {
        val count = matrix.size.coerceAtLeast(1)
        val totalModules = count + quietZoneModules * 2
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val cell = sizePx.toFloat() / totalModules.toFloat()
        val paint = Paint().apply {
            color = Color.BLACK
            isAntiAlias = false
            style = Paint.Style.FILL
        }

        for (r in 0 until count) {
            for (c in 0 until count) {
                if (matrix.get(r, c)) {
                    val left = (c + quietZoneModules) * cell
                    val top = (r + quietZoneModules) * cell
                    canvas.drawRect(left, top, left + cell + 0.5f, top + cell + 0.5f, paint)
                }
            }
        }
        return bitmap
    }

    private fun escapeVCard(value: String): String {
        com.lpms.app.rust.LpmsRustCore.escapeVCardOrNull(value)?.let { return it }
        return value
            .replace("\\", "\\\\")
            .replace("\r\n", "\\n")
            .replace("\r", "\\n")
            .replace("\n", "\\n")
            .replace(";", "\\;")
            .replace(",", "\\,")
    }

    private fun truncateUtf8(bytes: ByteArray, maxBytes: Int): ByteArray {
        if (bytes.size <= maxBytes) return bytes
        val asText = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull()
        if (asText != null) {
            com.lpms.app.rust.LpmsRustCore.truncateUtf8BytesOrNull(asText, maxBytes)
                ?.let { return it.toByteArray(Charsets.UTF_8) }
        }
        var end = maxBytes
        // Back up over UTF-8 continuation bytes (10xxxxxx) so we never split a multi-byte character
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) {
            end--
        }
        return bytes.copyOf(end)
    }

    fun buildVCard(profile: AdvocateProfileEntity): String {
        val fn = profile.formattedAdvocateName.ifBlank { "Advocate" }
        val url = profile.website.trim().let {
            if (it.isEmpty()) ""
            else if (it.startsWith("http://", true) || it.startsWith("https://", true)) it
            else "https://$it"
        }
        val cleanAddr = profile.officeAddress.trim()
            .replace("\r\n", ", ").replace("\r", ", ").replace("\n", ", ")
        com.lpms.app.rust.LpmsRustCore.buildAdvocateVCardOrNull(
            fullName = fn,
            designation = profile.designation,
            mobile = profile.fullMobile,
            altMobile = profile.fullAlternateMobile,
            email = profile.email,
            website = url,
            officeAddress = cleanAddr,
            barNo = profile.barCouncilNo,
            maxBytes = 0,
        )?.let { return it }

        val sb = StringBuilder()
        sb.append("BEGIN:VCARD\nVERSION:3.0\n")
        sb.append("FN:").append(escapeVCard(fn)).append('\n')
        if (profile.designation.isNotBlank()) {
            sb.append("TITLE:").append(escapeVCard(profile.designation.trim())).append('\n')
        }
        if (profile.fullMobile.isNotBlank()) {
            sb.append("TEL;TYPE=CELL:").append(escapeVCard(profile.fullMobile.replace(" ", ""))).append('\n')
        }
        if (profile.fullAlternateMobile.isNotBlank()) {
            sb.append("TEL;TYPE=WORK:").append(escapeVCard(profile.fullAlternateMobile.replace(" ", ""))).append('\n')
        }
        if (profile.email.isNotBlank()) {
            sb.append("EMAIL:").append(escapeVCard(profile.email.trim())).append('\n')
        }
        if (url.isNotEmpty()) {
            sb.append("URL:").append(escapeVCard(url)).append('\n')
        }
        if (cleanAddr.isNotEmpty()) {
            sb.append("ADR:;;").append(escapeVCard(cleanAddr)).append(";;;;\n")
        }
        if (profile.barCouncilNo.isNotBlank()) {
            sb.append("NOTE:Bar Council No. ").append(escapeVCard(profile.barCouncilNo.trim())).append('\n')
        }
        sb.append("END:VCARD")
        return sb.toString()
    }

    private data class VersionSpec(
        val version: Int,
        val totalDataCodewords: Int,
        val ecCodewordsPerBlock: Int,
        val group1Blocks: Int,
        val group1DataPerBlock: Int,
        val group2Blocks: Int = 0,
        val group2DataPerBlock: Int = 0,
        val alignmentCenters: IntArray = intArrayOf(),
    )

    // ISO/IEC 18004 ECC-L specs for Versions 1..10
    private val VERSION_SPECS = listOf(
        VersionSpec(1, 19, 7, 1, 19),
        VersionSpec(2, 34, 10, 1, 34, alignmentCenters = intArrayOf(6, 18)),
        VersionSpec(3, 55, 15, 1, 55, alignmentCenters = intArrayOf(6, 22)),
        VersionSpec(4, 80, 20, 1, 80, alignmentCenters = intArrayOf(6, 26)),
        VersionSpec(5, 108, 26, 1, 108, alignmentCenters = intArrayOf(6, 30)),
        VersionSpec(6, 136, 18, 2, 68, alignmentCenters = intArrayOf(6, 34)),
        VersionSpec(7, 156, 20, 2, 78, alignmentCenters = intArrayOf(6, 22, 38)),
        VersionSpec(8, 194, 24, 2, 97, alignmentCenters = intArrayOf(6, 24, 42)),
        VersionSpec(9, 232, 30, 2, 116, alignmentCenters = intArrayOf(6, 26, 46)),
        VersionSpec(10, 274, 18, 2, 68, 2, 69, alignmentCenters = intArrayOf(6, 28, 50)),
    )

    private val VERSION_INFO_BITS = mapOf(
        7 to 0x07C94,
        8 to 0x085BC,
        9 to 0x09A99,
        10 to 0x0A4D3,
    )

    fun encode(text: String): QrMatrix {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        // Truncate safely on UTF-8 codepoint boundary beyond Version 10 capacity (271 bytes)
        val payload = truncateUtf8(rawBytes, 271)

        val spec = VERSION_SPECS.firstOrNull { candidate ->
            val charCountBits = if (candidate.version <= 9) 8 else 16
            val neededBits = 4 + charCountBits + payload.size * 8
            neededBits <= candidate.totalDataCodewords * 8
        } ?: VERSION_SPECS.last()

        val dataCodewords = encodeDataCodewords(payload, spec)
        val interleaved = buildInterleavedCodewords(dataCodewords, spec)
        return renderMatrix(spec, interleaved)
    }

    private fun encodeDataCodewords(payload: ByteArray, spec: VersionSpec): IntArray {
        val bits = ArrayList<Int>(spec.totalDataCodewords * 8)

        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator: 0100
        appendBits(0b0100, 4)
        val charCountBits = if (spec.version <= 9) 8 else 16
        appendBits(payload.size, charCountBits)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val maxBits = spec.totalDataCodewords * 8
        // Terminator (up to 4 zero bits)
        val terminatorBits = minOf(4, maxBits - bits.size)
        repeat(terminatorBits) { bits.add(0) }
        // Pad to byte boundary
        while (bits.size % 8 != 0) {
            bits.add(0)
        }

        val codewords = IntArray(spec.totalDataCodewords)
        var byteIndex = 0
        var i = 0
        while (i < bits.size && byteIndex < codewords.size) {
            var value = 0
            for (b in 0 until 8) {
                value = (value shl 1) or bits[i + b]
            }
            codewords[byteIndex++] = value
            i += 8
        }

        // Alternating pad codewords 0xEC, 0x11
        var toggle = true
        while (byteIndex < codewords.size) {
            codewords[byteIndex++] = if (toggle) 0xEC else 0x11
            toggle = !toggle
        }
        return codewords
    }

    private fun buildInterleavedCodewords(data: IntArray, spec: VersionSpec): IntArray {
        val dataBlocks = ArrayList<IntArray>()
        val ecBlocks = ArrayList<IntArray>()
        val generator = reedSolomonGenerator(spec.ecCodewordsPerBlock)

        var offset = 0
        repeat(spec.group1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group1DataPerBlock)
            offset += spec.group1DataPerBlock
            dataBlocks.add(block)
            ecBlocks.add(reedSolomonRemainder(block, generator))
        }
        repeat(spec.group2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.group2DataPerBlock)
            offset += spec.group2DataPerBlock
            dataBlocks.add(block)
            ecBlocks.add(reedSolomonRemainder(block, generator))
        }

        val totalBlocks = dataBlocks.size
        val totalLength = spec.totalDataCodewords + totalBlocks * spec.ecCodewordsPerBlock
        val result = IntArray(totalLength)
        var out = 0

        val maxDataLen = dataBlocks.maxOf { it.size }
        for (col in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (col < block.size) {
                    result[out++] = block[col]
                }
            }
        }
        for (col in 0 until spec.ecCodewordsPerBlock) {
            for (ec in ecBlocks) {
                result[out++] = ec[col]
            }
        }
        return result
    }

    private fun gfMultiply(a: Int, b: Int): Int {
        var x = a
        var y = b
        var product = 0
        repeat(8) {
            if ((y and 1) != 0) product = product xor x
            val highBit = (x and 0x80) != 0
            x = (x shl 1) and 0xFF
            if (highBit) x = x xor 0x1D
            y = y ushr 1
        }
        return product
    }

    private fun reedSolomonGenerator(degree: Int): IntArray {
        var poly = intArrayOf(1)
        var root = 1
        repeat(degree) {
            val next = IntArray(poly.size + 1)
            for (i in poly.indices) {
                next[i] = next[i] xor poly[i]
                next[i + 1] = next[i + 1] xor gfMultiply(poly[i], root)
            }
            poly = next
            root = gfMultiply(root, 2)
        }
        return poly
    }

    private fun reedSolomonRemainder(data: IntArray, generator: IntArray): IntArray {
        val ecLen = generator.size - 1
        val remainder = IntArray(ecLen)
        for (byte in data) {
            val factor = byte xor remainder[0]
            for (i in 0 until ecLen - 1) {
                remainder[i] = remainder[i + 1]
            }
            remainder[ecLen - 1] = 0
            for (i in 0 until ecLen) {
                remainder[i] = remainder[i] xor gfMultiply(generator[i + 1], factor)
            }
        }
        return remainder
    }

    private fun renderMatrix(spec: VersionSpec, codewords: IntArray): QrMatrix {
        val size = 17 + 4 * spec.version
        val modules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        fun setFunction(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r * size + c] = dark
                isFunction[r * size + c] = true
            }
        }

        // Finder patterns + separators
        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dark = (dr in 0..6 && dc in 0..6) && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setFunction(r, c, dark)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (rCenter in centers) {
            for (cCenter in centers) {
                val overlapsFinder =
                    (rCenter <= 8 && cCenter <= 8) ||
                        (rCenter <= 8 && cCenter >= size - 9) ||
                        (rCenter >= size - 9 && cCenter <= 8)
                if (overlapsFinder) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFunction(rCenter + dr, cCenter + dc, dist != 1)
                    }
                }
            }
        }

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            if (!isFunction[6 * size + i]) setFunction(6, i, dark)
            if (!isFunction[i * size + 6]) setFunction(i, 6, dark)
        }

        // Dark module
        setFunction(size - 8, 8, true)

        // Reserve format info strips
        for (i in 0..8) {
            if (i != 6) {
                if (!isFunction[8 * size + i]) setFunction(8, i, false)
                if (!isFunction[i * size + 8]) setFunction(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunction(8, size - 1 - i, false)
        }
        for (i in 0..6) {
            setFunction(size - 1 - i, 8, false)
        }

        // Version info for Version >= 7
        VERSION_INFO_BITS[spec.version]?.let { versionBits ->
            for (i in 0 until 18) {
                val bit = ((versionBits ushr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunction(a, b, bit)
                setFunction(b, a, bit)
            }
        }

        // Place data bits in zigzag columns with Mask 0 ((r + c) % 2 == 0)
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var upward = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunction[row * size + c]) {
                        val rawDark = if (bitIdx < totalBits) {
                            val cw = codewords[bitIdx ushr 3]
                            ((cw ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        bitIdx++
                        val masked = if ((row + c) % 2 == 0) !rawDark else rawDark
                        modules[row * size + c] = masked
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Write Format Info for ECC-L (01) + Mask 0 (000) -> 0x77C4
        val formatBits = 0x77C4
        for (i in 0..5) setFunction(8, i, ((formatBits ushr (14 - i)) and 1) != 0)
        setFunction(8, 7, ((formatBits ushr 8) and 1) != 0)
        setFunction(8, 8, ((formatBits ushr 7) and 1) != 0)
        setFunction(7, 8, ((formatBits ushr 6) and 1) != 0)
        for (i in 9..14) setFunction(14 - i, 8, ((formatBits ushr (14 - i)) and 1) != 0)

        for (i in 0..7) setFunction(8, size - 1 - i, ((formatBits ushr i) and 1) != 0)
        for (i in 0..6) setFunction(size - 1 - i, 8, ((formatBits ushr (14 - i)) and 1) != 0)
        setFunction(size - 8, 8, true)

        return QrMatrix(size = size, modules = modules)
    }
}
