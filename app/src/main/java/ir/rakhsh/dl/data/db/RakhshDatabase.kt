package ir.rakhsh.dl.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DownloadEntity::class, DownloadPartEntity::class],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class RakhshDatabase : RoomDatabase() {

    abstract fun downloadDao(): DownloadDao

    companion object {
        fun build(context: Context): RakhshDatabase =
            Room.databaseBuilder(context, RakhshDatabase::class.java, "rakhsh.db")
                // v2 added per-download speed limits and saved-tree paths; keep the list.
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN speedLimitKbps INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN treeUri TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN treePath TEXT")
            }
        }

        /** v3 lets one download carry its own User-Agent, Referer and cookies. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN userAgent TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN referer TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN cookies TEXT")
            }
        }
    }
}
