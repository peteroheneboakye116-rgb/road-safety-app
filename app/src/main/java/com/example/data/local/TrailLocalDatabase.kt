package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room SQLite Database for storing local user-pinned favorite spots, custom marker configurations,
 * and offline travel bookmarks.
 */
@Database(
    entities = [
        FavoriteSpotEntity::class,
        CachedMapTileEntity::class,
        CachedItineraryEntity::class,
        CachedRouteCoordinateEntity::class,
        CachedMapRegionEntity::class,
        EmergencyContactEntity::class,
        SosIncidentEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TrailLocalDatabase : RoomDatabase() {

    abstract fun favoriteSpotDao(): FavoriteSpotDao
    abstract fun offlineMapCacheDao(): OfflineMapCacheDao
    abstract fun sosDao(): SosDao

    companion object {
        @Volatile
        private var INSTANCE: TrailLocalDatabase? = null

        fun getInstance(context: Context): TrailLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TrailLocalDatabase::class.java,
                    "trailpin_local.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
