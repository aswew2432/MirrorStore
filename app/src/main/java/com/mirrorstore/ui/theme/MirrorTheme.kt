package com.mirrorstore.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mirrorstore.domain.model.AppSettings
import com.mirrorstore.domain.model.ThemeMode

internal val accents = listOf(0xff5064b4L, 0xff25685dL, 0xff914767L, 0xff83502eL)

private data class Accent(val ink: Long, val pastel: Long, val deep: Long, val darkest: Long)
private val palettes = listOf(
    Accent(accents[0], 0xffdce1ff, 0xff394a91, 0xff111b51),
    Accent(accents[1], 0xffa9f3de, 0xff125048, 0xff00201b),
    Accent(accents[2], 0xffffd8e7, 0xff73304e, 0xff390722),
    Accent(accents[3], 0xffffdbc5, 0xff663a1a, 0xff301400)
)

private val storeTypography = Typography(
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.0).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.45.sp)
)

@Composable
internal fun MirrorTheme(settings: AppSettings, content: @Composable (Boolean) -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val a = palettes.firstOrNull { it.ink == settings.accentSeed } ?: palettes.first()
    val scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = Color(a.pastel), onPrimary = Color(a.darkest), primaryContainer = Color(a.deep),
            onPrimaryContainer = Color(a.pastel), secondary = Color(0xffbed0ef),
            secondaryContainer = Color(0xff35435e), onSecondaryContainer = Color(0xffdce6ff),
            tertiary = Color(0xff95d8cb), tertiaryContainer = Color(0xff204a44), onTertiaryContainer = Color(0xffbcf4e9),
            background = Color(0xff121318), surface = Color(0xff121318), onBackground = Color(0xffe3e2eb),
            onSurface = Color(0xffe3e2eb), onSurfaceVariant = Color(0xffc6c5d0), outline = Color(0xff92929e),
            outlineVariant = Color(0xff444552), surfaceContainerLowest = Color(0xff0d0e12),
            surfaceContainerLow = Color(0xff191a22), surfaceContainer = Color(0xff1f2029),
            surfaceContainerHigh = Color(0xff282a35), surfaceContainerHighest = Color(0xff323440)
        )
        else -> lightColorScheme(
            primary = Color(a.ink), onPrimary = Color.White, primaryContainer = Color(a.pastel), onPrimaryContainer = Color(a.darkest),
            secondary = Color(0xff4b5d80), secondaryContainer = Color(0xffdce6ff), onSecondaryContainer = Color(0xff182a49),
            tertiary = Color(0xff21685f), tertiaryContainer = Color(0xffbdf4e7), onTertiaryContainer = Color(0xff072e29),
            background = Color(0xfff9f9ff), surface = Color(0xfff9f9ff), onBackground = Color(0xff1a1b23),
            onSurface = Color(0xff1a1b23), onSurfaceVariant = Color(0xff474854), outline = Color(0xff767684),
            outlineVariant = Color(0xffc6c5d4), surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xfff2f2fc), surfaceContainer = Color(0xffebecf8),
            surfaceContainerHigh = Color(0xffe5e6f2), surfaceContainerHighest = Color(0xffdedfec)
        )
    }
    val colors = if (dark && settings.amoledBlack) scheme.copy(
        background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xff101015), surfaceContainer = Color(0xff18181f)
    ) else scheme
    MaterialTheme(colorScheme = colors, typography = storeTypography) { content(dark) }
}
