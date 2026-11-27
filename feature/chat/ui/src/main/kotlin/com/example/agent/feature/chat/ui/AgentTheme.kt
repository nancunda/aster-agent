@file:Suppress("FunctionName", "ktlint:standard:function-naming")

package com.example.agent.feature.chat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Brand palette for the agent chat surface.
 *
 * Components never reference these values directly. They read [MaterialTheme.colorScheme]
 * so the screen keeps working when a host substitutes its own palette.
 */
public val AgentLightColorScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF1F5AD8),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCE4FF),
        onPrimaryContainer = Color(0xFF00174D),
        inversePrimary = Color(0xFFB4C5FF),
        secondary = Color(0xFF00696B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF9CF0F1),
        onSecondaryContainer = Color(0xFF002021),
        tertiary = Color(0xFF006C51),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF8FF8D4),
        onTertiaryContainer = Color(0xFF002118),
        background = Color(0xFFFAF9FE),
        onBackground = Color(0xFF1A1B21),
        surface = Color(0xFFFAF9FE),
        onSurface = Color(0xFF1A1B21),
        surfaceVariant = Color(0xFFE1E2EC),
        onSurfaceVariant = Color(0xFF44464F),
        surfaceTint = Color(0xFF1F5AD8),
        inverseSurface = Color(0xFF2F3036),
        inverseOnSurface = Color(0xFFF1F0F7),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF757780),
        outlineVariant = Color(0xFFC5C6D0),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFAF9FE),
        surfaceDim = Color(0xFFDAD9E0),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF4F3FA),
        surfaceContainer = Color(0xFFEEEDF4),
        surfaceContainerHigh = Color(0xFFE8E7EF),
        surfaceContainerHighest = Color(0xFFE2E2E9),
    )

/** Dark counterpart of [AgentLightColorScheme]. */
public val AgentDarkColorScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFFB4C5FF),
        onPrimary = Color(0xFF002B77),
        primaryContainer = Color(0xFF0942A6),
        onPrimaryContainer = Color(0xFFDCE4FF),
        inversePrimary = Color(0xFF1F5AD8),
        secondary = Color(0xFF80D4D5),
        onSecondary = Color(0xFF003737),
        secondaryContainer = Color(0xFF004F50),
        onSecondaryContainer = Color(0xFF9CF0F1),
        tertiary = Color(0xFF74DBB7),
        onTertiary = Color(0xFF003828),
        tertiaryContainer = Color(0xFF00513C),
        onTertiaryContainer = Color(0xFF8FF8D4),
        background = Color(0xFF121318),
        onBackground = Color(0xFFE4E1E9),
        surface = Color(0xFF121318),
        onSurface = Color(0xFFE4E1E9),
        surfaceVariant = Color(0xFF44464F),
        onSurfaceVariant = Color(0xFFC5C6D0),
        surfaceTint = Color(0xFFB4C5FF),
        inverseSurface = Color(0xFFE4E1E9),
        inverseOnSurface = Color(0xFF2F3036),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8F9099),
        outlineVariant = Color(0xFF44464F),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF38393F),
        surfaceDim = Color(0xFF121318),
        surfaceContainerLowest = Color(0xFF0D0E13),
        surfaceContainerLow = Color(0xFF1A1B21),
        surfaceContainer = Color(0xFF1E1F25),
        surfaceContainerHigh = Color(0xFF282A2F),
        surfaceContainerHighest = Color(0xFF33343A),
    )

/** Tightened type ramp with slightly heavier titles and calmer body copy. */
public val AgentTypography: Typography =
    Typography().let { base ->
        base.copy(
            headlineSmall =
                base.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                ),
            titleLarge =
                base.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                ),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            bodyLarge =
                base.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                ),
            bodyMedium = base.bodyMedium.copy(lineHeight = 20.sp),
            labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Medium),
            labelMedium =
                base.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.3.sp,
                ),
            labelSmall =
                base.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                ),
        )
    }

/** Rounded surfaces for bubbles, cards, and the composer. */
public val AgentShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

/**
 * Applies the agent palette, type ramp, and shape scale.
 *
 * Hosts should wrap [ChatScreen] in this theme. Preview and test code do the same.
 */
@Composable
public fun AgentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) AgentDarkColorScheme else AgentLightColorScheme,
        typography = AgentTypography,
        shapes = AgentShapes,
        content = content,
    )
}
