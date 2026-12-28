package com.localbeat.app.di

import android.content.Context
import androidx.room.Room
import com.localbeat.app.data.local.db.LocalBeatDatabase
import com.localbeat.app.data.local.db.dao.EqPresetDao
import com.localbeat.app.data.local.db.dao.MovieDao
import com.localbeat.app.data.local.db.dao.PlaybackHistoryDao
import com.localbeat.app.data.local.db.dao.PlaylistDao
import com.localbeat.app.data.local.db.dao.TrackDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LocalBeatDatabase {
        return Room.databaseBuilder(
            context,
            LocalBeatDatabase::class.java,
            LocalBeatDatabase.DB_NAME
        )
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()
    }

    @Provides
    fun provideTrackDao(db: LocalBeatDatabase): TrackDao = db.trackDao()

    @Provides
    fun provideMovieDao(db: LocalBeatDatabase): MovieDao = db.movieDao()

    @Provides
    fun providePlaylistDao(db: LocalBeatDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideEqPresetDao(db: LocalBeatDatabase): EqPresetDao = db.eqPresetDao()

    @Provides
    fun providePlaybackHistoryDao(db: LocalBeatDatabase): PlaybackHistoryDao = db.playbackHistoryDao()
}
