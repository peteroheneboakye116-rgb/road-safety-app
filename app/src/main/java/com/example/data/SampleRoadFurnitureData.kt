package com.example.data

import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType

object SampleRoadFurnitureData {

    val PRESET_ROAD_HAZARDS = listOf(
        // Big Sur / PCH Hazards
        RoadFurnitureHazard(
            id = "rf_pch_bump_1",
            type = RoadFurnitureType.SPEED_RAMP,
            title = "Carmel Highlands Speed Ramp",
            description = "Raised crosswalk speed table near residential crossing",
            latitude = 36.5020,
            longitude = -121.9360,
            speedLimitKmh = 25,
            warningDistanceMeters = 200,
            reportedBy = "Caltrans / Local Patrol"
        ),
        RoadFurnitureHazard(
            id = "rf_pch_zebra_1",
            type = RoadFurnitureType.ZEBRA_CROSSING,
            title = "Point Lobos State Park Crossing",
            description = "High pedestrian traffic zebra crossing between park entrance and trail",
            latitude = 36.5160,
            longitude = -121.9420,
            speedLimitKmh = 35,
            warningDistanceMeters = 250,
            reportedBy = "State Park Ranger"
        ),
        RoadFurnitureHazard(
            id = "rf_pch_speed_1",
            type = RoadFurnitureType.SPEED_LIMIT,
            title = "Big Sur Coastal Speed Zone",
            description = "Winding coast speed enforcement zone",
            latitude = 36.3680,
            longitude = -121.8950,
            speedLimitKmh = 45,
            warningDistanceMeters = 300,
            reportedBy = "Highway Patrol"
        ),
        RoadFurnitureHazard(
            id = "rf_pch_curve_1",
            type = RoadFurnitureType.SHARP_CURVE,
            title = "Hurricane Point Hairpin Curve",
            description = "Exposed coastal bluff sharp hairpin with strong ocean crosswinds",
            latitude = 36.3570,
            longitude = -121.9050,
            speedLimitKmh = 30,
            warningDistanceMeters = 300,
            reportedBy = "Coastal Safety"
        ),
        RoadFurnitureHazard(
            id = "rf_pch_zebra_2",
            type = RoadFurnitureType.ZEBRA_CROSSING,
            title = "Pfeiffer Big Sur Pedestrian Crosswalk",
            description = "Campground and lodge guest crossing zone",
            latitude = 36.2420,
            longitude = -121.7860,
            speedLimitKmh = 25,
            warningDistanceMeters = 180,
            reportedBy = "Local Community"
        ),
        RoadFurnitureHazard(
            id = "rf_pch_bump_2",
            type = RoadFurnitureType.SPEED_RAMP,
            title = "Big Sur Valley Speed Table",
            description = "Speed ramp calming traffic near general store and bakery",
            latitude = 36.2360,
            longitude = -121.7830,
            speedLimitKmh = 20,
            warningDistanceMeters = 150,
            reportedBy = "Big Sur Station"
        ),

        // Yosemite High Pass Hazards
        RoadFurnitureHazard(
            id = "rf_yos_speed_1",
            type = RoadFurnitureType.SPEED_LIMIT,
            title = "Yosemite Valley Speed Reduction",
            description = "Strict wildlife protection zone: 25 mph / 40 km/h",
            latitude = 37.7420,
            longitude = -119.5980,
            speedLimitKmh = 40,
            warningDistanceMeters = 350,
            reportedBy = "NPS Wildlife Safety"
        ),
        RoadFurnitureHazard(
            id = "rf_yos_zebra_1",
            type = RoadFurnitureType.ZEBRA_CROSSING,
            title = "Yosemite Falls Trailhead Crosswalk",
            description = "Heavy tourist pedestrian zebra crossing at shuttle stop",
            latitude = 37.7470,
            longitude = -119.5950,
            speedLimitKmh = 20,
            warningDistanceMeters = 200,
            reportedBy = "Yosemite Shuttle Ops"
        ),
        RoadFurnitureHazard(
            id = "rf_yos_bump_1",
            type = RoadFurnitureType.SPEED_RAMP,
            title = "Curry Village Traffic Calming Ramp",
            description = "Speed ramp at village lodging entrance",
            latitude = 37.7370,
            longitude = -119.5710,
            speedLimitKmh = 15,
            warningDistanceMeters = 150,
            reportedBy = "Village Safety"
        ),
        RoadFurnitureHazard(
            id = "rf_yos_grade_1",
            type = RoadFurnitureType.STEEP_GRADE,
            title = "Tioga Pass 8% Descent",
            description = "Steep mountain grade descent into Lee Vining. Use lower gear.",
            latitude = 37.9300,
            longitude = -119.1800,
            speedLimitKmh = 45,
            warningDistanceMeters = 400,
            reportedBy = "Mountain Highway"
        ),

        // Zion National Park Hazards
        RoadFurnitureHazard(
            id = "rf_zion_school_1",
            type = RoadFurnitureType.SCHOOL_ZONE,
            title = "Springdale School & Pedestrian Zone",
            description = "School zone and bike lane crossing before park gate",
            latitude = 37.1950,
            longitude = -112.9980,
            speedLimitKmh = 30,
            warningDistanceMeters = 250,
            reportedBy = "Town of Springdale"
        ),
        RoadFurnitureHazard(
            id = "rf_zion_bump_1",
            type = RoadFurnitureType.SPEED_RAMP,
            title = "Zion Canyon Visitor Center Speed Table",
            description = "Speed ramp at shuttle terminal entrance",
            latitude = 37.2010,
            longitude = -112.9870,
            speedLimitKmh = 20,
            warningDistanceMeters = 180,
            reportedBy = "Zion Rangers"
        ),
        RoadFurnitureHazard(
            id = "rf_zion_zebra_1",
            type = RoadFurnitureType.ZEBRA_CROSSING,
            title = "Weeping Rock Shuttle Crossing",
            description = "Zebra crossing across Zion Canyon scenic drive",
            latitude = 37.2710,
            longitude = -112.9380,
            speedLimitKmh = 25,
            warningDistanceMeters = 200,
            reportedBy = "Zion Shuttle System"
        ),

        // Ghana Road Safety Corridors (Accra - Tema - Aburi - Nsawam - Kumasi)
        RoadFurnitureHazard(
            id = "rf_gh_accra_circle_signal",
            type = RoadFurnitureType.TRAFFIC_LIGHT,
            title = "Kwame Nkrumah Circle Traffic Signal",
            description = "Major multi-lane interchange signal & pedestrian flow checkpoint",
            latitude = 5.5698,
            longitude = -0.2149,
            speedLimitKmh = 40,
            warningDistanceMeters = 300,
            reportedBy = "NRSA Ghana"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_achimota_zebra",
            type = RoadFurnitureType.ZEBRA_CROSSING,
            title = "Achimota Overhead Zebra Crossing",
            description = "High pedestrian market crossing along Accra-Nsawam N6 Highway",
            latitude = 5.6164,
            longitude = -0.2339,
            speedLimitKmh = 30,
            warningDistanceMeters = 250,
            reportedBy = "MTTD Road Safety"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_legon_school",
            type = RoadFurnitureType.SCHOOL_ZONE,
            title = "University of Ghana / Legon School Zone",
            description = "Student crossing zone with reduced 30 km/h speed enforcement",
            latitude = 5.6506,
            longitude = -0.1869,
            speedLimitKmh = 30,
            warningDistanceMeters = 300,
            reportedBy = "NRSA Patrol"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_nsawam_ramp",
            type = RoadFurnitureType.SPEED_RAMP,
            title = "Nsawam Junction Speed Ramp",
            description = "Heavy dual speed tables approaching Nsawam town market",
            latitude = 5.8089,
            longitude = -0.3508,
            speedLimitKmh = 20,
            warningDistanceMeters = 250,
            reportedBy = "Ghana Highway Authority"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_aburi_curve",
            type = RoadFurnitureType.SHARP_CURVE,
            title = "Aburi Escarpment Hairpin Curve",
            description = "Steep mountain switchback climb above Peduase Lodge",
            latitude = 5.8475,
            longitude = -0.1753,
            speedLimitKmh = 30,
            warningDistanceMeters = 350,
            reportedBy = "Eastern Region Safety"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_aburi_grade",
            type = RoadFurnitureType.STEEP_GRADE,
            title = "Peduase 9% Steep Grade Warning",
            description = "Steep hill ascent & descent; maintain low gear",
            latitude = 5.8290,
            longitude = -0.1812,
            speedLimitKmh = 35,
            warningDistanceMeters = 400,
            reportedBy = "Ghana Highway Authority"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_tema_speed",
            type = RoadFurnitureType.SPEED_LIMIT,
            title = "Accra-Tema Motorway 100 km/h Zone",
            description = "Expressway speed limit enforcement corridor",
            latitude = 5.6492,
            longitude = -0.0885,
            speedLimitKmh = 100,
            warningDistanceMeters = 400,
            reportedBy = "MTTD Highway Unit"
        ),
        RoadFurnitureHazard(
            id = "rf_gh_suhum_work",
            type = RoadFurnitureType.ROAD_WORK,
            title = "Suhum N6 Road Construction Ahead",
            description = "Single-lane diversion & highway surface maintenance zone",
            latitude = 6.0387,
            longitude = -0.4501,
            speedLimitKmh = 30,
            warningDistanceMeters = 350,
            reportedBy = "Ghana Highway Authority"
        )
    )
}
