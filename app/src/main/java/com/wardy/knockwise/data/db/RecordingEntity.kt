package com.wardy.knockwise.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Status { PENDING, DONE, FAILED }

enum class FixStatus { OPEN, FIXED, CONFIRMED }

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val audioPath: String,
    val durationMs: Long,
    val contextJson: String,
    val status: Status,
    val diagnosisJson: String? = null,
    val errorKind: String? = null,
    val checkedJson: String? = null,
    @ColumnInfo(defaultValue = "OPEN") val fixStatus: FixStatus = FixStatus.OPEN,
    val parentId: Long? = null,
    val fixedAt: Long? = null,
    /** With "Ask all AIs", one line per AI that failed (newline-separated). */
    val errorDetail: String? = null,
)
