package com.followme.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object FollowMeColors {
    val Canvas = Color(0xFFF7F7F5)
    val Surface = Color(0xFFFFFFFF)
    val Tile = Color(0xFFF7F7F5)
    val Border = Color(0xFFDDE1DC)
    val Divider = Color(0xFFECEEEB)
    val Ink = Color(0xFF11181C)
    val MutedInk = Color(0xFF55605B)
    val Forest = Color(0xFF146C43)
    val ForestLight = Color(0xFFEFF7F2)
    val ForestBorder = Color(0xFFBFE0CD)
    val ForestDark = Color(0xFF0F472B)
    val StopRed = Color(0xFFC93B2B)
    val ExportDark = Color(0xFF11181C)
    val DisabledGreenBg = Color(0xFFD5E3DA)
    val DisabledGreenFg = Color(0xFF5C7A6B)
    val DisabledRedBg = Color(0xFFE7D8D6)
    val DisabledRedFg = Color(0xFF967470)
    val DisabledDarkBg = Color(0xFFD5DAD4)
    val DisabledDarkFg = Color(0xFF747F7A)
}

private val LightColors = lightColorScheme(
    primary = FollowMeColors.Forest,
    onPrimary = Color.White,
    background = FollowMeColors.Canvas,
    onBackground = FollowMeColors.Ink,
    surface = FollowMeColors.Surface,
    onSurface = FollowMeColors.Ink,
    outline = FollowMeColors.Border
)

@Composable
fun FollowMeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
