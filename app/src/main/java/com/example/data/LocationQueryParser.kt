package com.example.data

import com.example.model.SavedCity

data class ParsedLocationQuery(
    val town: String,
    val stateFullName: String? = null,
    val stateAbbrev: String? = null,
    val statePartialInput: String? = null,
    val hasComma: Boolean = false,
)

object LocationQueryParser {

    val US_STATE_ABBREVS: Map<String, String> = mapOf(
        "AL" to "Alabama",
        "AK" to "Alaska",
        "AZ" to "Arizona",
        "AR" to "Arkansas",
        "CA" to "California",
        "CO" to "Colorado",
        "CT" to "Connecticut",
        "DE" to "Delaware",
        "DC" to "District of Columbia",
        "FL" to "Florida",
        "GA" to "Georgia",
        "HI" to "Hawaii",
        "ID" to "Idaho",
        "IL" to "Illinois",
        "IN" to "Indiana",
        "IA" to "Iowa",
        "KS" to "Kansas",
        "KY" to "Kentucky",
        "LA" to "Louisiana",
        "ME" to "Maine",
        "MD" to "Maryland",
        "MA" to "Massachusetts",
        "MI" to "Michigan",
        "MN" to "Minnesota",
        "MS" to "Mississippi",
        "MO" to "Missouri",
        "MT" to "Montana",
        "NE" to "Nebraska",
        "NV" to "Nevada",
        "NH" to "New Hampshire",
        "NJ" to "New Jersey",
        "NM" to "New Mexico",
        "NY" to "New York",
        "NC" to "North Carolina",
        "ND" to "North Dakota",
        "OH" to "Ohio",
        "OK" to "Oklahoma",
        "OR" to "Oregon",
        "PA" to "Pennsylvania",
        "PR" to "Puerto Rico",
        "RI" to "Rhode Island",
        "SC" to "South Carolina",
        "SD" to "South Dakota",
        "TN" to "Tennessee",
        "TX" to "Texas",
        "UT" to "Utah",
        "VT" to "Vermont",
        "VA" to "Virginia",
        "WA" to "Washington",
        "WV" to "West Virginia",
        "WI" to "Wisconsin",
        "WY" to "Wyoming",
    )

    private val NAME_TO_ABBREV: Map<String, String> = US_STATE_ABBREVS.entries.associate { (abbr, name) ->
        name.lowercase() to abbr
    }

    private val US_COUNTRY_TOKENS = setOf("us", "usa", "united states", "united states of america")

    fun stateAbbrevFor(adminRegion: String): String? {
        val cleaned = adminRegion.trim()
        if (cleaned.isEmpty()) return null
        val upper = cleaned.uppercase()
        if (upper in US_STATE_ABBREVS) return upper
        return NAME_TO_ABBREV[cleaned.lowercase()]
    }

    fun isUnitedStates(country: String?, countryCode: String? = null): Boolean {
        if (countryCode.equals("US", ignoreCase = true) || countryCode.equals("PR", ignoreCase = true)) {
            return true
        }
        val c = country?.trim()?.lowercase().orEmpty()
        return c in US_COUNTRY_TOKENS || c == "puerto rico"
    }

    fun formatCityDisplayName(city: SavedCity): String {
        val abbr = if (isUnitedStates(city.country)) stateAbbrevFor(city.adminRegion) else null
        return if (abbr != null) "${city.name}, $abbr" else city.name
    }

    fun formatCitySubtitle(city: SavedCity): String {
        val abbr = if (isUnitedStates(city.country)) stateAbbrevFor(city.adminRegion) else null
        return if (abbr != null) {
            listOf(city.adminRegion, city.country).filter { it.isNotBlank() }.joinToString(", ")
        } else {
            city.subtitle
        }
    }

    fun parse(rawQuery: String): ParsedLocationQuery {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return ParsedLocationQuery(town = "")

        // Comma-separated format: "Austin, TX", "Austin, TX, US", "Austin, Texas", or "Austin,"
        if (trimmed.contains(',')) {
            val segments = trimmed.split(',')
                .map { it.trim().trimEnd('.') }
                .filter { it.isNotEmpty() }

            if (segments.isEmpty()) return ParsedLocationQuery(town = "", hasComma = true)

            val townPart = segments[0]
            val rest = segments.drop(1)
                .filterNot { it.lowercase() in US_COUNTRY_TOKENS }

            if (rest.isEmpty()) {
                return ParsedLocationQuery(town = townPart, hasComma = true)
            }

            val stateToken = rest.first()
            val upper = stateToken.uppercase()
            val lower = stateToken.lowercase()

            // Exact 2-letter abbreviation match (e.g. "TX")
            val fullFromAbbr = US_STATE_ABBREVS[upper]
            if (fullFromAbbr != null) {
                return ParsedLocationQuery(
                    town = townPart,
                    stateFullName = fullFromAbbr,
                    stateAbbrev = upper,
                    hasComma = true,
                )
            }

            // Exact full state name match (e.g. "Texas")
            val abbrFromName = NAME_TO_ABBREV[lower]
            if (abbrFromName != null) {
                return ParsedLocationQuery(
                    town = townPart,
                    stateFullName = US_STATE_ABBREVS[abbrFromName],
                    stateAbbrev = abbrFromName,
                    hasComma = true,
                )
            }

            // Partial state input while typing after comma (e.g. "Austin, t" or "Portland, ore")
            return ParsedLocationQuery(
                town = townPart,
                statePartialInput = stateToken,
                hasComma = true,
            )
        }

        // Space-separated format: "Austin TX", "St. Louis MO", "Salt Lake City UT"
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size >= 2) {
            val lastRaw = tokens.last().trimEnd('.')
            val lastUpper = lastRaw.uppercase()
            val fullFromAbbr = if (lastRaw.length == 2) US_STATE_ABBREVS[lastUpper] else null
            if (fullFromAbbr != null) {
                val townPart = tokens.dropLast(1).joinToString(" ").trim()
                if (townPart.length >= 2) {
                    return ParsedLocationQuery(
                        town = townPart,
                        stateFullName = fullFromAbbr,
                        stateAbbrev = lastUpper,
                        hasComma = false,
                    )
                }
            }
        }

        return ParsedLocationQuery(town = trimmed)
    }

    fun matchesStatePartial(adminRegion: String, partial: String): Boolean {
        val cleanPartial = partial.trim().lowercase()
        if (cleanPartial.isEmpty()) return true
        val abbr = stateAbbrevFor(adminRegion)?.lowercase().orEmpty()
        return adminRegion.lowercase().startsWith(cleanPartial) || abbr.startsWith(cleanPartial)
    }
}
