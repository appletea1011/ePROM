package com.example.postopeprom.domain

object IdentifierPolicy {
    const val PATIENT_REGISTRATION_NUMBER = "patient_registration_number"

    val analysisForbiddenKeys: Set<String> = setOf(
        PATIENT_REGISTRATION_NUMBER,
        "registration_number",
        "patient_name",
        "name"
    )

    fun analysisTextContainsDirectIdentifier(text: String, knownRegistrationNumbers: List<String> = emptyList()): Boolean {
        val lower = text.lowercase()
        if (analysisForbiddenKeys.any { lower.contains(it) }) return true
        return knownRegistrationNumbers.any { it.isNotBlank() && text.contains(it) }
    }
}
