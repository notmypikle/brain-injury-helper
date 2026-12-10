package com.bih.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// GREEN ON PURPOSE. Brain-injury awareness green, the way pink is the
// breast-cancer ribbon. The owner said the green stays.
//
// Original light-theme greens (v0.1.4 onward):
//   primary   #1B5E20
//   secondary #2E7D32
// Evening Calm keeps that family. On the charcoal background the original
// #1B5E20 is too dark to see (about 2.2:1). #327E36 is #2E7D32 lifted a
// hair so white text stays above 4.5:1 and the green itself stays at
// least 3:1 on both the page and the cards. It is not teal.

private val Night = Color(0xFF161C24)
private val NightCard = Color(0xFF1F2731)
private val NightRaised = Color(0xFF242D38)
private val Ink = Color(0xFFE8ECEF)
private val InkMuted = Color(0xFFA8B3BE)
private val Line = Color(0xFF3A4654)
private val AwarenessGreen = Color(0xFF327E36)
private val AwarenessDeep = Color(0xFF1B5E20)
private val GreenWash = Color(0xFF1E3A24)
private val Day = Color(0xFFF6F3EE)
private val DayCard = Color(0xFFFFFCF8)
private val DayInk = Color(0xFF1C2420)
private val DayMuted = Color(0xFF5C675F)
private val DayLine = Color(0xFFD9D3C8)

private val EveningCalm = darkColorScheme(
    primary = AwarenessGreen,
    onPrimary = Color.White,
    primaryContainer = GreenWash,
    onPrimaryContainer = Ink,
    secondary = AwarenessGreen,
    onSecondary = Color.White,
    secondaryContainer = GreenWash,
    onSecondaryContainer = Ink,
    tertiary = AwarenessGreen,
    onTertiary = Color.White,
    background = Night,
    onBackground = Ink,
    surface = Night,
    onSurface = Ink,
    surfaceVariant = NightRaised,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Night,
    surfaceContainerLow = Color(0xFF1B222C),
    surfaceContainer = NightCard,
    surfaceContainerHigh = NightRaised,
    surfaceContainerHighest = Color(0xFF2A3440),
    outline = Line,
    outlineVariant = Color(0xFF2C3642),
    surfaceTint = Night,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val DayCalm = lightColorScheme(
    primary = AwarenessDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF06210A),
    secondary = Color(0xFF2E7D32),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEDC8),
    onSecondaryContainer = Color(0xFF0B260D),
    tertiary = AwarenessDeep,
    onTertiary = Color.White,
    background = Day,
    onBackground = DayInk,
    surface = Day,
    onSurface = DayInk,
    surfaceVariant = DayCard,
    onSurfaceVariant = DayMuted,
    surfaceContainerLowest = Day,
    surfaceContainerLow = DayCard,
    surfaceContainer = DayCard,
    surfaceContainerHigh = Color(0xFFF3EEE6),
    surfaceContainerHighest = Color(0xFFEFEAE3),
    outline = DayLine,
    outlineVariant = Color(0xFFE6E0D6),
    surfaceTint = Day,
)

// Large on purpose. sp follows the phone's font size.
private val BihTypography = Typography(
    bodyLarge = Typography().bodyLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = Typography().bodyMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
    titleLarge = Typography().titleLarge.copy(fontSize = 28.sp, lineHeight = 34.sp),
    titleMedium = Typography().titleMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
)

private val BihShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BihTheme(evening: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (evening) EveningCalm else DayCalm,
        typography = BihTypography,
        shapes = BihShapes,
        content = content,
    )
}
