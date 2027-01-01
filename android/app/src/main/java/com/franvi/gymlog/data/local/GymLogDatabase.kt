package com.franvi.gymlog.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutSetEntity::class,
        PersonalRecordEntity::class,
        ExerciseGoalEntity::class,
        BilboCycleEntity::class,
        RoutineEntity::class,
        RoutineBlockEntity::class,
        UserRoutineStateEntity::class,
        CardioSessionEntity::class,
        BodyMeasurementEntity::class,
        ProgressLogEntity::class,
        ProgressPhotoEntity::class,
        WearableDailyEntity::class,
        SyncOutboxEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class GymLogDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun personalRecordDao(): PersonalRecordDao
    abstract fun bilboDao(): BilboDao
    abstract fun routineDao(): RoutineDao
    abstract fun cardioDao(): CardioDao
    abstract fun bodyDao(): BodyDao
    abstract fun progressPhotoDao(): ProgressPhotoDao
    abstract fun wearableDao(): WearableDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        @Volatile
        private var INSTANCE: GymLogDatabase? = null

        /**
         * Explicit lossless migration from v1 to v2:
         * - Adds clientId to workouts & cardio_sessions (backfilled from id for stable retries)
         * - Renames progress_log -> progression_log without losing history
         * - Creates user_routines_state for lossless JSONB envelope merging
         * - Adds ownerUserId & status to sync_outbox for account isolation & error classification
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workouts ADD COLUMN clientId TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE workouts SET clientId = id WHERE clientId = ''")

                db.execSQL("ALTER TABLE cardio_sessions ADD COLUMN clientId TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE cardio_sessions SET clientId = id WHERE clientId = ''")

                db.execSQL("ALTER TABLE progress_log RENAME TO progression_log")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_routines_state (
                        userId TEXT NOT NULL PRIMARY KEY,
                        routineJson TEXT NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        syncState TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN status TEXT NOT NULL DEFAULT 'pending'")
            }
        }

        /**
         * Explicit lossless migration from v2 to v3:
         * - Adds nullable durationSeconds to workout_sets for time-based exercises (weighted jumps, holds, etc.)
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN durationSeconds INTEGER")
            }
        }

        /**
         * Explicit lossless migration from v3 to v4:
         * - Adds rating to workouts
         * - Adds blockType, perSide, supersetId to workout_sets
         * - Adds perSide, supersetId, notes to routine_blocks
         * - Adds gpsPointsJson to cardio_sessions
         * - Creates progress_photos table for local Photo Picker progress gallery
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workouts ADD COLUMN rating INTEGER")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN blockType TEXT NOT NULL DEFAULT 'strength'")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN perSide INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN supersetId TEXT")
                db.execSQL("ALTER TABLE routine_blocks ADD COLUMN perSide INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE routine_blocks ADD COLUMN supersetId TEXT")
                db.execSQL("ALTER TABLE routine_blocks ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cardio_sessions ADD COLUMN gpsPointsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS progress_photos (
                        id TEXT NOT NULL PRIMARY KEY,
                        dateIso TEXT NOT NULL,
                        uriString TEXT NOT NULL,
                        weightKg REAL,
                        note TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Explicit lossless migration from v4 to v5:
         * - Adds templateId to routines for clean template reset/cloning
         * - Adds dayOfWeek to routine_blocks so multi-day routines preserve per-day splits
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routines ADD COLUMN templateId TEXT")
                db.execSQL("ALTER TABLE routine_blocks ADD COLUMN dayOfWeek INTEGER")
            }
        }

        fun getInstance(context: Context): GymLogDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }

        private fun buildDatabase(appContext: Context): GymLogDatabase {
            lateinit var db: GymLogDatabase
            db = Room.databaseBuilder(appContext, GymLogDatabase::class.java, "gymlog_local.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .addCallback(object : Callback() {
                    override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                        super.onCreate(sqliteDb)
                        CoroutineScope(Dispatchers.IO).launch {
                            db.exerciseDao().upsertAll(PrepopulateExercises.publicCatalog)
                        }
                    }
                })
                .build()
            return db
        }
    }
}

