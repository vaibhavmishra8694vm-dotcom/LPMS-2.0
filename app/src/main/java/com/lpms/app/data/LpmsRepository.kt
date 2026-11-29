package com.lpms.app.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class DiaryEntry(
    val hearing: HearingEntity,
    val caseEntity: CaseEntity,
)

data class CaseDetailData(
    val caseEntity: CaseEntity,
    val client: ClientEntity?,
    val hearings: List<HearingEntity>,
    val documents: List<CaseDocument> = emptyList(),
    val notes: List<CaseNote> = emptyList(),
    val drafts: List<Draft> = emptyList(),
) {
    val nextHearing: HearingEntity?
        get() {
            if (caseEntity.isDisposed) return null
            val today = DiaryDate.today()
            return hearings
                .filter {
                    it.date >= today &&
                        !it.purpose.equals(HearingStage.FILED, ignoreCase = true) &&
                        !it.purpose.equals(HearingStage.DISPOSED, ignoreCase = true)
                }
                .minByOrNull { it.date }
                ?: hearings.filter { it.date > today }.minByOrNull { it.date }
        }

    val editableNextHearingDate: String?
        get() {
            if (caseEntity.isDisposed) return null
            val pendingCarried = hearings.lastOrNull {
                it.carriedFromHearingId != null &&
                    it.purpose.isBlank() &&
                    it.proceedings.isBlank() &&
                    it.nextDate == null
            }
            if (pendingCarried != null) return pendingCarried.date
            return hearings.lastOrNull { !it.nextDate.isNullOrBlank() }?.nextDate
        }
}

data class ClientDetailData(
    val client: ClientEntity,
    val cases: List<CaseListItem>,
)

class LpmsRepository(
    private val database: LpmsDatabase,
    private val appContext: Context? = null,
) {
    private val clientDao: ClientDao = database.clientDao()
    private val caseDao: CaseDao = database.caseDao()
    private val diaryDao: DiaryDao = database.diaryDao()
    private val profileDao: ProfileDao = database.profileDao()
    private val caseDocumentDao: CaseDocumentDao = database.caseDocumentDao()
    private val caseNoteDao: CaseNoteDao = database.caseNoteDao()
    private val draftDao: DraftDao = database.draftDao()

    // -------------------- MIGRATION HELPER --------------------

    /**
     * Idempotently ensures every existing case has a "Filed" hearing on its Filing Date.
     * Safe to invoke multiple times — never creates duplicate "Filed" hearings.
     */
    suspend fun ensureFilingHearingsForExistingCases() {
        database.withTransaction {
            val allCases = caseDao.getAllCasesOnce()
            for (caseEntity in allCases) {
                val existingFiled = diaryDao.getFilingHearingForCase(caseEntity.id)
                if (existingFiled != null) continue

                val allHearings = diaryDao.getHearingsForCaseOnce(caseEntity.id)
                val resolvedFilingDate = caseEntity.filingDate
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: allHearings.minOfOrNull { it.date }
                    ?: DiaryDate.today()

                if (caseEntity.filingDate.isNullOrBlank()) {
                    caseDao.updateCase(caseEntity.copy(filingDate = resolvedFilingDate))
                }

                val nextAfterFiling = if (caseEntity.isDisposed) {
                    null
                } else {
                    allHearings.firstOrNull { it.date > resolvedFilingDate }?.date
                }
                val freeSlot = findNextFreeRowIndex(resolvedFilingDate)
                diaryDao.insertHearing(
                    HearingEntity(
                        caseId = caseEntity.id,
                        date = resolvedFilingDate,
                        rowIndex = freeSlot,
                        previousDate = null,
                        purpose = HearingStage.FILED,
                        proceedings = "",
                        nextDate = nextAfterFiling,
                        carriedFromHearingId = null,
                    )
                )
            }
        }
    }

    // -------------------- ADVOCATE PROFILE & CARD TEMPLATE --------------------

    fun observeProfile(): Flow<AdvocateProfileEntity?> =
        profileDao.observeProfile()

    suspend fun saveProfile(
        fullName: String,
        designation: String,
        barCouncilNo: String,
        mobile: String,
        mobileCountryCode: String = "+91",
        alternateMobile: String = "",
        alternateMobileCountryCode: String = "+91",
        email: String,
        website: String = "",
        officeAddress: String,
        photoPath: String?,
        selectedTemplate: String? = null,
    ) {
        database.withTransaction {
            val existing = profileDao.getProfile()
            val templateToSave = selectedTemplate
                ?: existing?.selectedTemplate
                ?: BusinessCardTemplate.CLASSIC_NAVY.id
            profileDao.upsertProfile(
                AdvocateProfileEntity(
                    id = AdvocateProfileEntity.SINGLETON_ID,
                    fullName = fullName.trim(),
                    designation = designation.trim(),
                    barCouncilNo = barCouncilNo.trim(),
                    mobile = mobile.trim(),
                    mobileCountryCode = mobileCountryCode.trim().ifEmpty { "+91" },
                    alternateMobile = alternateMobile.trim(),
                    alternateMobileCountryCode = alternateMobileCountryCode.trim().ifEmpty { "+91" },
                    email = email.trim(),
                    website = website.trim(),
                    officeAddress = officeAddress.trim(),
                    photoPath = photoPath,
                    selectedTemplate = templateToSave,
                )
            )
        }
    }

    suspend fun updateSelectedTemplate(templateId: String) {
        database.withTransaction {
            val existing = profileDao.getProfile()
            if (existing == null) {
                profileDao.upsertProfile(
                    AdvocateProfileEntity(
                        id = AdvocateProfileEntity.SINGLETON_ID,
                        selectedTemplate = templateId,
                    )
                )
            } else {
                profileDao.updateSelectedTemplate(templateId)
            }
        }
    }

    // -------------------- CLIENTS --------------------

    fun observeClientsWithStats(): Flow<List<ClientWithStats>> =
        clientDao.observeAllClientsWithStats()

    fun observeAllClients(): Flow<List<ClientEntity>> =
        clientDao.observeAllClients()

    fun observeClientDetail(clientId: Long): Flow<ClientDetailData?> {
        val today = DiaryDate.today()
        return combine(
            clientDao.observeClientById(clientId),
            caseDao.observeCaseListItemsForClient(clientId, today),
        ) { client, cases ->
            client?.let { ClientDetailData(client = it, cases = cases) }
        }
    }

    suspend fun getLinkedCaseCount(clientId: Long): Int =
        clientDao.countCasesForClient(clientId)

    suspend fun saveClient(
        id: Long = 0,
        name: String,
        phone: String,
        phoneCountryCode: String = "+91",
        alternatePhone: String,
        alternatePhoneCountryCode: String = "+91",
        email: String,
        address: String,
        notes: String,
    ): Long {
        val trimmedName = name.trim()
        val cleanCode = phoneCountryCode.trim().ifEmpty { "+91" }
        val cleanAltCode = alternatePhoneCountryCode.trim().ifEmpty { "+91" }
        return if (id == 0L) {
            clientDao.insertClient(
                ClientEntity(
                    name = trimmedName,
                    phone = phone.trim(),
                    phoneCountryCode = cleanCode,
                    alternatePhone = alternatePhone.trim(),
                    alternatePhoneCountryCode = cleanAltCode,
                    email = email.trim(),
                    address = address.trim(),
                    notes = notes.trim(),
                    createdDate = DiaryDate.today(),
                )
            )
        } else {
            val existing = clientDao.getClientById(id)
            val updated = (existing ?: ClientEntity(id = id, name = trimmedName)).copy(
                name = trimmedName,
                phone = phone.trim(),
                phoneCountryCode = cleanCode,
                alternatePhone = alternatePhone.trim(),
                alternatePhoneCountryCode = cleanAltCode,
                email = email.trim(),
                address = address.trim(),
                notes = notes.trim(),
            )
            clientDao.updateClient(updated)
            id
        }
    }

    suspend fun deleteClient(clientId: Long) {
        clientDao.deleteClientById(clientId)
    }

    // -------------------- CASES --------------------

    fun observeAllCaseListItems(): Flow<List<CaseListItem>> =
        caseDao.observeAllCaseListItems(DiaryDate.today())

    fun observeAllCases(): Flow<List<CaseEntity>> =
        caseDao.observeAllCases()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCaseDetail(caseId: Long): Flow<CaseDetailData?> {
        return caseDao.observeCaseById(caseId).flatMapLatest { caseEntity ->
            if (caseEntity == null) {
                flowOf(null)
            } else {
                val clientFlow = caseEntity.clientId?.let { clientDao.observeClientById(it) }
                    ?: flowOf(null)
                combine(
                    clientFlow,
                    diaryDao.observeHearingsForCase(caseId),
                    caseDocumentDao.observeForCase(caseId),
                    caseNoteDao.observeForCase(caseId),
                    draftDao.observeDraftsForCase(caseId),
                ) { client, hearings, documents, notes, drafts ->
                    CaseDetailData(
                        caseEntity = caseEntity,
                        client = client,
                        hearings = hearings,
                        documents = documents,
                        notes = notes,
                        drafts = drafts,
                    )
                }
            }
        }
    }

    suspend fun getCaseDetailOnce(caseId: Long): CaseDetailData? {
        val caseEntity = caseDao.getCaseById(caseId) ?: return null
        val client = caseEntity.clientId?.let { clientDao.getClientById(it) }
        val hearings = diaryDao.getHearingsForCaseOnce(caseId)
        val documents = caseDocumentDao.getForCaseOnce(caseId)
        val notes = caseNoteDao.getForCaseOnce(caseId)
        val drafts = draftDao.getForCaseOnce(caseId)
        return CaseDetailData(
            caseEntity = caseEntity,
            client = client,
            hearings = hearings,
            documents = documents,
            notes = notes,
            drafts = drafts,
        )
    }

    suspend fun saveCase(
        id: Long = 0,
        clientId: Long?,
        caseNumber: String,
        court: String,
        caseType: String,
        petitioner: String,
        respondent: String,
        ourSide: String,
        filingDate: String?,
        nextHearingDate: String? = null,
        currentStage: String,
        status: String,
        disposalDate: String?,
        notes: String,
        syncNextHearingDate: Boolean = true,
    ): Long {
        val combinedParties = combinePartiesText(petitioner, respondent)
        val isDisposed = status == CaseStatus.DISPOSED
        val effectiveFilingDate = filingDate?.trim()?.takeIf { it.isNotEmpty() } ?: DiaryDate.today()
        val effectiveDisposalDate = if (isDisposed) {
            disposalDate?.trim()?.takeIf { it.isNotEmpty() } ?: DiaryDate.today()
        } else {
            null
        }
        val effectiveNextHearingDate = if (isDisposed) {
            null
        } else {
            nextHearingDate?.trim()?.takeIf { it.isNotEmpty() && it != effectiveFilingDate }
        }
        val effectiveStage = when {
            isDisposed -> HearingStage.DISPOSED
            currentStage.isNotBlank() -> currentStage.trim()
            else -> HearingStage.FILED
        }

        return database.withTransaction {
            if (id == 0L) {
                val newCaseId = caseDao.insertCase(
                    CaseEntity(
                        clientId = clientId,
                        caseNumber = caseNumber.trim(),
                        court = court.trim(),
                        caseType = caseType,
                        petitioner = petitioner.trim(),
                        respondent = respondent.trim(),
                        parties = combinedParties,
                        ourSide = ourSide,
                        filingDate = effectiveFilingDate,
                        currentStage = effectiveStage,
                        status = status,
                        disposalDate = effectiveDisposalDate,
                        notes = notes.trim(),
                    )
                )

                // Always create the automatic "Filed" Hearing on the Filing Date
                val filingSlot = findNextFreeRowIndex(effectiveFilingDate)
                val filedHearingId = diaryDao.insertHearing(
                    HearingEntity(
                        caseId = newCaseId,
                        date = effectiveFilingDate,
                        rowIndex = filingSlot,
                        previousDate = null,
                        purpose = HearingStage.FILED,
                        proceedings = "",
                        nextDate = effectiveNextHearingDate,
                        carriedFromHearingId = null,
                    )
                )

                // If active and a Hearing Date was provided, carry forward to that date
                if (!isDisposed && effectiveNextHearingDate != null) {
                    syncCarriedForwardHearing(
                        sourceHearingId = filedHearingId,
                        caseId = newCaseId,
                        sourceDate = effectiveFilingDate,
                        targetNextDate = effectiveNextHearingDate,
                    )
                }

                // If created already Disposed, record the final Disposed entry on disposalDate
                if (isDisposed && effectiveDisposalDate != null) {
                    ensureDisposedHearing(
                        caseId = newCaseId,
                        disposalDate = effectiveDisposalDate,
                    )
                }

                newCaseId
            } else {
                val existing = caseDao.getCaseById(id) ?: return@withTransaction id
                caseDao.updateCase(
                    existing.copy(
                        clientId = clientId,
                        caseNumber = caseNumber.trim(),
                        court = court.trim(),
                        caseType = caseType,
                        petitioner = petitioner.trim(),
                        respondent = respondent.trim(),
                        parties = combinedParties,
                        ourSide = ourSide,
                        filingDate = effectiveFilingDate,
                        currentStage = if (isDisposed) {
                            HearingStage.DISPOSED
                        } else {
                            currentStage.trim().ifBlank { existing.currentStage.ifBlank { HearingStage.FILED } }
                        },
                        status = status,
                        disposalDate = effectiveDisposalDate,
                        notes = notes.trim(),
                        updatedAt = System.currentTimeMillis(),
                    )
                )

                // 1. Ensure & move "Filed" Hearing if Filing Date changed
                var filedHearing = diaryDao.getFilingHearingForCase(id)
                if (filedHearing == null) {
                    val slot = findNextFreeRowIndex(effectiveFilingDate)
                    val insertedId = diaryDao.insertHearing(
                        HearingEntity(
                            caseId = id,
                            date = effectiveFilingDate,
                            rowIndex = slot,
                            previousDate = null,
                            purpose = HearingStage.FILED,
                            proceedings = "",
                            nextDate = null,
                            carriedFromHearingId = null,
                        )
                    )
                    filedHearing = diaryDao.getHearingById(insertedId)!!
                } else if (filedHearing.date != effectiveFilingDate) {
                    val targetSlot = findNextFreeRowIndex(effectiveFilingDate)
                    diaryDao.moveHearingToDate(filedHearing.id, effectiveFilingDate, targetSlot)
                    val carriedFromFiled = diaryDao.getCarriedHearingFrom(filedHearing.id)
                    if (carriedFromFiled != null) {
                        diaryDao.updatePreviousDate(carriedFromFiled.id, effectiveFilingDate)
                    }
                    filedHearing = filedHearing.copy(date = effectiveFilingDate, rowIndex = targetSlot)
                }

                // 2. Sync Disposal or Upcoming Hearing Date
                if (isDisposed) {
                    val disposalIso = effectiveDisposalDate ?: DiaryDate.today()
                    cleanupCarriedHearingsOnDisposal(caseId = id, disposalDate = disposalIso)
                    ensureDisposedHearing(caseId = id, disposalDate = disposalIso)
                } else if (syncNextHearingDate) {
                    val allHearings = diaryDao.getHearingsForCaseOnce(id)
                    val pendingEmptyCarried = allHearings.lastOrNull {
                        it.carriedFromHearingId != null && isCarriedRowEmpty(it)
                    }
                    val sourceHearing = pendingEmptyCarried?.carriedFromHearingId?.let { srcId ->
                        allHearings.firstOrNull { it.id == srcId }
                    } ?: allHearings.lastOrNull { !it.nextDate.isNullOrBlank() } ?: filedHearing

                    if (effectiveNextHearingDate == null) {
                        diaryDao.updateHearingNextDate(sourceHearing.id, null)
                        syncCarriedForwardHearing(
                            sourceHearingId = sourceHearing.id,
                            caseId = id,
                            sourceDate = sourceHearing.date,
                            targetNextDate = null,
                        )
                    } else if (effectiveNextHearingDate != sourceHearing.date) {
                        diaryDao.updateHearingNextDate(sourceHearing.id, effectiveNextHearingDate)
                        syncCarriedForwardHearing(
                            sourceHearingId = sourceHearing.id,
                            caseId = id,
                            sourceDate = sourceHearing.date,
                            targetNextDate = effectiveNextHearingDate,
                        )
                    }
                }
                id
            }
        }
    }

    suspend fun deleteCase(caseId: Long) {
        database.withTransaction {
            diaryDao.deleteUpcomingHearings(caseId, DiaryDate.today())
            caseDao.deleteCaseById(caseId)
        }
        DocumentFileStore.deleteCaseDirectory(appContext, caseId)
    }

    // -------------------- CASE DOCUMENTS & NOTES --------------------

    fun observeCaseDocuments(caseId: Long): Flow<List<CaseDocument>> =
        caseDocumentDao.observeForCase(caseId)

    suspend fun insertCaseDocument(document: CaseDocument): Long {
        return database.withTransaction {
            val id = caseDocumentDao.insert(document)
            caseDao.touchCaseUpdatedAt(document.caseId)
            id
        }
    }

    suspend fun renameCaseDocument(documentId: Long, caseId: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        database.withTransaction {
            caseDocumentDao.rename(documentId, cleaned)
            caseDao.touchCaseUpdatedAt(caseId)
        }
    }

    suspend fun updateCaseDocumentType(documentId: Long, caseId: Long, docType: String) {
        database.withTransaction {
            caseDocumentDao.updateDocType(documentId, docType)
            caseDao.touchCaseUpdatedAt(caseId)
        }
    }

    suspend fun updateCaseDocumentNote(documentId: Long, caseId: Long, note: String?) {
        val cleaned = note?.trim()?.takeIf { it.isNotEmpty() }
        database.withTransaction {
            caseDocumentDao.updateNote(documentId, cleaned)
            caseDao.touchCaseUpdatedAt(caseId)
        }
    }

    suspend fun deleteCaseDocument(document: CaseDocument) {
        database.withTransaction {
            caseDocumentDao.deleteById(document.id)
            caseDao.touchCaseUpdatedAt(document.caseId)
        }
        DocumentFileStore.deleteFileSafe(document.filePath)
    }

    fun observeCaseNotes(caseId: Long): Flow<List<CaseNote>> =
        caseNoteDao.observeForCase(caseId)

    suspend fun saveCaseNote(
        noteId: Long = 0L,
        caseId: Long,
        text: String,
        pinned: Boolean,
    ): Long {
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val savedId = if (noteId == 0L) {
                caseNoteDao.insert(
                    CaseNote(
                        caseId = caseId,
                        text = text,
                        pinned = pinned,
                        createdAt = now,
                        updatedAt = now,
                    )
                )
            } else {
                val existing = caseNoteDao.getById(noteId)
                if (existing != null) {
                    caseNoteDao.update(
                        existing.copy(
                            text = text,
                            pinned = pinned,
                            updatedAt = now,
                        )
                    )
                    existing.id
                } else {
                    caseNoteDao.insert(
                        CaseNote(
                            caseId = caseId,
                            text = text,
                            pinned = pinned,
                            createdAt = now,
                            updatedAt = now,
                        )
                    )
                }
            }
            caseDao.touchCaseUpdatedAt(caseId, now)
            savedId
        }
    }

    suspend fun toggleCaseNotePinned(noteId: Long, caseId: Long, pinned: Boolean) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            caseNoteDao.setPinned(noteId, pinned, now)
            caseDao.touchCaseUpdatedAt(caseId, now)
        }
    }

    suspend fun deleteCaseNote(noteId: Long, caseId: Long) {
        database.withTransaction {
            caseNoteDao.deleteById(noteId)
            caseDao.touchCaseUpdatedAt(caseId)
        }
    }

    // -------------------- DRAFTS --------------------

    fun observeAllDraftItems(): Flow<List<DraftListItem>> =
        draftDao.observeAllDraftItems()

    fun observeAllDrafts(): Flow<List<Draft>> =
        draftDao.observeAllDrafts()

    fun observeDraftById(draftId: Long): Flow<Draft?> =
        draftDao.observeDraftById(draftId)

    suspend fun getDraftByIdOnce(draftId: Long): Draft? =
        draftDao.getById(draftId)

    suspend fun getProfileOnce(): AdvocateProfileEntity? =
        profileDao.getProfile()

    suspend fun createDraft(
        title: String,
        body: String,
        templateType: String,
        caseId: Long?,
        useLetterhead: Boolean = false,
    ): Long {
        val now = System.currentTimeMillis()
        val resolvedTitle = title.trim().ifEmpty { DraftTemplates.specFor(templateType).defaultTitle }
        return draftDao.insert(
            Draft(
                title = resolvedTitle,
                body = body,
                templateType = templateType,
                caseId = caseId,
                useLetterhead = useLetterhead,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun duplicateDraft(draftId: Long): Long? {
        val original = draftDao.getById(draftId) ?: return null
        val now = System.currentTimeMillis()
        val copyTitle = if (original.title.endsWith("(Copy)")) {
            "${original.title} 2"
        } else {
            "${original.title} (Copy)"
        }
        return draftDao.insert(
            original.copy(
                id = 0L,
                title = copyTitle,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun updateDraftContent(
        draftId: Long,
        title: String,
        body: String,
    ) {
        val cleanedTitle = title.trim().ifEmpty { "Untitled Draft" }
        draftDao.updateContent(
            draftId = draftId,
            title = cleanedTitle,
            body = body,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun renameDraft(draftId: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        draftDao.rename(
            draftId = draftId,
            title = cleaned,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun updateDraftCaseLink(draftId: Long, caseId: Long?) {
        draftDao.updateCaseId(
            draftId = draftId,
            caseId = caseId,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun updateDraftUseLetterhead(draftId: Long, useLetterhead: Boolean) {
        draftDao.updateUseLetterhead(
            draftId = draftId,
            useLetterhead = useLetterhead,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun deleteDraft(draftId: Long) {
        draftDao.deleteById(draftId)
    }

    suspend fun addHearingForCase(
        caseId: Long,
        date: String,
        stage: String,
        proceedings: String,
        nextDate: String?,
    ) {
        database.withTransaction {
            val caseEntity = caseDao.getCaseById(caseId) ?: return@withTransaction
            // Disposed cases do not create or carry forward new Hearings
            if (caseEntity.isDisposed) return@withTransaction

            val existingOnDate = diaryDao.getHearingForCaseOnDate(caseId, date)
            val priorDate = diaryDao.getLatestDateBefore(caseId, date)
            val effectiveNextDate = nextDate?.trim()?.takeIf { it.isNotEmpty() && it != date }

            val hearingId = if (existingOnDate != null && !existingOnDate.purpose.equals(HearingStage.FILED, ignoreCase = true)) {
                diaryDao.updateHearing(
                    existingOnDate.copy(
                        purpose = stage.trim().ifBlank { existingOnDate.purpose },
                        proceedings = proceedings.trim().ifBlank { existingOnDate.proceedings },
                        nextDate = effectiveNextDate ?: existingOnDate.nextDate,
                    )
                )
                existingOnDate.id
            } else {
                val freeSlot = findNextFreeRowIndex(date)
                diaryDao.insertHearing(
                    HearingEntity(
                        caseId = caseId,
                        date = date,
                        rowIndex = freeSlot,
                        previousDate = priorDate,
                        purpose = stage.trim(),
                        proceedings = proceedings.trim(),
                        nextDate = effectiveNextDate,
                    )
                )
            }

            if (stage.isNotBlank()) {
                caseDao.updateCaseCurrentStage(caseId, stage.trim())
            } else {
                caseDao.touchCaseUpdatedAt(caseId)
            }

            if (!effectiveNextDate.isNullOrBlank()) {
                syncCarriedForwardHearing(
                    sourceHearingId = hearingId,
                    caseId = caseId,
                    sourceDate = date,
                    targetNextDate = effectiveNextDate,
                )
            }
        }
    }

    // -------------------- CASE DIARY --------------------

    fun observeDatesWithCases(): Flow<Set<String>> =
        diaryDao.observeDatesWithCases().map { it.toSet() }

    fun observeEntriesForDate(date: String): Flow<List<DiaryEntry>> {
        return diaryDao.observeHearingsForDate(date).map { items ->
            items.map { item ->
                DiaryEntry(
                    hearing = item.hearing,
                    caseEntity = item.caseEntity,
                )
            }
        }
    }

    /**
     * Upserts text fields for a table row slot at (date, rowIndex) directly without popups.
     * Creates a new Case in Case List (with clientId = null) on first non-empty write,
     * or updates the linked Case & Hearing in place thereafter.
     */
    suspend fun upsertRowText(
        date: String,
        rowIndex: Int,
        caseNumber: String,
        court: String,
        parties: String,
        positionStage: String,
    ) {
        val (petitioner, respondent) = splitPartiesText(parties)
        database.withTransaction {
            val existing = diaryDao.getHearingAtSlot(date, rowIndex)
            if (existing == null) {
                if (caseNumber.isBlank() && court.isBlank() && parties.isBlank() && positionStage.isBlank()) {
                    return@withTransaction
                }
                val caseId = caseDao.insertCase(
                    CaseEntity(
                        clientId = null,
                        caseNumber = caseNumber.trim(),
                        court = court.trim(),
                        petitioner = petitioner,
                        respondent = respondent,
                        parties = parties,
                        filingDate = date,
                        currentStage = positionStage.trim(),
                        status = CaseStatus.ACTIVE,
                    )
                )
                diaryDao.insertHearing(
                    HearingEntity(
                        caseId = caseId,
                        date = date,
                        rowIndex = rowIndex,
                        purpose = positionStage,
                    )
                )
            } else {
                val existingCase = caseDao.getCaseById(existing.caseId) ?: return@withTransaction
                caseDao.updateCase(
                    existingCase.copy(
                        caseNumber = caseNumber,
                        court = court,
                        petitioner = petitioner,
                        respondent = respondent,
                        parties = parties,
                        currentStage = if (positionStage.isNotBlank()) positionStage.trim() else existingCase.currentStage,
                        updatedAt = System.currentTimeMillis(),
                    )
                )
                diaryDao.updateHearing(
                    existing.copy(
                        purpose = positionStage,
                    )
                )
            }
        }
    }

    /**
     * Links a Diary row slot to an existing Case selected from the autocomplete suggestion dropdown,
     * cleaning up any temporary single-hearing draft case created while the user typed.
     */
    suspend fun linkDiaryRowToExistingCase(
        date: String,
        rowIndex: Int,
        existingCaseId: Long,
    ) {
        database.withTransaction {
            val targetCase = caseDao.getCaseById(existingCaseId) ?: return@withTransaction
            val existingSlot = diaryDao.getHearingAtSlot(date, rowIndex)
            val priorDate = diaryDao.getLatestDateBefore(existingCaseId, date)

            if (existingSlot == null) {
                diaryDao.insertHearing(
                    HearingEntity(
                        caseId = existingCaseId,
                        date = date,
                        rowIndex = rowIndex,
                        previousDate = priorDate,
                        purpose = targetCase.currentStage,
                    )
                )
            } else if (existingSlot.caseId != existingCaseId) {
                val oldCaseId = existingSlot.caseId
                diaryDao.relinkHearingCase(
                    hearingId = existingSlot.id,
                    caseId = existingCaseId,
                    previousDate = existingSlot.previousDate ?: priorDate,
                )
                // Remove temporary draft case if it has no remaining hearings
                if (diaryDao.countHearingsForCase(oldCaseId) == 0) {
                    caseDao.deleteCaseById(oldCaseId)
                }
            }
            caseDao.touchCaseUpdatedAt(existingCaseId)
        }
    }

    suspend fun upsertRowPreviousDate(
        date: String,
        rowIndex: Int,
        previousDate: String?,
    ) {
        database.withTransaction {
            val existing = diaryDao.getHearingAtSlot(date, rowIndex)
            if (existing == null) {
                if (previousDate.isNullOrBlank()) return@withTransaction
                val caseId = caseDao.insertCase(
                    CaseEntity(
                        clientId = null,
                        caseNumber = "",
                        parties = "",
                        court = "",
                        status = CaseStatus.ACTIVE,
                    )
                )
                diaryDao.insertHearing(
                    HearingEntity(
                        caseId = caseId,
                        date = date,
                        rowIndex = rowIndex,
                        previousDate = previousDate,
                    )
                )
            } else {
                diaryDao.updatePreviousDate(existing.id, previousDate)
                caseDao.touchCaseUpdatedAt(existing.caseId)
            }
        }
    }

    suspend fun upsertRowNextDate(
        date: String,
        rowIndex: Int,
        nextDate: String?,
    ) {
        database.withTransaction {
            val existing = diaryDao.getHearingAtSlot(date, rowIndex)
            if (existing == null) {
                if (nextDate.isNullOrBlank()) return@withTransaction
                val caseId = caseDao.insertCase(
                    CaseEntity(
                        clientId = null,
                        caseNumber = "",
                        parties = "",
                        court = "",
                        status = CaseStatus.ACTIVE,
                    )
                )
                val hearingId = diaryDao.insertHearing(
                    HearingEntity(
                        caseId = caseId,
                        date = date,
                        rowIndex = rowIndex,
                        nextDate = nextDate,
                    )
                )
                syncCarriedForwardHearing(
                    sourceHearingId = hearingId,
                    caseId = caseId,
                    sourceDate = date,
                    targetNextDate = nextDate,
                )
            } else {
                val caseEntity = caseDao.getCaseById(existing.caseId) ?: return@withTransaction
                if (caseEntity.isDisposed) return@withTransaction

                diaryDao.updateHearingNextDate(existing.id, nextDate)
                syncCarriedForwardHearing(
                    sourceHearingId = existing.id,
                    caseId = existing.caseId,
                    sourceDate = existing.date,
                    targetNextDate = nextDate,
                )
                caseDao.touchCaseUpdatedAt(existing.caseId)
            }
        }
    }

    suspend fun markCaseDisposed(
        caseId: Long,
        currentHearingId: Long? = null,
        currentDate: String = DiaryDate.today(),
    ) {
        database.withTransaction {
            caseDao.updateCaseStatus(
                caseId = caseId,
                status = CaseStatus.DISPOSED,
                disposalDate = currentDate,
            )
            caseDao.updateCaseCurrentStage(caseId, HearingStage.DISPOSED)
            cleanupCarriedHearingsOnDisposal(
                caseId = caseId,
                disposalDate = currentDate,
                currentHearingId = currentHearingId,
            )
            ensureDisposedHearing(
                caseId = caseId,
                disposalDate = currentDate,
                preferredHearingId = currentHearingId,
            )
        }
    }

    private suspend fun cleanupCarriedHearingsOnDisposal(
        caseId: Long,
        disposalDate: String,
        currentHearingId: Long? = null,
    ) {
        if (currentHearingId != null) {
            diaryDao.updateHearingNextDate(currentHearingId, null)
            val directChild = diaryDao.getCarriedHearingFrom(currentHearingId)
            if (directChild != null && isCarriedRowEmpty(directChild)) {
                diaryDao.deleteHearingById(directChild.id)
            }
        }
        diaryDao.deleteEmptyFutureCarriedHearings(caseId = caseId, afterDate = disposalDate)
        // Also clear nextDate on any hearing that points beyond disposalDate
        val hearings = diaryDao.getHearingsForCaseOnce(caseId)
        for (h in hearings) {
            if (!h.nextDate.isNullOrBlank() && h.nextDate > disposalDate) {
                val child = diaryDao.getCarriedHearingFrom(h.id)
                if (child == null) {
                    diaryDao.updateHearingNextDate(h.id, null)
                }
            }
        }
    }

    private suspend fun ensureDisposedHearing(
        caseId: Long,
        disposalDate: String,
        preferredHearingId: Long? = null,
    ) {
        val existingDisposed = diaryDao.getDisposedHearingForCase(caseId)
        if (existingDisposed != null) {
            if (existingDisposed.date != disposalDate) {
                val targetSlot = findNextFreeRowIndex(disposalDate)
                diaryDao.moveHearingToDate(existingDisposed.id, disposalDate, targetSlot)
            }
            diaryDao.updateHearingNextDate(existingDisposed.id, null)
            return
        }

        if (preferredHearingId != null) {
            val preferred = diaryDao.getHearingById(preferredHearingId)
            if (preferred != null &&
                preferred.date == disposalDate &&
                !preferred.purpose.equals(HearingStage.FILED, ignoreCase = true)
            ) {
                diaryDao.updateHearing(
                    preferred.copy(
                        purpose = HearingStage.DISPOSED,
                        nextDate = null,
                    )
                )
                return
            }
        }

        val existingOnDate = diaryDao.getHearingForCaseOnDate(caseId, disposalDate)
        if (existingOnDate != null && isCarriedRowEmpty(existingOnDate)) {
            diaryDao.updateHearing(
                existingOnDate.copy(
                    purpose = HearingStage.DISPOSED,
                    nextDate = null,
                )
            )
            return
        }

        val priorDate = diaryDao.getLatestDateBefore(caseId, disposalDate)
        val freeSlot = findNextFreeRowIndex(disposalDate)
        diaryDao.insertHearing(
            HearingEntity(
                caseId = caseId,
                date = disposalDate,
                rowIndex = freeSlot,
                previousDate = priorDate,
                purpose = HearingStage.DISPOSED,
                proceedings = "",
                nextDate = null,
                carriedFromHearingId = null,
            )
        )
    }

    suspend fun reopenCase(caseId: Long) {
        database.withTransaction {
            val now = System.currentTimeMillis()
            caseDao.updateCaseStatus(
                caseId = caseId,
                status = CaseStatus.ACTIVE,
                disposalDate = null,
                updatedAt = now,
            )
            val existing = caseDao.getCaseById(caseId)
            if (existing != null && existing.currentStage.equals(HearingStage.DISPOSED, ignoreCase = true)) {
                val restoredStage = diaryDao.getHearingsForCaseOnce(caseId)
                    .lastOrNull {
                        it.purpose.isNotBlank() &&
                            !it.purpose.equals(HearingStage.DISPOSED, ignoreCase = true)
                    }
                    ?.purpose
                    ?: HearingStage.FILED
                caseDao.updateCaseCurrentStage(caseId, restoredStage, now)
            }
        }
    }

    suspend fun deleteHearing(hearingId: Long) {
        database.withTransaction {
            val hearing = diaryDao.getHearingById(hearingId) ?: return@withTransaction
            val directChild = diaryDao.getCarriedHearingFrom(hearingId)
            if (directChild != null && isCarriedRowEmpty(directChild)) {
                diaryDao.deleteHearingById(directChild.id)
            }
            diaryDao.deleteHearingById(hearingId)
            caseDao.touchCaseUpdatedAt(hearing.caseId)
        }
    }

    private fun isCarriedRowEmpty(hearing: HearingEntity): Boolean {
        return hearing.purpose.isBlank() && hearing.proceedings.isBlank() && hearing.nextDate == null
    }

    private suspend fun findNextFreeRowIndex(date: String): Int {
        val occupied = diaryDao.getOccupiedRowIndices(date).toHashSet()
        var index = 0
        while (index in occupied) {
            index++
        }
        return index
    }

    private suspend fun syncCarriedForwardHearing(
        sourceHearingId: Long,
        caseId: Long,
        sourceDate: String,
        targetNextDate: String?,
    ) {
        val existingCarried = diaryDao.getCarriedHearingFrom(sourceHearingId)

        if (targetNextDate.isNullOrBlank() || targetNextDate == sourceDate) {
            if (existingCarried != null && isCarriedRowEmpty(existingCarried)) {
                diaryDao.deleteHearingById(existingCarried.id)
            }
            return
        }

        val duplicateOnTarget = diaryDao.getHearingForCaseOnDate(caseId, targetNextDate)

        if (existingCarried != null) {
            if (existingCarried.date == targetNextDate) {
                if (existingCarried.previousDate != sourceDate) {
                    diaryDao.updatePreviousDate(existingCarried.id, sourceDate)
                }
                return
            }
            if (duplicateOnTarget != null && duplicateOnTarget.id != existingCarried.id) {
                if (isCarriedRowEmpty(existingCarried)) {
                    diaryDao.deleteHearingById(existingCarried.id)
                }
            } else {
                val targetSlot = findNextFreeRowIndex(targetNextDate)
                diaryDao.moveHearingToDate(existingCarried.id, targetNextDate, targetSlot)
                diaryDao.updatePreviousDate(existingCarried.id, sourceDate)
            }
        } else {
            if (duplicateOnTarget == null) {
                val targetSlot = findNextFreeRowIndex(targetNextDate)
                diaryDao.insertHearing(
                    HearingEntity(
                        caseId = caseId,
                        date = targetNextDate,
                        rowIndex = targetSlot,
                        previousDate = sourceDate,
                        purpose = "",
                        proceedings = "",
                        nextDate = null,
                        carriedFromHearingId = sourceHearingId,
                    )
                )
            }
        }
    }

    companion object {
        @Volatile
        private var instance: LpmsRepository? = null

        fun getInstance(context: Context): LpmsRepository {
            val appCtx = context.applicationContext
            return instance ?: synchronized(this) {
                instance ?: LpmsRepository(
                    database = LpmsDatabase.getInstance(appCtx),
                    appContext = appCtx,
                ).also {
                    instance = it
                }
            }
        }
    }
}
