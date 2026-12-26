package com.rotagozu.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ObstaclePointEntity::class, ReportEntity::class, VerificationEntity::class,
        ProfileEntity::class, EarnedBadgeEntity::class, SessionEntity::class,
        DeletedReportEntity::class, SyncCursorEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun obstacleDao(): ObstacleDao
    abstract fun accountDao(): AccountDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "rotagozu.db")
                .addMigrations(MIGRATION_1_2)
                .build()

        /** Senkronizasyon alanlarını ve hesap tablolarını, var olan kayıtları koruyarak ekler. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "ALTER TABLE reports ADD COLUMN photoUrl TEXT",
                    "ALTER TABLE reports ADD COLUMN pending INTEGER NOT NULL DEFAULT 1",
                    "ALTER TABLE verifications ADD COLUMN pending INTEGER NOT NULL DEFAULT 1",
                    "CREATE TABLE profiles (userId TEXT NOT NULL PRIMARY KEY, avatarName TEXT, avatarUrl TEXT, " +
                        "walkedMeters REAL NOT NULL, createdAt INTEGER NOT NULL, " +
                        "restoredFromCloud INTEGER NOT NULL, pending INTEGER NOT NULL)",
                    "CREATE TABLE earned_badges (userId TEXT NOT NULL, badge TEXT NOT NULL, " +
                        "earnedAt INTEGER NOT NULL, PRIMARY KEY(userId, badge))",
                    "CREATE TABLE sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, userId TEXT NOT NULL, " +
                        "startedAt INTEGER NOT NULL, durationMillis INTEGER NOT NULL, walkedMeters REAL NOT NULL, " +
                        "drivenMeters REAL NOT NULL, detectionCount INTEGER NOT NULL, " +
                        "harshBrakes INTEGER NOT NULL, harshTurns INTEGER NOT NULL)",
                    "CREATE INDEX index_sessions_userId ON sessions (userId)",
                    "CREATE TABLE deleted_reports (reportId TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL)",
                    "CREATE TABLE sync_cursors (name TEXT NOT NULL PRIMARY KEY, position INTEGER NOT NULL)",
                ).forEach(db::execSQL)
            }
        }
    }
}
