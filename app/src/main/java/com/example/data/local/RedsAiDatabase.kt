package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        ProjectEntity::class,
        VisualObservationEntity::class,
        GeneratedMediaEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class RedsAiDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun memoryDao(): MemoryDao
    abstract fun projectDao(): ProjectDao
    abstract fun visualObservationDao(): VisualObservationDao
    abstract fun generatedMediaDao(): GeneratedMediaDao

    companion object {
        private const val DB_NAME = "reds_ai_local_memory.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `generated_media` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `fps` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `frameCount` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `promptOrNotes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_generated_media_createdAt` ON `generated_media` (`createdAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_generated_media_format` ON `generated_media` (`format`)")
            }
        }

        @Volatile
        private var instance: RedsAiDatabase? = null

        fun getInstance(context: Context): RedsAiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RedsAiDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
