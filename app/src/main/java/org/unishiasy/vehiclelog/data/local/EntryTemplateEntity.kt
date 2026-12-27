package org.unishiasy.vehiclelog.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "entry_templates")
data class EntryTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    @ColumnInfo(name = "amount_rials") val amountRials: Long? = null,
    val notes: String? = null,
    val tags: String? = null,
    @ColumnInfo(name = "created_at_epoch_millis") val createdAtEpochMillis: Long,
)
