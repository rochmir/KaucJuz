package pl.kaucjuz.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import pl.kaucjuz.app.data.local.entity.NetworkEntity

@Dao
interface NetworkDao {

    @Query("SELECT * FROM networks ORDER BY `order` ASC")
    fun observeAll(): Flow<List<NetworkEntity>>

    @Query("SELECT * FROM networks WHERE active = 1 ORDER BY `order` ASC")
    fun observeActive(): Flow<List<NetworkEntity>>

    @Query("SELECT * FROM networks ORDER BY `order` ASC")
    suspend fun getAll(): List<NetworkEntity>

    @Query("SELECT * FROM networks WHERE id = :id")
    suspend fun getById(id: String): NetworkEntity?

    @Query("SELECT COUNT(*) FROM networks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(networks: List<NetworkEntity>)

    @Query("DELETE FROM networks")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(networks: List<NetworkEntity>) {
        deleteAll()
        upsertAll(networks)
    }
}
