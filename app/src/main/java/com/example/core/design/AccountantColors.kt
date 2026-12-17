package com.example.core.design

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Core Accountant Pro Brand & Institutional Palette
val BrandPrimary = Color(0xFF245A81)
val BrandSecondary = Color(0xFF193B56)
val BrandBackground = Color(0xFFF5F7FA)
val BrandSurface = Color(0xFFFFFFFF)
val BrandSuccess = Color(0xFF16805D)
val BrandAccent = Color(0xFFD39E36)
val BrandTextPrimary = Color(0xFF0F172A)
val BrandTextSecondary = Color(0xFF64748B)
val BrandTextMuted = Color(0xFF94A3B8)
val BrandBorder = Color(0xFFE2E8F0)
val BrandBorderStrong = Color(0xFFCBD5E1)

val BrandPrimaryContainer = Color(0xFFE4EFF7)
val BrandOnPrimaryContainer = Color(0xFF12354E)
val BrandSecondaryContainer = Color(0xFFE8EEF4)
val BrandOnSecondaryContainer = Color(0xFF193B56)
val BrandSuccessContainer = Color(0xFFE3F4ED)
val BrandOnSuccessContainer = Color(0xFF0D523B)
val BrandAccentContainer = Color(0xFFFCF3DF)
val BrandOnAccentContainer = Color(0xFF5D420B)
val BrandError = Color(0xFFB91C1C)
val BrandErrorContainer = Color(0xFFFEE2E2)
val BrandOnErrorContainer = Color(0xFF7F1D1D)
val BrandSurfaceSubtle = Color(0xFFF8FAFC)
val BrandSurfaceContainer = Color(0xFFF1F5F9)
val BrandSurfaceContainerHigh = Color(0xFFE9EFF6)

val AccountantLightColorScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = BrandPrimaryContainer,
    onPrimaryContainer = BrandOnPrimaryContainer,
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = BrandSecondaryContainer,
    onSecondaryContainer = BrandOnSecondaryContainer,
    tertiary = BrandAccent,
    onTertiary = Color(0xFF1F1604),
    tertiaryContainer = BrandAccentContainer,
    onTertiaryContainer = BrandOnAccentContainer,
    background = BrandBackground,
    onBackground = BrandTextPrimary,
    surface = BrandSurface,
    onSurface = BrandTextPrimary,
    surfaceVariant = BrandSurfaceContainer,
    onSurfaceVariant = BrandTextSecondary,
    surfaceContainerLowest = BrandSurface,
    surfaceContainerLow = BrandSurfaceSubtle,
    surfaceContainer = BrandSurfaceContainer,
    surfaceContainerHigh = BrandSurfaceContainerHigh,
    surfaceContainerHighest = BrandBorder,
    outline = BrandBorderStrong,
    outlineVariant = BrandBorder,
    error = BrandError,
    onError = Color.White,
    errorContainer = BrandErrorContainer,
    onErrorContainer = BrandOnErrorContainer,
)

@Immutable
data class AccountantExtendedColors(
    val success: Color = BrandSuccess,
    val onSuccess: Color = Color.White,
    val successContainer: Color = BrandSuccessContainer,
    val onSuccessContainer: Color = BrandOnSuccessContainer,
    val accent: Color = BrandAccent,
    val onAccent: Color = Color(0xFF1F1604),
    val accentContainer: Color = BrandAccentContainer,
    val onAccentContainer: Color = BrandOnAccentContainer,
    val border: Color = BrandBorder,
    val borderStrong: Color = BrandBorderStrong,
    val textPrimary: Color = BrandTextPrimary,
    val textSecondary: Color = BrandTextSecondary,
    val textMuted: Color = BrandTextMuted,
    val surfaceSubtle: Color = BrandSurfaceSubtle,
)

val LocalAccountantColors = staticCompositionLocalOf { AccountantExtendedColors() }
