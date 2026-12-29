package com.lpms.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.lpms.app.rust.LpmsRustCore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full ZIP backup archive containing:
 * - `backup.json` (Room DB snapshot including sources, chunks, and fee_entries)
 * - `case_documents/...` (all PDFs and scanned case images)
 * - `research_sources/...` (all imported research PDFs/images)
 * - `advocate_photo.jpg` (if present)
 * - `payment_qr.png` (if present)
 *
 * When a passphrase is supplied, the archive is encrypted with our zero-dependency Rust
 * PBKDF2-HMAC-SHA256 (100,000 rounds) + Encrypt-then-MAC (`LPMSENC1`, `.lpmsbak`).
 * Import enforces strict Zip Slip canonical path checks.
 */
object ZipBackupManager {

    private const val MAX_ZIP_ENTRY_BYTES = 80L * 1024L * 1024L

    suspend fun exportFullBackup(
        context: Context,
        passphrase: String = "",
    ): File = withContext(Dispatchers.IO) {
        val db = LpmsDatabase.getInstance(context)
        val jsonFile = BackupManager.exportBackupToShareableFile(context)
        val rootJson = JSONObject(jsonFile.readText(Charsets.UTF_8))

        // Include fee_entries in full archive
        val fees = db.feeDao().getAllOnce()
        val feesArr = JSONArray()
        for (f in fees) {
            feesArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("caseId", f.caseId)
                    put("kind", f.kind)
                    put("amountRupees", f.amountRupees)
                    put("date", f.date)
                    put("description", f.description)
                    put("paymentMode", f.paymentMode)
                    put("receiptNumber", f.receiptNumber)
                    put("createdAt", f.createdAt)
                }
            )
        }
        rootJson.put("feeEntries", feesArr)

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                fun putBytes(entryName: String, data: ByteArray) {
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(data)
                    zos.closeEntry()
                }

                fun addDirRecursive(dir: File, prefix: String) {
                    if (!dir.exists() || !dir.isDirectory) return
                    dir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(dir).invariantSeparatorsPath
                        val entry = ZipEntry("$prefix/$rel")
                        zos.putNextEntry(entry)
                        f.inputStream().use { input -> input.copyTo(zos) }
                        zos.closeEntry()
                    }
                }

                putBytes("backup.json", rootJson.toString().toByteArray(Charsets.UTF_8))
                addDirRecursive(File(context.filesDir, "case_documents"), "case_documents")
                addDirRecursive(File(context.filesDir, "research_sources"), "research_sources")

                context.filesDir.listFiles { file ->
                    file.isFile && file.name.startsWith("advocate_photo_") && file.name.endsWith(".jpg")
                }?.firstOrNull()?.let { photo ->
                    zos.putNextEntry(ZipEntry("advocate_photo.jpg"))
                    photo.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }

                val qrFile = File(context.filesDir, "payment_qr.png")
                if (qrFile.exists() && qrFile.isFile) {
                    zos.putNextEntry(ZipEntry("payment_qr.png"))
                    qrFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            baos.toByteArray()
        }

        val cleanPass = passphrase.trim()
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val dateStamp = DiaryDate.today()

        val (outFile, outBytes) = if (cleanPass.isNotEmpty()) {
            val rng = SecureRandom()
            val salt = ByteArray(16).also { rng.nextBytes(it) }
            val nonce = ByteArray(16).also { rng.nextBytes(it) }
            val encrypted = LpmsRustCore.encryptBackupOrNull(zipBytes, cleanPass, salt, nonce)
                ?: throw IllegalStateException("Rust encryption engine is unavailable on this build.")
            File(backupDir, "LPMS_Full_Backup_${dateStamp}.lpmsbak") to encrypted
        } else {
            File(backupDir, "LPMS_Full_Backup_${dateStamp}.zip") to zipBytes
        }

        val tmpFile = File(backupDir, "${outFile.name}.tmp")
        try {
            tmpFile.writeBytes(outBytes)
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
            }
        } finally {
            if (tmpFile.exists()) tmpFile.delete()
        }
        outFile
    }

    fun shareBackupFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val mime = if (file.name.endsWith(".zip")) "application/zip" else "application/octet-stream"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "LPMS Full Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Full LPMS Backup")) }
    }

    suspend fun importFullBackup(
        context: Context,
        uri: Uri,
        passphrase: String = "",
    ): BackupSummary = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read backup archive.")

        val zipBytes = if (LpmsRustCore.isEncryptedBackup(rawBytes)) {
            if (passphrase.isBlank()) {
                throw IllegalArgumentException("This backup is encrypted. Please enter your passphrase.")
            }
            LpmsRustCore.decryptBackupOrNull(rawBytes, passphrase.trim())
                ?: throw IllegalArgumentException("Wrong passphrase or corrupted encrypted backup.")
        } else {
            rawBytes
        }

        val stageDir = File(context.cacheDir, "zip_restore_stage").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        try {
            val stageCanonical = stageDir.canonicalPath + File.separator
            var jsonFile: File? = null

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }
                    if (!LpmsRustCore.isSafeZipEntryName(entry.name)) {
                        throw SecurityException("Blocked unsafe path in backup archive.")
                    }
                    val target = File(stageDir, entry.name)
                    if (!target.canonicalPath.startsWith(stageCanonical)) {
                        throw SecurityException("Blocked unsafe path in backup archive.")
                    }
                    target.parentFile?.mkdirs()
                    var total = 0L
                    target.outputStream().use { out ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = zis.read(buf)
                            if (r < 0) break
                            total += r
                            if (total > MAX_ZIP_ENTRY_BYTES) {
                                throw IllegalStateException("Backup entry exceeds safety size limit.")
                            }
                            out.write(buf, 0, r)
                        }
                    }
                    if (entry.name == "backup.json") jsonFile = target
                    zis.closeEntry()
                }
            }

            val backupJson = jsonFile ?: throw IllegalArgumentException("Archive is missing backup.json.")

            // Restore binary files safely into app storage
            val restoredCaseDocs = File(stageDir, "case_documents")
            if (restoredCaseDocs.exists()) {
                val destRoot = File(context.filesDir, "case_documents").apply {
                    if (exists()) deleteRecursively()
                    mkdirs()
                }
                restoredCaseDocs.copyRecursively(destRoot, overwrite = true)
            }
            val restoredSources = File(stageDir, "research_sources")
            if (restoredSources.exists()) {
                val destRoot = File(context.filesDir, "research_sources").apply {
                    if (exists()) deleteRecursively()
                    mkdirs()
                }
                restoredSources.copyRecursively(destRoot, overwrite = true)
            }
            val restoredPhoto = File(stageDir, "advocate_photo.jpg")
            var restoredPhotoPath: String? = null
            if (restoredPhoto.exists()) {
                val destPhoto = File(context.filesDir, "advocate_photo_${System.currentTimeMillis()}.jpg")
                restoredPhoto.copyTo(destPhoto, overwrite = true)
                restoredPhotoPath = destPhoto.absolutePath
            }
            val restoredQr = File(stageDir, "payment_qr.png")
            if (restoredQr.exists()) {
                restoredQr.copyTo(File(context.filesDir, "payment_qr.png"), overwrite = true)
            }

            val jsonUri = Uri.fromFile(backupJson)
            val summary = BackupManager.importBackupFromUri(context, jsonUri)

            val db = LpmsDatabase.getInstance(context)
            if (restoredPhotoPath != null) {
                db.profileDao().getProfile()?.let { prof ->
                    db.profileDao().upsertProfile(prof.copy(photoPath = restoredPhotoPath))
                }
            }

            // Restore fee_entries if present
            val rootObj = JSONObject(backupJson.readText(Charsets.UTF_8))
            val feesArr = rootObj.optJSONArray("feeEntries")
            if (feesArr != null) {
                val validCaseIds = db.caseDao().getAllCasesOnce().map { it.id }.toSet()
                db.feeDao().deleteAll()
                for (i in 0 until feesArr.length()) {
                    val o = feesArr.optJSONObject(i) ?: continue
                    val cid = o.optLong("caseId", 0L)
                    if (cid !in validCaseIds) continue
                    db.feeDao().insert(
                        FeeEntry(
                            id = o.optLong("id", 0L),
                            caseId = cid,
                            kind = o.optString("kind", FeeEntryKind.PAYMENT),
                            amountRupees = o.optLong("amountRupees", 0L),
                            date = o.optString("date", DiaryDate.today()),
                            description = o.optString("description"),
                            paymentMode = o.optString("paymentMode", "UPI"),
                            receiptNumber = o.optString("receiptNumber"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        )
                    )
                }
            }

            summary
        } finally {
            stageDir.deleteRecursively()
        }
    }
}
