package com.wardy.knockwise.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Status { PENDING, DONE, FAILED }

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
)
