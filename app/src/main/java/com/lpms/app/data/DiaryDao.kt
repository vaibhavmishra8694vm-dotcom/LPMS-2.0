package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class HearingWithCase(
    @Embedded val hearing: HearingEntity,
    @Relation(
        parentColumn = "caseId",
        entityColumn = "id",
    )
    val caseEntity: CaseEntity,
)

@Dao
interface DiaryDao {

    @Transaction
    @Query("SELECT * FROM hearings WHERE date = :date ORDER BY rowIndex ASC, id ASC")
    fun observeHearingsForDate(date: String): Flow<List<HearingWithCase>>

    @Query(
        "SELECT * FROM hearings WHERE caseId = :caseId " +
            "ORDER BY date ASC, " +
            "CASE WHEN LOWER(TRIM(purpose)) = 'filed' THEN 0 " +
            "WHEN LOWER(TRIM(purpose)) = 'disposed' THEN 2 " +
            "ELSE 1 END ASC, id ASC"
    )
    fun observeHearingsForCase(caseId: Long): Flow<List<HearingEntity>>

    @Query(
        "SELECT * FROM hearings WHERE caseId = :caseId " +
            "ORDER BY date ASC, " +
            "CASE WHEN LOWER(TRIM(purpose)) = 'filed' THEN 0 " +
            "WHEN LOWER(TRIM(purpose)) = 'disposed' THEN 2 " +
            "ELSE 1 END ASC, id ASC"
    )
    suspend fun getHearingsForCaseOnce(caseId: Long): List<HearingEntity>

    @Query(
        "SELECT * FROM hearings WHERE caseId = :caseId " +
            "AND LOWER(TRIM(purpose)) = 'filed' " +
            "ORDER BY date ASC, id ASC LIMIT 1"
    )
    suspend fun getFilingHearingForCase(caseId: Long): HearingEntity?

    @Query(
        "SELECT * FROM hearings WHERE caseId = :caseId " +
            "AND LOWER(TRIM(purpose)) = 'disposed' " +
            "ORDER BY date DESC, id DESC LIMIT 1"
    )
    suspend fun getDisposedHearingForCase(caseId: Long): HearingEntity?

    @Query("SELECT DISTINCT date FROM hearings")
    fun observeDatesWithCases(): Flow<List<String>>

    @Query("SELECT rowIndex FROM hearings WHERE date = :date ORDER BY rowIndex ASC")
    suspend fun getOccupiedRowIndices(date: String): List<Int>

    @Query("SELECT * FROM hearings WHERE date = :date AND rowIndex = :rowIndex ORDER BY id ASC LIMIT 1")
    suspend fun getHearingAtSlot(date: String, rowIndex: Int): HearingEntity?

    @Query(
        "SELECT date FROM hearings " +
            "WHERE caseId = :caseId AND date < :beforeDate " +
            "ORDER BY date DESC, id DESC LIMIT 1"
    )
    suspend fun getLatestDateBefore(caseId: Long, beforeDate: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHearing(hearing: HearingEntity): Long

    @Update
    suspend fun updateHearing(hearing: HearingEntity)

    @Query("SELECT * FROM hearings WHERE id = :hearingId LIMIT 1")
    suspend fun getHearingById(hearingId: Long): HearingEntity?

    @Query("SELECT * FROM hearings WHERE carriedFromHearingId = :sourceHearingId ORDER BY id ASC LIMIT 1")
    suspend fun getCarriedHearingFrom(sourceHearingId: Long): HearingEntity?

    @Query(
        "SELECT * FROM hearings WHERE caseId = :caseId AND date = :date " +
            "ORDER BY CASE WHEN LOWER(TRIM(purpose)) = 'filed' THEN 1 " +
            "WHEN LOWER(TRIM(purpose)) = 'disposed' THEN 2 ELSE 0 END ASC, id ASC LIMIT 1"
    )
    suspend fun getHearingForCaseOnDate(caseId: Long, date: String): HearingEntity?

    @Query("UPDATE hearings SET date = :newDate, rowIndex = :newRowIndex WHERE id = :hearingId")
    suspend fun moveHearingToDate(hearingId: Long, newDate: String, newRowIndex: Int)

    @Query("UPDATE hearings SET previousDate = :previousDate WHERE id = :hearingId")
    suspend fun updatePreviousDate(hearingId: Long, previousDate: String?)

    @Query("UPDATE hearings SET nextDate = :nextDate WHERE id = :hearingId")
    suspend fun updateHearingNextDate(hearingId: Long, nextDate: String?)

    @Query("UPDATE hearings SET caseId = :caseId, previousDate = :previousDate WHERE id = :hearingId")
    suspend fun relinkHearingCase(hearingId: Long, caseId: Long, previousDate: String?)

    @Query("DELETE FROM hearings WHERE id = :hearingId")
    suspend fun deleteHearingById(hearingId: Long)

    @Query(
        "DELETE FROM hearings " +
            "WHERE caseId = :caseId AND date > :afterDate " +
            "AND carriedFromHearingId IS NOT NULL " +
            "AND TRIM(purpose) = '' AND TRIM(proceedings) = '' AND nextDate IS NULL"
    )
    suspend fun deleteEmptyFutureCarriedHearings(caseId: Long, afterDate: String)

    @Query("DELETE FROM hearings WHERE caseId = :caseId AND date >= :fromDate")
    suspend fun deleteUpcomingHearings(caseId: Long, fromDate: String)

    @Query("SELECT COUNT(*) FROM hearings WHERE caseId = :caseId")
    suspend fun countHearingsForCase(caseId: Long): Int

    @Query("SELECT * FROM hearings ORDER BY id ASC")
    suspend fun getAllHearingsOnce(): List<HearingEntity>

    @Query("DELETE FROM hearings")
    suspend fun deleteAllHearings()
}
