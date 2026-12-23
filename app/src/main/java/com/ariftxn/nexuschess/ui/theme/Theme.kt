package com.ariftxn.nexuschess.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF0B1220)
val BgCard = Color(0xFF131D31)
val BgCardAlt = Color(0xFF1B2942)
val BorderSoft = Color(0xFF283A5A)

val ArrowPrimaryCyan = Color(0xFF1DA9E6)
val ArrowSecondaryGold = Color(0xFFEAB308)
val ArrowTertiaryRed = Color(0xFFDC4C3E)

val BoardLight = Color(0xFFEEEED2)
val BoardDark = Color(0xFF769656)
val BoardLastMove = Color(0xCCF6F669)
val BoardSelected = Color(0x991DA9E6)

val TextMain = Color(0xFFF1F5F9)
val TextMuted = Color(0xFF94A3B8)

private val NexusColors = darkColorScheme(
    primary = ArrowPrimaryCyan,
    secondary = ArrowSecondaryGold,
    tertiary = ArrowTertiaryRed,
    background = BgDeep,
    surface = BgCard,
    surfaceVariant = BgCardAlt,
    onPrimary = Color(0xFF061522),
    onSecondary = Color(0xFF1F1602),
    onBackground = TextMain,
    onSurface = TextMain,
    onSurfaceVariant = TextMuted,
    outline = BorderSoft
)

@Composable
fun NexusChessTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexusColors,
        content = content
    )
}
