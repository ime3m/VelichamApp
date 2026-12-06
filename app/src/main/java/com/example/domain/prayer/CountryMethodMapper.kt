package com.example.domain.prayer

import com.example.domain.model.CalculationMethod

object CountryMethodMapper {

    private val codeToMethod: Map<String, CalculationMethod> = mapOf(
        // Arabian Peninsula
        "SA" to CalculationMethod.UMM_AL_QURA,
        "YE" to CalculationMethod.UMM_AL_QURA,
        "OM" to CalculationMethod.UMM_AL_QURA,
        "BH" to CalculationMethod.UMM_AL_QURA,
        "AE" to CalculationMethod.DUBAI,
        "QA" to CalculationMethod.QATAR,
        "KW" to CalculationMethod.KUWAIT,

        // South Asia
        "PK" to CalculationMethod.KARACHI,
        "IN" to CalculationMethod.KARACHI,
        "BD" to CalculationMethod.KARACHI,
        "AF" to CalculationMethod.KARACHI,
        "LK" to CalculationMethod.KARACHI,
        "NP" to CalculationMethod.KARACHI,
        "MV" to CalculationMethod.KARACHI,

        // North America
        "US" to CalculationMethod.ISNA,
        "CA" to CalculationMethod.ISNA,
        "MX" to CalculationMethod.ISNA,

        // Southeast Asia
        "SG" to CalculationMethod.SINGAPORE,
        "MY" to CalculationMethod.SINGAPORE,
        "ID" to CalculationMethod.SINGAPORE,
        "BN" to CalculationMethod.SINGAPORE,
        "PH" to CalculationMethod.SINGAPORE,

        // United Kingdom & Europe
        "GB" to CalculationMethod.MUSLIM_WORLD_LEAGUE,
        "UK" to CalculationMethod.MUSLIM_WORLD_LEAGUE,

        // Egypt, Africa, Levant
        "EG" to CalculationMethod.EGYPTIAN,
        "SD" to CalculationMethod.EGYPTIAN,
        "LY" to CalculationMethod.EGYPTIAN,
        "TN" to CalculationMethod.EGYPTIAN,
        "DZ" to CalculationMethod.EGYPTIAN,
        "MA" to CalculationMethod.EGYPTIAN,
        "SY" to CalculationMethod.EGYPTIAN,
        "LB" to CalculationMethod.EGYPTIAN,
        "JO" to CalculationMethod.EGYPTIAN,
        "PS" to CalculationMethod.EGYPTIAN,
        "IQ" to CalculationMethod.EGYPTIAN,
        "NG" to CalculationMethod.EGYPTIAN,
        "KE" to CalculationMethod.EGYPTIAN,
        "TZ" to CalculationMethod.EGYPTIAN,
        "SO" to CalculationMethod.EGYPTIAN,
        "ZA" to CalculationMethod.EGYPTIAN,

        // Turkey
        "TR" to CalculationMethod.TURKEY,
        "AZ" to CalculationMethod.TURKEY
    )

    private val countryNameKeywords: List<Pair<String, CalculationMethod>> = listOf(
        "saudi" to CalculationMethod.UMM_AL_QURA,
        "yemen" to CalculationMethod.UMM_AL_QURA,
        "oman" to CalculationMethod.UMM_AL_QURA,
        "bahrain" to CalculationMethod.UMM_AL_QURA,
        "united arab emirates" to CalculationMethod.DUBAI,
        "emirates" to CalculationMethod.DUBAI,
        "qatar" to CalculationMethod.QATAR,
        "kuwait" to CalculationMethod.KUWAIT,
        "pakistan" to CalculationMethod.KARACHI,
        "india" to CalculationMethod.KARACHI,
        "bangladesh" to CalculationMethod.KARACHI,
        "afghanistan" to CalculationMethod.KARACHI,
        "sri lanka" to CalculationMethod.KARACHI,
        "united states" to CalculationMethod.ISNA,
        "usa" to CalculationMethod.ISNA,
        "canada" to CalculationMethod.ISNA,
        "singapore" to CalculationMethod.SINGAPORE,
        "malaysia" to CalculationMethod.SINGAPORE,
        "indonesia" to CalculationMethod.SINGAPORE,
        "brunei" to CalculationMethod.SINGAPORE,
        "philippines" to CalculationMethod.SINGAPORE,
        "united kingdom" to CalculationMethod.MUSLIM_WORLD_LEAGUE,
        "england" to CalculationMethod.MUSLIM_WORLD_LEAGUE,
        "scotland" to CalculationMethod.MUSLIM_WORLD_LEAGUE,
        "wales" to CalculationMethod.MUSLIM_WORLD_LEAGUE,
        "egypt" to CalculationMethod.EGYPTIAN,
        "sudan" to CalculationMethod.EGYPTIAN,
        "morocco" to CalculationMethod.EGYPTIAN,
        "algeria" to CalculationMethod.EGYPTIAN,
        "tunisia" to CalculationMethod.EGYPTIAN,
        "jordan" to CalculationMethod.EGYPTIAN,
        "lebanon" to CalculationMethod.EGYPTIAN,
        "syria" to CalculationMethod.EGYPTIAN,
        "iraq" to CalculationMethod.EGYPTIAN,
        "nigeria" to CalculationMethod.EGYPTIAN,
        "south africa" to CalculationMethod.EGYPTIAN,
        "turkey" to CalculationMethod.TURKEY,
        "türkiye" to CalculationMethod.TURKEY
    )

    fun methodForCountry(countryCode: String, countryName: String): CalculationMethod {
        val code = countryCode.trim().uppercase()
        codeToMethod[code]?.let { return it }

        val lowerName = countryName.trim().lowercase()
        countryNameKeywords.firstOrNull { (keyword, _) -> lowerName.contains(keyword) }
            ?.let { return it.second }

        return CalculationMethod.MUSLIM_WORLD_LEAGUE
    }
}
