package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Unified 24dp Lucide-inspired rounded-stroke outline icon set for VELICHAM.
 * Ensures consistent 1.75dp geometric stroke weight, rounded caps/joins, and modern visual clarity.
 */
object VelichamIcons {

    private fun lucideIcon(
        name: String,
        autoMirror: Boolean = false,
        block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply(block).build()

    private fun androidx.compose.ui.graphics.vector.ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.75f,
        fillAlpha: Float = 0f,
        pathData: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = if (fillAlpha > 0f) SolidColor(Color.Black) else null,
            fillAlpha = fillAlpha,
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathData
        )
    }

    // Navigation & Time
    val Clock: ImageVector by lazy {
        lucideIcon("VelichamClock") {
            strokePath {
                // Circle center (12,12) r=9
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                close()
                moveTo(12f, 7f)
                verticalLineTo(12f)
                lineTo(15.5f, 14f)
            }
        }
    }

    val Compass: ImageVector by lazy {
        lucideIcon("VelichamCompass") {
            strokePath {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                close()
                // Diamond needle
                moveTo(15.8f, 8.2f)
                lineTo(13.8f, 13.8f)
                lineTo(8.2f, 15.8f)
                lineTo(10.2f, 10.2f)
                close()
            }
        }
    }

    val Calendar: ImageVector by lazy {
        lucideIcon("VelichamCalendar") {
            strokePath {
                moveTo(8f, 3f)
                verticalLineTo(6f)
                moveTo(16f, 3f)
                verticalLineTo(6f)
                moveTo(5f, 5f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 7f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(7f)
                arcTo(2f, 2f, 0f, false, true, 5f, 5f)
                close()
                moveTo(3f, 10f)
                horizontalLineTo(21f)
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        lucideIcon("VelichamBookOpen") {
            strokePath {
                moveTo(2f, 4.5f)
                horizontalLineTo(8f)
                arcTo(4f, 4f, 0f, false, true, 12f, 8.5f)
                verticalLineTo(20f)
                arcTo(3f, 3f, 0f, false, false, 9f, 17f)
                horizontalLineTo(2f)
                close()
                moveTo(22f, 4.5f)
                horizontalLineTo(16f)
                arcTo(4f, 4f, 0f, false, false, 12f, 8.5f)
                verticalLineTo(20f)
                arcTo(3f, 3f, 0f, false, true, 15f, 17f)
                horizontalLineTo(22f)
                close()
            }
        }
    }

    val Sliders: ImageVector by lazy {
        lucideIcon("VelichamSliders") {
            strokePath {
                moveTo(4f, 6f)
                horizontalLineTo(11f)
                moveTo(15f, 6f)
                horizontalLineTo(20f)
                moveTo(13f, 4f)
                verticalLineTo(8f)

                moveTo(4f, 12f)
                horizontalLineTo(7f)
                moveTo(11f, 12f)
                horizontalLineTo(20f)
                moveTo(9f, 10f)
                verticalLineTo(14f)

                moveTo(4f, 18f)
                horizontalLineTo(14f)
                moveTo(18f, 18f)
                horizontalLineTo(20f)
                moveTo(16f, 16f)
                verticalLineTo(20f)
            }
        }
    }

    // Location & Actions
    val MapPin: ImageVector by lazy {
        lucideIcon("VelichamMapPin") {
            strokePath {
                moveTo(20f, 10f)
                curveTo(20f, 14.993f, 14.461f, 19.693f, 12.601f, 21.199f)
                curveTo(12.248f, 21.484f, 11.752f, 21.484f, 11.399f, 21.199f)
                curveTo(9.539f, 19.693f, 4f, 14.993f, 4f, 10f)
                arcTo(8f, 8f, 0f, true, true, 20f, 10f)
                close()
                moveTo(14.8f, 10f)
                arcTo(2.8f, 2.8f, 0f, true, true, 9.2f, 10f)
                arcTo(2.8f, 2.8f, 0f, true, true, 14.8f, 10f)
                close()
            }
        }
    }

    val MapPinOff: ImageVector by lazy {
        lucideIcon("VelichamMapPinOff") {
            strokePath {
                moveTo(12.75f, 7.09f)
                arcTo(3f, 3f, 0f, false, true, 14.91f, 9.25f)
                moveTo(17.13f, 17.13f)
                curveTo(15.22f, 19.16f, 13.21f, 20.73f, 12.6f, 21.2f)
                curveTo(12.25f, 21.48f, 11.75f, 21.48f, 11.4f, 21.2f)
                curveTo(9.54f, 19.69f, 4f, 14.99f, 4f, 10f)
                curveTo(4f, 8.21f, 4.59f, 6.55f, 5.58f, 5.22f)
                moveTo(8.47f, 2.82f)
                arcTo(8f, 8f, 0f, false, true, 20f, 10f)
                curveTo(20f, 11.45f, 19.53f, 12.9f, 18.8f, 14.27f)
                moveTo(3f, 3f)
                lineTo(21f, 21f)
            }
        }
    }

    val LocateFixed: ImageVector by lazy {
        lucideIcon("VelichamLocateFixed") {
            strokePath {
                moveTo(12f, 2f)
                verticalLineTo(5f)
                moveTo(12f, 19f)
                verticalLineTo(22f)
                moveTo(2f, 12f)
                horizontalLineTo(5f)
                moveTo(19f, 12f)
                horizontalLineTo(22f)
                moveTo(19f, 12f)
                arcTo(7f, 7f, 0f, true, true, 5f, 12f)
                arcTo(7f, 7f, 0f, true, true, 19f, 12f)
                close()
                moveTo(14.5f, 12f)
                arcTo(2.5f, 2.5f, 0f, true, true, 9.5f, 12f)
                arcTo(2.5f, 2.5f, 0f, true, true, 14.5f, 12f)
                close()
            }
        }
    }

    val Search: ImageVector by lazy {
        lucideIcon("VelichamSearch") {
            strokePath {
                moveTo(18f, 11f)
                arcTo(7f, 7f, 0f, true, true, 4f, 11f)
                arcTo(7f, 7f, 0f, true, true, 18f, 11f)
                close()
                moveTo(20.5f, 20.5f)
                lineTo(16f, 16f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        lucideIcon("VelichamChevronDown") {
            strokePath {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        lucideIcon("VelichamChevronLeft", autoMirror = true) {
            strokePath {
                moveTo(15f, 18f)
                lineTo(9f, 12f)
                lineTo(15f, 6f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        lucideIcon("VelichamChevronRight", autoMirror = true) {
            strokePath {
                moveTo(9f, 18f)
                lineTo(15f, 12f)
                lineTo(9f, 6f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        lucideIcon("VelichamArrowLeft", autoMirror = true) {
            strokePath {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11f, 18f)
                lineTo(5f, 12f)
                lineTo(11f, 6f)
            }
        }
    }

    val Close: ImageVector by lazy {
        lucideIcon("VelichamClose") {
            strokePath {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }

    val Check: ImageVector by lazy {
        lucideIcon("VelichamCheck") {
            strokePath(strokeWidth = 2f) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        lucideIcon("VelichamCheckCircle") {
            strokePath {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                close()
                moveTo(8.5f, 12.2f)
                lineTo(11f, 14.7f)
                lineTo(15.8f, 9.8f)
            }
        }
    }

    // Prayer & Celestial Icons
    val Sunrise: ImageVector by lazy {
        lucideIcon("VelichamSunrise") {
            strokePath {
                moveTo(12f, 3f)
                verticalLineTo(7f)
                moveTo(9.5f, 5.5f)
                lineTo(12f, 3f)
                lineTo(14.5f, 5.5f)
                moveTo(4.93f, 10.93f)
                lineTo(6.34f, 12.34f)
                moveTo(19.07f, 10.93f)
                lineTo(17.66f, 12.34f)
                moveTo(2f, 18f)
                horizontalLineTo(22f)
                moveTo(7f, 21f)
                horizontalLineTo(17f)
                moveTo(16f, 18f)
                arcTo(4f, 4f, 0f, false, false, 8f, 18f)
            }
        }
    }

    val Sun: ImageVector by lazy {
        lucideIcon("VelichamSun") {
            strokePath {
                moveTo(16f, 12f)
                arcTo(4f, 4f, 0f, true, true, 8f, 12f)
                arcTo(4f, 4f, 0f, true, true, 16f, 12f)
                close()
                moveTo(12f, 2.5f)
                verticalLineTo(4.5f)
                moveTo(12f, 19.5f)
                verticalLineTo(21.5f)
                moveTo(4.93f, 4.93f)
                lineTo(6.34f, 6.34f)
                moveTo(17.66f, 17.66f)
                lineTo(19.07f, 19.07f)
                moveTo(2.5f, 12f)
                horizontalLineTo(4.5f)
                moveTo(19.5f, 12f)
                horizontalLineTo(21.5f)
                moveTo(6.34f, 17.66f)
                lineTo(4.93f, 19.07f)
                moveTo(19.07f, 4.93f)
                lineTo(17.66f, 6.34f)
            }
        }
    }

    val SunAfternoon: ImageVector by lazy {
        lucideIcon("VelichamSunAfternoon") {
            strokePath {
                moveTo(15f, 12f)
                arcTo(3.5f, 3.5f, 0f, true, true, 8f, 12f)
                arcTo(3.5f, 3.5f, 0f, true, true, 15f, 12f)
                close()
                moveTo(11.5f, 3.5f)
                verticalLineTo(5f)
                moveTo(5.5f, 6f)
                lineTo(6.6f, 7.1f)
                moveTo(3.5f, 12f)
                horizontalLineTo(5f)
                moveTo(18f, 12f)
                horizontalLineTo(19.5f)
                moveTo(17.5f, 6f)
                lineTo(16.4f, 7.1f)
                moveTo(4f, 19f)
                horizontalLineTo(20f)
            }
        }
    }

    val Sunset: ImageVector by lazy {
        lucideIcon("VelichamSunset") {
            strokePath {
                moveTo(12f, 9f)
                verticalLineTo(3f)
                moveTo(9.5f, 6.5f)
                lineTo(12f, 9f)
                lineTo(14.5f, 6.5f)
                moveTo(4.93f, 11.93f)
                lineTo(6.34f, 13.34f)
                moveTo(19.07f, 11.93f)
                lineTo(17.66f, 13.34f)
                moveTo(2f, 18f)
                horizontalLineTo(22f)
                moveTo(7f, 21f)
                horizontalLineTo(17f)
                moveTo(16f, 18f)
                arcTo(4f, 4f, 0f, false, false, 8f, 18f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        lucideIcon("VelichamMoon") {
            strokePath {
                moveTo(20.5f, 14.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 3.5f)
                arcTo(6.5f, 6.5f, 0f, false, false, 20.5f, 14.5f)
                close()
            }
        }
    }

    // Notifications
    val Bell: ImageVector by lazy {
        lucideIcon("VelichamBell") {
            strokePath {
                moveTo(18f, 15f)
                curveTo(19f, 16.5f, 20f, 17f, 20f, 17f)
                horizontalLineTo(4f)
                curveTo(4f, 17f, 5f, 16.5f, 6f, 15f)
                verticalLineTo(10f)
                arcTo(6f, 6f, 0f, true, true, 18f, 10f)
                close()
                moveTo(10.3f, 20f)
                arcTo(1.94f, 1.94f, 0f, false, false, 13.7f, 20f)
            }
        }
    }

    val BellOff: ImageVector by lazy {
        lucideIcon("VelichamBellOff") {
            strokePath {
                moveTo(8.7f, 4.9f)
                arcTo(6f, 6f, 0f, false, true, 18f, 10f)
                verticalLineTo(13.2f)
                moveTo(6f, 10f)
                verticalLineTo(15f)
                curveTo(5f, 16.5f, 4f, 17f, 4f, 17f)
                horizontalLineTo(16.5f)
                moveTo(10.3f, 20f)
                arcTo(1.94f, 1.94f, 0f, false, false, 13.7f, 20f)
                moveTo(3f, 3f)
                lineTo(21f, 21f)
            }
        }
    }

    // Quran, Language & Audio
    val Languages: ImageVector by lazy {
        lucideIcon("VelichamLanguages") {
            strokePath {
                moveTo(4f, 6f)
                horizontalLineTo(13f)
                moveTo(8.5f, 4f)
                verticalLineTo(6f)
                moveTo(11f, 6f)
                curveTo(10.5f, 10.2f, 8f, 13.5f, 4.5f, 15.5f)
                moveTo(6.5f, 9.5f)
                curveTo(7.8f, 11.7f, 9.6f, 13.6f, 11.5f, 15f)
                moveTo(13.5f, 20f)
                lineTo(17f, 11f)
                lineTo(20.5f, 20f)
                moveTo(14.7f, 17.5f)
                horizontalLineTo(19.3f)
            }
        }
    }

    val AudioLines: ImageVector by lazy {
        lucideIcon("VelichamAudioLines") {
            strokePath {
                moveTo(4f, 10f)
                verticalLineTo(14f)
                moveTo(8f, 6f)
                verticalLineTo(18f)
                moveTo(12f, 3f)
                verticalLineTo(21f)
                moveTo(16f, 8f)
                verticalLineTo(16f)
                moveTo(20f, 10f)
                verticalLineTo(14f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        lucideIcon("VelichamBookmark") {
            strokePath {
                moveTo(6f, 4f)
                arcTo(2f, 2f, 0f, false, true, 8f, 2f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, false, true, 18f, 4f)
                verticalLineTo(21f)
                lineTo(12f, 17f)
                lineTo(6f, 21f)
                close()
            }
        }
    }

    val BookmarkFilled: ImageVector by lazy {
        lucideIcon("VelichamBookmarkFilled") {
            strokePath(fillAlpha = 0.9f) {
                moveTo(6f, 4f)
                arcTo(2f, 2f, 0f, false, true, 8f, 2f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, false, true, 18f, 4f)
                verticalLineTo(21f)
                lineTo(12f, 17f)
                lineTo(6f, 21f)
                close()
            }
        }
    }

    val Play: ImageVector by lazy {
        lucideIcon("VelichamPlay") {
            strokePath {
                moveTo(7f, 4.5f)
                lineTo(19f, 12f)
                lineTo(7f, 19.5f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        lucideIcon("VelichamPause") {
            strokePath {
                moveTo(7f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(7f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(17f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                close()
            }
        }
    }

    val SkipBack: ImageVector by lazy {
        lucideIcon("VelichamSkipBack") {
            strokePath {
                moveTo(18f, 19f)
                lineTo(9f, 12f)
                lineTo(18f, 5f)
                close()
                moveTo(6f, 5f)
                verticalLineTo(19f)
            }
        }
    }

    val SkipForward: ImageVector by lazy {
        lucideIcon("VelichamSkipForward") {
            strokePath {
                moveTo(6f, 5f)
                lineTo(15f, 12f)
                lineTo(6f, 19f)
                close()
                moveTo(18f, 5f)
                verticalLineTo(19f)
            }
        }
    }

    val DownloadCloud: ImageVector by lazy {
        lucideIcon("VelichamDownloadCloud") {
            strokePath {
                moveTo(12f, 12f)
                verticalLineTo(20f)
                moveTo(9f, 17f)
                lineTo(12f, 20f)
                lineTo(15f, 17f)
                moveTo(18.5f, 17.5f)
                arcTo(4f, 4f, 0f, false, false, 18f, 9.6f)
                arcTo(5.5f, 5.5f, 0f, false, false, 7.3f, 8.3f)
                arcTo(4f, 4f, 0f, false, false, 5.5f, 16f)
            }
        }
    }

    val HardDrive: ImageVector by lazy {
        lucideIcon("VelichamHardDrive") {
            strokePath {
                moveTo(4f, 14f)
                horizontalLineTo(20f)
                moveTo(5.45f, 5.11f)
                lineTo(2.5f, 11.5f)
                curveTo(2.18f, 12.18f, 2f, 12.92f, 2f, 13.68f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 4f, 20f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 22f, 18f)
                verticalLineTo(13.68f)
                curveTo(22f, 12.92f, 21.82f, 12.18f, 21.5f, 11.5f)
                lineTo(18.55f, 5.11f)
                arcTo(2f, 2f, 0f, false, false, 16.73f, 4f)
                horizontalLineTo(7.27f)
                arcTo(2f, 2f, 0f, false, false, 5.45f, 5.11f)
                close()
                moveTo(7f, 17f)
                horizontalLineTo(7.05f)
                moveTo(11f, 17f)
                horizontalLineTo(11.05f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        lucideIcon("VelichamTrash") {
            strokePath {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                moveTo(9f, 6f)
                verticalLineTo(4f)
                arcTo(1f, 1f, 0f, false, true, 10f, 3f)
                horizontalLineTo(14f)
                arcTo(1f, 1f, 0f, false, true, 15f, 4f)
                verticalLineTo(6f)
                moveTo(6f, 6f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, false, 8f, 21f)
                horizontalLineTo(16f)
                arcTo(2f, 2f, 0f, false, false, 18f, 19f)
                verticalLineTo(6f)
                moveTo(10f, 11f)
                verticalLineTo(17f)
                moveTo(14f, 11f)
                verticalLineTo(17f)
            }
        }
    }

    val RefreshCcw: ImageVector by lazy {
        lucideIcon("VelichamRefreshCcw") {
            strokePath {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, false, true, 18.36f, 5.64f)
                lineTo(21f, 8f)
                moveTo(21f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(16f)
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, false, true, 5.64f, 18.36f)
                lineTo(3f, 16f)
                moveTo(3f, 21f)
                verticalLineTo(16f)
                horizontalLineTo(8f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        lucideIcon("VelichamSparkles") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(13.8f, 8.2f)
                lineTo(19f, 10f)
                lineTo(13.8f, 11.8f)
                lineTo(12f, 17f)
                lineTo(10.2f, 11.8f)
                lineTo(5f, 10f)
                lineTo(10.2f, 8.2f)
                close()
                moveTo(19f, 16f)
                verticalLineTo(20f)
                moveTo(17f, 18f)
                horizontalLineTo(21f)
            }
        }
    }

    val Volume2: ImageVector by lazy {
        lucideIcon("VelichamVolume2") {
            strokePath {
                moveTo(11f, 5f)
                lineTo(6f, 9f)
                horizontalLineTo(2f)
                verticalLineTo(15f)
                horizontalLineTo(6f)
                lineTo(11f, 19f)
                close()
                moveTo(15.54f, 8.46f)
                arcTo(5f, 5f, 0f, false, true, 15.54f, 15.54f)
                moveTo(18.36f, 5.64f)
                arcTo(9f, 9f, 0f, false, true, 18.36f, 18.36f)
            }
        }
    }

    val VolumeX: ImageVector by lazy {
        lucideIcon("VelichamVolumeX") {
            strokePath {
                moveTo(11f, 5f)
                lineTo(6f, 9f)
                horizontalLineTo(2f)
                verticalLineTo(15f)
                horizontalLineTo(6f)
                lineTo(11f, 19f)
                close()
                moveTo(22f, 9f)
                lineTo(16f, 15f)
                moveTo(16f, 9f)
                lineTo(22f, 15f)
            }
        }
    }

    val StopSquare: ImageVector by lazy {
        lucideIcon("VelichamStopSquare") {
            strokePath {
                moveTo(6f, 6f)
                horizontalLineTo(18f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        lucideIcon("VelichamShieldCheck") {
            strokePath {
                moveTo(12f, 2.5f)
                lineTo(19f, 5.5f)
                verticalLineTo(11.5f)
                curveTo(19f, 16.2f, 16f, 20f, 12f, 21.5f)
                curveTo(8f, 20f, 5f, 16.2f, 5f, 11.5f)
                verticalLineTo(5.5f)
                close()
                moveTo(9f, 12f)
                lineTo(11f, 14f)
                lineTo(15.5f, 9.5f)
            }
        }
    }

    val Battery: ImageVector by lazy {
        lucideIcon("VelichamBattery") {
            strokePath {
                moveTo(4f, 7f)
                horizontalLineTo(17f)
                arcTo(2f, 2f, 0f, false, true, 19f, 9f)
                verticalLineTo(15f)
                arcTo(2f, 2f, 0f, false, true, 17f, 17f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 15f)
                verticalLineTo(9f)
                arcTo(2f, 2f, 0f, false, true, 4f, 7f)
                close()
                moveTo(22f, 10.5f)
                verticalLineTo(13.5f)
                moveTo(11.5f, 9.5f)
                lineTo(9.5f, 12f)
                horizontalLineTo(12.5f)
                lineTo(10.5f, 14.5f)
            }
        }
    }

    val BellRing: ImageVector by lazy {
        lucideIcon("VelichamBellRing") {
            strokePath {
                moveTo(6f, 8f)
                arcTo(6f, 6f, 0f, false, true, 18f, 8f)
                curveTo(18f, 12f, 19.5f, 14f, 20.5f, 15f)
                horizontalLineTo(3.5f)
                curveTo(4.5f, 14f, 6f, 12f, 6f, 8f)
                moveTo(10.3f, 20f)
                arcTo(1.94f, 1.94f, 0f, false, false, 13.7f, 20f)
                moveTo(4f, 3.5f)
                curveTo(2.6f, 5f, 2f, 6.8f, 2f, 8.5f)
                moveTo(20f, 3.5f)
                curveTo(21.4f, 5f, 22f, 6.8f, 22f, 8.5f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        lucideIcon("VelichamRepeat") {
            strokePath {
                moveTo(17f, 2f)
                lineTo(21f, 6f)
                lineTo(17f, 10f)
                moveTo(3f, 11f)
                verticalLineTo(9f)
                arcTo(4f, 4f, 0f, false, true, 7f, 5f)
                horizontalLineTo(21f)
                moveTo(7f, 22f)
                lineTo(3f, 18f)
                lineTo(7f, 14f)
                moveTo(21f, 13f)
                verticalLineTo(15f)
                arcTo(4f, 4f, 0f, false, true, 17f, 19f)
                horizontalLineTo(3f)
            }
        }
    }

    val RepeatOne: ImageVector by lazy {
        lucideIcon("VelichamRepeatOne") {
            strokePath {
                moveTo(17f, 2f)
                lineTo(21f, 6f)
                lineTo(17f, 10f)
                moveTo(3f, 11f)
                verticalLineTo(9f)
                arcTo(4f, 4f, 0f, false, true, 7f, 5f)
                horizontalLineTo(21f)
                moveTo(7f, 22f)
                lineTo(3f, 18f)
                lineTo(7f, 14f)
                moveTo(21f, 13f)
                verticalLineTo(15f)
                arcTo(4f, 4f, 0f, false, true, 17f, 19f)
                horizontalLineTo(3f)
                moveTo(11f, 10f)
                lineTo(12.5f, 9f)
                verticalLineTo(15f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        lucideIcon("VelichamCopy") {
            strokePath {
                moveTo(10f, 8f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, true, 20f, 10f)
                verticalLineTo(18f)
                arcTo(2f, 2f, 0f, false, true, 18f, 20f)
                horizontalLineTo(10f)
                arcTo(2f, 2f, 0f, false, true, 8f, 18f)
                verticalLineTo(10f)
                arcTo(2f, 2f, 0f, false, true, 10f, 8f)
                close()
                moveTo(16f, 8f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 14f, 4f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 6f)
                verticalLineTo(14f)
                arcTo(2f, 2f, 0f, false, false, 6f, 16f)
                horizontalLineTo(8f)
            }
        }
    }

    val Info: ImageVector by lazy {
        lucideIcon("VelichamInfo") {
            strokePath {
                moveTo(21f, 12f)
                arcTo(9f, 9f, 0f, true, true, 3f, 12f)
                arcTo(9f, 9f, 0f, true, true, 21f, 12f)
                close()
                moveTo(12f, 16f)
                verticalLineTo(12f)
                moveTo(12f, 8f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val AlertTriangle: ImageVector by lazy {
        lucideIcon("VelichamAlertTriangle") {
            strokePath {
                moveTo(10.29f, 3.86f)
                lineTo(1.82f, 18f)
                arcTo(2f, 2f, 0f, false, false, 3.53f, 21f)
                horizontalLineTo(20.47f)
                arcTo(2f, 2f, 0f, false, false, 22.18f, 18f)
                lineTo(13.71f, 3.86f)
                arcTo(2f, 2f, 0f, false, false, 10.29f, 3.86f)
                close()
                moveTo(12f, 9f)
                verticalLineTo(13f)
                moveTo(12f, 17f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val Droplets: ImageVector by lazy {
        lucideIcon("VelichamDroplets") {
            strokePath {
                moveTo(7f, 16.3f)
                curveTo(7f, 18.89f, 9.24f, 21f, 12f, 21f)
                curveTo(14.76f, 21f, 17f, 18.89f, 17f, 16.3f)
                curveTo(17f, 13.4f, 12f, 7f, 12f, 7f)
                curveTo(12f, 7f, 7f, 13.4f, 7f, 16.3f)
                close()
                moveTo(10.5f, 16.5f)
                curveTo(10.5f, 17.6f, 11.2f, 18.3f, 12f, 18.3f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        lucideIcon("VelichamLock") {
            strokePath {
                moveTo(5f, 11f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 13f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 20f)
                verticalLineTo(13f)
                arcTo(2f, 2f, 0f, false, true, 5f, 11f)
                close()
                moveTo(7f, 11f)
                verticalLineTo(7f)
                arcTo(5f, 5f, 0f, false, true, 17f, 7f)
                verticalLineTo(11f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        lucideIcon("VelichamEdit") {
            strokePath {
                moveTo(12f, 20f)
                horizontalLineTo(21f)
                moveTo(16.5f, 3.5f)
                arcTo(2.121f, 2.121f, 0f, false, true, 19.5f, 6.5f)
                lineTo(7f, 19f)
                lineTo(3f, 20f)
                lineTo(4f, 16f)
                close()
            }
        }
    }

    val Plus: ImageVector by lazy {
        lucideIcon("VelichamPlus") {
            strokePath {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Minus: ImageVector by lazy {
        lucideIcon("VelichamMinus") {
            strokePath {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val RotateCcw: ImageVector by lazy {
        lucideIcon("VelichamRotateCcw") {
            strokePath {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, true, false, 9f, 3.5f)
                lineTo(4f, 6f)
                moveTo(4f, 2f)
                verticalLineTo(6f)
                horizontalLineTo(8f)
            }
        }
    }

    val Heart: ImageVector by lazy {
        lucideIcon("VelichamHeart") {
            strokePath {
                moveTo(19f, 14f)
                curveTo(20.49f, 12.54f, 22f, 10.79f, 22f, 8.5f)
                arcTo(5.5f, 5.5f, 0f, false, false, 16.5f, 3f)
                curveTo(14.74f, 3f, 13.5f, 3.5f, 12f, 5f)
                curveTo(10.5f, 3.5f, 9.26f, 3f, 7.5f, 3f)
                arcTo(5.5f, 5.5f, 0f, false, false, 2f, 8.5f)
                curveTo(2f, 10.8f, 3.5f, 12.55f, 5f, 14f)
                lineTo(12f, 21f)
                close()
            }
        }
    }

    val HeartFilled: ImageVector by lazy {
        lucideIcon("VelichamHeartFilled") {
            strokePath(fillAlpha = 0.9f) {
                moveTo(19f, 14f)
                curveTo(20.49f, 12.54f, 22f, 10.79f, 22f, 8.5f)
                arcTo(5.5f, 5.5f, 0f, false, false, 16.5f, 3f)
                curveTo(14.74f, 3f, 13.5f, 3.5f, 12f, 5f)
                curveTo(10.5f, 3.5f, 9.26f, 3f, 7.5f, 3f)
                arcTo(5.5f, 5.5f, 0f, false, false, 2f, 8.5f)
                curveTo(2f, 10.8f, 3.5f, 12.55f, 5f, 14f)
                lineTo(12f, 21f)
                close()
            }
        }
    }

    val Share: ImageVector by lazy {
        lucideIcon("VelichamShare") {
            strokePath {
                moveTo(18f, 5f)
                arcTo(3f, 3f, 0f, true, true, 12f, 5f)
                arcTo(3f, 3f, 0f, true, true, 18f, 5f)
                moveTo(9f, 12f)
                arcTo(3f, 3f, 0f, true, true, 3f, 12f)
                arcTo(3f, 3f, 0f, true, true, 9f, 12f)
                moveTo(18f, 19f)
                arcTo(3f, 3f, 0f, true, true, 12f, 19f)
                arcTo(3f, 3f, 0f, true, true, 18f, 19f)
                moveTo(8.59f, 13.51f)
                lineTo(15.42f, 17.49f)
                moveTo(15.41f, 6.51f)
                lineTo(8.59f, 10.49f)
            }
        }
    }

    val LayoutGrid: ImageVector by lazy {
        lucideIcon("VelichamLayoutGrid") {
            strokePath {
                moveTo(4f, 4f)
                horizontalLineTo(10f)
                verticalLineTo(10f)
                horizontalLineTo(4f)
                close()
                moveTo(14f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10f)
                horizontalLineTo(14f)
                close()
                moveTo(14f, 14f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(14f)
                close()
                moveTo(4f, 14f)
                horizontalLineTo(10f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
            }
        }
    }

    val MoonStar: ImageVector by lazy {
        lucideIcon("VelichamMoonStar") {
            strokePath {
                moveTo(20.5f, 14.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 3.5f)
                arcTo(6.5f, 6.5f, 0f, false, false, 20.5f, 14.5f)
                close()
                moveTo(18f, 4f)
                verticalLineTo(8f)
                moveTo(16f, 6f)
                horizontalLineTo(20f)
            }
        }
    }

    val FileText: ImageVector by lazy {
        lucideIcon("VelichamFileText") {
            strokePath {
                moveTo(14f, 2f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, false, 4f, 4f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 6f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(8f)
                close()
                moveTo(14f, 2f)
                verticalLineTo(8f)
                horizontalLineTo(20f)
                moveTo(8f, 13f)
                horizontalLineTo(16f)
                moveTo(8f, 17f)
                horizontalLineTo(14f)
            }
        }
    }

    val Image: ImageVector by lazy {
        lucideIcon("VelichamImage") {
            strokePath {
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 5f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 5f, 3f)
                close()
                moveTo(10.5f, 9f)
                arcTo(1.5f, 1.5f, 0f, true, true, 7.5f, 9f)
                arcTo(1.5f, 1.5f, 0f, true, true, 10.5f, 9f)
                close()
                moveTo(21f, 15f)
                lineTo(16f, 10f)
                lineTo(5f, 21f)
            }
        }
    }
}

