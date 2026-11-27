package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for local Room database operations on favorite pinned spots.
 */
@Dao
interface FavoriteSpotDao {

    @Query("SELECT * FROM favorite_spots ORDER BY createdAt DESC")
    fun getAllFavorites(): Flow<List<FavoriteSpotEntity>>

    @Query("SELECT * FROM favorite_spots WHERE id = :id LIMIT 1")
    suspend fun getFavoriteById(id: Long): FavoriteSpotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(spot: FavoriteSpotEntity): Long

    @Update
    suspend fun updateFavorite(spot: FavoriteSpotEntity)

    @Delete
    suspend fun deleteFavorite(spot: FavoriteSpotEntity)

    @Query("DELETE FROM favorite_spots WHERE id = :id")
    suspend fun deleteFavoriteById(id: Long)

    @Query("SELECT COUNT(*) FROM favorite_spots")
    fun getFavoritesCount(): Flow<Int>
}
