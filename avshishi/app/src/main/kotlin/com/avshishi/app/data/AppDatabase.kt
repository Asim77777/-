package com.avshishi.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class Converters {
    @TypeConverter fun fromStatus(s: TaskStatus): String = s.name
    @TypeConverter fun toStatus(s: String): TaskStatus = TaskStatus.valueOf(s)
}

@Database(
    entities = [MemoryEntity::class, TaskEntity::class, AuditEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memories(): MemoryDao
    abstract fun tasks(): TaskDao
    abstract fun audit(): AuditDao
    abstract fun chat(): ChatDao

    companion object {
        /** The database file is encrypted with SQLCipher; its key lives in the Android Keystore. */
        fun open(context: Context, passphrase: ByteArray): AppDatabase {
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, AppDatabase::class.java, "avshishi.db")
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
        }
    }
}
