package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocalConversationEntity::class,
        LocalMessageEntity::class,
        LocalProviderConfigEntity::class,
        LocalUsageLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MatrixDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun providerConfigDao(): ProviderConfigDao
    abstract fun usageLogDao(): UsageLogDao

    companion object {
        @Volatile
        private var INSTANCE: MatrixDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_provider_configs ADD COLUMN detectedModelsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE local_provider_configs ADD COLUMN connectionStatus TEXT NOT NULL DEFAULT 'UNTESTED'")
                db.execSQL("ALTER TABLE local_provider_configs ADD COLUMN lastError TEXT")
                db.execSQL("ALTER TABLE local_provider_configs ADD COLUMN lastSyncedAtMillis INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_usage_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        module TEXT NOT NULL,
                        provider TEXT NOT NULL,
                        model TEXT NOT NULL,
                        estimatedTokens INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        latencyMs INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE local_conversations ADD COLUMN thinkingMode TEXT NOT NULL DEFAULT 'AUTO'"
                )
            }
        }

        fun getInstance(context: Context): MatrixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MatrixDatabase::class.java,
                    "ai_matrix_local.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
