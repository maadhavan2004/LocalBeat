package com.localbeat.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.localbeat.app.data.local.db.dao.EqPresetDao
import com.localbeat.app.data.local.db.dao.MovieDao
import com.localbeat.app.data.local.db.dao.PlaybackHistoryDao
import com.localbeat.app.data.local.db.dao.PlaylistDao
import com.localbeat.app.data.local.db.dao.TrackDao
import com.localbeat.app.data.local.db.entity.EqPresetEntity
import com.localbeat.app.data.local.db.entity.MovieEntity
import com.localbeat.app.data.local.db.entity.PlaybackHistoryEntity
import com.localbeat.app.data.local.db.entity.PlaylistEntity
import com.localbeat.app.data.local.db.entity.PlaylistTrackCrossRef
import com.localbeat.app.data.local.db.entity.TrackEntity
import com.localbeat.app.data.local.db.entity.TrackFtsEntity

@Database(
    entities = [
        MovieEntity::class,
        TrackEntity::class,
        TrackFtsEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        EqPresetEntity::class,
        PlaybackHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class LocalBeatDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun movieDao(): MovieDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun eqPresetDao(): EqPresetDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao

    companion object {
        const val DB_NAME = "localbeat.db"

        /**
         * Built-in EQ presets. Normal is strictly flat at 0dB ("0,0,0,0,0").
         */
        val DEFAULT_EQ_PRESETS = listOf(
            EqPresetEntity(
                name = "Normal",
                bandLevelsMb = "0,0,0,0,0",
                bassBoost = 0,
                virtualizer = 0,
                loudnessMb = 0,
                isBuiltIn = true
            ),
            EqPresetEntity(
                name = "Rock",
                bandLevelsMb = "500,300,-100,300,500",
                bassBoost = 350,
                virtualizer = 200,
                loudnessMb = 150,
                isBuiltIn = true
            ),
            EqPresetEntity(
                name = "Pop",
                bandLevelsMb = "-100,200,450,200,-100",
                bassBoost = 200,
                virtualizer = 150,
                loudnessMb = 100,
                isBuiltIn = true
            ),
            EqPresetEntity(
                name = "Classical",
                bandLevelsMb = "400,250,-100,200,400",
                bassBoost = 100,
                virtualizer = 300,
                loudnessMb = 0,
                isBuiltIn = true
            ),
            EqPresetEntity(
                name = "Custom",
                bandLevelsMb = "0,0,0,0,0",
                bassBoost = 0,
                virtualizer = 0,
                loudnessMb = 0,
                isBuiltIn = true
            )
        )
    }
}
