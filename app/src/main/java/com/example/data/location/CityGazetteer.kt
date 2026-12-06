package com.example.data.location

import com.example.domain.model.LocationSource
import com.example.domain.model.UserLocation
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CityRecord(
    val city: String,
    val country: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val region: String = ""
) {
    fun toUserLocation(source: LocationSource = LocationSource.MANUAL): UserLocation =
        UserLocation(
            city = city,
            country = country,
            countryCode = countryCode,
            latitude = latitude,
            longitude = longitude,
            timeZoneId = timeZoneId,
            source = source
        )
}

object CityGazetteer {

    val cities: List<CityRecord> = listOf(
        // Saudi Arabia & Arabian Peninsula
        CityRecord("Makkah", "Saudi Arabia", "SA", 21.4225, 39.8262, "Asia/Riyadh"),
        CityRecord("Madinah", "Saudi Arabia", "SA", 24.4672, 39.6111, "Asia/Riyadh"),
        CityRecord("Riyadh", "Saudi Arabia", "SA", 24.7136, 46.6753, "Asia/Riyadh"),
        CityRecord("Jeddah", "Saudi Arabia", "SA", 21.4858, 39.1925, "Asia/Riyadh"),
        CityRecord("Dammam", "Saudi Arabia", "SA", 26.4207, 50.0888, "Asia/Riyadh"),
        CityRecord("Dubai", "United Arab Emirates", "AE", 25.2048, 55.2708, "Asia/Dubai"),
        CityRecord("Abu Dhabi", "United Arab Emirates", "AE", 24.4539, 54.3773, "Asia/Dubai"),
        CityRecord("Sharjah", "United Arab Emirates", "AE", 25.3463, 55.4209, "Asia/Dubai"),
        CityRecord("Doha", "Qatar", "QA", 25.2854, 51.5310, "Asia/Qatar"),
        CityRecord("Kuwait City", "Kuwait", "KW", 29.3759, 47.9774, "Asia/Kuwait", "Kuwait"),
        CityRecord("Al Farwaniyah", "Kuwait", "KW", 29.2775, 47.9586, "Asia/Kuwait", "Kuwait"),
        CityRecord("Salmiya", "Kuwait", "KW", 29.3339, 48.0761, "Asia/Kuwait", "Kuwait"),
        CityRecord("Manama", "Bahrain", "BH", 26.2285, 50.5860, "Asia/Bahrain"),
        CityRecord("Muscat", "Oman", "OM", 23.5880, 58.3829, "Asia/Muscat"),
        CityRecord("Sana'a", "Yemen", "YE", 15.3694, 44.1910, "Asia/Aden"),

        // Levant & Middle East
        CityRecord("Jerusalem", "Palestine", "PS", 31.7683, 35.2137, "Asia/Jerusalem"),
        CityRecord("Amman", "Jordan", "JO", 31.9454, 35.9284, "Asia/Amman"),
        CityRecord("Beirut", "Lebanon", "LB", 33.8938, 35.5018, "Asia/Beirut"),
        CityRecord("Damascus", "Syria", "SY", 33.5138, 36.2765, "Asia/Damascus"),
        CityRecord("Baghdad", "Iraq", "IQ", 33.3152, 44.3661, "Asia/Baghdad"),
        CityRecord("Tehran", "Iran", "IR", 35.6892, 51.3890, "Asia/Tehran"),

        // South Asia
        CityRecord("Chennai", "India", "IN", 13.0827, 80.2707, "Asia/Kolkata"),
        CityRecord("Mumbai", "India", "IN", 19.0760, 72.8777, "Asia/Kolkata"),
        CityRecord("New Delhi", "India", "IN", 28.6139, 77.2090, "Asia/Kolkata"),
        CityRecord("Bengaluru", "India", "IN", 12.9716, 77.5946, "Asia/Kolkata"),
        CityRecord("Hyderabad", "India", "IN", 17.3850, 78.4867, "Asia/Kolkata"),
        CityRecord("Kochi", "India", "IN", 9.9312, 76.2673, "Asia/Kolkata", "Kerala"),
        CityRecord("Kolkata", "India", "IN", 22.5726, 88.3639, "Asia/Kolkata"),
        CityRecord("Lucknow", "India", "IN", 26.8467, 80.9462, "Asia/Kolkata"),
        CityRecord("Ahmedabad", "India", "IN", 23.0225, 72.5714, "Asia/Kolkata"),
        CityRecord("Kozhikode", "India", "IN", 11.2588, 75.7804, "Asia/Kolkata", "Kerala"),
        CityRecord("Thiruvananthapuram", "India", "IN", 8.5241, 76.9366, "Asia/Kolkata", "Kerala"),
        CityRecord("Thrissur", "India", "IN", 10.5276, 76.2144, "Asia/Kolkata", "Kerala"),
        CityRecord("Malappuram", "India", "IN", 11.0510, 76.0711, "Asia/Kolkata", "Kerala"),
        CityRecord("Kannur", "India", "IN", 11.8745, 75.3704, "Asia/Kolkata", "Kerala"),
        CityRecord("Karachi", "Pakistan", "PK", 24.8607, 67.0011, "Asia/Karachi"),
        CityRecord("Lahore", "Pakistan", "PK", 31.5204, 74.3587, "Asia/Karachi"),
        CityRecord("Islamabad", "Pakistan", "PK", 33.6844, 73.0479, "Asia/Karachi"),
        CityRecord("Peshawar", "Pakistan", "PK", 34.0151, 71.5249, "Asia/Karachi"),
        CityRecord("Dhaka", "Bangladesh", "BD", 23.8103, 90.4125, "Asia/Dhaka"),
        CityRecord("Chittagong", "Bangladesh", "BD", 22.3569, 91.7832, "Asia/Dhaka"),
        CityRecord("Colombo", "Sri Lanka", "LK", 6.9271, 79.8612, "Asia/Colombo"),
        CityRecord("Malé", "Maldives", "MV", 4.1755, 73.5093, "Indian/Maldives"),
        CityRecord("Kabul", "Afghanistan", "AF", 34.5553, 69.2075, "Asia/Kabul"),

        // Southeast & East Asia
        CityRecord("Kuala Lumpur", "Malaysia", "MY", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        CityRecord("Penang", "Malaysia", "MY", 5.4164, 100.3327, "Asia/Kuala_Lumpur"),
        CityRecord("Johor Bahru", "Malaysia", "MY", 1.4927, 103.7414, "Asia/Kuala_Lumpur"),
        CityRecord("Singapore", "Singapore", "SG", 1.3521, 103.8198, "Asia/Singapore"),
        CityRecord("Jakarta", "Indonesia", "ID", -6.2088, 106.8456, "Asia/Jakarta"),
        CityRecord("Surabaya", "Indonesia", "ID", -7.2575, 112.7521, "Asia/Jakarta"),
        CityRecord("Bandung", "Indonesia", "ID", -6.9175, 107.6191, "Asia/Jakarta"),
        CityRecord("Medan", "Indonesia", "ID", 3.5952, 98.6722, "Asia/Jakarta"),
        CityRecord("Bandar Seri Begawan", "Brunei", "BN", 4.9031, 114.9398, "Asia/Brunei"),
        CityRecord("Bangkok", "Thailand", "TH", 13.7563, 100.5018, "Asia/Bangkok"),
        CityRecord("Manila", "Philippines", "PH", 14.5995, 120.9842, "Asia/Manila"),
        CityRecord("Tokyo", "Japan", "JP", 35.6762, 139.6503, "Asia/Tokyo"),
        CityRecord("Osaka", "Japan", "JP", 34.6937, 135.5023, "Asia/Tokyo"),
        CityRecord("Seoul", "South Korea", "KR", 37.5665, 126.9780, "Asia/Seoul"),
        CityRecord("Beijing", "China", "CN", 39.9042, 116.4074, "Asia/Shanghai"),
        CityRecord("Hong Kong", "China", "HK", 22.3193, 114.1694, "Asia/Hong_Kong"),

        // Central Asia & Turkey
        CityRecord("Istanbul", "Turkey", "TR", 41.0082, 28.9784, "Europe/Istanbul"),
        CityRecord("Ankara", "Turkey", "TR", 39.9334, 32.8597, "Europe/Istanbul"),
        CityRecord("Izmir", "Turkey", "TR", 38.4237, 27.1428, "Europe/Istanbul"),
        CityRecord("Baku", "Azerbaijan", "AZ", 40.4093, 49.8671, "Asia/Baku"),
        CityRecord("Tashkent", "Uzbekistan", "UZ", 41.2995, 69.2401, "Asia/Tashkent"),
        CityRecord("Almaty", "Kazakhstan", "KZ", 43.2220, 76.8512, "Asia/Almaty"),

        // Africa
        CityRecord("Cairo", "Egypt", "EG", 30.0444, 31.2357, "Africa/Cairo"),
        CityRecord("Alexandria", "Egypt", "EG", 31.2001, 29.9187, "Africa/Cairo"),
        CityRecord("Casablanca", "Morocco", "MA", 33.5731, -7.5898, "Africa/Casablanca"),
        CityRecord("Rabat", "Morocco", "MA", 34.0209, -6.8416, "Africa/Casablanca"),
        CityRecord("Marrakesh", "Morocco", "MA", 31.6295, -7.9811, "Africa/Casablanca"),
        CityRecord("Algiers", "Algeria", "DZ", 36.7538, 3.0588, "Africa/Algiers"),
        CityRecord("Tunis", "Tunisia", "TN", 36.8065, 10.1815, "Africa/Tunis"),
        CityRecord("Tripoli", "Libya", "LY", 32.8872, 13.1913, "Africa/Tripoli"),
        CityRecord("Khartoum", "Sudan", "SD", 15.5007, 32.5599, "Africa/Khartoum"),
        CityRecord("Lagos", "Nigeria", "NG", 6.5244, 3.3792, "Africa/Lagos"),
        CityRecord("Abuja", "Nigeria", "NG", 9.0765, 7.3986, "Africa/Lagos"),
        CityRecord("Nairobi", "Kenya", "KE", -1.2921, 36.8219, "Africa/Nairobi"),
        CityRecord("Mombasa", "Kenya", "KE", -4.0435, 39.6682, "Africa/Nairobi"),
        CityRecord("Mogadishu", "Somalia", "SO", 2.0469, 45.3182, "Africa/Mogadishu"),
        CityRecord("Dar es Salaam", "Tanzania", "TZ", -6.7924, 39.2083, "Africa/Dar_es_Salaam"),
        CityRecord("Addis Ababa", "Ethiopia", "ET", 9.0320, 38.7469, "Africa/Addis_Ababa"),
        CityRecord("Dakar", "Senegal", "SN", 14.7167, -17.4677, "Africa/Dakar"),
        CityRecord("Johannesburg", "South Africa", "ZA", -26.2041, 28.0473, "Africa/Johannesburg"),
        CityRecord("Cape Town", "South Africa", "ZA", -33.9249, 18.4241, "Africa/Johannesburg"),

        // Europe
        CityRecord("London", "United Kingdom", "GB", 51.5072, -0.1276, "Europe/London"),
        CityRecord("Birmingham", "United Kingdom", "GB", 52.4862, -1.8904, "Europe/London"),
        CityRecord("Manchester", "United Kingdom", "GB", 53.4808, -2.2426, "Europe/London"),
        CityRecord("Edinburgh", "United Kingdom", "GB", 55.9533, -3.1883, "Europe/London"),
        CityRecord("Paris", "France", "FR", 48.8566, 2.3522, "Europe/Paris"),
        CityRecord("Lyon", "France", "FR", 45.7640, 4.8357, "Europe/Paris"),
        CityRecord("Marseille", "France", "FR", 43.2965, 5.3698, "Europe/Paris"),
        CityRecord("Berlin", "Germany", "DE", 52.5200, 13.4050, "Europe/Berlin"),
        CityRecord("Frankfurt", "Germany", "DE", 50.1109, 8.6821, "Europe/Berlin"),
        CityRecord("Munich", "Germany", "DE", 48.1351, 11.5820, "Europe/Berlin"),
        CityRecord("Amsterdam", "Netherlands", "NL", 52.3676, 4.9041, "Europe/Amsterdam"),
        CityRecord("Brussels", "Belgium", "BE", 50.8503, 4.3517, "Europe/Brussels"),
        CityRecord("Madrid", "Spain", "ES", 40.4168, -3.7038, "Europe/Madrid"),
        CityRecord("Barcelona", "Spain", "ES", 41.3874, 2.1686, "Europe/Madrid"),
        CityRecord("Rome", "Italy", "IT", 41.9028, 12.4964, "Europe/Rome"),
        CityRecord("Milan", "Italy", "IT", 45.4642, 9.1900, "Europe/Rome"),
        CityRecord("Vienna", "Austria", "AT", 48.2082, 16.3738, "Europe/Vienna"),
        CityRecord("Zurich", "Switzerland", "CH", 47.3769, 8.5417, "Europe/Zurich"),
        CityRecord("Stockholm", "Sweden", "SE", 59.3293, 18.0686, "Europe/Stockholm"),
        CityRecord("Oslo", "Norway", "NO", 59.9139, 10.7522, "Europe/Oslo"),
        CityRecord("Copenhagen", "Denmark", "DK", 55.6761, 12.5683, "Europe/Copenhagen"),
        CityRecord("Sarajevo", "Bosnia and Herzegovina", "BA", 43.8563, 18.4131, "Europe/Sarajevo"),
        CityRecord("Moscow", "Russia", "RU", 55.7558, 37.6173, "Europe/Moscow"),
        CityRecord("Dublin", "Ireland", "IE", 53.3498, -6.2603, "Europe/Dublin"),

        // North & South America
        CityRecord("New York", "United States", "US", 40.7128, -74.0060, "America/New_York"),
        CityRecord("Chicago", "United States", "US", 41.8781, -87.6298, "America/Chicago"),
        CityRecord("Houston", "United States", "US", 29.7604, -95.3698, "America/Chicago"),
        CityRecord("Dallas", "United States", "US", 32.7767, -96.7970, "America/Chicago"),
        CityRecord("Los Angeles", "United States", "US", 34.0522, -118.2437, "America/Los_Angeles"),
        CityRecord("San Francisco", "United States", "US", 37.7749, -122.4194, "America/Los_Angeles"),
        CityRecord("Seattle", "United States", "US", 47.6062, -122.3321, "America/Los_Angeles"),
        CityRecord("Detroit", "United States", "US", 42.3314, -83.0458, "America/Detroit"),
        CityRecord("Dearborn", "United States", "US", 42.3223, -83.1763, "America/Detroit"),
        CityRecord("Washington, D.C.", "United States", "US", 38.9072, -77.0369, "America/New_York"),
        CityRecord("Atlanta", "United States", "US", 33.7490, -84.3880, "America/New_York"),
        CityRecord("Miami", "United States", "US", 25.7617, -80.1918, "America/New_York"),
        CityRecord("Denver", "United States", "US", 39.7392, -104.9903, "America/Denver"),
        CityRecord("Toronto", "Canada", "CA", 43.6532, -79.3832, "America/Toronto"),
        CityRecord("Montreal", "Canada", "CA", 45.5017, -73.5673, "America/Toronto"),
        CityRecord("Ottawa", "Canada", "CA", 45.4215, -75.6972, "America/Toronto"),
        CityRecord("Vancouver", "Canada", "CA", 49.2827, -123.1207, "America/Vancouver"),
        CityRecord("Calgary", "Canada", "CA", 51.0447, -114.0719, "America/Edmonton"),
        CityRecord("Mexico City", "Mexico", "MX", 19.4326, -99.1332, "America/Mexico_City"),
        CityRecord("São Paulo", "Brazil", "BR", -23.5505, -46.6333, "America/Sao_Paulo"),
        CityRecord("Buenos Aires", "Argentina", "AR", -34.6037, -58.3816, "America/Argentina/Buenos_Aires"),

        // Oceania
        CityRecord("Sydney", "Australia", "AU", -33.8688, 151.2093, "Australia/Sydney"),
        CityRecord("Melbourne", "Australia", "AU", -37.8136, 144.9631, "Australia/Melbourne"),
        CityRecord("Perth", "Australia", "AU", -31.9505, 115.8605, "Australia/Perth"),
        CityRecord("Brisbane", "Australia", "AU", -27.4705, 153.0260, "Australia/Brisbane"),
        CityRecord("Auckland", "New Zealand", "NZ", -36.8509, 174.7645, "Pacific/Auckland")
    )

    private val countryDefaultZones: Map<String, String> = mapOf(
        "SA" to "Asia/Riyadh",
        "AE" to "Asia/Dubai",
        "QA" to "Asia/Qatar",
        "KW" to "Asia/Kuwait",
        "BH" to "Asia/Bahrain",
        "OM" to "Asia/Muscat",
        "YE" to "Asia/Aden",
        "JO" to "Asia/Amman",
        "LB" to "Asia/Beirut",
        "SY" to "Asia/Damascus",
        "IQ" to "Asia/Baghdad",
        "IR" to "Asia/Tehran",
        "IN" to "Asia/Kolkata",
        "PK" to "Asia/Karachi",
        "BD" to "Asia/Dhaka",
        "LK" to "Asia/Colombo",
        "MV" to "Indian/Maldives",
        "AF" to "Asia/Kabul",
        "MY" to "Asia/Kuala_Lumpur",
        "SG" to "Asia/Singapore",
        "BN" to "Asia/Brunei",
        "TH" to "Asia/Bangkok",
        "PH" to "Asia/Manila",
        "JP" to "Asia/Tokyo",
        "KR" to "Asia/Seoul",
        "CN" to "Asia/Shanghai",
        "TR" to "Europe/Istanbul",
        "EG" to "Africa/Cairo",
        "MA" to "Africa/Casablanca",
        "DZ" to "Africa/Algiers",
        "TN" to "Africa/Tunis",
        "LY" to "Africa/Tripoli",
        "SD" to "Africa/Khartoum",
        "NG" to "Africa/Lagos",
        "KE" to "Africa/Nairobi",
        "ZA" to "Africa/Johannesburg",
        "GB" to "Europe/London",
        "IE" to "Europe/Dublin",
        "FR" to "Europe/Paris",
        "DE" to "Europe/Berlin",
        "NL" to "Europe/Amsterdam",
        "BE" to "Europe/Brussels",
        "ES" to "Europe/Madrid",
        "IT" to "Europe/Rome",
        "AT" to "Europe/Vienna",
        "CH" to "Europe/Zurich",
        "SE" to "Europe/Stockholm",
        "NO" to "Europe/Oslo",
        "DK" to "Europe/Copenhagen",
        "NZ" to "Pacific/Auckland"
    )

    fun search(query: String): List<CityRecord> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return cities.take(25)
        return cities.filter {
            it.city.lowercase().contains(trimmed) ||
                it.country.lowercase().contains(trimmed) ||
                it.region.lowercase().contains(trimmed) ||
                it.countryCode.lowercase() == trimmed
        }.sortedByDescending {
            it.city.lowercase().startsWith(trimmed)
        }
    }

    fun findNearestCity(latitude: Double, longitude: Double): CityRecord {
        return cities.minBy { haversineKm(latitude, longitude, it.latitude, it.longitude) }
    }

    fun resolveTimeZoneId(
        countryCode: String,
        latitude: Double,
        longitude: Double
    ): String {
        val code = countryCode.trim().uppercase()
        // For single-timezone countries, use the exact national timezone
        countryDefaultZones[code]?.let { return it }

        // For multi-timezone countries (US, CA, ID, AU, RU, BR), pick nearest major city in that country if within 1800 km
        val sameCountryCities = cities.filter { it.countryCode.equals(code, ignoreCase = true) }
        if (sameCountryCities.isNotEmpty()) {
            val nearest = sameCountryCities.minBy {
                haversineKm(latitude, longitude, it.latitude, it.longitude)
            }
            if (haversineKm(latitude, longitude, nearest.latitude, nearest.longitude) < 1800.0) {
                return nearest.timeZoneId
            }
        }

        // Nearest global gazetteer city if close (within 400 km)
        val nearestGlobal = findNearestCity(latitude, longitude)
        if (haversineKm(latitude, longitude, nearestGlobal.latitude, nearestGlobal.longitude) < 400.0) {
            return nearestGlobal.timeZoneId
        }

        // Fallback to longitude-derived GMT offset
        val offsetHours = (longitude / 15.0).roundToInt().coerceIn(-12, 14)
        return when {
            offsetHours == 0 -> "UTC"
            offsetHours > 0 -> "Etc/GMT-$offsetHours"
            else -> "Etc/GMT+${-offsetHours}"
        }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
