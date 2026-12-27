package org.unishiasy.vehiclelog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface EntryTemplateDao {
    @Query("SELECT * FROM entry_templates ORDER BY created_at_epoch_millis DESC")
    fun observeAll(): Flow<List<EntryTemplateEntity>>

    @Query("SELECT * FROM entry_templates ORDER BY created_at_epoch_millis DESC")
    suspend fun listAll(): List<EntryTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: EntryTemplateEntity)

    @Query("DELETE FROM entry_templates WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM entry_templates")
    suspend fun deleteAll()
}
