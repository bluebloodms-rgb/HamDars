package com.hamdars.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A university course. Color is a hex string like "#RRGGBB". */
@Entity(tableName = "courses")
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val professor: String? = null,
    val color: String,
    val credits: Int? = null,
    val notes: String? = null,
)

/** One weekly class meeting. Day: 0=Saturday .. 6=Friday. Minutes from midnight. */
@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = Course::class, parentColumns = ["id"], childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("courseId")],
)
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val dayOfWeek: Int,
    val startMinute: Int,
    val endMinute: Int,
    val location: String? = null,
    val type: String, // SessionType.name
)
