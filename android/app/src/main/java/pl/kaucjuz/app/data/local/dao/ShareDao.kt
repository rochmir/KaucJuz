package pl.kaucjuz.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import pl.kaucjuz.app.data.local.entity.ShareEntity

@Dao
interface ShareDao {

    @Query("SELECT * FROM shares ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ShareEntity>>

    @Query("SELECT * FROM shares WHERE id = :id")
    suspend fun getById(id: String): ShareEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(share: ShareEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(shares: List<ShareEntity>)

    @Query("UPDATE shares SET revoked = 1 WHERE id = :id")
    suspend fun markRevoked(id: String)

    @Query("DELETE FROM shares WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM shares")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(shares: List<ShareEntity>) {
        deleteAll()
        upsertAll(shares)
    }
}
