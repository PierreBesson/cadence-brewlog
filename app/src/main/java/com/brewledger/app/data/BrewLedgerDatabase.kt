package com.brewledger.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CoffeeBeanEntity::class,
        EquipmentProfileEntity::class,
        BrewEntryEntity::class,
        ShotProfileEntity::class,
        ShotTelemetryEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class BrewLedgerDatabase : RoomDatabase() {
    abstract fun coffeeBeanDao(): CoffeeBeanDao
    abstract fun equipmentDao(): EquipmentDao
    abstract fun brewEntryDao(): BrewEntryDao
    abstract fun shotProfileDao(): ShotProfileDao
    abstract fun shotTelemetryDao(): ShotTelemetryDao

    companion object {
        @Volatile
        private var INSTANCE: BrewLedgerDatabase? = null

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN lastSyncedAt INTEGER")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN lastSyncedHash TEXT")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE coffee_beans
                    SET syncUuid = lower(
                        hex(randomblob(4)) || '-' ||
                        hex(randomblob(2)) || '-4' ||
                        substr(hex(randomblob(2)), 2) || '-' ||
                        substr('89ab', abs(random()) % 4 + 1, 1) ||
                        substr(hex(randomblob(2)), 2) || '-' ||
                        hex(randomblob(6))
                    ),
                    updatedAt = createdAt
                    WHERE syncUuid = ''
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_coffee_beans_syncUuid ON coffee_beans(syncUuid)"
                )

                db.execSQL("ALTER TABLE brew_entries ADD COLUMN syncUuid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE brew_entries ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE brew_entries ADD COLUMN lastSyncedAt INTEGER")
                db.execSQL("ALTER TABLE brew_entries ADD COLUMN lastSyncedHash TEXT")
                db.execSQL("ALTER TABLE brew_entries ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE brew_entries
                    SET syncUuid = lower(
                        hex(randomblob(4)) || '-' ||
                        hex(randomblob(2)) || '-4' ||
                        substr(hex(randomblob(2)), 2) || '-' ||
                        substr('89ab', abs(random()) % 4 + 1, 1) ||
                        substr(hex(randomblob(2)), 2) || '-' ||
                        hex(randomblob(6))
                    ),
                    updatedAt = createdAt
                    WHERE syncUuid = ''
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_brew_entries_syncUuid ON brew_entries(syncUuid)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shot_profiles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        profileKey TEXT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        defaultRatio REAL NOT NULL,
                        defaultPreInfusionSec REAL NOT NULL,
                        targetMinSec REAL NOT NULL,
                        targetMaxSec REAL NOT NULL,
                        defaultPressure TEXT NOT NULL,
                        isBuiltIn INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shot_profiles ADD COLUMN meticulousProfileId TEXT")
                db.execSQL("ALTER TABLE shot_profiles ADD COLUMN meticulousProfileJson TEXT")

                db.execSQL("ALTER TABLE brew_entries ADD COLUMN meticulousShotId TEXT")
                db.execSQL("ALTER TABLE brew_entries ADD COLUMN hasShotGraph INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_brew_entries_meticulousShotId ON brew_entries(meticulousShotId)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shot_telemetry (
                        brewEntryId INTEGER PRIMARY KEY NOT NULL,
                        meticulousShotId TEXT,
                        profileName TEXT NOT NULL,
                        profileAuthor TEXT NOT NULL,
                        profileTemperatureC REAL,
                        profileFinalWeightG REAL,
                        profileJson TEXT,
                        samplesJson TEXT NOT NULL,
                        peakPressureBar REAL,
                        peakFlowMlPerSec REAL,
                        avgTemperatureC REAL,
                        FOREIGN KEY(brewEntryId) REFERENCES brew_entries(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN isOnShelf INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN remainingGrams REAL")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN bagWeightGrams REAL")
                db.execSQL("ALTER TABLE coffee_beans ADD COLUMN catalogSource TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE coffee_beans SET catalogSource = 'Substance Café', isOnShelf = 0 WHERE isSubstanceCatalog = 1"
                )

                db.execSQL("ALTER TABLE brew_entries ADD COLUMN locationType TEXT NOT NULL DEFAULT 'HOME'")
                db.execSQL("ALTER TABLE brew_entries ADD COLUMN locationName TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN filterDripper TEXT NOT NULL DEFAULT 'Hario V60'")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN filterGrinder TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN filterWaterProfile TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE equipment_profiles ADD COLUMN filterWaterTdsPpm INTEGER")
            }
        }

        fun getInstance(context: Context): BrewLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BrewLedgerDatabase::class.java,
                    "brew_ledger.db"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
