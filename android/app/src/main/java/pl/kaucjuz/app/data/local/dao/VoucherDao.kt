package pl.kaucjuz.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import pl.kaucjuz.app.data.local.entity.VoucherEntity

@Dao
interface VoucherDao {

    @Query("SELECT * FROM vouchers WHERE deleted = 0 ORDER BY expiry ASC")
    fun observeNonDeleted(): Flow<List<VoucherEntity>>

    @Query("SELECT * FROM vouchers WHERE id = :id")
    fun observeById(id: String): Flow<VoucherEntity?>

    @Query("SELECT * FROM vouchers WHERE id = :id")
    suspend fun getById(id: String): VoucherEntity?

    @Query("SELECT COUNT(*) FROM vouchers WHERE deleted = 0")
    suspend fun countNonDeleted(): Int

    @Query("SELECT * FROM vouchers WHERE dirty = 1 AND syncError IS NULL")
    suspend fun getDirty(): List<VoucherEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(voucher: VoucherEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(vouchers: List<VoucherEntity>)

    @Query("UPDATE vouchers SET used = 1, usedAt = :usedAt, restorePending = 0, modifiedAt = :modifiedAt, dirty = 1, syncError = NULL WHERE id = :id")
    suspend fun markUsed(id: String, usedAt: Long, modifiedAt: Long)

    @Query("UPDATE vouchers SET used = 0, usedAt = NULL, restorePending = 1, modifiedAt = :modifiedAt, dirty = 1, syncError = NULL WHERE id = :id")
    suspend fun restore(id: String, modifiedAt: Long)

    @Query("UPDATE vouchers SET deleted = 1, modifiedAt = :modifiedAt, dirty = 1, syncError = NULL WHERE id = :id")
    suspend fun markDeleted(id: String, modifiedAt: Long)

    @Query("UPDATE vouchers SET syncError = :error WHERE id = :id")
    suspend fun updateSyncError(id: String, error: String?)

    @Query("DELETE FROM vouchers WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vouchers WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM vouchers")
    suspend fun deleteAll()
}
