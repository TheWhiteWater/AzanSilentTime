package nz.co.redice.azansilenttime.ui.location

import java.text.Normalizer
import java.time.ZoneId
import java.util.Locale
import nz.co.redice.azansilenttime.prayer.Coordinates

data class CityPlace(
    val name: String,
    val adminArea: String,
    val country: String,
    val coordinates: Coordinates,
    val zoneId: ZoneId,
    val population: Long,
) {
    val displayLabel: String
        get() = cityDisplayLabel(name, adminArea, country)
}

class OfflineCityIndex private constructor(
    private val entries: List<IndexedCity>,
) {
    fun search(query: String, limit: Int = DEFAULT_LIMIT): List<CityPlace> {
        require(limit in 1..MAX_LIMIT) { "City result limit must be between 1 and $MAX_LIMIT" }
        val normalizedQuery = query.searchKey()
        if (normalizedQuery.length < MIN_QUERY_LENGTH) return emptyList()

        return entries.asSequence()
            .mapNotNull { entry -> entry.matchRank(normalizedQuery)?.let { rank -> RankedCity(entry, rank) } }
            .sortedWith(
                compareBy<RankedCity> { it.rank }
                    .thenByDescending { it.entry.population }
                    .thenBy { it.entry.displayLabel },
            )
            .take(limit)
            .map { it.entry.toPlace() }
            .toList()
    }

    private data class IndexedCity(
        val name: String,
        val adminArea: String,
        val country: String,
        val latitude: Double,
        val longitude: Double,
        val timezoneId: String,
        val population: Long,
        val normalizedName: String,
        val normalizedAsciiName: String,
        val normalizedDisplay: String,
    ) {
        val displayLabel: String
            get() = cityDisplayLabel(name, adminArea, country)

        fun matchRank(query: String): Int? = when {
            normalizedName == query || normalizedAsciiName == query -> 0
            normalizedName.startsWith(query) || normalizedAsciiName.startsWith(query) -> 1
            normalizedDisplay.startsWith(query) || " $query" in normalizedDisplay -> 2
            query in normalizedDisplay -> 3
            else -> null
        }

        fun toPlace(): CityPlace = CityPlace(
            name = name,
            adminArea = adminArea,
            country = country,
            coordinates = Coordinates(latitude, longitude),
            zoneId = ZoneId.of(timezoneId),
            population = population,
        )
    }

    private data class RankedCity(val entry: IndexedCity, val rank: Int)

    companion object {
        const val ASSET_NAME = "cities-v1.tsv"
        const val DEFAULT_LIMIT = 6
        private const val MAX_LIMIT = 20
        private const val MIN_QUERY_LENGTH = 2
        private val AVAILABLE_TIMEZONES = ZoneId.getAvailableZoneIds()

        fun fromLines(lines: Sequence<String>): OfflineCityIndex = OfflineCityIndex(
            lines.mapNotNull(::parseLine).toList(),
        )

        private fun parseLine(line: String): IndexedCity? {
            val fields = line.split('\t')
            if (fields.size != 8) return null
            val latitude = fields[4].toDoubleOrNull()?.takeIf { it.isFinite() && it in -90.0..90.0 }
                ?: return null
            val longitude = fields[5].toDoubleOrNull()?.takeIf { it.isFinite() && it in -180.0..180.0 }
                ?: return null
            val timezoneId = fields[6].takeIf { it in AVAILABLE_TIMEZONES } ?: return null
            val population = fields[7].toLongOrNull()?.takeIf { it >= 0 } ?: return null
            val name = fields[0].trim().takeIf(String::isNotEmpty) ?: return null
            val asciiName = fields[1].trim().ifEmpty { name }
            val adminArea = fields[2].trim()
            val country = fields[3].trim()
            return IndexedCity(
                name = name,
                adminArea = adminArea,
                country = country,
                latitude = latitude,
                longitude = longitude,
                timezoneId = timezoneId,
                population = population,
                normalizedName = name.searchKey(),
                normalizedAsciiName = asciiName.searchKey(),
                normalizedDisplay = cityDisplayLabel(name, adminArea, country).searchKey(),
            )
        }
    }
}

private fun cityDisplayLabel(name: String, adminArea: String, country: String): String = buildList {
    add(name)
    if (adminArea.isNotBlank() &&
        !adminArea.equals(name, ignoreCase = true) &&
        !adminArea.equals(country, ignoreCase = true)
    ) {
        add(adminArea)
    }
    if (country.isNotBlank() && !country.equals(name, ignoreCase = true)) add(country)
}.joinToString(", ")

private fun String.searchKey(): String = Normalizer.normalize(trim(), Normalizer.Form.NFD)
    .replace(COMBINING_MARKS, "")
    .lowercase(Locale.ROOT)
    .replace(NON_SEARCH_CHARACTERS, " ")
    .replace(MULTIPLE_SPACES, " ")
    .trim()

private val COMBINING_MARKS = Regex("\\p{M}+")
private val NON_SEARCH_CHARACTERS = Regex("[^\\p{L}\\p{N}]+")
private val MULTIPLE_SPACES = Regex("\\s+")
