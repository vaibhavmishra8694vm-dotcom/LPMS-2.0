package com.lpms.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lpms.app.data.CaseStatus
import com.lpms.app.data.CaseType
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.LpmsRepository
import com.lpms.app.data.OurSide
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LpmsRepositoryTest {

    private lateinit var database: LpmsDatabase
    private lateinit var repository: LpmsRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LpmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LpmsRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `diary row auto creates case in case list and carry forward updates hearing history`() = runTest {
        repository.upsertRowText(
            date = "2026-11-21",
            rowIndex = 0,
            caseNumber = "CS/142/2026",
            court = "District Court, Room 4",
            parties = "Ramesh Sharma vs State",
            positionStage = "Arguments",
        )
        repository.upsertRowNextDate(
            date = "2026-11-21",
            rowIndex = 0,
            nextDate = "2026-11-28",
        )

        val cases = repository.observeAllCaseListItems().first()
        assertEquals(1, cases.size)
        val createdCase = cases.first().caseEntity
        assertNull(createdCase.clientId)
        assertEquals("CS/142/2026", createdCase.caseNumber)
        assertEquals("Ramesh Sharma", createdCase.petitioner)
        assertEquals("State", createdCase.respondent)

        val futureEntries = repository.observeEntriesForDate("2026-11-28").first()
        assertEquals(1, futureEntries.size)
        assertEquals("2026-11-21", futureEntries.first().hearing.previousDate)
        assertEquals("", futureEntries.first().hearing.purpose)

        val detail = repository.observeCaseDetail(createdCase.id).first()
        assertNotNull(detail)
        assertEquals(2, detail!!.hearings.size)
        assertEquals("2026-11-21", detail.hearings[0].date)
        assertEquals("2026-11-28", detail.hearings[1].date)
    }

    @Test
    fun `linking diary row to existing case cleans draft and syncs edits across diary and clients`() = runTest {
        val clientId = repository.saveClient(
            name = "Rajesh Verma",
            phone = "9876543210",
            alternatePhone = "",
            email = "rajesh@example.com",
            address = "Lucknow",
            notes = "",
        )
        val caseId = repository.saveCase(
            clientId = clientId,
            caseNumber = "WP/88/2026",
            court = "High Court",
            caseType = CaseType.WRIT,
            petitioner = "Rajesh Verma",
            respondent = "Union of India",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-10-01",
            currentStage = "Notice",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "",
        )

        // User starts typing in diary row then picks WP/88/2026 from suggestion dropdown
        repository.upsertRowText("2026-11-21", 1, "WP", "", "", "")
        repository.linkDiaryRowToExistingCase("2026-11-21", 1, caseId)

        // No duplicate orphan case left behind
        assertEquals(1, repository.observeAllCases().first().size)
        val diaryRow = repository.observeEntriesForDate("2026-11-21").first().first()
        assertEquals(caseId, diaryRow.caseEntity.id)
        assertEquals("High Court", diaryRow.caseEntity.court)

        // Editing case from Case Detail updates diary row immediately
        repository.saveCase(
            id = caseId,
            clientId = clientId,
            caseNumber = "WP/88/2026-A",
            court = "High Court, Bench 2",
            caseType = CaseType.WRIT,
            petitioner = "Rajesh Verma",
            respondent = "Union of India",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-10-01",
            currentStage = "Hearing",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "",
        )
        val updatedRow = repository.observeEntriesForDate("2026-11-21").first().first()
        assertEquals("WP/88/2026-A", updatedRow.caseEntity.caseNumber)
        assertEquals("High Court, Bench 2", updatedRow.caseEntity.court)

        // Renaming client updates Case List & Client stats immediately
        repository.saveClient(
            id = clientId,
            name = "Rajesh K. Verma",
            phone = "9876543210",
            alternatePhone = "",
            email = "rajesh@example.com",
            address = "Lucknow",
            notes = "",
        )
        val caseListItem = repository.observeAllCaseListItems().first().first()
        assertEquals("Rajesh K. Verma", caseListItem.clientName)
        assertEquals(1, repository.getLinkedCaseCount(clientId))
    }

    @Test
    fun `mark disposed updates everywhere and deleting case removes upcoming hearings`() = runTest {
        val clientId = repository.saveClient(
            name = "Amit Kumar",
            phone = "9999999999",
            alternatePhone = "",
            email = "",
            address = "",
            notes = "",
        )
        val caseId = repository.saveCase(
            clientId = clientId,
            caseNumber = "CR/19/2026",
            court = "Sessions Court",
            caseType = CaseType.CRIMINAL,
            petitioner = "State",
            respondent = "Amit Kumar",
            ourSide = OurSide.RESPONDENT,
            filingDate = null,
            currentStage = "Final Order",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "",
        )
        val futureDate = DiaryDate.addDays(DiaryDate.today(), 7)
        repository.addHearingForCase(
            caseId = caseId,
            date = DiaryDate.today(),
            stage = "Arguments",
            proceedings = "Heard.",
            nextDate = futureDate,
        )

        assertEquals(1, repository.observeEntriesForDate(futureDate).first().size)

        // Mark Disposed updates Case, Diary, and Client active count
        repository.markCaseDisposed(caseId = caseId)
        assertTrue(repository.observeEntriesForDate(futureDate).first().isEmpty())
        val clientStats = repository.observeClientsWithStats().first().first()
        assertEquals(0, clientStats.activeCaseCount)
        assertEquals(1, clientStats.totalCaseCount)

        // Deleting case removes case & its hearings cleanly
        repository.deleteCase(caseId)
        assertTrue(repository.observeAllCases().first().isEmpty())
        assertTrue(repository.observeEntriesForDate(DiaryDate.today()).first().isEmpty())
    }

    @Test
    fun `profile and business card template persist and QR encodes vCard`() = runTest {
        assertNull(repository.observeProfile().first())

        repository.saveProfile(
            fullName = "Vaibhav Mishra",
            designation = "Advocate, High Court",
            barCouncilNo = "UP/1234/2018",
            mobile = "9876543210",
            email = "vaibhav@chambers.in",
            officeAddress = "Chamber 14, High Court, Lucknow",
            photoPath = null,
        )

        val saved = repository.observeProfile().first()
        assertNotNull(saved)
        assertEquals("Adv. Vaibhav Mishra", saved!!.formattedAdvocateName)
        assertEquals(com.lpms.app.data.BusinessCardTemplate.CLASSIC_NAVY, saved.template)

        repository.updateSelectedTemplate(com.lpms.app.data.BusinessCardTemplate.IVORY_GOLD.id)
        val afterTemplate = repository.observeProfile().first()
        assertEquals(com.lpms.app.data.BusinessCardTemplate.IVORY_GOLD, afterTemplate!!.template)

        // Updating profile details preserves previously selected template
        repository.saveProfile(
            fullName = "Adv. Vaibhav Mishra",
            designation = "Senior Advocate",
            barCouncilNo = "UP/1234/2018",
            mobile = "9876543210",
            email = "vaibhav@chambers.in",
            officeAddress = "Chamber 14, High Court, Lucknow",
            photoPath = null,
        )
        val afterEdit = repository.observeProfile().first()
        assertEquals(com.lpms.app.data.BusinessCardTemplate.IVORY_GOLD, afterEdit!!.template)
        assertEquals("Adv. Vaibhav Mishra", afterEdit.formattedAdvocateName)

        // QR code generates valid finder-patterned square matrix for vCard
        val vCard = com.lpms.app.util.QrCodeGenerator.buildVCard(afterEdit)
        assertTrue(vCard.contains("BEGIN:VCARD"))
        assertTrue(vCard.contains("9876543210"))
        val matrix = com.lpms.app.util.QrCodeGenerator.encode(vCard)
        assertTrue(matrix.size >= 21)
        assertTrue(matrix.get(0, 0))
        assertTrue(matrix.get(3, 3))
    }

    @Test
    fun `case created in case list creates Filed and upcoming hearings and handles edits clearing and disposal`() = runTest {
        val caseId = repository.saveCase(
            clientId = null,
            caseNumber = "OS/501/2026",
            court = "Civil Judge Senior Division",
            caseType = CaseType.CIVIL,
            petitioner = "Suresh Kumar",
            respondent = "Mohan Lal",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-11-10",
            nextHearingDate = "2026-11-25",
            currentStage = "",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "Initial suit",
        )

        // Appears on Filing Date's Diary page with Stage = "Filed"
        val filingEntries = repository.observeEntriesForDate("2026-11-10").first()
        assertEquals(1, filingEntries.size)
        assertEquals("Filed", filingEntries.first().hearing.purpose)
        assertNull(filingEntries.first().hearing.previousDate)
        assertEquals("2026-11-25", filingEntries.first().hearing.nextDate)

        // Upcoming hearing auto-created on Next / First Hearing Date
        val upcomingEntries = repository.observeEntriesForDate("2026-11-25").first()
        assertEquals(1, upcomingEntries.size)
        assertEquals("2026-11-10", upcomingEntries.first().hearing.previousDate)
        assertEquals("", upcomingEntries.first().hearing.purpose)

        // Complete chronological timeline in Case Detail (Filed -> Upcoming)
        val detail1 = repository.observeCaseDetail(caseId).first()!!
        assertEquals(2, detail1.hearings.size)
        assertEquals("2026-11-10", detail1.hearings[0].date)
        assertEquals("Filed", detail1.hearings[0].purpose)
        assertEquals("2026-11-25", detail1.hearings[1].date)

        // Edit Filing Date -> moves "Filed" hearing & updates carried hearing's previousDate
        // Edit Next Hearing Date -> moves upcoming hearing with no duplicates
        repository.saveCase(
            id = caseId,
            clientId = null,
            caseNumber = "OS/501/2026",
            court = "Civil Judge Senior Division",
            caseType = CaseType.CIVIL,
            petitioner = "Suresh Kumar",
            respondent = "Mohan Lal",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-11-12",
            nextHearingDate = "2026-12-02",
            currentStage = "Filed",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "Updated dates",
        )

        assertTrue(repository.observeEntriesForDate("2026-11-10").first().isEmpty())
        assertTrue(repository.observeEntriesForDate("2026-11-25").first().isEmpty())
        val movedFiled = repository.observeEntriesForDate("2026-11-12").first()
        assertEquals(1, movedFiled.size)
        assertEquals("Filed", movedFiled.first().hearing.purpose)
        assertEquals("2026-12-02", movedFiled.first().hearing.nextDate)

        val movedUpcoming = repository.observeEntriesForDate("2026-12-02").first()
        assertEquals(1, movedUpcoming.size)
        assertEquals("2026-11-12", movedUpcoming.first().hearing.previousDate)

        // Clear Next Hearing Date -> removes upcoming empty hearing
        repository.saveCase(
            id = caseId,
            clientId = null,
            caseNumber = "OS/501/2026",
            court = "Civil Judge Senior Division",
            caseType = CaseType.CIVIL,
            petitioner = "Suresh Kumar",
            respondent = "Mohan Lal",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-11-12",
            nextHearingDate = null,
            currentStage = "Filed",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "Cleared next date",
        )
        assertTrue(repository.observeEntriesForDate("2026-12-02").first().isEmpty())
        assertNull(repository.observeEntriesForDate("2026-11-12").first().first().hearing.nextDate)

        // Mark Disposed -> adds final "Disposed" hearing on disposal date and blocks new hearings
        repository.markCaseDisposed(caseId = caseId, currentDate = "2026-12-10")
        val disposedEntries = repository.observeEntriesForDate("2026-12-10").first()
        assertEquals(1, disposedEntries.size)
        assertEquals("Disposed", disposedEntries.first().hearing.purpose)

        // Attempting to add a hearing to a Disposed case is ignored
        repository.addHearingForCase(
            caseId = caseId,
            date = "2026-12-20",
            stage = "Orders",
            proceedings = "Should not be added",
            nextDate = "2026-12-28",
        )
        assertTrue(repository.observeEntriesForDate("2026-12-20").first().isEmpty())
        assertTrue(repository.observeEntriesForDate("2026-12-28").first().isEmpty())

        // Timeline shows Filed -> Disposed in order
        val finalDetail = repository.observeCaseDetail(caseId).first()!!
        assertEquals(2, finalDetail.hearings.size)
        assertEquals("Filed", finalDetail.hearings[0].purpose)
        assertEquals("Disposed", finalDetail.hearings[1].purpose)
    }

    @Test
    fun `filing hearing migration for existing cases is idempotent and avoids duplicates`() = runTest {
        // Insert a legacy case directly via DAO with no hearings
        val legacyCaseId = database.caseDao().insertCase(
            com.lpms.app.data.CaseEntity(
                caseNumber = "LEGACY/10/2025",
                court = "District Court",
                petitioner = "Alpha",
                respondent = "Beta",
                parties = "Alpha vs Beta",
                filingDate = "2025-08-15",
                status = CaseStatus.ACTIVE,
            )
        )
        assertTrue(repository.observeEntriesForDate("2025-08-15").first().isEmpty())

        // Run migration twice
        repository.ensureFilingHearingsForExistingCases()
        repository.ensureFilingHearingsForExistingCases()

        val entries = repository.observeEntriesForDate("2025-08-15").first()
        assertEquals(1, entries.size)
        assertEquals(legacyCaseId, entries.first().caseEntity.id)
        assertEquals("Filed", entries.first().hearing.purpose)
    }

    @Test
    fun `case files sorting reopen stage restoration and case summary and pdf export work cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clientId = repository.saveClient(
            name = "Meera Nair",
            phone = "9811122233",
            alternatePhone = "",
            email = "meera@example.com",
            address = "Delhi",
            notes = "",
        )
        val today = DiaryDate.today()
        val idA = repository.saveCase(
            clientId = clientId,
            caseNumber = "CS/10/2026",
            court = "District Court",
            caseType = CaseType.CIVIL,
            petitioner = "Zoya Khan",
            respondent = "State",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-09-01",
            nextHearingDate = DiaryDate.addDays(today, 10),
            currentStage = "Evidence",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "Key civil matter",
        )
        val idB = repository.saveCase(
            clientId = null,
            caseNumber = "WP/20/2026",
            court = "High Court",
            caseType = CaseType.WRIT,
            petitioner = "Anil Verma",
            respondent = "Union of India",
            ourSide = OurSide.PETITIONER,
            filingDate = "2026-10-15",
            nextHearingDate = DiaryDate.addDays(today, 3),
            currentStage = "Notice",
            status = CaseStatus.ACTIVE,
            disposalDate = null,
            notes = "",
        )

        val items = repository.observeAllCaseListItems().first()
        assertEquals(2, items.size)

        val byNameAsc = com.lpms.app.ui.cases.CaseViewModel.sortCaseItems(
            items,
            com.lpms.app.ui.cases.CaseSortOption.NAME_ASC,
        )
        assertEquals(idB, byNameAsc.first().caseEntity.id)

        val byNameDesc = com.lpms.app.ui.cases.CaseViewModel.sortCaseItems(
            items,
            com.lpms.app.ui.cases.CaseSortOption.NAME_DESC,
        )
        assertEquals(idA, byNameDesc.first().caseEntity.id)

        val byFilingNewest = com.lpms.app.ui.cases.CaseViewModel.sortCaseItems(
            items,
            com.lpms.app.ui.cases.CaseSortOption.FILING_NEWEST,
        )
        assertEquals(idB, byFilingNewest.first().caseEntity.id)

        val byFilingOldest = com.lpms.app.ui.cases.CaseViewModel.sortCaseItems(
            items,
            com.lpms.app.ui.cases.CaseSortOption.FILING_OLDEST,
        )
        assertEquals(idA, byFilingOldest.first().caseEntity.id)

        val byNextNearest = com.lpms.app.ui.cases.CaseViewModel.sortCaseItems(
            items,
            com.lpms.app.ui.cases.CaseSortOption.NEXT_HEARING_NEAREST,
        )
        assertEquals(idB, byNextNearest.first().caseEntity.id)

        // Mark disposed then reopen restores Active status and non-Disposed stage
        repository.markCaseDisposed(caseId = idA, currentDate = today)
        val disposedDetail = repository.getCaseDetailOnce(idA)!!
        assertTrue(disposedDetail.caseEntity.isDisposed)
        assertEquals("Disposed", disposedDetail.caseEntity.currentStage)

        repository.reopenCase(idA)
        val reopenedDetail = repository.getCaseDetailOnce(idA)!!
        assertEquals(CaseStatus.ACTIVE, reopenedDetail.caseEntity.status)
        assertNull(reopenedDetail.caseEntity.disposalDate)
        assertEquals("Filed", reopenedDetail.caseEntity.currentStage)

        // Share summary text & safe PDF file naming
        val summary = com.lpms.app.util.CaseExporter.buildCaseSummaryText(reopenedDetail)
        assertTrue(summary.contains("CS/10/2026"))
        assertTrue(summary.contains("Zoya Khan vs State"))
        assertTrue(summary.contains("Meera Nair"))
        assertTrue(summary.contains("Recent Hearings"))

        val pdfFileName = com.lpms.app.util.CaseExporter.buildSafePdfFileName(
            reopenedDetail.caseEntity.caseNumber,
            reopenedDetail.caseEntity.id,
        )
        assertEquals("LPMS_CS_10_2026.pdf", pdfFileName)
    }
}
