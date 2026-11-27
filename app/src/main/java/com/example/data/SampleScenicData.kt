package com.example.data

import com.example.data.model.RoadTripItinerary
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint

object SampleScenicData {

    val SCENIC_LOCATIONS = listOf(
        TravelPin(
            id = "preset_glacier_point",
            title = "Glacier Point Viewpoint",
            description = "Breathtaking overlook with panoramic views of Half Dome, Yosemite Valley, and Yosemite Falls.",
            category = "Scenic View",
            latitude = 37.7304,
            longitude = -119.5737,
            rating = 5.0,
            tags = listOf("sunset", "yosemite", "photography"),
            photoUrl = "https://images.unsplash.com/photo-1506744038136-46273834b3fb",
            shared = true,
            authorName = "Sierra Explorer",
            shareCode = "YOS-01"
        ),
        TravelPin(
            id = "preset_bixby_bridge",
            title = "Bixby Creek Bridge",
            description = "Iconic single-span concrete arch bridge along California's rugged Big Sur coastline.",
            category = "Scenic View",
            latitude = 36.3714,
            longitude = -121.9018,
            rating = 4.9,
            tags = listOf("bigsur", "coastal", "architecture"),
            photoUrl = "https://images.unsplash.com/photo-1519681393784-d120267933ba",
            shared = true,
            authorName = "Pacific Coast Club",
            shareCode = "PCH-02"
        ),
        TravelPin(
            id = "preset_pfeiffer_beach",
            title = "Pfeiffer Beach & Keyhole Arch",
            description = "Famous purple sand beach and stunning natural sea arch where sunset beams shine through.",
            category = "Scenic View",
            latitude = 36.2381,
            longitude = -121.8142,
            rating = 4.8,
            tags = listOf("beach", "sunset", "keyhole"),
            photoUrl = "https://images.unsplash.com/photo-1469854523086-cc02fe5d8800",
            shared = true,
            authorName = "Big Sur Adventurer",
            shareCode = "PCH-03"
        ),
        TravelPin(
            id = "preset_angels_landing",
            title = "Angels Landing Trailhead",
            description = "Thrilling ridge hike with chain sections offering 360-degree canyon panoramas.",
            category = "Hiking Trail",
            latitude = 37.2691,
            longitude = -112.9479,
            rating = 4.9,
            tags = listOf("hiking", "zion", "adventure"),
            photoUrl = "https://images.unsplash.com/photo-1511576661531-b34d7da5d0bb",
            shared = true,
            authorName = "Canyon Wanderer",
            shareCode = "ZION-01"
        ),
        TravelPin(
            id = "preset_sedona_cathedral",
            title = "Cathedral Rock Vortex",
            description = "Iconic red sandstone butte and world-renowned energetic vortex with magical sunset reflections.",
            category = "Scenic View",
            latitude = 34.8191,
            longitude = -111.7925,
            rating = 4.8,
            tags = listOf("redrocks", "sedona", "hiking"),
            photoUrl = "https://images.unsplash.com/photo-1476514525535-07fb3b4ae5f1",
            shared = true,
            authorName = "Desert Nomad",
            shareCode = "SED-01"
        ),
        TravelPin(
            id = "preset_blue_ridge_linville",
            title = "Linville Gorge & Falls",
            description = "The 'Grand Canyon of the Blue Ridge' with spectacular waterfalls and wilderness hiking trails.",
            category = "Scenic View",
            latitude = 35.8979,
            longitude = -81.9365,
            rating = 4.7,
            tags = listOf("blueridge", "waterfalls", "camping"),
            photoUrl = "https://images.unsplash.com/photo-1447752875215-b2761acb3c5d",
            shared = true,
            authorName = "Appalachian Way",
            shareCode = "BRP-01"
        ),
        TravelPin(
            id = "preset_big_sur_bakery",
            title = "Big Sur Bakery & Cafe",
            description = "Rustic wood-fired cafe serving artisan coffee, morning pastries, and seasonal farm-to-table cuisine.",
            category = "Food & Cafe",
            latitude = 36.2345,
            longitude = -121.7820,
            rating = 4.7,
            tags = listOf("coffee", "bakery", "roadtrip-fuel"),
            shared = true,
            authorName = "Coastline Foodie",
            shareCode = "CAFE-01"
        ),
        TravelPin(
            id = "preset_kirk_creek_camp",
            title = "Kirk Creek Campground",
            description = "Oceanside cliff-edge bluff campsites overlooking the Pacific waves. World class star gazing.",
            category = "Campsite",
            latitude = 35.9902,
            longitude = -121.4939,
            rating = 4.9,
            tags = listOf("camping", "stars", "oceanview"),
            shared = true,
            authorName = "Campfire Nights",
            shareCode = "CAMP-01"
        )
    )

    val PRESET_ROAD_TRIPS = listOf(
        RoadTripItinerary(
            id = "preset_trip_pch",
            title = "Pacific Coast Highway Classic",
            description = "From San Francisco down through Monterey, Big Sur coastline, and Santa Barbara to Malibu.",
            startDate = "2026-07-10",
            endDate = "2026-07-16",
            waypoints = listOf(
                Waypoint("wp1", "San Francisco (Golden Gate)", 37.8199, -122.4783, 0, "Start", "Begin at Vista Point", 45).toMap(),
                Waypoint("wp2", "Monterey Bay & Cannery Row", 36.6177, -121.8988, 1, "Stop", "Aquarium & seafood lunch", 90).toMap(),
                Waypoint("wp3", "Bixby Creek Bridge", 36.3714, -121.9018, 2, "Photo Stop", "Iconic coastal photo stop", 30).toMap(),
                Waypoint("wp4", "McWay Falls & Big Sur", 36.1578, -121.6721, 3, "Scenic", "Waterfall dropping directly onto beach", 60).toMap(),
                Waypoint("wp5", "San Simeon (Hearst Castle)", 35.6444, -121.1925, 4, "Historic", "Historic castle & elephant seals", 120).toMap(),
                Waypoint("wp6", "Santa Barbara Waterfront", 34.4140, -119.6890, 5, "Stay", "Spanish architecture & pier dining", 180).toMap(),
                Waypoint("wp7", "Malibu Point Dume", 34.0016, -118.8066, 6, "Destination", "Sunset overlook finish", 60).toMap()
            ),
            totalDistanceKm = 720.0,
            estimatedDurationHours = 11.5,
            sharedWithUserIds = emptyList(),
            shareCode = "PCH-99"
        ),
        RoadTripItinerary(
            id = "preset_trip_yosemite",
            title = "Sierra High Passes & Yosemite Loop",
            description = "Tuolumne Meadows, Tioga Pass summit (9,943 ft), Mono Lake, and Yosemite Valley granite domes.",
            startDate = "2026-08-01",
            endDate = "2026-08-05",
            waypoints = listOf(
                Waypoint("yp1", "El Portal Gateway", 37.6744, -119.7844, 0, "Start", "Ranger station & maps", 30).toMap(),
                Waypoint("yp2", "Yosemite Valley (El Capitan)", 37.7340, -119.6370, 1, "Scenic", "Gaze up at the 3,000 ft monolith", 60).toMap(),
                Waypoint("yp3", "Glacier Point", 37.7304, -119.5737, 2, "Scenic", "Panoramic valley view", 90).toMap(),
                Waypoint("yp4", "Olmsted Point & Tenaya Lake", 37.8654, -119.4851, 3, "Swim & Hike", "Granite domes and glacial tarn lake", 60).toMap(),
                Waypoint("yp5", "Tioga Pass Summit", 37.9108, -119.2572, 4, "Pass", "Highest vehicle pass in CA", 30).toMap(),
                Waypoint("yp6", "Mono Lake Tufa Towers", 37.9431, -119.0267, 5, "Destination", "Otherworldly limestone tufa spires", 75).toMap()
            ),
            totalDistanceKm = 310.0,
            estimatedDurationHours = 6.2,
            sharedWithUserIds = emptyList(),
            shareCode = "SIERRA-44"
        ),
        RoadTripItinerary(
            id = "preset_trip_ghana_safety",
            title = "Accra – Aburi & Nsawam Safety Route",
            description = "Ghana highway safety corridor from Kwame Nkrumah Circle past Achimota, Legon, Aburi Escarpment, and Nsawam.",
            startDate = "2026-11-17",
            endDate = "2026-11-18",
            waypoints = listOf(
                Waypoint("gh1", "Kwame Nkrumah Circle (Accra)", 5.5698, -0.2149, 0, "Start", "Traffic signal interchange start", 15).toMap(),
                Waypoint("gh2", "Achimota Highway Crossing", 5.6164, -0.2339, 1, "Safety Check", "Major pedestrian zebra crossing", 10).toMap(),
                Waypoint("gh3", "Legon / University Gate", 5.6506, -0.1869, 2, "School Zone", "30 km/h campus speed zone", 15).toMap(),
                Waypoint("gh4", "Peduase Steep Climb", 5.8290, -0.1812, 3, "Grade", "9% escarpment hill ascent", 20).toMap(),
                Waypoint("gh5", "Aburi Botanical Gardens", 5.8475, -0.1753, 4, "Scenic", "Hairpin bend overlook & rest stop", 45).toMap(),
                Waypoint("gh6", "Nsawam Junction", 5.8089, -0.3508, 5, "Destination", "Market speed tables & N6 highway junction", 30).toMap()
            ),
            totalDistanceKm = 82.0,
            estimatedDurationHours = 2.1,
            sharedWithUserIds = emptyList(),
            shareCode = "GH-SAFE1"
        )
    )
}
