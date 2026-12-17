package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

@Immutable
data class MatrixColors(
    val background: Color,
    val glassSurface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val capsuleBg: Color,
    val capsuleSurface: Color,
    val capsuleHover: Color,
    val capsuleText: Color,
    val capsulePlaceholder: Color,
    val capsuleActionBg: Color,
    val capsuleActionFg: Color,
    val thinkingPillBg: Color,
    val thinkingPillBorder: Color,
    val thinkingPillHover: Color,
    val isDark: Boolean
)

@Immutable
data class MatrixSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp
)

@Immutable
data class MatrixMotion(
    val durationMs: Int = 200,
    val reduceMotion: Boolean = false
) {
    val effectiveDurationMs: Int get() = if (reduceMotion) 0 else durationMs
}

private val DarkMatrixColors = MatrixColors(
    background = MatrixBackgroundDark,
    glassSurface = MatrixGlassSurfaceDark,
    surfaceElevated = MatrixSurfaceElevatedDark,
    primary = MatrixPrimaryViolet,
    accent = MatrixAccentCyan,
    textPrimary = MatrixTextPrimaryDark,
    textSecondary = MatrixTextSecondaryDark,
    border = MatrixBorderDark,
    success = MatrixSuccessDark,
    warning = MatrixWarningDark,
    error = MatrixErrorDark,
    capsuleBg = CapsuleBlackBackground,
    capsuleSurface = CapsuleInputDarkSurface,
    capsuleHover = CapsuleHoverDarkSurface,
    capsuleText = CapsuleWhiteText,
    capsulePlaceholder = CapsulePlaceholderGray,
    capsuleActionBg = CapsuleWhiteText,
    capsuleActionFg = CapsuleBlackBackground,
    thinkingPillBg = ThinkingPillBackground,
    thinkingPillBorder = ThinkingPillBorder,
    thinkingPillHover = ThinkingPillHover,
    isDark = true
)

private val LightMatrixColors = MatrixColors(
    background = MatrixBackgroundLight,
    glassSurface = MatrixGlassSurfaceLight,
    surfaceElevated = MatrixSurfaceElevatedLight,
    primary = MatrixPrimaryVioletLight,
    accent = MatrixAccentCyanLight,
    textPrimary = MatrixTextPrimaryLight,
    textSecondary = MatrixTextSecondaryLight,
    border = MatrixBorderLight,
    success = MatrixSuccessLight,
    warning = MatrixWarningLight,
    error = MatrixErrorLight,
    capsuleBg = CapsuleBlackBackground,
    capsuleSurface = CapsuleInputDarkSurface,
    capsuleHover = CapsuleHoverDarkSurface,
    capsuleText = CapsuleWhiteText,
    capsulePlaceholder = CapsulePlaceholderGray,
    capsuleActionBg = CapsuleWhiteText,
    capsuleActionFg = CapsuleBlackBackground,
    thinkingPillBg = ThinkingPillBackground,
    thinkingPillBorder = ThinkingPillBorder,
    thinkingPillHover = ThinkingPillHover,
    isDark = false
)

val LocalMatrixColors = staticCompositionLocalOf { DarkMatrixColors }
val LocalMatrixSpacing = staticCompositionLocalOf { MatrixSpacing() }
val LocalMatrixMotion = staticCompositionLocalOf { MatrixMotion() }

object MatrixTheme {
    val colors: MatrixColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMatrixColors.current

    val spacing: MatrixSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalMatrixSpacing.current

    val motion: MatrixMotion
        @Composable
        @ReadOnlyComposable
        get() = LocalMatrixMotion.current
}

private val MatrixShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun AiMatrixTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val reduceMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val targetColors = if (useDark) DarkMatrixColors else LightMatrixColors
    val motion = MatrixMotion(durationMs = 200, reduceMotion = reduceMotion)
    val animSpec = tween<Color>(
        durationMillis = motion.effectiveDurationMs,
        easing = FastOutSlowInEasing
    )

    val bg = animateColorAsState(targetColors.background, animSpec, label = "bg").value
    val surface = animateColorAsState(targetColors.glassSurface, animSpec, label = "surface").value
    val elevated = animateColorAsState(targetColors.surfaceElevated, animSpec, label = "elevated").value
    val primary = animateColorAsState(targetColors.primary, animSpec, label = "primary").value
    val accent = animateColorAsState(targetColors.accent, animSpec, label = "accent").value
    val textPrimary = animateColorAsState(targetColors.textPrimary, animSpec, label = "textPrimary").value
    val textSecondary = animateColorAsState(targetColors.textSecondary, animSpec, label = "textSecondary").value
    val border = animateColorAsState(targetColors.border, animSpec, label = "border").value

    val animatedColors = targetColors.copy(
        background = bg,
        glassSurface = surface,
        surfaceElevated = elevated,
        primary = primary,
        accent = accent,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        border = border
    )

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = animatedColors.primary,
            onPrimary = Color.White,
            secondary = animatedColors.accent,
            onSecondary = MatrixBackgroundDark,
            background = animatedColors.background,
            onBackground = animatedColors.textPrimary,
            surface = animatedColors.glassSurface,
            onSurface = animatedColors.textPrimary,
            surfaceVariant = animatedColors.surfaceElevated,
            onSurfaceVariant = animatedColors.textSecondary,
            outline = animatedColors.border,
            error = animatedColors.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = animatedColors.primary,
            onPrimary = Color.White,
            secondary = animatedColors.accent,
            onSecondary = Color.White,
            background = animatedColors.background,
            onBackground = animatedColors.textPrimary,
            surface = animatedColors.glassSurface,
            onSurface = animatedColors.textPrimary,
            surfaceVariant = animatedColors.surfaceElevated,
            onSurfaceVariant = animatedColors.textSecondary,
            outline = animatedColors.border,
            error = animatedColors.error,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalMatrixColors provides animatedColors,
        LocalMatrixSpacing provides MatrixSpacing(),
        LocalMatrixMotion provides motion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MatrixTypography,
            shapes = MatrixShapes,
            content = content
        )
    }
}
