package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RecentDocumentEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DocDockDatabase : RoomDatabase() {
    abstract fun recentDocumentDao(): RecentDocumentDao

    companion object {
        @Volatile
        private var instance: DocDockDatabase? = null

        fun getInstance(context: Context): DocDockDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DocDockDatabase::class.java,
                    "doc_dock.db",
                ).build().also { instance = it }
            }
        }
    }
}
