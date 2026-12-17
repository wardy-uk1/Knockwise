package com.wardy.knockwise.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [RecordingEntity::class], version = 3, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "knockwise.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

        /** v1.1: checklist ticks, fix-it status and the link to the recording being re-recorded. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordings ADD COLUMN checkedJson TEXT")
                db.execSQL("ALTER TABLE recordings ADD COLUMN fixStatus TEXT NOT NULL DEFAULT 'OPEN'")
                db.execSQL("ALTER TABLE recordings ADD COLUMN parentId INTEGER")
                db.execSQL("ALTER TABLE recordings ADD COLUMN fixedAt INTEGER")
            }
        }

        /** v1.3.1: every AI's failure reason when "Ask all AIs" fails completely. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordings ADD COLUMN errorDetail TEXT")
            }
        }
    }
}
