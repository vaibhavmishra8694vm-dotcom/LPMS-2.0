package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ClientWithStats(
    @Embedded val client: ClientEntity,
    val activeCaseCount: Int,
    val totalCaseCount: Int,
)

@Dao
interface ClientDao {

    @Query(
        "SELECT c.*, " +
            "COALESCE(SUM(CASE WHEN cs.status = 'Active' THEN 1 ELSE 0 END), 0) AS activeCaseCount, " +
            "COUNT(cs.id) AS totalCaseCount " +
            "FROM clients c " +
            "LEFT JOIN cases cs ON cs.clientId = c.id " +
            "GROUP BY c.id " +
            "ORDER BY c.name COLLATE NOCASE ASC"
    )
    fun observeAllClientsWithStats(): Flow<List<ClientWithStats>>

    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE ASC")
    fun observeAllClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE id = :clientId LIMIT 1")
    fun observeClientById(clientId: Long): Flow<ClientEntity?>

    @Query("SELECT * FROM clients WHERE id = :clientId LIMIT 1")
    suspend fun getClientById(clientId: Long): ClientEntity?

    @Query("SELECT COUNT(*) FROM cases WHERE clientId = :clientId")
    suspend fun countCasesForClient(clientId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Query("SELECT * FROM clients ORDER BY id ASC")
    suspend fun getAllClientsOnce(): List<ClientEntity>

    @Query("DELETE FROM clients WHERE id = :clientId")
    suspend fun deleteClientById(clientId: Long)

    @Query("DELETE FROM clients")
    suspend fun deleteAllClients()
}
