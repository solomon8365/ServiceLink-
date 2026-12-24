package com.servicelink.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Typography
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

@Immutable
data class ServiceLinkExtraColors(
    val textSecondary: Color,
    val borderSubtle: Color,
    val surfaceSubtle: Color,
    val brandBlueSoft: Color,
    val statusRejectedBg: Color,
    val statusRejectedText: Color
)

private val LightColorPalette = lightColors(
    primary = BrandBlueLight,
    primaryVariant = BrandBlueDarkLight,
    secondary = BrandTealLight,
    secondaryVariant = BrandTealLight,
    background = ScreenBackgroundLight,
    surface = SurfaceCardLight,
    error = StatusRejectedTextLight,
    onPrimary = White,
    onSecondary = White,
    onBackground = TextPrimaryLight,
    onSurface = TextPrimaryLight,
    onError = White
)

private val DarkColorPalette = darkColors(
    primary = BrandBlueDark,
    primaryVariant = BrandBlueDarkNight,
    secondary = BrandTealDark,
    secondaryVariant = BrandTealDark,
    background = ScreenBackgroundDark,
    surface = SurfaceCardDark,
    error = StatusRejectedTextDark,
    onPrimary = White,
    onSecondary = White,
    onBackground = TextPrimaryDark,
    onSurface = TextPrimaryDark,
    onError = White
)

private val LightExtraColors = ServiceLinkExtraColors(
    textSecondary = TextSecondaryLight,
    borderSubtle = BorderSubtleLight,
    surfaceSubtle = SurfaceSubtleLight,
    brandBlueSoft = BrandBlueSoftLight,
    statusRejectedBg = StatusRejectedBgLight,
    statusRejectedText = StatusRejectedTextLight
)

private val DarkExtraColors = ServiceLinkExtraColors(
    textSecondary = TextSecondaryDark,
    borderSubtle = BorderSubtleDark,
    surfaceSubtle = SurfaceSubtleDark,
    brandBlueSoft = BrandBlueSoftDark,
    statusRejectedBg = StatusRejectedBgDark,
    statusRejectedText = StatusRejectedTextDark
)

val LocalServiceLinkExtraColors = staticCompositionLocalOf { LightExtraColors }

private val ServiceLinkTypography = Typography(
    h6 = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        lineHeight = TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    subtitle1 = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    subtitle2 = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
        lineHeight = TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    body1 = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    body2 = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    caption = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        lineHeight = TextUnit.Unspecified,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    )
)

object ServiceLinkTheme {
    val extraColors: ServiceLinkExtraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalServiceLinkExtraColors.current
}

@Composable
fun ServiceLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColorPalette else LightColorPalette
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalServiceLinkExtraColors provides extraColors) {
        MaterialTheme(
            colors = colors,
            typography = ServiceLinkTypography,
            content = content
        )
    }
}
