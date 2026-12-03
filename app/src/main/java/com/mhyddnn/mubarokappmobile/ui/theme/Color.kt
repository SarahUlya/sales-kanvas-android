package com.mhyddnn.mubarokappmobile.ui.theme

import androidx.compose.ui.graphics.Color

// --- Light Mode (Rose Identity, Blue Actions) ---
val md_primary = Color(0xFFB85C79)
val md_onPrimary = Color(0xFFFFFFFF)
val md_primaryContainer = Color(0xFFF5E1E7)
val md_onPrimaryContainer = Color(0xFF421220)

val md_secondary = Color(0xFF3B62A3)
val md_onSecondary = Color(0xFFFFFFFF)
val md_secondaryContainer = Color(0xFFDCE7F5)
val md_onSecondaryContainer = Color(0xFF102647)

val md_actionPrimary = Color(0xFF3B62A3)
val md_onActionPrimary = Color(0xFFFFFFFF)
val md_actionSecondary = Color(0xFFF5E1E7)
val md_onActionSecondary = Color(0xFF3B62A3)

val md_background = Color(0xFFF7F9FC)
val md_onBackground = Color(0xFF182235)
val md_surface = Color(0xFFFFFFFF)
val md_onSurface = Color(0xFF182235)
val md_onSurfaceVariant = Color(0xFF4A5568)
val md_outline = Color(0xFF8B9BB4)
val md_outlineVariant = Color(0xFFE2E8F0)

val md_error = Color(0xFFBA1A1A)
val md_onError = Color(0xFFFFFFFF)

// --- Dark Mode (Soft Rose & Blue Slate Dark Mode) ---
val md_primary_dark = Color(0xFFE9A9BC)
val md_onPrimary_dark = Color(0xFF2E121B)
val md_primaryContainer_dark = Color(0xFF38232C)
val md_onPrimaryContainer_dark = Color(0xFFF7D6E0)

val md_secondary_dark = Color(0xFF8EAFE8)
val md_onSecondary_dark = Color(0xFF0F1D36)
val md_secondaryContainer_dark = Color(0xFF233554)
val md_onSecondaryContainer_dark = Color(0xFFDCE7F5)

val md_actionPrimary_dark = Color(0xFF8EAFE8)
val md_onActionPrimary_dark = Color(0xFF0F1D36)
val md_actionSecondary_dark = Color(0xFF38232C)
val md_onActionSecondary_dark = Color(0xFFF7D6E0)

val md_background_dark = Color(0xFF0F172A)
val md_onBackground_dark = Color(0xFFF8FAFC)
val md_surface_dark = Color(0xFF1E293B)
val md_onSurface_dark = Color(0xFFF1F5F9)
val md_onSurfaceVariant_dark = Color(0xFF94A3B8)
val md_outline_dark = Color(0xFF334155)
val md_outlineVariant_dark = Color(0xFF1E293B)

val md_error_dark = Color(0xFFFFB4AB)
val md_onError_dark = Color(0xFF690005)

// ============================================================================

data class AppColors(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val actionPrimary: Color,
    val onActionPrimary: Color,
    val actionSecondary: Color,
    val onActionSecondary: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val error: Color,
    val onError: Color,
    val scrim: Color,
)

val LightAppColors = AppColors(
    primary = md_primary,
    onPrimary = md_onPrimary,
    primaryContainer = md_primaryContainer,
    onPrimaryContainer = md_onPrimaryContainer,
    secondary = md_secondary,
    onSecondary = md_onSecondary,
    secondaryContainer = md_secondaryContainer,
    onSecondaryContainer = md_onSecondaryContainer,
    actionPrimary = md_actionPrimary,
    onActionPrimary = md_onActionPrimary,
    actionSecondary = md_actionSecondary,
    onActionSecondary = md_onActionSecondary,
    background = md_background,
    onBackground = md_onBackground,
    surface = md_surface,
    onSurface = md_onSurface,
    onSurfaceVariant = md_onSurfaceVariant,
    outline = md_outline,
    outlineVariant = md_outlineVariant,
    error = md_error,
    onError = md_onError,
    scrim = Color.Black,
)

val DarkAppColors = AppColors(
    primary = md_primary_dark,
    onPrimary = md_onPrimary_dark,
    primaryContainer = md_primaryContainer_dark,
    onPrimaryContainer = md_onPrimaryContainer_dark,
    secondary = md_secondary_dark,
    onSecondary = md_onSecondary_dark,
    secondaryContainer = md_secondaryContainer_dark,
    onSecondaryContainer = md_onSecondaryContainer_dark,
    actionPrimary = md_actionPrimary_dark,
    onActionPrimary = md_onActionPrimary_dark,
    actionSecondary = md_actionSecondary_dark,
    onActionSecondary = md_onActionSecondary_dark,
    background = md_background_dark,
    onBackground = md_onBackground_dark,
    surface = md_surface_dark,
    onSurface = md_onSurface_dark,
    onSurfaceVariant = md_onSurfaceVariant_dark,
    outline = md_outline_dark,
    outlineVariant = md_outlineVariant_dark,
    error = md_error_dark,
    onError = md_onError_dark,
    scrim = Color.Black,
)

// ============================================================================

data class StatusToneColors(val container: Color, val content: Color)

data class StatusPalette(
    val neutral: StatusToneColors,
    val info: StatusToneColors,
    val success: StatusToneColors,
    val warning: StatusToneColors,
    val danger: StatusToneColors,
)

val LightStatusPalette = StatusPalette(
    neutral = StatusToneColors(Color(0xFFE2E8F0), Color(0xFF334155)),
    info = StatusToneColors(Color(0xFFDCE7F5), Color(0xFF1D4ED8)),
    success = StatusToneColors(Color(0xFFD1FAE5), Color(0xFF065F46)),
    warning = StatusToneColors(Color(0xFFFEF3C7), Color(0xFF92400E)),
    danger = StatusToneColors(Color(0xFFFEE2E2), Color(0xFF991B1B)),
)

val DarkStatusPalette = StatusPalette(
    neutral = StatusToneColors(Color(0xFF334155), Color(0xFFE2E8F0)),
    info = StatusToneColors(Color(0xFF233554), Color(0xFF7FA3E2)),
    success = StatusToneColors(Color(0xFF064E3B), Color(0xFFA7F3D0)),
    warning = StatusToneColors(Color(0xFF78350F), Color(0xFFFDE68A)),
    danger = StatusToneColors(Color(0xFF7F1D1D), Color(0xFFFECACA)),
)
