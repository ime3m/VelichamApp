package com.example.ui.screens.quran

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.domain.model.MushafBookTheme

@Immutable
data class MushafBookPalette(
    val theme: MushafBookTheme,
    val isDark: Boolean,
    val backdropColor: Color,
    val pageSurface: Color,
    val pageSurfaceInner: Color,
    val arabicInk: Color,
    val metadataInk: Color,
    val ayahMarkerInk: Color,
    val ornamentTint: Color,
    val ornamentFill: Color,
    val ornamentBorder: Color,
    val spineShadowOuter: Color,
    val spineShadowDeep: Color,
    val spineCreaseLine: Color,
    val playingHighlight: Color,
    val inspectedHighlight: Color,
    val bookmarkedMarkerTint: Color,
    val toolbarSurface: Color,
    val toolbarBorder: Color,
    val toolbarIcon: Color,
    val toolbarActiveIcon: Color,
    val toolbarActiveFill: Color,
    val hudSurface: Color,
    val hudText: Color,
    val hudSecondaryText: Color
)

object MushafBookPalettes {

    val Light = MushafBookPalette(
        theme = MushafBookTheme.LIGHT,
        isDark = false,
        backdropColor = Color(0xFFECEAE2),
        pageSurface = Color(0xFFFAF9F4),
        pageSurfaceInner = Color(0xFFF3F1E9),
        arabicInk = Color(0xFF161A18),
        metadataInk = Color(0xFF5D6A64),
        ayahMarkerInk = Color(0xFF2E5B4C),
        ornamentTint = Color(0xFF1A4B3C),
        ornamentFill = Color(0xFFF0EDE3),
        ornamentBorder = Color(0xFFD2C7A8),
        spineShadowOuter = Color(0x00000000),
        spineShadowDeep = Color(0x21000000),
        spineCreaseLine = Color(0x30000000),
        playingHighlight = Color(0x2DC8A14D),
        inspectedHighlight = Color(0x220E5A43),
        bookmarkedMarkerTint = Color(0xFFB38629),
        toolbarSurface = Color(0xE8F8F7F2),
        toolbarBorder = Color(0x241A332B),
        toolbarIcon = Color(0xFF3E4A45),
        toolbarActiveIcon = Color(0xFF0B4635),
        toolbarActiveFill = Color(0x1C0B4635),
        hudSurface = Color(0xEBFAF9F4),
        hudText = Color(0xFF16221D),
        hudSecondaryText = Color(0xFF5D6A64)
    )

    val Sepia = MushafBookPalette(
        theme = MushafBookTheme.SEPIA,
        isDark = false,
        backdropColor = Color(0xFFE2D4B7),
        pageSurface = Color(0xFFF5ECD8),
        pageSurfaceInner = Color(0xFFECE0C6),
        arabicInk = Color(0xFF281E14),
        metadataInk = Color(0xFF725D44),
        ayahMarkerInk = Color(0xFF6A4E22),
        ornamentTint = Color(0xFF4A3516),
        ornamentFill = Color(0xFFECE0C5),
        ornamentBorder = Color(0xFFCBB58A),
        spineShadowOuter = Color(0x002B1B08),
        spineShadowDeep = Color(0x2A36230B),
        spineCreaseLine = Color(0x3836230B),
        playingHighlight = Color(0x36B5892E),
        inspectedHighlight = Color(0x268B6420),
        bookmarkedMarkerTint = Color(0xFF9C6D14),
        toolbarSurface = Color(0xEAF3E7CE),
        toolbarBorder = Color(0x2E5C4422),
        toolbarIcon = Color(0xFF54422B),
        toolbarActiveIcon = Color(0xFF7A5311),
        toolbarActiveFill = Color(0x229C6D14),
        hudSurface = Color(0xEEF5ECD8),
        hudText = Color(0xFF2B2014),
        hudSecondaryText = Color(0xFF725D44)
    )

    val Dark = MushafBookPalette(
        theme = MushafBookTheme.DARK,
        isDark = true,
        backdropColor = Color(0xFF0A0D0E),
        pageSurface = Color(0xFF131719),
        pageSurfaceInner = Color(0xFF0F1315),
        arabicInk = Color(0xFFEBE7DC),
        metadataInk = Color(0xFF8C9C95),
        ayahMarkerInk = Color(0xFFD6B56A),
        ornamentTint = Color(0xFFDCC07B),
        ornamentFill = Color(0xFF1A2022),
        ornamentBorder = Color(0xFF313B38),
        spineShadowOuter = Color(0x00000000),
        spineShadowDeep = Color(0x70000000),
        spineCreaseLine = Color(0x8A000000),
        playingHighlight = Color(0x3AC8A14D),
        inspectedHighlight = Color(0x38328E70),
        bookmarkedMarkerTint = Color(0xFFE0BD6D),
        toolbarSurface = Color(0xE01A2124),
        toolbarBorder = Color(0x2EEBE7DC),
        toolbarIcon = Color(0xFFBDC8C3),
        toolbarActiveIcon = Color(0xFFE3C376),
        toolbarActiveFill = Color(0x26D6B56A),
        hudSurface = Color(0xE6181F22),
        hudText = Color(0xFFEBE7DC),
        hudSecondaryText = Color(0xFF8C9C95)
    )

    fun forTheme(theme: MushafBookTheme): MushafBookPalette = when (theme) {
        MushafBookTheme.LIGHT -> Light
        MushafBookTheme.SEPIA -> Sepia
        MushafBookTheme.DARK -> Dark
    }
}
