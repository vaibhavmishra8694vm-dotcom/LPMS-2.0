package com.lpms.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(
    val clientsCount: Int,
    val casesCount: Int,
    val hearingsCount: Int,
    val notebooksCount: Int,
    val sourcesCount: Int = 0,
    val chunksCount: Int = 0,
    val caseDocumentsCount: Int = 0,
    val caseNotesCount: Int = 0,
    val draftsCount: Int = 0,
)

object BackupManager {

    private const val BACKUP_FORMAT_VERSION = 2

    private fun optNonNullString(obj: JSONObject, key: String, default: String = ""): String {
        if (!obj.has(key) || obj.isNull(key)) return default
        return obj.optString(key, default)
    }

    private fun optNullableString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optString(key).takeIf { it != "null" }
    }

    private fun optNullableLong(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optLong(key)
    }

    private fun optNullableInt(obj: JSONObject, key: String): Int? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optInt(key)
    }

    suspend fun exportBackupToShareableFile(context: Context): File = withContext(Dispatchers.IO) {
        val db = LpmsDatabase.getInstance(context)
        val clients = db.clientDao().getAllClientsOnce()
        val cases = db.caseDao().getAllCasesOnce()
        val hearings = db.diaryDao().getAllHearingsOnce()
        val profile = db.profileDao().getProfile()
        val notebooks = db.notebookDao().getAllOnce()
        val sources = db.sourceDao().getAllOnce()
        val chunks = db.chunkDao().getAllOnce()
        val caseDocuments = db.caseDocumentDao().getAllOnce()
        val caseNotes = db.caseNoteDao().getAllOnce()
        val drafts = db.draftDao().getAllOnce()

        val root = JSONObject().apply {
            put("app", "LPMS")
            put("backupVersion", BACKUP_FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())

            put("clients", JSONArray().apply {
                clients.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("phone", c.phone)
                            put("phoneCountryCode", c.phoneCountryCode)
                            put("alternatePhone", c.alternatePhone)
                            put("alternatePhoneCountryCode", c.alternatePhoneCountryCode)
                            put("email", c.email)
                            put("address", c.address)
                            put("notes", c.notes)
                            put("createdDate", c.createdDate)
                        }
                    )
                }
            })

            put("cases", JSONArray().apply {
                cases.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("clientId", c.clientId ?: JSONObject.NULL)
                            put("caseNumber", c.caseNumber)
                            put("court", c.court)
                            put("caseType", c.caseType)
                            put("petitioner", c.petitioner)
                            put("respondent", c.respondent)
                            put("parties", c.parties)
                            put("ourSide", c.ourSide)
                            put("filingDate", c.filingDate ?: JSONObject.NULL)
                            put("currentStage", c.currentStage)
                            put("status", c.status)
                            put("disposalDate", c.disposalDate ?: JSONObject.NULL)
                            put("notes", c.notes)
                            put("createdAt", c.createdAt)
                            put("updatedAt", c.updatedAt)
                        }
                    )
                }
            })

            put("hearings", JSONArray().apply {
                hearings.forEach { h ->
                    put(
                        JSONObject().apply {
                            put("id", h.id)
                            put("caseId", h.caseId)
                            put("date", h.date)
                            put("rowIndex", h.rowIndex)
                            put("previousDate", h.previousDate ?: JSONObject.NULL)
                            put("purpose", h.purpose)
                            put("proceedings", h.proceedings)
                            put("nextDate", h.nextDate ?: JSONObject.NULL)
                            put("carriedFromHearingId", h.carriedFromHearingId ?: JSONObject.NULL)
                            put("createdAt", h.createdAt)
                        }
                    )
                }
            })

            if (profile != null) {
                put(
                    "profile",
                    JSONObject().apply {
                        put("fullName", profile.fullName)
                        put("designation", profile.designation)
                        put("barCouncilNo", profile.barCouncilNo)
                        put("mobile", profile.mobile)
                        put("mobileCountryCode", profile.mobileCountryCode)
                        put("alternateMobile", profile.alternateMobile)
                        put("alternateMobileCountryCode", profile.alternateMobileCountryCode)
                        put("email", profile.email)
                        put("website", profile.website)
                        put("officeAddress", profile.officeAddress)
                        put("selectedTemplate", profile.selectedTemplate)
                    },
                )
            }

            put("notebooks", JSONArray().apply {
                notebooks.forEach { n ->
                    put(
                        JSONObject().apply {
                            put("id", n.id)
                            put("title", n.title)
                            put("emoji", n.emoji)
                            put("createdAt", n.createdAt)
                            put("updatedAt", n.updatedAt)
                        }
                    )
                }
            })

            put("sources", JSONArray().apply {
                sources.forEach { s ->
                    put(
                        JSONObject().apply {
                            put("id", s.id)
                            put("notebookId", s.notebookId)
                            put("type", s.type)
                            put("title", s.title)
                            put("originalUri", s.originalUri ?: JSONObject.NULL)
                            put("status", s.status)
                            put("errorMessage", s.errorMessage ?: JSONObject.NULL)
                            put("enabled", s.enabled)
                            put("pageCount", s.pageCount)
                            put("charCount", s.charCount)
                            put("createdAt", s.createdAt)
                        }
                    )
                }
            })

            put("chunks", JSONArray().apply {
                chunks.forEach { ch ->
                    put(
                        JSONObject().apply {
                            put("id", ch.id)
                            put("sourceId", ch.sourceId)
                            put("notebookId", ch.notebookId)
                            put("chunkIndex", ch.chunkIndex)
                            put("pageNumber", ch.pageNumber ?: JSONObject.NULL)
                            put("text", ch.text)
                        }
                    )
                }
            })

            put("caseDocuments", JSONArray().apply {
                caseDocuments.forEach { d ->
                    put(
                        JSONObject().apply {
                            put("id", d.id)
                            put("caseId", d.caseId)
                            put("title", d.title)
                            put("docType", d.docType)
                            put("filePath", d.filePath)
                            put("mimeType", d.mimeType)
                            put("sizeBytes", d.sizeBytes)
                            put("pageCount", d.pageCount ?: JSONObject.NULL)
                            put("addedAt", d.addedAt)
                            put("note", d.note ?: JSONObject.NULL)
                        }
                    )
                }
            })

            put("caseNotes", JSONArray().apply {
                caseNotes.forEach { cn ->
                    put(
                        JSONObject().apply {
                            put("id", cn.id)
                            put("caseId", cn.caseId)
                            put("text", cn.text)
                            put("pinned", cn.pinned)
                            put("createdAt", cn.createdAt)
                            put("updatedAt", cn.updatedAt)
                        }
                    )
                }
            })

            put("drafts", JSONArray().apply {
                drafts.forEach { d ->
                    put(
                        JSONObject().apply {
                            put("id", d.id)
                            put("title", d.title)
                            put("body", d.body)
                            put("templateType", d.templateType)
                            put("caseId", d.caseId ?: JSONObject.NULL)
                            put("useLetterhead", d.useLetterhead)
                            put("createdAt", d.createdAt)
                            put("updatedAt", d.updatedAt)
                        }
                    )
                }
            })
        }

        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val fileName = "LPMS_Backup_${DiaryDate.today()}.json"
        val outFile = File(backupDir, fileName)
        val tmpFile = File(backupDir, "$fileName.tmp")
        try {
            tmpFile.writeText(root.toString(), Charsets.UTF_8)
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
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "LPMS Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Export LPMS Backup"))
        }
    }

    suspend fun importBackupFromUri(context: Context, uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: throw IllegalStateException("Could not read backup file")
        com.lpms.app.rust.LpmsRustCore.validateBackupJsonOrNull(jsonText)?.let { validationJson ->
            val vObj = runCatching { JSONObject(validationJson) }.getOrNull()
            if (vObj != null && !vObj.optBoolean("valid", true)) {
                throw IllegalArgumentException(vObj.optString("error", "Invalid LPMS backup file."))
            }
        }
        val root = JSONObject(jsonText)
        if (optNonNullString(root, "app") != "LPMS") {
            throw IllegalArgumentException("This file is not a valid LPMS backup.")
        }
        val version = root.optInt("backupVersion", 1)
        if (version < 1 || version > BACKUP_FORMAT_VERSION) {
            throw IllegalArgumentException("Unsupported backup version ($version). Please update LPMS.")
        }

        val db = LpmsDatabase.getInstance(context)
        val clientsArr = root.optJSONArray("clients") ?: JSONArray()
        val casesArr = root.optJSONArray("cases") ?: JSONArray()
        val hearingsArr = root.optJSONArray("hearings") ?: JSONArray()
        val notebooksArr = root.optJSONArray("notebooks") ?: JSONArray()
        val hasSources = root.has("sources") && root.optJSONArray("sources") != null
        val sourcesArr = root.optJSONArray("sources") ?: JSONArray()
        val hasChunks = root.has("chunks") && root.optJSONArray("chunks") != null
        val chunksArr = root.optJSONArray("chunks") ?: JSONArray()
        val caseDocumentsArr = root.optJSONArray("caseDocuments") ?: JSONArray()
        val caseNotesArr = root.optJSONArray("caseNotes") ?: JSONArray()
        val draftsArr = root.optJSONArray("drafts") ?: JSONArray()
        val profileObj = root.optJSONObject("profile")

        // Cancel in-flight background work so it cannot race with restore
        SourceRepository.getInstance(context).cancelAllJobs()
        OcrJobManager.cancelAll()

        var restoredClients = 0
        var restoredCases = 0
        var restoredHearings = 0
        var restoredNotebooks = 0
        var restoredSources = 0
        var restoredChunks = 0
        var restoredDocs = 0
        var restoredNotes = 0
        var restoredDrafts = 0

        db.withTransaction {
            // Preserve existing research sources/chunks when importing a legacy v1 backup that omitted them
            val preservedSources = if (!hasSources) db.sourceDao().getAllOnce() else emptyList()
            val preservedChunks = if (!hasChunks) db.chunkDao().getAllOnce() else emptyList()
            val existingPhoto = db.profileDao().getProfile()?.photoPath

            db.chunkDao().deleteAll()
            db.sourceDao().deleteAll()
            db.draftDao().deleteAll()
            db.caseDocumentDao().deleteAll()
            db.caseNoteDao().deleteAll()
            db.diaryDao().deleteAllHearings()
            db.caseDao().deleteAllCases()
            db.clientDao().deleteAllClients()
            db.notebookDao().deleteAll()

            val insertedClientIds = HashSet<Long>()
            for (i in 0 until clientsArr.length()) {
                val obj = clientsArr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !insertedClientIds.add(id)) continue
                val actualId = db.clientDao().insertClient(
                    ClientEntity(
                        id = id,
                        name = optNonNullString(obj, "name"),
                        phone = optNonNullString(obj, "phone"),
                        phoneCountryCode = optNonNullString(obj, "phoneCountryCode", "+91"),
                        alternatePhone = optNonNullString(obj, "alternatePhone"),
                        alternatePhoneCountryCode = optNonNullString(obj, "alternatePhoneCountryCode", "+91"),
                        email = optNonNullString(obj, "email"),
                        address = optNonNullString(obj, "address"),
                        notes = optNonNullString(obj, "notes"),
                        createdDate = optNonNullString(obj, "createdDate", DiaryDate.today()),
                    )
                )
                insertedClientIds.add(actualId)
                restoredClients++
            }

            val insertedCaseIds = HashSet<Long>()
            for (i in 0 until casesArr.length()) {
                val obj = casesArr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !insertedCaseIds.add(id)) continue
                val rawClientId = optNullableLong(obj, "clientId")
                val safeClientId = rawClientId?.takeIf { it in insertedClientIds }
                val actualId = db.caseDao().insertCase(
                    CaseEntity(
                        id = id,
                        clientId = safeClientId,
                        caseNumber = optNonNullString(obj, "caseNumber"),
                        court = optNonNullString(obj, "court"),
                        caseType = optNonNullString(obj, "caseType", CaseType.CIVIL),
                        petitioner = optNonNullString(obj, "petitioner"),
                        respondent = optNonNullString(obj, "respondent"),
                        parties = optNonNullString(obj, "parties"),
                        ourSide = optNonNullString(obj, "ourSide", OurSide.PETITIONER),
                        filingDate = optNullableString(obj, "filingDate"),
                        currentStage = optNonNullString(obj, "currentStage"),
                        status = optNonNullString(obj, "status", CaseStatus.ACTIVE),
                        disposalDate = optNullableString(obj, "disposalDate"),
                        notes = optNonNullString(obj, "notes"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
                insertedCaseIds.add(actualId)
                restoredCases++
            }

            val insertedHearingIds = HashSet<Long>()
            for (i in 0 until hearingsArr.length()) {
                val obj = hearingsArr.optJSONObject(i) ?: continue
                val caseId = obj.optLong("caseId", 0L)
                if (caseId !in insertedCaseIds) continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !insertedHearingIds.add(id)) continue
                val actualId = db.diaryDao().insertHearing(
                    HearingEntity(
                        id = id,
                        caseId = caseId,
                        date = optNonNullString(obj, "date"),
                        rowIndex = obj.optInt("rowIndex", 0),
                        previousDate = optNullableString(obj, "previousDate"),
                        purpose = optNonNullString(obj, "purpose"),
                        proceedings = optNonNullString(obj, "proceedings"),
                        nextDate = optNullableString(obj, "nextDate"),
                        carriedFromHearingId = optNullableLong(obj, "carriedFromHearingId"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
                insertedHearingIds.add(actualId)
                restoredHearings++
            }

            if (profileObj != null) {
                db.profileDao().upsertProfile(
                    AdvocateProfileEntity(
                        id = AdvocateProfileEntity.SINGLETON_ID,
                        fullName = optNonNullString(profileObj, "fullName"),
                        designation = optNonNullString(profileObj, "designation"),
                        barCouncilNo = optNonNullString(profileObj, "barCouncilNo"),
                        mobile = optNonNullString(profileObj, "mobile"),
                        mobileCountryCode = optNonNullString(profileObj, "mobileCountryCode", "+91"),
                        alternateMobile = optNonNullString(profileObj, "alternateMobile"),
                        alternateMobileCountryCode = optNonNullString(profileObj, "alternateMobileCountryCode", "+91"),
                        email = optNonNullString(profileObj, "email"),
                        website = optNonNullString(profileObj, "website"),
                        officeAddress = optNonNullString(profileObj, "officeAddress"),
                        photoPath = existingPhoto,
                        selectedTemplate = optNonNullString(
                            profileObj,
                            "selectedTemplate",
                            BusinessCardTemplate.CLASSIC_NAVY.id,
                        ),
                    )
                )
            } else {
                db.profileDao().deleteProfile()
            }

            val insertedNotebookIds = HashSet<Long>()
            for (i in 0 until notebooksArr.length()) {
                val obj = notebooksArr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !insertedNotebookIds.add(id)) continue
                val actualId = db.notebookDao().insert(
                    Notebook(
                        id = id,
                        title = optNonNullString(obj, "title", NotebookEmojiMatcher.DEFAULT_TITLE),
                        emoji = optNonNullString(obj, "emoji", NotebookEmojiMatcher.DEFAULT_EMOJI),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
                insertedNotebookIds.add(actualId)
                restoredNotebooks++
            }

            val insertedSourceIds = HashSet<Long>()
            if (hasSources) {
                for (i in 0 until sourcesArr.length()) {
                    val obj = sourcesArr.optJSONObject(i) ?: continue
                    val notebookId = obj.optLong("notebookId", 0L)
                    if (notebookId !in insertedNotebookIds) continue
                    val id = obj.optLong("id", 0L)
                    if (id > 0L && !insertedSourceIds.add(id)) continue
                    val actualId = db.sourceDao().insert(
                        Source(
                            id = id,
                            notebookId = notebookId,
                            type = optNonNullString(obj, "type", SourceType.NOTE),
                            title = optNonNullString(obj, "title"),
                            originalUri = optNullableString(obj, "originalUri"),
                            status = optNonNullString(obj, "status", SourceStatus.READY),
                            errorMessage = optNullableString(obj, "errorMessage"),
                            enabled = obj.optBoolean("enabled", true),
                            pageCount = obj.optInt("pageCount", 0),
                            charCount = obj.optInt("charCount", 0),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        )
                    )
                    insertedSourceIds.add(actualId)
                    restoredSources++
                }
            } else {
                for (src in preservedSources) {
                    if (src.notebookId !in insertedNotebookIds) continue
                    val actualId = db.sourceDao().insert(src)
                    insertedSourceIds.add(actualId)
                    restoredSources++
                }
            }

            if (hasChunks) {
                val validChunks = mutableListOf<Chunk>()
                val seenChunkIds = HashSet<Long>()
                for (i in 0 until chunksArr.length()) {
                    val obj = chunksArr.optJSONObject(i) ?: continue
                    val sourceId = obj.optLong("sourceId", 0L)
                    val notebookId = obj.optLong("notebookId", 0L)
                    if (sourceId !in insertedSourceIds || notebookId !in insertedNotebookIds) continue
                    val id = obj.optLong("id", 0L)
                    if (id > 0L && !seenChunkIds.add(id)) continue
                    validChunks.add(
                        Chunk(
                            id = id,
                            sourceId = sourceId,
                            notebookId = notebookId,
                            chunkIndex = obj.optInt("chunkIndex", 0),
                            pageNumber = optNullableInt(obj, "pageNumber"),
                            text = optNonNullString(obj, "text"),
                        )
                    )
                }
                validChunks.chunked(200).forEach { batch -> db.chunkDao().insertAll(batch) }
                restoredChunks = validChunks.size
            } else if (preservedChunks.isNotEmpty()) {
                val validChunks = preservedChunks.filter {
                    it.sourceId in insertedSourceIds && it.notebookId in insertedNotebookIds
                }
                validChunks.chunked(200).forEach { batch -> db.chunkDao().insertAll(batch) }
                restoredChunks = validChunks.size
            }

            val seenDocIds = HashSet<Long>()
            for (i in 0 until caseDocumentsArr.length()) {
                val obj = caseDocumentsArr.optJSONObject(i) ?: continue
                val caseId = obj.optLong("caseId", 0L)
                if (caseId !in insertedCaseIds) continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !seenDocIds.add(id)) continue
                val rawPath = optNonNullString(obj, "filePath")
                val safePath = if (DocumentFileStore.isPathInsideCaseDocuments(context, rawPath)) {
                    rawPath
                } else {
                    ""
                }
                db.caseDocumentDao().insert(
                    CaseDocument(
                        id = id,
                        caseId = caseId,
                        title = optNonNullString(obj, "title"),
                        docType = optNonNullString(obj, "docType", CaseDocumentType.OTHER),
                        filePath = safePath,
                        mimeType = optNonNullString(obj, "mimeType", "application/octet-stream"),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        pageCount = optNullableInt(obj, "pageCount"),
                        addedAt = obj.optLong("addedAt", System.currentTimeMillis()),
                        note = optNullableString(obj, "note"),
                    )
                )
                restoredDocs++
            }

            val seenNoteIds = HashSet<Long>()
            for (i in 0 until caseNotesArr.length()) {
                val obj = caseNotesArr.optJSONObject(i) ?: continue
                val caseId = obj.optLong("caseId", 0L)
                if (caseId !in insertedCaseIds) continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !seenNoteIds.add(id)) continue
                db.caseNoteDao().insert(
                    CaseNote(
                        id = id,
                        caseId = caseId,
                        text = optNonNullString(obj, "text"),
                        pinned = obj.optBoolean("pinned", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
                restoredNotes++
            }

            val seenDraftIds = HashSet<Long>()
            for (i in 0 until draftsArr.length()) {
                val obj = draftsArr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id > 0L && !seenDraftIds.add(id)) continue
                val rawCaseId = optNullableLong(obj, "caseId")
                val safeCaseId = rawCaseId?.takeIf { it in insertedCaseIds }
                db.draftDao().insert(
                    Draft(
                        id = id,
                        title = optNonNullString(obj, "title", "Untitled Draft"),
                        body = optNonNullString(obj, "body"),
                        templateType = optNonNullString(obj, "templateType", DraftTemplateType.BLANK),
                        caseId = safeCaseId,
                        useLetterhead = obj.optBoolean("useLetterhead", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
                restoredDrafts++
            }
        }

        // Clear stale case-to-notebook link metadata after restore
        CaseResearchLinker.getInstance(context).clearAll()

        BackupSummary(
            clientsCount = restoredClients,
            casesCount = restoredCases,
            hearingsCount = restoredHearings,
            notebooksCount = restoredNotebooks,
            sourcesCount = restoredSources,
            chunksCount = restoredChunks,
            caseDocumentsCount = restoredDocs,
            caseNotesCount = restoredNotes,
            draftsCount = restoredDrafts,
        )
    }

    suspend fun clearAllAppData(context: Context) = withContext(Dispatchers.IO) {
        SourceRepository.getInstance(context).cancelAllJobs()
        OcrJobManager.cancelAll()

        val db = LpmsDatabase.getInstance(context)
        db.withTransaction {
            db.feeDao().deleteAll()
            db.caseTaskDao().deleteAll()
            db.caseWitnessDao().deleteAll()
            db.chunkDao().deleteAll()
            db.sourceDao().deleteAll()
            db.draftDao().deleteAll()
            db.caseDocumentDao().deleteAll()
            db.caseNoteDao().deleteAll()
            db.diaryDao().deleteAllHearings()
            db.caseDao().deleteAllCases()
            db.clientDao().deleteAllClients()
            db.profileDao().deleteProfile()
            db.notebookDao().deleteAll()
        }

        GeminiSettingsRepository.getInstance(context).clearAll()
        UsageCounter.getInstance(context).reset()
        PaymentQrRepository.getInstance(context).clearAll()
        SettingsRepository.getInstance(context).clearAll()
        CaseResearchLinker.getInstance(context).clearAll()

        context.filesDir.listFiles { file ->
            file.name.startsWith("advocate_photo_") ||
                file.name == "lpms_backup_v9.db" ||
                file.name == "lpms_backup_v10.db"
        }?.forEach { it.delete() }

        DocumentFileStore.deleteAllCaseDirectories(context)
        LocalSourceFileStorage.deleteAllManagedFiles(context)

        listOf("shared_pdfs", "shared_cards", "camera_photos", "backups").forEach { sub ->
            runCatching { File(context.cacheDir, sub).deleteRecursively() }
        }
    }
}
