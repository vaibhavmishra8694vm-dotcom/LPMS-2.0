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
)

object BackupManager {

    private const val BACKUP_FORMAT_VERSION = 1

    suspend fun exportBackupToShareableFile(context: Context): File = withContext(Dispatchers.IO) {
        val db = LpmsDatabase.getInstance(context)
        val clients = db.clientDao().getAllClientsOnce()
        val cases = db.caseDao().getAllCasesOnce()
        val hearings = db.diaryDao().getAllHearingsOnce()
        val profile = db.profileDao().getProfile()
        val notebooks = db.notebookDao().getAllOnce()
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
        outFile.writeText(root.toString(2), Charsets.UTF_8)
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
        context.startActivity(Intent.createChooser(intent, "Export LPMS Backup"))
    }

    suspend fun importBackupFromUri(context: Context, uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("Could not read backup file")
        val root = JSONObject(jsonText)
        if (root.optString("app") != "LPMS") {
            throw IllegalArgumentException("This file is not a valid LPMS backup.")
        }

        val db = LpmsDatabase.getInstance(context)
        val clientsArr = root.optJSONArray("clients") ?: JSONArray()
        val casesArr = root.optJSONArray("cases") ?: JSONArray()
        val hearingsArr = root.optJSONArray("hearings") ?: JSONArray()
        val notebooksArr = root.optJSONArray("notebooks") ?: JSONArray()
        val caseDocumentsArr = root.optJSONArray("caseDocuments") ?: JSONArray()
        val caseNotesArr = root.optJSONArray("caseNotes") ?: JSONArray()
        val draftsArr = root.optJSONArray("drafts") ?: JSONArray()
        val profileObj = root.optJSONObject("profile")

        db.withTransaction {
            db.draftDao().deleteAll()
            db.caseDocumentDao().deleteAll()
            db.caseNoteDao().deleteAll()
            db.diaryDao().deleteAllHearings()
            db.caseDao().deleteAllCases()
            db.clientDao().deleteAllClients()
            db.notebookDao().deleteAll()

            for (i in 0 until clientsArr.length()) {
                val obj = clientsArr.getJSONObject(i)
                db.clientDao().insertClient(
                    ClientEntity(
                        id = obj.optLong("id", 0L),
                        name = obj.optString("name"),
                        phone = obj.optString("phone"),
                        phoneCountryCode = obj.optString("phoneCountryCode", "+91"),
                        alternatePhone = obj.optString("alternatePhone"),
                        alternatePhoneCountryCode = obj.optString("alternatePhoneCountryCode", "+91"),
                        email = obj.optString("email"),
                        address = obj.optString("address"),
                        notes = obj.optString("notes"),
                        createdDate = obj.optString("createdDate", DiaryDate.today()),
                    )
                )
            }

            for (i in 0 until casesArr.length()) {
                val obj = casesArr.getJSONObject(i)
                db.caseDao().insertCase(
                    CaseEntity(
                        id = obj.optLong("id", 0L),
                        clientId = if (obj.isNull("clientId")) null else obj.optLong("clientId"),
                        caseNumber = obj.optString("caseNumber"),
                        court = obj.optString("court"),
                        caseType = obj.optString("caseType", CaseType.CIVIL),
                        petitioner = obj.optString("petitioner"),
                        respondent = obj.optString("respondent"),
                        parties = obj.optString("parties"),
                        ourSide = obj.optString("ourSide", OurSide.PETITIONER),
                        filingDate = if (obj.isNull("filingDate")) null else obj.optString("filingDate"),
                        currentStage = obj.optString("currentStage"),
                        status = obj.optString("status", CaseStatus.ACTIVE),
                        disposalDate = if (obj.isNull("disposalDate")) null else obj.optString("disposalDate"),
                        notes = obj.optString("notes"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }

            for (i in 0 until hearingsArr.length()) {
                val obj = hearingsArr.getJSONObject(i)
                db.diaryDao().insertHearing(
                    HearingEntity(
                        id = obj.optLong("id", 0L),
                        caseId = obj.optLong("caseId"),
                        date = obj.optString("date"),
                        rowIndex = obj.optInt("rowIndex", 0),
                        previousDate = if (obj.isNull("previousDate")) null else obj.optString("previousDate"),
                        purpose = obj.optString("purpose"),
                        proceedings = obj.optString("proceedings"),
                        nextDate = if (obj.isNull("nextDate")) null else obj.optString("nextDate"),
                        carriedFromHearingId = if (obj.isNull("carriedFromHearingId")) {
                            null
                        } else {
                            obj.optLong("carriedFromHearingId")
                        },
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    )
                )
            }

            if (profileObj != null) {
                val existingPhoto = db.profileDao().getProfile()?.photoPath
                db.profileDao().upsertProfile(
                    AdvocateProfileEntity(
                        id = AdvocateProfileEntity.SINGLETON_ID,
                        fullName = profileObj.optString("fullName"),
                        designation = profileObj.optString("designation"),
                        barCouncilNo = profileObj.optString("barCouncilNo"),
                        mobile = profileObj.optString("mobile"),
                        mobileCountryCode = profileObj.optString("mobileCountryCode", "+91"),
                        alternateMobile = profileObj.optString("alternateMobile"),
                        alternateMobileCountryCode = profileObj.optString("alternateMobileCountryCode", "+91"),
                        email = profileObj.optString("email"),
                        website = profileObj.optString("website"),
                        officeAddress = profileObj.optString("officeAddress"),
                        photoPath = existingPhoto,
                        selectedTemplate = profileObj.optString(
                            "selectedTemplate",
                            BusinessCardTemplate.CLASSIC_NAVY.id,
                        ),
                    )
                )
            }

            for (i in 0 until notebooksArr.length()) {
                val obj = notebooksArr.getJSONObject(i)
                db.notebookDao().insert(
                    Notebook(
                        id = obj.optLong("id", 0L),
                        title = obj.optString("title", NotebookEmojiMatcher.DEFAULT_TITLE),
                        emoji = obj.optString("emoji", NotebookEmojiMatcher.DEFAULT_EMOJI),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }

            for (i in 0 until caseDocumentsArr.length()) {
                val obj = caseDocumentsArr.getJSONObject(i)
                db.caseDocumentDao().insert(
                    CaseDocument(
                        id = obj.optLong("id", 0L),
                        caseId = obj.optLong("caseId"),
                        title = obj.optString("title"),
                        docType = obj.optString("docType", CaseDocumentType.OTHER),
                        filePath = obj.optString("filePath"),
                        mimeType = obj.optString("mimeType", "application/octet-stream"),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        pageCount = if (obj.isNull("pageCount")) null else obj.optInt("pageCount"),
                        addedAt = obj.optLong("addedAt", System.currentTimeMillis()),
                        note = if (obj.isNull("note")) null else obj.optString("note"),
                    )
                )
            }

            for (i in 0 until caseNotesArr.length()) {
                val obj = caseNotesArr.getJSONObject(i)
                db.caseNoteDao().insert(
                    CaseNote(
                        id = obj.optLong("id", 0L),
                        caseId = obj.optLong("caseId"),
                        text = obj.optString("text"),
                        pinned = obj.optBoolean("pinned", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }

            for (i in 0 until draftsArr.length()) {
                val obj = draftsArr.getJSONObject(i)
                db.draftDao().insert(
                    Draft(
                        id = obj.optLong("id", 0L),
                        title = obj.optString("title", "Untitled Draft"),
                        body = obj.optString("body"),
                        templateType = obj.optString("templateType", DraftTemplateType.BLANK),
                        caseId = if (obj.isNull("caseId")) null else obj.optLong("caseId"),
                        useLetterhead = obj.optBoolean("useLetterhead", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    )
                )
            }
        }

        BackupSummary(
            clientsCount = clientsArr.length(),
            casesCount = casesArr.length(),
            hearingsCount = hearingsArr.length(),
            notebooksCount = notebooksArr.length(),
        )
    }

    suspend fun clearAllAppData(context: Context) = withContext(Dispatchers.IO) {
        val db = LpmsDatabase.getInstance(context)
        db.withTransaction {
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
        context.filesDir.listFiles { file ->
            file.name.startsWith("advocate_photo_")
        }?.forEach { it.delete() }
        DocumentFileStore.deleteAllCaseDirectories(context)
        LocalSourceFileStorage.deleteAllManagedFiles(context)
    }
}
