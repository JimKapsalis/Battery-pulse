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
        subtitle = "Obsidian & Liquid Emerald",
        isDark = true,
        background = Color(0xFF0A0F14),
        surface = Color(0xFF111922),
        surfaceElevated = Color(0xFF17222F),
        outline = Color(0xFF283A4E),
        primaryAccent = Color(0xFF00E676),
        secondaryAccent = Color(0xFF00B0FF),
        warningAccent = Color(0xFFFFB300),
        dangerAccent = Color(0xFFFF3D57),
        textPrimary = Color(0xFFF0F6FC),
        textSecondary = Color(0xFF94A8BE),
        textMuted = Color(0xFF60768E)
    ),
    CYBER_PLASMA(
        id = "cyber_plasma",
        title = "Cyber Plasma",
        subtitle = "Deep Violet & Neon Aqua",
        isDark = true,
        background = Color(0xFF0B0714),
        surface = Color(0xFF140E24),
        surfaceElevated = Color(0xFF1E1633),
        outline = Color(0xFF342654),
        primaryAccent = Color(0xFF00F5D4),
        secondaryAccent = Color(0xFFC77DFF),
        warningAccent = Color(0xFFFFBE0B),
        dangerAccent = Color(0xFFFF2A85),
        textPrimary = Color(0xFFF7F2FF),
        textSecondary = Color(0xFFB8A9D1),
        textMuted = Color(0xFF7B6B99)
    ),
    SOLAR_FLARE(
        id = "solar_flare",
        title = "Solar Flare",
        subtitle = "Carbon Titanium & Molten Gold",
        isDark = true,
        background = Color(0xFF100C0A),
        surface = Color(0xFF1A1411),
        surfaceElevated = Color(0xFF261D18),
        outline = Color(0xFF423229),
        primaryAccent = Color(0xFFFF9E00),
        secondaryAccent = Color(0xFFFF5400),
        warningAccent = Color(0xFFFFD000),
        dangerAccent = Color(0xFFFF2A55),
        textPrimary = Color(0xFFFFF8F2),
        textSecondary = Color(0xFFC9B3A3),
        textMuted = Color(0xFF8C7565)
    ),
    CRYO_LIQUID(
        id = "cryo_liquid",
        title = "Cryo Liquid",
        subtitle = "Abyssal Blue & Glacier Cyan",
        isDark = true,
        background = Color(0xFF061018),
        surface = Color(0xFF0C1C29),
        surfaceElevated = Color(0xFF13283A),
        outline = Color(0xFF21425E),
        primaryAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFF64FFDA),
        warningAccent = Color(0xFFFFCA28),
        dangerAccent = Color(0xFFFF5252),
        textPrimary = Color(0xFFECFAFF),
        textSecondary = Color(0xFF8FB8CC),
        textMuted = Color(0xFF567D91)
    ),
    DAYLIGHT_LAB(
        id = "daylight_lab",
        title = "Daylight Lab",
        subtitle = "Crisp Alabaster & Emerald",
        isDark = false,
        background = Color(0xFFF2F6FA),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE6EEF6),
        outline = Color(0xFFCBD8E6),
        primaryAccent = Color(0xFF00A859),
        secondaryAccent = Color(0xFF0077C2),
        warningAccent = Color(0xFFE68A00),
        dangerAccent = Color(0xFFD92644),
        textPrimary = Color(0xFF0D1B2A),
        textSecondary = Color(0xFF415A77),
        textMuted = Color(0xFF778DA9)
    );

    companion object {
        fun fromId(id: String?): AppVisualTheme {
            return entries.firstOrNull { it.id == id } ?: VOLT_EMERALD
        }
    }
}

// Legacy semantic aliases that default to Volt Emerald tokens when not reading LocalAppTheme
val ObsidianBackground = Color(0xFF0A0F14)
val ObsidianSurface = Color(0xFF111922)
val ObsidianSurfaceElevated = Color(0xFF17222F)
val ObsidianSurfaceBright = Color(0xFF1E2D3D)
val ObsidianOutline = Color(0xFF283A4E)

val VoltEmerald = Color(0xFF00E676)
val VoltEmeraldContainer = Color(0xFF082E1E)
val OnVoltEmeraldContainer = Color(0xFF69F0AE)

val ElectricCyan = Color(0xFF00B0FF)
val ElectricCyanContainer = Color(0xFF07293D)
val OnElectricCyanContainer = Color(0xFF80D8FF)

val ThermalWarmAmber = Color(0xFFFFB300)
val ThermalHotCrimson = Color(0xFFFF3D57)
val ThermalAmberContainer = Color(0xFF332400)
val ThermalCrimsonContainer = Color(0xFF380D16)

val TelemetryTextPrimary = Color(0xFFF0F6FC)
val TelemetryTextSecondary = Color(0xFF94A8BE)
val TelemetryTextMuted = Color(0xFF60768E)
