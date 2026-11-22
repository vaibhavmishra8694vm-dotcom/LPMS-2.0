package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {

    @Query("SELECT * FROM advocate_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<AdvocateProfileEntity?>

    @Query("SELECT * FROM advocate_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): AdvocateProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: AdvocateProfileEntity)

    @Query("UPDATE advocate_profile SET selectedTemplate = :templateId WHERE id = 1")
    suspend fun updateSelectedTemplate(templateId: String)

    @Query("DELETE FROM advocate_profile")
    suspend fun deleteProfile()
}
