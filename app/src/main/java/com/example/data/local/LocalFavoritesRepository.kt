package com.example.data.local

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Repository handling Room local database persistence for pinned favorite spots.
 */
class LocalFavoritesRepository(
    private val favoriteSpotDao: FavoriteSpotDao
) {
    /**
     * Reactive stream of all local favorite spots ordered by newest first.
     */
    val allFavorites: Flow<List<FavoriteSpotEntity>> = favoriteSpotDao
        .getAllFavorites()
        .flowOn(Dispatchers.IO)

    /**
     * Reactive count of saved local favorites.
     */
    val favoritesCount: Flow<Int> = favoriteSpotDao
        .getFavoritesCount()
        .flowOn(Dispatchers.IO)

    suspend fun saveFavorite(spot: FavoriteSpotEntity): Long = withContext(Dispatchers.IO) {
        favoriteSpotDao.insertFavorite(spot)
    }

    suspend fun updateFavorite(spot: FavoriteSpotEntity) = withContext(Dispatchers.IO) {
        favoriteSpotDao.updateFavorite(spot)
    }

    suspend fun deleteFavorite(spot: FavoriteSpotEntity) = withContext(Dispatchers.IO) {
        favoriteSpotDao.deleteFavorite(spot)
    }

    suspend fun deleteFavoriteById(id: Long) = withContext(Dispatchers.IO) {
        favoriteSpotDao.deleteFavoriteById(id)
    }

    suspend fun getFavoriteById(id: Long): FavoriteSpotEntity? = withContext(Dispatchers.IO) {
        favoriteSpotDao.getFavoriteById(id)
    }
}
