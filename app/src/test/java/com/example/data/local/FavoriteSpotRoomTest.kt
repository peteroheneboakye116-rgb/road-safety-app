package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FavoriteSpotRoomTest {

    private lateinit var db: TrailLocalDatabase
    private lateinit var dao: FavoriteSpotDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TrailLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.favoriteSpotDao()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        db.close()
    }

    @Test
    fun insertAndGetFavoriteSpot() = runBlocking {
        val spot = FavoriteSpotEntity(
            title = "Big Sur Redwood Grove",
            notes = "Serene campsite near stream with clear night skies",
            category = "Campsite",
            latitude = 36.2704,
            longitude = -121.8081,
            customIcon = CustomMarkerIcon.CAMP.id,
            markerColorHex = "#10B981"
        )

        val id = dao.insertFavorite(spot)
        assertTrue(id > 0)

        val retrieved = dao.getFavoriteById(id)
        assertNotNull(retrieved)
        assertEquals("Big Sur Redwood Grove", retrieved?.title)
        assertEquals(CustomMarkerIcon.CAMP.id, retrieved?.customIcon)
        assertEquals("#10B981", retrieved?.markerColorHex)
        assertEquals(36.2704, retrieved?.latitude ?: 0.0, 0.0001)
    }

    @Test
    fun getAllFavoritesFlow() = runBlocking {
        dao.insertFavorite(
            FavoriteSpotEntity(
                title = "Point Lobos Whalers Cove",
                latitude = 36.5222,
                longitude = -121.9408,
                customIcon = CustomMarkerIcon.CAMERA.id,
                markerColorHex = "#0284C7"
            )
        )
        dao.insertFavorite(
            FavoriteSpotEntity(
                title = "Nepenthe Cliff Cafe",
                latitude = 36.2224,
                longitude = -121.7586,
                customIcon = CustomMarkerIcon.COFFEE.id,
                markerColorHex = "#F59E0B"
            )
        )

        val list = dao.getAllFavorites().first()
        assertEquals(2, list.size)
        assertTrue(list.any { it.customIcon == CustomMarkerIcon.CAMERA.id })
        assertTrue(list.any { it.customIcon == CustomMarkerIcon.COFFEE.id })
    }

    @Test
    fun deleteFavoriteSpot() = runBlocking {
        val id = dao.insertFavorite(
            FavoriteSpotEntity(
                title = "Temporary Rest",
                latitude = 36.5,
                longitude = -121.5,
                customIcon = CustomMarkerIcon.STAR.id
            )
        )

        assertNotNull(dao.getFavoriteById(id))
        dao.deleteFavoriteById(id)
        assertNull(dao.getFavoriteById(id))
    }
}
