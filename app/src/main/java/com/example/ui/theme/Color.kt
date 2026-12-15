package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class AppVisualTheme(
    val id: String,
    val title: String,
    val subtitle: String,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val outline: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val warningAccent: Color,
    val dangerAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
) {
    VOLT_EMERALD(
        id = "volt_emerald",
        title = "Volt Emerald",
        subtitle = "Obsidian Carbon & Liquid Emerald",
        isDark = true,
        background = Color(0xFF060A0E),
        surface = Color(0xFF0E151D),
        surfaceElevated = Color(0xFF15202C),
        outline = Color(0xFF243548),
        primaryAccent = Color(0xFF00E676),
        secondaryAccent = Color(0xFF00C4FF),
        warningAccent = Color(0xFFFFB703),
        dangerAccent = Color(0xFFFF4D6D),
        textPrimary = Color(0xFFF3F8FD),
        textSecondary = Color(0xFF93A8BE),
        textMuted = Color(0xFF5D738A)
    ),
    CYBER_PLASMA(
        id = "cyber_plasma",
        title = "Cyber Plasma",
        subtitle = "Deep Violet & Neon Aqua",
        isDark = true,
        background = Color(0xFF080510),
        surface = Color(0xFF120C21),
        surfaceElevated = Color(0xFF1B1330),
        outline = Color(0xFF332554),
        primaryAccent = Color(0xFF00F5D4),
        secondaryAccent = Color(0xFFC77DFF),
        warningAccent = Color(0xFFFFBE0B),
        dangerAccent = Color(0xFFFF2A85),
        textPrimary = Color(0xFFF8F4FF),
        textSecondary = Color(0xFFB7A8D1),
        textMuted = Color(0xFF796899)
    ),
    SOLAR_FLARE(
        id = "solar_flare",
        title = "Solar Flare",
        subtitle = "Carbon Titanium & Molten Gold",
        isDark = true,
        background = Color(0xFF0B0807),
        surface = Color(0xFF16110E),
        surfaceElevated = Color(0xFF221A15),
        outline = Color(0xFF3F2F26),
        primaryAccent = Color(0xFFFFA200),
        secondaryAccent = Color(0xFFFF5E1A),
        warningAccent = Color(0xFFFFD166),
        dangerAccent = Color(0xFFFF3355),
        textPrimary = Color(0xFFFFF8F2),
        textSecondary = Color(0xFFC9B3A3),
        textMuted = Color(0xFF8A7262)
    ),
    CRYO_LIQUID(
        id = "cryo_liquid",
        title = "Cryo Liquid",
        subtitle = "Abyssal Blue & Glacier Cyan",
        isDark = true,
        background = Color(0xFF040C13),
        surface = Color(0xFF0B1926),
        surfaceElevated = Color(0xFF122638),
        outline = Color(0xFF20415E),
        primaryAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFF64FFDA),
        warningAccent = Color(0xFFFFCA28),
        dangerAccent = Color(0xFFFF5252),
        textPrimary = Color(0xFFECFAFF),
        textSecondary = Color(0xFF8EB7CC),
        textMuted = Color(0xFF557B90)
    ),
    DAYLIGHT_LAB(
        id = "daylight_lab",
        title = "Daylight Lab",
        subtitle = "Crisp Alabaster & Precision Emerald",
        isDark = false,
        background = Color(0xFFF1F5F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE7EFF7),
        outline = Color(0xFFCBD8E6),
        primaryAccent = Color(0xFF00A859),
        secondaryAccent = Color(0xFF0077C2),
        warningAccent = Color(0xFFE08200),
        dangerAccent = Color(0xFFD92644),
        textPrimary = Color(0xFF0B1929),
        textSecondary = Color(0xFF425B76),
        textMuted = Color(0xFF738AA3)
    ),
    PURE_GLASS_OLED(
        id = "pure_glass_oled",
        title = "Pure Glass OLED",
        subtitle = "True #000000 AMOLED & Smoked Glass",
        isDark = true,
        background = Color(0xFF000000),
        surface = Color(0xFF0A0F14),
        surfaceElevated = Color(0xFF131B24),
        outline = Color(0xFF28384A),
        primaryAccent = Color(0xFF00F59B),
        secondaryAccent = Color(0xFF38D9FF),
        warningAccent = Color(0xFFFFC233),
        dangerAccent = Color(0xFFFF477E),
        textPrimary = Color(0xFFF7FBFF),
        textSecondary = Color(0xFF9EB3C9),
        textMuted = Color(0xFF5E7389)
    );

    companion object {
        fun fromId(id: String?): AppVisualTheme {
            return entries.firstOrNull { it.id == id } ?: VOLT_EMERALD
        }
    }
}

// Legacy semantic aliases that default to Volt Emerald tokens when not reading LocalAppTheme
val ObsidianBackground = Color(0xFF060A0E)
val ObsidianSurface = Color(0xFF0E151D)
val ObsidianSurfaceElevated = Color(0xFF15202C)
val ObsidianSurfaceBright = Color(0xFF1D2B3A)
val ObsidianOutline = Color(0xFF243548)

val VoltEmerald = Color(0xFF00E676)
val VoltEmeraldContainer = Color(0xFF082E1E)
val OnVoltEmeraldContainer = Color(0xFF69F0AE)

val ElectricCyan = Color(0xFF00C4FF)
val ElectricCyanContainer = Color(0xFF07293D)
val OnElectricCyanContainer = Color(0xFF80D8FF)

val ThermalWarmAmber = Color(0xFFFFB703)
val ThermalHotCrimson = Color(0xFFFF4D6D)
val ThermalAmberContainer = Color(0xFF332400)
val ThermalCrimsonContainer = Color(0xFF380D16)

val TelemetryTextPrimary = Color(0xFFF3F8FD)
val TelemetryTextSecondary = Color(0xFF93A8BE)
val TelemetryTextMuted = Color(0xFF5D738A)
