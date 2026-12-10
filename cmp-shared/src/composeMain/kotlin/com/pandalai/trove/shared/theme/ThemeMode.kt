package com.pandalai.trove.shared.theme

/** Which face Trove wears: follow the device, or force day or night. Stored as its [id]. */
enum class ThemeMode(
    val id: String,
    val label: String,
) {
    SYSTEM("system", "Follow system"),
    LIGHT("light", "Day"),
    NIGHT("night", "Night"),
    ;

    /** Whether the dark face applies, given what the device says. */
    fun isDark(systemDark: Boolean): Boolean =
        when (this) {
            SYSTEM -> systemDark
            LIGHT -> false
            NIGHT -> true
        }

    companion object {
        fun of(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}
