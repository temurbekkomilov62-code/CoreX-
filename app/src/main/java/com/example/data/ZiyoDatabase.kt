package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.ai.UnifiedAgentBrain

@Database(
    entities = [
        ProjectEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        MemoryFactEntity::class,
        ArtifactEntity::class,
        ReminderEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ZiyoDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun memoryFactDao(): MemoryFactDao
    abstract fun artifactDao(): ArtifactDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var INSTANCE: ZiyoDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `triggerAtMillis` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Suppress("DEPRECATION")
        fun getInstance(context: Context): ZiyoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZiyoDatabase::class.java,
                    "ziyo_assistant.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val builtInProjects: List<ProjectEntity> = listOf(
            ProjectEntity(
                name = "CoreX Yagona Agent",
                description = "OpenJarvis, Ultron, Skydive, FreeBuff va Claude imkoniyatlari birgalikda",
                systemPrompt = UnifiedAgentBrain.systemPrompt,
                modeKey = UnifiedAgentBrain.MODE_KEY,
                isBuiltIn = true
            )
        )
    }
}
