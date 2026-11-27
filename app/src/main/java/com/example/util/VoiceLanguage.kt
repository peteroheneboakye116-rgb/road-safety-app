package com.example.util

import com.example.data.model.RoadFurnitureHazard
import com.example.data.model.RoadFurnitureType
import java.util.Locale

/**
 * Supported Ghanaian and global voice control languages for TrailPin.
 */
enum class VoiceLanguage(
    val bcp47Tag: String,
    val displayName: String,
    val shortBadge: String,
    val regionLabel: String,
    val locale: Locale
) {
    TWI(
        bcp47Tag = "ak-GH",
        displayName = "Twi (Akan)",
        shortBadge = "🇬🇭 Twi",
        regionLabel = "Asante / Akuapem / Fante",
        locale = Locale("ak", "GH")
    ),
    GHANA_ENGLISH(
        bcp47Tag = "en-GH",
        displayName = "English (Ghana)",
        shortBadge = "🇬🇭 EN-GH",
        regionLabel = "Ghanaian English & Pidgin",
        locale = Locale("en", "GH")
    ),
    GA(
        bcp47Tag = "gaa-GH",
        displayName = "Ga",
        shortBadge = "🇬🇭 Ga",
        regionLabel = "Greater Accra",
        locale = Locale("gaa", "GH")
    ),
    EWE(
        bcp47Tag = "ee-GH",
        displayName = "Ewe",
        shortBadge = "🇬🇭 Ewe",
        regionLabel = "Volta Region",
        locale = Locale("ee", "GH")
    ),
    DAGBANI(
        bcp47Tag = "dag-GH",
        displayName = "Dagbani",
        shortBadge = "🇬🇭 Dagbani",
        regionLabel = "Northern Ghana",
        locale = Locale("dag", "GH")
    ),
    HAUSA(
        bcp47Tag = "ha-GH",
        displayName = "Hausa (Ghana)",
        shortBadge = "🇬🇭 Hausa",
        regionLabel = "Zongo & Northern Routes",
        locale = Locale("ha", "GH")
    ),
    US_ENGLISH(
        bcp47Tag = "en-US",
        displayName = "English (Global)",
        shortBadge = "🌐 EN-US",
        regionLabel = "Standard English",
        locale = Locale.US
    );

    fun sampleCommands(): List<Pair<String, String>> = when (this) {
        TWI -> listOf(
            "Dɛn na ɛwɔ anim?" to "Dɛn na ɛwɔ anim?",
            "Bɔ pin wɔ ha" to "Bɔ pin wɔ ha",
            "Speed ramp wɔ ha" to "Speed ramp wɔ ha",
            "Zebra crossing" to "Zebra crossing wɔ ha",
            "Kaa wɔ anim?" to "Kaa wɔ anim?",
            "Me kɔ ntɛm sɛn?" to "Me kɔ ntɛm sɛn?",
            "Baabi a yɛrekɔ" to "Baabi a yɛrekɔ",
            "Bue radar" to "Bue radar"
        )
        GHANA_ENGLISH -> listOf(
            "Wetin dey front?" to "Wetin dey front?",
            "Pin dis place" to "Pin dis place",
            "Center my car" to "Center my car",
            "Zoom in" to "Zoom in",
            "Switch to satellite" to "Switch to satellite",
            "Can I overtake?" to "Can I overtake?",
            "Go to Aburi" to "Go to Aburi",
            "Cache dis area" to "Cache dis area",
            "Speed ramp dey here" to "Speed ramp dey here",
            "Car dey front?" to "Car dey front?"
        )
        GA -> listOf(
            "Mɛni yɔ hiɛ?" to "Mɛni yɔ hiɛ?",
            "Kɛ he nɛɛ" to "Kɛ he nɛɛ",
            "Speed ramp yɛ biɛ" to "Speed ramp yɛ biɛ",
            "Gbɔmɛi afo mli" to "Gbɔmɛi afo mli",
            "Tsɔne yɛ hiɛ?" to "Tsɔne yɛ hiɛ?",
            "He ni wɔyaa" to "He ni wɔyaa",
            "Gbele radar" to "Gbele radar"
        )
        EWE -> listOf(
            "Nuka le ngɔgbe?" to "Nuka le ngɔgbe?",
            "Dzra afisia" to "Dzra afisia",
            "Mɔdzi kpo le afi" to "Mɔdzi kpo le afi",
            "Amewo tso mɔ" to "Amewo tso mɔ",
            "Ʋu le ngɔgbe?" to "Ʋu le ngɔgbe?",
            "Afika míeyina?" to "Afika míeyina?",
            "Ʋu radar" to "Ʋu radar"
        )
        DAGBANI -> listOf(
            "Bo n-be tooni?" to "Bo n-be tooni?",
            "Gbaagi kpe" to "Gbaagi kpe",
            "Speed ramp be kpe" to "Speed ramp be kpe",
            "Lɔɔri be tooni?" to "Lɔɔri be tooni?",
            "Ya ka ti chani?" to "Ya ka ti chani?",
            "Yoo radar" to "Yoo radar"
        )
        HAUSA -> listOf(
            "Me ke gaba?" to "Me ke gaba?",
            "Ajiye nan" to "Ajiye nan",
            "Speed ramp a nan" to "Speed ramp a nan",
            "Mota a gaba?" to "Mota a gaba?",
            "Inda za mu?" to "Inda za mu?",
            "Buɗe radar" to "Bude radar"
        )
        US_ENGLISH -> listOf(
            "What's ahead?" to "What's ahead?",
            "Pin current location" to "Pin current location",
            "Report speed ramp" to "Report speed ramp",
            "Report zebra crossing" to "Report zebra crossing",
            "Next waypoint" to "Next stop",
            "Current speed" to "Current speed",
            "Report 50 km/h" to "Report speed limit 50"
        )
    }

    fun promptHint(): String = when (this) {
        TWI -> "Ka: 'Dɛn na ɛwɔ anim', 'Bɔ pin wɔ ha', 'Speed ramp wɔ ha'"
        GHANA_ENGLISH -> "Say: 'Center my car', 'Zoom in', 'Go to Aburi', 'Can I overtake', 'Pin dis place'"
        GA -> "Kɛɛmɔ: 'Mɛni yɔ hiɛ', 'Kɛ he nɛɛ', 'Tsɔne yɛ hiɛ'"
        EWE -> "Gblɔ: 'Nuka le ngɔgbe', 'Dzra afisia', 'Mɔdzi kpo'"
        DAGBANI -> "Yɛli: 'Bo n-be tooni', 'Gbaagi kpe', 'Lɔɔri be tooni'"
        HAUSA -> "Faɗa: 'Me ke gaba', 'Ajiye nan', 'Mota a gaba'"
        US_ENGLISH -> "Tap mic or say 'What's ahead', 'Report speed ramp', 'Next stop'"
    }

    fun listeningLabel(): String = when (this) {
        TWI -> "Retie Twi (Akan)..."
        GHANA_ENGLISH -> "Listening (Ghanaian English)..."
        GA -> "Ebo Ga toi..."
        EWE -> "Ele Eʋegbe sem..."
        DAGBANI -> "Wumdi Dagbanli..."
        HAUSA -> "Ana sauraron Hausa..."
        US_ENGLISH -> "Listening for command..."
    }
}

/**
 * Normalizes Ghanaian orthography characters (ɛ, ɔ, ŋ, ʋ, ɖ, ƒ) and punctuation
 * so speech transcripts and ASCII approximations both match reliably.
 */
fun normalizeGhanaianText(raw: String): String {
    val lowered = raw.lowercase(Locale.US).trim()
    val mapped = buildString(lowered.length) {
        for (ch in lowered) {
            when (ch) {
                'ɛ', 'è', 'é', 'ê', 'ë' -> append('e')
                'ɔ', 'ò', 'ó', 'ô', 'ö' -> append('o')
                'ŋ', 'ñ' -> append('n')
                'ʋ' -> append('v')
                'ɖ', 'ɗ' -> append('d')
                'ƒ' -> append('f')
                'ɣ' -> append('g')
                'à', 'á', 'â', 'ä' -> append('a')
                'ì', 'í', 'î', 'ï' -> append('i')
                'ù', 'ú', 'û', 'ü' -> append('u')
                '\'', '’', '?', '!', ',', '.' -> append(' ')
                else -> append(ch)
            }
        }
    }
    return mapped.replace(Regex("\\s+"), " ").trim()
}

/**
 * Generates localized Ghanaian language spoken alerts and voice feedback.
 */
object GhanaianVoiceStrings {

    fun hazardWarning(language: VoiceLanguage, hazard: RoadFurnitureHazard, distanceMeters: Int): String {
        return when (language) {
            VoiceLanguage.TWI -> when (hazard.type) {
                RoadFurnitureType.SPEED_RAMP -> "Hwɛ yie! Speed ramp wɔ w'anim mita $distanceMeters. Brɛ ase."
                RoadFurnitureType.ZEBRA_CROSSING -> "Nnipa twam bea wɔ w'anim mita $distanceMeters. Hwɛ anammɔn."
                RoadFurnitureType.SPEED_LIMIT -> "Mmra ntɛm yɛ ${hazard.speedLimitKmh} km/h wɔ mita $distanceMeters mu."
                RoadFurnitureType.SHARP_CURVE -> "Kwan konton wɔ w'anim mita $distanceMeters. Kɔ bɔkɔɔ."
                RoadFurnitureType.SCHOOL_ZONE -> "Sukuu baabi wɔ w'anim mita $distanceMeters. Brɛ ase."
                else -> "${hazard.title} wɔ w'anim mita $distanceMeters."
            }
            VoiceLanguage.GA -> when (hazard.type) {
                RoadFurnitureType.SPEED_RAMP -> "Kwɛmɔ jogbaŋŋ! Speed ramp yɛ ohiɛ mita $distanceMeters. Ba ohe shi."
                RoadFurnitureType.ZEBRA_CROSSING -> "Gbɔmɛi afo mli yɛ ohiɛ mita $distanceMeters. Kwɛmɔ jogbaŋŋ."
                else -> "${hazard.title} yɛ ohiɛ mita $distanceMeters."
            }
            VoiceLanguage.EWE -> when (hazard.type) {
                RoadFurnitureType.SPEED_RAMP -> "Kpɔ nyuie! Mɔdzi kpo le ngɔgbe meta $distanceMeters. Ðe duɖiɖi dzi kpɔtɔ."
                RoadFurnitureType.ZEBRA_CROSSING -> "Amewo tso mɔ le ngɔgbe meta $distanceMeters. Kpɔ nyuie."
                else -> "${hazard.title} le ngɔgbe meta $distanceMeters."
            }
            VoiceLanguage.DAGBANI -> when (hazard.type) {
                RoadFurnitureType.SPEED_RAMP -> "Maali yɛda! Speed ramp be tooni mita $distanceMeters. Siɣim chandi."
                else -> "${hazard.title} be tooni mita $distanceMeters."
            }
            VoiceLanguage.HAUSA -> when (hazard.type) {
                RoadFurnitureType.SPEED_RAMP -> "Yi hankali! Akwai speed ramp a gaba mita $distanceMeters. Rage gudu."
                RoadFurnitureType.ZEBRA_CROSSING -> "Wurin ketarewa mutane a gaba mita $distanceMeters."
                else -> "${hazard.title} a gaba mita $distanceMeters."
            }
            VoiceLanguage.GHANA_ENGLISH -> "Heads up! ${hazard.title} dey front in $distanceMeters meters. Slow down small."
            VoiceLanguage.US_ENGLISH -> hazard.getSpokenWarning(distanceMeters)
        }
    }

    fun roadClear(language: VoiceLanguage): String = when (language) {
        VoiceLanguage.TWI -> "Anim hɔ tew. Speed ramp anaa asɛm biara nni mita 400 mu."
        VoiceLanguage.GA -> "Hiɛ lɛ mli tse. Gbɛ siw ko bɛ mita 400 mli."
        VoiceLanguage.EWE -> "Ngɔgbe dza. Afɔku aɖeke mele meta 400 me o."
        VoiceLanguage.DAGBANI -> "Tooni mali alaafee. Yɛli ka be mita 400 puuni."
        VoiceLanguage.HAUSA -> "Gaba yana da kyau. Babu haɗari cikin mita 400."
        VoiceLanguage.GHANA_ENGLISH -> "Road clear! No speed ramp or hazard dey front within 400 meters."
        VoiceLanguage.US_ENGLISH -> "Road ahead is clear. No speed ramps, zebra crossings, or active hazards detected within 400 meters."
    }

    fun pinSaved(language: VoiceLanguage, title: String): String = when (language) {
        VoiceLanguage.TWI -> "Yɛabɔ pin wɔ ha ama $title!"
        VoiceLanguage.GA -> "Akɛ he nɛɛ ato hɔ aha $title!"
        VoiceLanguage.EWE -> "Míedzra afisia ɖo na $title!"
        VoiceLanguage.DAGBANI -> "Ti gbaagi kpe n-ti $title!"
        VoiceLanguage.HAUSA -> "An ajiye wannan wuri na $title!"
        VoiceLanguage.GHANA_ENGLISH -> "We pin dis spot: $title!"
        VoiceLanguage.US_ENGLISH -> "Dropping pin for $title."
    }

    fun speedStatus(language: VoiceLanguage, currentSpeed: Int, speedLimit: Int): String = when (language) {
        VoiceLanguage.TWI -> "Wokɔ ntɛm $currentSpeed km/h. Mmra ntɛm wɔ ha yɛ $speedLimit."
        VoiceLanguage.GA -> "Oyaa $currentSpeed km/h. Mla lɛ ji $speedLimit."
        VoiceLanguage.EWE -> "Èle du dzi $currentSpeed km/h. Se la nye $speedLimit."
        VoiceLanguage.DAGBANI -> "A chani $currentSpeed km/h. Zaligu nyɛ $speedLimit."
        VoiceLanguage.HAUSA -> "Gudunka yanzu $currentSpeed km/h. Iyakar gudu $speedLimit ne."
        VoiceLanguage.GHANA_ENGLISH -> "You dey move $currentSpeed km/h. Speed limit here be $speedLimit."
        VoiceLanguage.US_ENGLISH -> "Current vehicle speed is $currentSpeed kilometers per hour. Speed limit in this zone is $speedLimit."
    }

    fun nextWaypoint(language: VoiceLanguage, name: String, distKm: Double): String {
        val dist = String.format(Locale.US, "%.1f", distKm)
        return when (language) {
            VoiceLanguage.TWI -> "Baabi a yɛrekɔ ne $name, bɛyɛ kilomita $dist wɔ w'anim."
            VoiceLanguage.GA -> "He ni wɔyaa ji $name, eji kilomita $dist yɛ ohiɛ."
            VoiceLanguage.EWE -> "Afika míeyina enye $name, anɔ kilomita $dist le ngɔgbe."
            VoiceLanguage.DAGBANI -> "Ti chani $name, di be kilomita $dist tooni."
            VoiceLanguage.HAUSA -> "Wuri na gaba shi ne $name, kimanin kilomita $dist."
            VoiceLanguage.GHANA_ENGLISH -> "Next stop be $name, about $dist kilometers ahead."
            VoiceLanguage.US_ENGLISH -> "Next stop is $name, approximately $dist kilometers ahead."
        }
    }

    fun carAhead(language: VoiceLanguage, vehicleName: String, distance: String, speed: Int, limit: Int, isSpeeding: Boolean): String {
        return when (language) {
            VoiceLanguage.TWI -> if (isSpeeding) {
                "Kaa $vehicleName wɔ w'anim $distance. Ɔrekɔ ntɛm dodo: $speed km/h."
            } else {
                "Kaa $vehicleName wɔ w'anim $distance. Ɔrekɔ $speed km/h."
            }
            VoiceLanguage.GA -> "Tsɔne $vehicleName yɛ ohiɛ $distance, eyaa $speed km/h."
            VoiceLanguage.EWE -> "Ʋu $vehicleName le ngɔgbe $distance, ele du dzi $speed km/h."
            VoiceLanguage.DAGBANI -> "Lɔɔri $vehicleName be tooni $distance, o chani $speed km/h."
            VoiceLanguage.HAUSA -> "Mota $vehicleName na gaba $distance, tana gudu $speed km/h."
            VoiceLanguage.GHANA_ENGLISH -> "Car dey front: $vehicleName, $distance ahead, going $speed km/h."
            VoiceLanguage.US_ENGLISH -> {
                val status = if (isSpeeding) "speeding at $speed km/h over the $limit limit."
                else "traveling at $speed km/h within the $limit limit."
                "Vehicle ahead is $vehicleName, $distance ahead, $status"
            }
        }
    }

    fun carBehind(language: VoiceLanguage, vehicleName: String, distance: String, speed: Int): String {
        return when (language) {
            VoiceLanguage.TWI -> "Kaa $vehicleName wɔ w'akyi $distance. Ɔrekɔ $speed km/h."
            VoiceLanguage.GA -> "Tsɔne $vehicleName yɛ osɛɛ $distance, eyaa $speed km/h."
            VoiceLanguage.EWE -> "Ʋu $vehicleName le megbe $distance, ele du dzi $speed km/h."
            VoiceLanguage.DAGBANI -> "Lɔɔri $vehicleName be nyaaŋa $distance, o chani $speed km/h."
            VoiceLanguage.HAUSA -> "Mota $vehicleName na baya $distance, tana gudu $speed km/h."
            VoiceLanguage.GHANA_ENGLISH -> "Car dey back: $vehicleName, $distance behind, going $speed km/h."
            VoiceLanguage.US_ENGLISH -> "Vehicle behind is $vehicleName, $distance behind, traveling at $speed km/h."
        }
    }

    fun languageSwitched(language: VoiceLanguage): String = when (language) {
        VoiceLanguage.TWI -> "Yɛasesa kasa no kɔ Twi. Ka 'Dɛn na ɛwɔ anim' anaa 'Bɔ pin wɔ ha'."
        VoiceLanguage.GHANA_ENGLISH -> "Ghanaian English voice control ready! Say 'Wetin dey front' or 'Pin dis place'."
        VoiceLanguage.GA -> "Akɛ Ga wiemɔ eto hɔ. Kɛɛmɔ 'Mɛni yɔ hiɛ' loo 'Kɛ he nɛɛ'."
        VoiceLanguage.EWE -> "Míetrɔ gbe la ɖo Eʋegbe me. Gblɔ 'Nuka le ngɔgbe' alo 'Dzra afisia'."
        VoiceLanguage.DAGBANI -> "Dagbanli yɛltɔɣa nyɛla shɛli. Yɛli 'Bo n-be tooni' bee 'Gbaagi kpe'."
        VoiceLanguage.HAUSA -> "An saita muryar Hausa. Faɗa 'Me ke gaba' ko 'Ajiye nan'."
        VoiceLanguage.US_ENGLISH -> "Voice control set to English."
    }

    fun unrecognized(language: VoiceLanguage): String = when (language) {
        VoiceLanguage.TWI -> "Mante aseɛ. Ka 'Dɛn na ɛwɔ anim', 'Bɔ pin wɔ ha', anaa 'Speed ramp wɔ ha'."
        VoiceLanguage.GA -> "Minuuu shishi. Kɛɛmɔ 'Mɛni yɔ hiɛ', 'Kɛ he nɛɛ', loo 'Gbele radar'."
        VoiceLanguage.EWE -> "Nyemese egɔme o. Gblɔ 'Nuka le ngɔgbe', 'Dzra afisia', alo 'Mɔdzi kpo'."
        VoiceLanguage.DAGBANI -> "N bi baŋ li. Yɛli 'Bo n-be tooni' bee 'Gbaagi kpe'."
        VoiceLanguage.HAUSA -> "Ban gane ba. Faɗa 'Me ke gaba' ko 'Ajiye nan'."
        VoiceLanguage.GHANA_ENGLISH -> "I no catch dat. Say 'Wetin dey front', 'Pin dis place', or 'Speed ramp dey here'."
        VoiceLanguage.US_ENGLISH -> "Command not recognized. Say 'What's ahead', 'Next stop', or 'Report speed ramp'."
    }
}
