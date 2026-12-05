package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    TrackEntity::class,
    PlaylistEntity::class,
    FavoriteEntity::class,
    CustomLyricsEntity::class,
    CachedLrcEntity::class,
    CustomMidiEntity::class,
    LinkedFolderEntity::class
  ],
  version = 4,
  exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
  abstract fun musicDao(): MusicDao

  companion object {
    @Volatile private var INSTANCE: MusicDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `custom_midi` (
            `trackSignature` TEXT NOT NULL,
            `midiPath` TEXT NOT NULL,
            `displayName` TEXT NOT NULL,
            `durationMs` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            PRIMARY KEY(`trackSignature`)
          )
          """.trimIndent()
        )
      }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_addedAt` ON `tracks` (`addedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_signature` ON `tracks` (`signature`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_artist` ON `tracks` (`artist`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_album` ON `tracks` (`album`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_genre` ON `tracks` (`genre`)")
      }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tracks` ADD COLUMN `folderPath` TEXT NOT NULL DEFAULT ''")
      }
    }

    fun getInstance(context: Context): MusicDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          MusicDatabase::class.java,
          "music_player_pro.db"
        )
          .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
