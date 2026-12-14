/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
 *
 * Additional attribution terms under GNU AGPL v3 section 7(b): see NOTICE.
 *
 * LocalWarmEdge is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * LocalWarmEdge is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with LocalWarmEdge. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.host4ideas.localwarmedge.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val Ember = Color(0xFFFF8A3D)
val Gold = Color(0xFFFFC857)
val Teal = Color(0xFF2DD4BF)
val WarmGreen = Color(0xFF4ADE80)
val WarmAmber = Color(0xFFFBBF24)
val WarmGray = Color(0xFF64748B)
val WarmRed = Color(0xFFF87171)
val DeepInk = Color(0xFF0C1017)
val NightSurface = Color(0xFF141A23)
val NightSurfaceVariant = Color(0xFF1C2431)
val Cream = Color(0xFFFFF8EF)
val Parchment = Color(0xFFF3E8DA)

private val DarkColors = darkColorScheme(
    primary = Ember,
    onPrimary = DeepInk,
    primaryContainer = Color(0xFF4A2A16),
    onPrimaryContainer = Color(0xFFFFD9BF),
    secondary = Gold,
    onSecondary = DeepInk,
    secondaryContainer = Color(0xFF3B2F16),
    onSecondaryContainer = Color(0xFFFFE9B8),
    tertiary = Teal,
    onTertiary = DeepInk,
    background = DeepInk,
    onBackground = Color(0xFFF8FAFC),
    surface = NightSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = Color(0xFFA9B4C4),
    surfaceContainer = Color(0xFF111721),
    surfaceContainerHigh = Color(0xFF171F2B),
    surfaceContainerHighest = Color(0xFF1D2634),
    outline = Color(0xFF3A4555),
    outlineVariant = Color(0xFF252E3C),
    error = WarmRed,
    onError = DeepInk,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFC75A14),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC7),
    onPrimaryContainer = Color(0xFF3A1800),
    secondary = Color(0xFF8A6400),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE7A8),
    onSecondaryContainer = Color(0xFF2A1E00),
    tertiary = Color(0xFF00796B),
    onTertiary = Color.White,
    background = Cream,
    onBackground = Color(0xFF221A12),
    surface = Color(0xFFFFFBF5),
    onSurface = Color(0xFF221A12),
    surfaceVariant = Parchment,
    onSurfaceVariant = Color(0xFF54453A),
    surfaceContainer = Color(0xFFF8EFE3),
    surfaceContainerHigh = Color(0xFFF2E7D8),
    surfaceContainerHighest = Color(0xFFEBDFCF),
    outline = Color(0xFF877466),
    outlineVariant = Color(0xFFD8C7B8),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

private val AppTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
        ),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.copy(lineHeight = 24.sp),
        bodyMedium = base.bodyMedium.copy(lineHeight = 21.sp),
    )
}

private val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)

@Composable
fun LocalWarmEdgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content,
    )
}

val CodeTextStyle: TextStyle get() = MonoStyle
