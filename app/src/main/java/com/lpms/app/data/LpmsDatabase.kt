package com.lpms.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

@Database(
    entities = [
        ClientEntity::class,
        CaseEntity::class,
        HearingEntity::class,
        AdvocateProfileEntity::class,
        Notebook::class,
        Source::class,
        Chunk::class,
        ChunkFts::class,
        CaseDocument::class,
        CaseNote::class,
        Draft::class,
        FeeEntry::class,
        CaseTask::class,
        CaseWitness::class,
    ],
    version = 13,
    exportSchema = false,
)
abstract class LpmsDatabase : RoomDatabase() {
    abstract fun clientDao(): ClientDao
    abstract fun caseDao(): CaseDao
    abstract fun diaryDao(): DiaryDao
    abstract fun profileDao(): ProfileDao
    abstract fun notebookDao(): NotebookDao
    abstract fun sourceDao(): SourceDao
    abstract fun chunkDao(): ChunkDao
    abstract fun caseDocumentDao(): CaseDocumentDao
    abstract fun caseNoteDao(): CaseNoteDao
    abstract fun draftDao(): DraftDao
    abstract fun feeDao(): FeeDao
    abstract fun caseTaskDao(): CaseTaskDao
    abstract fun caseWitnessDao(): CaseWitnessDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `clients` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `alternatePhone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdDate` TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cases_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `clientId` INTEGER,
                        `caseNumber` TEXT NOT NULL,
                        `court` TEXT NOT NULL,
                        `caseType` TEXT NOT NULL,
                        `petitioner` TEXT NOT NULL,
                        `respondent` TEXT NOT NULL,
                        `parties` TEXT NOT NULL,
                        `ourSide` TEXT NOT NULL,
                        `filingDate` TEXT,
                        `currentStage` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `disposalDate` TEXT,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`clientId`) REFERENCES `clients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO `cases_new` (
                        `id`, `clientId`, `caseNumber`, `court`, `caseType`,
                        `petitioner`, `respondent`, `parties`, `ourSide`,
                        `filingDate`, `currentStage`, `status`, `disposalDate`, `notes`, `createdAt`
                    )
                    SELECT
                        `id`,
                        NULL,
                        `caseNumber`,
                        `court`,
                        'Civil',
                        CASE
                            WHEN INSTR(LOWER(`parties`), ' vs ') > 0
                            THEN TRIM(SUBSTR(`parties`, 1, INSTR(LOWER(`parties`), ' vs ') - 1))
                            ELSE TRIM(`parties`)
                        END,
                        CASE
                            WHEN INSTR(LOWER(`parties`), ' vs ') > 0
                            THEN TRIM(SUBSTR(`parties`, INSTR(LOWER(`parties`), ' vs ') + 4))
                            ELSE ''
                        END,
                        `parties`,
                        'Petitioner',
                        NULL,
                        COALESCE(
                            (SELECT h.purpose FROM hearings h
                             WHERE h.caseId = cases.id AND TRIM(h.purpose) != ''
                             ORDER BY h.date DESC, h.id DESC LIMIT 1),
                            ''
                        ),
                        `status`,
                        NULL,
                        '',
                        `createdAt`
                    FROM `cases`
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE `cases`")
                db.execSQL("ALTER TABLE `cases_new` RENAME TO `cases`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cases_clientId` ON `cases` (`clientId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `advocate_profile` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `designation` TEXT NOT NULL,
                        `barCouncilNo` TEXT NOT NULL,
                        `mobile` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `officeAddress` TEXT NOT NULL,
                        `photoPath` TEXT,
                        `selectedTemplate` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val today = DiaryDate.today()
                // Backfill missing filingDate on existing cases using their earliest hearing date or today
                db.execSQL(
                    """
                    UPDATE `cases`
                    SET `filingDate` = COALESCE(
                        (SELECT MIN(h.`date`) FROM `hearings` h WHERE h.`caseId` = `cases`.`id`),
                        ?
                    )
                    WHERE `filingDate` IS NULL OR TRIM(`filingDate`) = ''
                    """.trimIndent(),
                    arrayOf(today),
                )

                // For every existing case without a "Filed" hearing, create one on its Filing Date
                val cursor = db.query(
                    """
                    SELECT c.`id`, c.`filingDate`
                    FROM `cases` c
                    WHERE NOT EXISTS (
                        SELECT 1 FROM `hearings` h
                        WHERE h.`caseId` = c.`id` AND LOWER(TRIM(h.`purpose`)) = 'filed'
                    )
                    """.trimIndent()
                )
                val casesToMigrate = mutableListOf<Pair<Long, String>>()
                cursor.use {
                    while (it.moveToNext()) {
                        val caseId = it.getLong(0)
                        val fDate = it.getString(1)?.takeIf { d -> d.isNotBlank() } ?: today
                        casesToMigrate.add(caseId to fDate)
                    }
                }

                for ((caseId, fDate) in casesToMigrate) {
                    val slotCursor = db.query(
                        "SELECT COALESCE(MAX(`rowIndex`) + 1, 0) FROM `hearings` WHERE `date` = ?",
                        arrayOf(fDate),
                    )
                    val nextRowIndex = slotCursor.use {
                        if (it.moveToFirst()) it.getInt(0) else 0
                    }

                    val nextDateCursor = db.query(
                        "SELECT MIN(`date`) FROM `hearings` WHERE `caseId` = ? AND `date` > ?",
                        arrayOf(caseId.toString(), fDate),
                    )
                    val linkedNextDate = nextDateCursor.use {
                        if (it.moveToFirst() && !it.isNull(0)) it.getString(0) else null
                    }

                    db.execSQL(
                        """
                        INSERT INTO `hearings` (
                            `caseId`, `date`, `rowIndex`, `previousDate`,
                            `purpose`, `proceedings`, `nextDate`, `carriedFromHearingId`, `createdAt`
                        ) VALUES (?, ?, ?, NULL, 'Filed', '', ?, NULL, ?)
                        """.trimIndent(),
                        arrayOf<Any?>(
                            caseId,
                            fDate,
                            nextRowIndex,
                            linkedNextDate,
                            System.currentTimeMillis(),
                        ),
                    )
                }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cases` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `cases` SET `updatedAt` = `createdAt` WHERE `updatedAt` = 0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notebooks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `clients` ADD COLUMN `phoneCountryCode` TEXT NOT NULL DEFAULT '+91'")
                db.execSQL("ALTER TABLE `clients` ADD COLUMN `alternatePhoneCountryCode` TEXT NOT NULL DEFAULT '+91'")
                db.execSQL("ALTER TABLE `advocate_profile` ADD COLUMN `mobileCountryCode` TEXT NOT NULL DEFAULT '+91'")
                db.execSQL("ALTER TABLE `advocate_profile` ADD COLUMN `alternateMobile` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `advocate_profile` ADD COLUMN `alternateMobileCountryCode` TEXT NOT NULL DEFAULT '+91'")
                db.execSQL("ALTER TABLE `advocate_profile` ADD COLUMN `website` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sources` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `notebookId` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `originalUri` TEXT,
                        `status` TEXT NOT NULL,
                        `errorMessage` TEXT,
                        `enabled` INTEGER NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `charCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`notebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sources_notebookId` ON `sources` (`notebookId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `chunks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourceId` INTEGER NOT NULL,
                        `notebookId` INTEGER NOT NULL,
                        `chunkIndex` INTEGER NOT NULL,
                        `pageNumber` INTEGER,
                        `text` TEXT NOT NULL,
                        FOREIGN KEY(`sourceId`) REFERENCES `sources`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`notebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chunks_sourceId` ON `chunks` (`sourceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chunks_notebookId` ON `chunks` (`notebookId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chunks_sourceId_chunkIndex` ON `chunks` (`sourceId`, `chunkIndex`)")

                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `chunks_fts` USING FTS4(`text` TEXT NOT NULL, tokenize=unicode61, content=`chunks`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_chunks_fts_BEFORE_UPDATE BEFORE UPDATE ON `chunks` BEGIN DELETE FROM `chunks_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_chunks_fts_BEFORE_DELETE BEFORE DELETE ON `chunks` BEGIN DELETE FROM `chunks_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_chunks_fts_AFTER_UPDATE AFTER UPDATE ON `chunks` BEGIN INSERT INTO `chunks_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_chunks_fts_AFTER_INSERT AFTER INSERT ON `chunks` BEGIN INSERT INTO `chunks_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `case_documents` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `caseId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `docType` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `pageCount` INTEGER,
                        `addedAt` INTEGER NOT NULL,
                        `note` TEXT,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_case_documents_caseId` ON `case_documents` (`caseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `case_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `caseId` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `pinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_case_notes_caseId` ON `case_notes` (`caseId`)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `drafts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `templateType` TEXT NOT NULL,
                        `caseId` INTEGER,
                        `useLetterhead` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_caseId` ON `drafts` (`caseId`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fee_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `caseId` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `amountRupees` INTEGER NOT NULL,
                        `date` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `paymentMode` TEXT NOT NULL,
                        `receiptNumber` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fee_entries_caseId` ON `fee_entries` (`caseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fee_entries_date` ON `fee_entries` (`date`)")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `case_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `caseId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `done` INTEGER NOT NULL,
                        `dueDate` TEXT NOT NULL,
                        `assignee` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_case_tasks_caseId` ON `case_tasks` (`caseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_case_tasks_dueDate` ON `case_tasks` (`dueDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `case_witnesses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `caseId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`caseId`) REFERENCES `cases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_case_witnesses_caseId` ON `case_witnesses` (`caseId`)")

                db.execSQL("ALTER TABLE `case_documents` ADD COLUMN `exhibitMark` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `case_documents` ADD COLUMN `exhibitDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `case_documents` ADD COLUMN `admissibility` TEXT NOT NULL DEFAULT ''")
            }
        }

        private const val DB_NAME = "lpms_case_diary.db"
        private const val V9_BACKUP_FILE_NAME = "lpms_backup_v9.db"
        private const val V10_BACKUP_FILE_NAME = "lpms_backup_v10.db"

        private fun copyBackupOnceIfUpgrading(
            appContext: Context,
            backupFileName: String,
            maxSourceVersion: Int,
        ) {
            runCatching {
                val dbFile = appContext.getDatabasePath(DB_NAME)
                val backupFile = File(appContext.filesDir, backupFileName)
                if (!dbFile.exists() || dbFile.length() <= 0L || backupFile.exists()) {
                    return
                }
                val existingVersion = runCatching {
                    SQLiteDatabase.openDatabase(
                        dbFile.absolutePath,
                        null,
                        SQLiteDatabase.OPEN_READWRITE,
                    ).use { sqlDb ->
                        val ver = sqlDb.version
                        if (ver in 1..maxSourceVersion) {
                            runCatching { sqlDb.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() } }
                        }
                        ver
                    }
                }.getOrDefault(0)
                if (existingVersion in 1..maxSourceVersion) {
                    val tempFile = File(appContext.filesDir, "$backupFileName.tmp")
                    try {
                        dbFile.inputStream().use { input ->
                            tempFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                        if (!tempFile.renameTo(backupFile)) {
                            tempFile.copyTo(backupFile, overwrite = false)
                        }
                    } finally {
                        if (tempFile.exists()) tempFile.delete()
                    }
                }
            }
        }

        @Volatile
        private var instance: LpmsDatabase? = null

        fun getInstance(context: Context): LpmsDatabase {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    copyBackupOnceIfUpgrading(appContext, V9_BACKUP_FILE_NAME, maxSourceVersion = 9)
                    copyBackupOnceIfUpgrading(appContext, V10_BACKUP_FILE_NAME, maxSourceVersion = 10)
                    Room.databaseBuilder(
                        appContext,
                        LpmsDatabase::class.java,
                        DB_NAME,
                    )
                        .addMigrations(
                            MIGRATION_2_3,
                            MIGRATION_3_4,
                            MIGRATION_4_5,
                            MIGRATION_5_6,
                            MIGRATION_6_7,
                            MIGRATION_7_8,
                            MIGRATION_8_9,
                            MIGRATION_9_10,
                            MIGRATION_10_11,
                            MIGRATION_11_12,
                            MIGRATION_12_13,
                        )
                        .build()
                        .also { instance = it }
                }
            }
        }
    }
}
