package com.roberrini.sundial.location

import java.text.Normalizer
import java.time.ZoneId
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class City(
    val id: String,
    val name: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    /** IANA zone, so a widget set to another city shows that city's day and its own clock. */
    val zone: String,
) {
    val label: String get() = "$name, $country"

    val zoneId: ZoneId get() = runCatching { ZoneId.of(zone) }.getOrDefault(ZoneId.systemDefault())

    /**
     * Default short form for the city face.
     *
     * One word gives its first three letters — Paris, PAR. Two or more give their
     * initials, which is how people actually write them: New York is NY, not NEW. The
     * little joining words are skipped, so Rio de Janeiro comes out RJ. Accents are
     * folded away first, so São Paulo reads SP rather than SÃO.
     */
    val code: String
        get() {
            val words = Normalizer.normalize(name, Normalizer.Form.NFD)
                .filter { it.isLetter() || it.isWhitespace() || it == '-' }
                .filter { it.code < 128 }
                .split(' ', '-')
                .filter { it.length > 2 }
            val joined = when {
                words.size > 1 -> words.take(3).map { it.first() }.joinToString("")
                else -> words.firstOrNull().orEmpty().take(3)
            }
            return joined.uppercase(Locale.ROOT)
        }
}

/**
 * Offline list for the manual fallback. City-level accuracy is all sunrise/sunset needs:
 * 50 km of error moves the times by a couple of minutes.
 */
object Cities {

    val all: List<City> = listOf(
        // France
        c("paris", "Paris", "France", 48.86, 2.35, "Europe/Paris"), c("marseille", "Marseille", "France", 43.30, 5.37, "Europe/Paris"),
        c("lyon", "Lyon", "France", 45.76, 4.84, "Europe/Paris"), c("toulouse", "Toulouse", "France", 43.60, 1.44, "Europe/Paris"),
        c("nice", "Nice", "France", 43.71, 7.26, "Europe/Paris"), c("nantes", "Nantes", "France", 47.22, -1.55, "Europe/Paris"),
        c("strasbourg", "Strasbourg", "France", 48.57, 7.75, "Europe/Paris"), c("montpellier", "Montpellier", "France", 43.61, 3.88, "Europe/Paris"),
        c("bordeaux", "Bordeaux", "France", 44.84, -0.58, "Europe/Paris"), c("lille", "Lille", "France", 50.63, 3.06, "Europe/Paris"),
        c("rennes", "Rennes", "France", 48.11, -1.68, "Europe/Paris"), c("grenoble", "Grenoble", "France", 45.19, 5.72, "Europe/Paris"),
        // Europe
        c("london", "London", "United Kingdom", 51.51, -0.13, "Europe/London"), c("edinburgh", "Edinburgh", "United Kingdom", 55.95, -3.19, "Europe/London"),
        c("dublin", "Dublin", "Ireland", 53.35, -6.26, "Europe/Dublin"), c("brussels", "Brussels", "Belgium", 50.85, 4.35, "Europe/Brussels"),
        c("amsterdam", "Amsterdam", "Netherlands", 52.37, 4.90, "Europe/Amsterdam"), c("luxembourg", "Luxembourg", "Luxembourg", 49.61, 6.13, "Europe/Luxembourg"),
        c("geneva", "Geneva", "Switzerland", 46.20, 6.14, "Europe/Zurich"), c("zurich", "Zurich", "Switzerland", 47.38, 8.54, "Europe/Zurich"),
        c("berlin", "Berlin", "Germany", 52.52, 13.41, "Europe/Berlin"), c("munich", "Munich", "Germany", 48.14, 11.58, "Europe/Berlin"),
        c("hamburg", "Hamburg", "Germany", 53.55, 9.99, "Europe/Berlin"), c("frankfurt", "Frankfurt", "Germany", 50.11, 8.68, "Europe/Berlin"),
        c("vienna", "Vienna", "Austria", 48.21, 16.37, "Europe/Vienna"), c("prague", "Prague", "Czechia", 50.08, 14.44, "Europe/Prague"),
        c("warsaw", "Warsaw", "Poland", 52.23, 21.01, "Europe/Warsaw"), c("budapest", "Budapest", "Hungary", 47.50, 19.04, "Europe/Budapest"),
        c("copenhagen", "Copenhagen", "Denmark", 55.68, 12.57, "Europe/Copenhagen"), c("oslo", "Oslo", "Norway", 59.91, 10.75, "Europe/Oslo"),
        c("stockholm", "Stockholm", "Sweden", 59.33, 18.07, "Europe/Stockholm"), c("helsinki", "Helsinki", "Finland", 60.17, 24.94, "Europe/Helsinki"),
        c("reykjavik", "Reykjavík", "Iceland", 64.15, -21.94, "Atlantic/Reykjavik"), c("tromso", "Tromsø", "Norway", 69.65, 18.96, "Europe/Oslo"),
        c("madrid", "Madrid", "Spain", 40.42, -3.70, "Europe/Madrid"), c("barcelona", "Barcelona", "Spain", 41.39, 2.17, "Europe/Madrid"),
        c("lisbon", "Lisbon", "Portugal", 38.72, -9.14, "Europe/Lisbon"), c("rome", "Rome", "Italy", 41.90, 12.50, "Europe/Rome"),
        c("milan", "Milan", "Italy", 45.46, 9.19, "Europe/Rome"), c("naples", "Naples", "Italy", 40.85, 14.27, "Europe/Rome"),
        c("athens", "Athens", "Greece", 37.98, 23.73, "Europe/Athens"), c("istanbul", "Istanbul", "Türkiye", 41.01, 28.98, "Europe/Istanbul"),
        c("bucharest", "Bucharest", "Romania", 44.43, 26.10, "Europe/Bucharest"), c("kyiv", "Kyiv", "Ukraine", 50.45, 30.52, "Europe/Kyiv"),
        c("moscow", "Moscow", "Russia", 55.76, 37.62, "Europe/Moscow"),
        // Africa & Middle East
        c("casablanca", "Casablanca", "Morocco", 33.57, -7.59, "Africa/Casablanca"), c("algiers", "Algiers", "Algeria", 36.75, 3.06, "Africa/Algiers"),
        c("tunis", "Tunis", "Tunisia", 36.81, 10.18, "Africa/Tunis"), c("cairo", "Cairo", "Egypt", 30.04, 31.24, "Africa/Cairo"),
        c("dakar", "Dakar", "Senegal", 14.72, -17.47, "Africa/Dakar"), c("abidjan", "Abidjan", "Côte d'Ivoire", 5.36, -4.01, "Africa/Abidjan"),
        c("lagos", "Lagos", "Nigeria", 6.52, 3.38, "Africa/Lagos"), c("nairobi", "Nairobi", "Kenya", -1.29, 36.82, "Africa/Nairobi"),
        c("addis", "Addis Ababa", "Ethiopia", 9.03, 38.74, "Africa/Addis_Ababa"), c("johannesburg", "Johannesburg", "South Africa", -26.20, 28.05, "Africa/Johannesburg"),
        c("capetown", "Cape Town", "South Africa", -33.93, 18.42, "Africa/Johannesburg"), c("antananarivo", "Antananarivo", "Madagascar", -18.88, 47.51, "Indian/Antananarivo"),
        c("telaviv", "Tel Aviv", "Israel", 32.09, 34.78, "Asia/Jerusalem"), c("beirut", "Beirut", "Lebanon", 33.89, 35.50, "Asia/Beirut"),
        c("riyadh", "Riyadh", "Saudi Arabia", 24.71, 46.68, "Asia/Riyadh"), c("dubai", "Dubai", "UAE", 25.20, 55.27, "Asia/Dubai"),
        c("tehran", "Tehran", "Iran", 35.69, 51.39, "Asia/Tehran"),
        // Asia & Oceania
        c("karachi", "Karachi", "Pakistan", 24.86, 67.01, "Asia/Karachi"), c("delhi", "New Delhi", "India", 28.61, 77.21, "Asia/Kolkata"),
        c("mumbai", "Mumbai", "India", 19.08, 72.88, "Asia/Kolkata"), c("bangalore", "Bengaluru", "India", 12.97, 77.59, "Asia/Kolkata"),
        c("dhaka", "Dhaka", "Bangladesh", 23.81, 90.41, "Asia/Dhaka"), c("bangkok", "Bangkok", "Thailand", 13.76, 100.50, "Asia/Bangkok"),
        c("hanoi", "Hanoi", "Vietnam", 21.03, 105.85, "Asia/Ho_Chi_Minh"), c("singapore", "Singapore", "Singapore", 1.35, 103.82, "Asia/Singapore"),
        c("jakarta", "Jakarta", "Indonesia", -6.21, 106.85, "Asia/Jakarta"), c("manila", "Manila", "Philippines", 14.60, 120.98, "Asia/Manila"),
        c("hongkong", "Hong Kong", "China", 22.32, 114.17, "Asia/Hong_Kong"), c("shanghai", "Shanghai", "China", 31.23, 121.47, "Asia/Shanghai"),
        c("beijing", "Beijing", "China", 39.90, 116.41, "Asia/Shanghai"), c("taipei", "Taipei", "Taiwan", 25.03, 121.57, "Asia/Taipei"),
        c("seoul", "Seoul", "South Korea", 37.57, 126.98, "Asia/Seoul"), c("tokyo", "Tokyo", "Japan", 35.68, 139.69, "Asia/Tokyo"),
        c("osaka", "Osaka", "Japan", 34.69, 135.50, "Asia/Tokyo"), c("sydney", "Sydney", "Australia", -33.87, 151.21, "Australia/Sydney"),
        c("melbourne", "Melbourne", "Australia", -37.81, 144.96, "Australia/Melbourne"), c("perth", "Perth", "Australia", -31.95, 115.86, "Australia/Perth"),
        c("auckland", "Auckland", "New Zealand", -36.85, 174.76, "Pacific/Auckland"), c("noumea", "Nouméa", "New Caledonia", -22.28, 166.46, "Pacific/Noumea"),
        c("papeete", "Papeete", "French Polynesia", -17.54, -149.57, "Pacific/Tahiti"),
        // Americas
        c("anchorage", "Anchorage", "USA", 61.22, -149.90, "America/Anchorage"), c("vancouver", "Vancouver", "Canada", 49.28, -123.12, "America/Vancouver"),
        c("seattle", "Seattle", "USA", 47.61, -122.33, "America/Los_Angeles"), c("sanfrancisco", "San Francisco", "USA", 37.77, -122.42, "America/Los_Angeles"),
        c("losangeles", "Los Angeles", "USA", 34.05, -118.24, "America/Los_Angeles"), c("denver", "Denver", "USA", 39.74, -104.99, "America/Denver"),
        c("chicago", "Chicago", "USA", 41.88, -87.63, "America/Chicago"), c("houston", "Houston", "USA", 29.76, -95.37, "America/Chicago"),
        c("toronto", "Toronto", "Canada", 43.65, -79.38, "America/Toronto"), c("montreal", "Montréal", "Canada", 45.50, -73.57, "America/Toronto"),
        c("newyork", "New York", "USA", 40.71, -74.01, "America/New_York"), c("washington", "Washington, DC", "USA", 38.91, -77.04, "America/New_York"),
        c("miami", "Miami", "USA", 25.76, -80.19, "America/New_York"), c("mexico", "Mexico City", "Mexico", 19.43, -99.13, "America/Mexico_City"),
        c("bogota", "Bogotá", "Colombia", 4.71, -74.07, "America/Bogota"), c("lima", "Lima", "Peru", -12.05, -77.04, "America/Lima"),
        c("santiago", "Santiago", "Chile", -33.45, -70.67, "America/Santiago"), c("buenosaires", "Buenos Aires", "Argentina", -34.60, -58.38, "America/Argentina/Buenos_Aires"),
        c("saopaulo", "São Paulo", "Brazil", -23.55, -46.63, "America/Sao_Paulo"), c("rio", "Rio de Janeiro", "Brazil", -22.91, -43.17, "America/Sao_Paulo"),
        c("cayenne", "Cayenne", "French Guiana", 4.94, -52.33, "America/Cayenne"), c("fortdefrance", "Fort-de-France", "Martinique", 14.62, -61.07, "America/Martinique"),
        c("pointeapitre", "Pointe-à-Pitre", "Guadeloupe", 16.24, -61.53, "America/Guadeloupe"), c("saintdenis", "Saint-Denis", "Réunion", -20.88, 55.45, "Indian/Reunion"),
    ).sortedBy { it.name }

    fun byId(id: String?): City? = id?.let { wanted -> all.firstOrNull { it.id == wanted } }

    /** Closest listed city, used to describe a device location as "Near Lyon". */
    fun nearest(lat: Double, lon: Double): City = all.minBy { distanceKm(lat, lon, it.lat, it.lon) }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 6371.0 * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    private fun c(id: String, name: String, country: String, lat: Double, lon: Double, zone: String) =
        City(id, name, country, lat, lon, zone)
}
