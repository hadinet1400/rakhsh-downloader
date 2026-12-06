package app.rakhsh.downloader.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [DownloadEntity::class, DownloadPartEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class RakhshDatabase : RoomDatabase() {

    abstract fun downloadDao(): DownloadDao

    companion object {
        fun build(context: Context): RakhshDatabase =
            Room.databaseBuilder(context, RakhshDatabase::class.java, "rakhsh.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
