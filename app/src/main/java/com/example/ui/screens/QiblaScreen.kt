package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.qibla.CompassAccuracyLevel
import com.example.data.qibla.CompassSensorState
import com.example.data.qibla.QiblaCompassController
import com.example.data.qibla.QiblaMath
import com.example.domain.model.LocationSource
import com.example.domain.model.UserLocation
import com.example.ui.LocationLoadState
import com.example.ui.VelichamUiState
import com.example.ui.components.AnimatedActiveAdhanStatusPill
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class NorthReferenceMode(val label: String) {
    TRUE_NORTH("True North"),
    MAGNETIC_NORTH("Magnetic North")
}

@Composable
fun QiblaScreen(
    uiState: VelichamUiState,
    onOpenLocationPicker: () -> Unit,
    onRequestGps: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onReopenActiveAdhan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val compassController = remember(context) { QiblaCompassController(context) }
    val sensorState by compassController.state.collectAsStateWithLifecycle()

    val location = uiState.preferences.location
    val trueBearing = uiState.qiblaBearingDegrees
    val distanceKm = uiState.kaabaDistanceKm

    var northMode by remember { mutableStateOf(NorthReferenceMode.TRUE_NORTH) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, compassController) {
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            compassController.start()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> compassController.start()
                Lifecycle.Event.ON_PAUSE -> compassController.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            compassController.stop()
        }
    }

    LaunchedEffect(location?.latitude, location?.longitude) {
        if (location != null) {
            compassController.updateLocation(location.latitude, location.longitude)
        }
    }

    val activeBearingDeg: Double? = remember(trueBearing, northMode, sensorState.magneticDeclinationDegrees) {
        trueBearing?.let { tb ->
            if (northMode == NorthReferenceMode.TRUE_NORTH) {
                tb
            } else {
                QiblaMath.normalizeDegrees(tb.toFloat() - sensorState.magneticDeclinationDegrees).toDouble()
            }
        }
    }

    val activeHeadingDeg: Float? = remember(northMode, sensorState.trueAzimuthDegrees, sensorState.magneticAzimuthDegrees) {
        if (northMode == NorthReferenceMode.TRUE_NORTH) {
            sensorState.trueAzimuthDegrees
        } else {
            sensorState.magneticAzimuthDegrees
        }
    }

    val turnDeltaDeg: Float? = remember(activeBearingDeg, activeHeadingDeg) {
        if (activeBearingDeg != null && activeHeadingDeg != null) {
            QiblaMath.shortestAngleDelta(activeHeadingDeg, activeBearingDeg.toFloat())
        } else {
            null
        }
    }
    val isAligned = turnDeltaDeg != null && abs(turnDeltaDeg) <= 3.0f

    var wasAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = isAligned
    }

    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("qibla_screen"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            QiblaHeader(
                location = location,
                isDetectingGps = uiState.locationLoadState is LocationLoadState.DetectingGps,
                onOpenLocationPicker = onOpenLocationPicker,
                onRequestGps = onRequestGps
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                AnimatedActiveAdhanStatusPill(
                    activePlayback = uiState.activeAdhanPlayback,
                    onClick = onReopenActiveAdhan,
                    pillTestTag = "qibla_active_adhan_pill",
                    textTestTag = "qibla_active_adhan_pill_text",
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            AnimatedVisibility(
                visible = uiState.locationLoadState is LocationLoadState.Error || uiState.permissionDeniedRecently,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    QiblaLocationNoticeBanner(
                        errorMessage = (uiState.locationLoadState as? LocationLoadState.Error)?.message,
                        permissionDenied = uiState.permissionDeniedRecently,
                        permissionPermanentlyDenied = uiState.permissionDeniedPermanently,
                        onRetryGps = onRequestGps,
                        onOpenSettings = onOpenAppSettings,
                        onSelectCity = onOpenLocationPicker,
                        onDismiss = onDismissError
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (location == null || trueBearing == null || activeBearingDeg == null) {
                QiblaLocationRequiredCard(
                    isDetectingGps = uiState.locationLoadState is LocationLoadState.DetectingGps,
                    onRequestGps = onRequestGps,
                    onOpenLocationPicker = onOpenLocationPicker
                )
            } else {
                // North reference mode toggle (True North vs Magnetic North)
                NorthReferenceSegmentedBar(
                    selected = northMode,
                    onSelect = { northMode = it },
                    declinationDegrees = sensorState.magneticDeclinationDegrees
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Sensor unavailability or calibration guidance banner
                if (!sensorState.hasCompassSensor) {
                    CompassSensorUnavailableBanner()
                    Spacer(modifier = Modifier.height(14.dp))
                } else if (sensorState.needsCalibration) {
                    CalibrationAlertBanner(
                        accuracyLevel = sensorState.accuracyLevel,
                        onOpenGuide = { showCalibrationDialog = true }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Main Compass Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 8.dp,
                            shape = cardShape,
                            ambientColor = DeepEmeraldDark.copy(alpha = 0.08f),
                            spotColor = DeepEmeraldDark.copy(alpha = 0.12f)
                        ),
                    shape = cardShape,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = location.formattedLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = String.format(
                                        Locale.ENGLISH,
                                        "%.3f°, %.3f° · %s",
                                        location.latitude,
                                        location.longitude,
                                        location.source.label
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (sensorState.hasCompassSensor) {
                                AccuracyStatusPill(
                                    accuracyLevel = sensorState.accuracyLevel,
                                    onClick = { showCalibrationDialog = true }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        InteractiveQiblaCompassDial(
                            hasCompassSensor = sensorState.hasCompassSensor,
                            activeHeadingDegrees = activeHeadingDeg,
                            activeQiblaBearingDegrees = activeBearingDeg,
                            northReferenceMode = northMode,
                            declinationDegrees = sensorState.magneticDeclinationDegrees,
                            isAligned = isAligned
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        AlignmentGuidancePill(
                            hasCompassSensor = sensorState.hasCompassSensor,
                            activeQiblaBearing = activeBearingDeg,
                            turnDeltaDegrees = turnDeltaDeg,
                            isAligned = isAligned,
                            northReferenceMode = northMode
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Telemetry grid: Bearing & Distance to Kaaba
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QiblaTelemetryCard(
                        title = "Qibla Bearing",
                        value = "${String.format(Locale.ENGLISH, "%.1f", trueBearing)}° ${QiblaMath.cardinalDirection(trueBearing)}",
                        subtitle = if (northMode == NorthReferenceMode.TRUE_NORTH) {
                            "True North (${String.format(Locale.ENGLISH, "%.1f", QiblaMath.normalizeDegrees(trueBearing.toFloat() - sensorState.magneticDeclinationDegrees))}° Mag)"
                        } else {
                            "Magnetic (${String.format(Locale.ENGLISH, "%.1f", trueBearing)}° True)"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    QiblaTelemetryCard(
                        title = "Distance to Kaaba",
                        value = formatDistanceKm(distanceKm ?: 0.0),
                        subtitle = formatDistanceMiles(distanceKm ?: 0.0),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Heading & Declination details card
                QiblaMagneticDetailsCard(
                    sensorState = sensorState,
                    northMode = northMode,
                    activeHeadingDeg = activeHeadingDeg,
                    onOpenCalibrationGuide = { showCalibrationDialog = true }
                )
            }

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(LocalBottomNavOverlayHeight.current + 16.dp)
            )
        }
    }

    if (showCalibrationDialog) {
        CalibrationGuideDialog(
            sensorState = sensorState,
            onDismiss = { showCalibrationDialog = false }
        )
    }
}

@Composable
private fun QiblaHeader(
    location: UserLocation?,
    isDetectingGps: Boolean,
    onOpenLocationPicker: () -> Unit,
    onRequestGps: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Qibla Compass",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenLocationPicker)
                    .testTag("qibla_location_selector")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (location?.source == LocationSource.GPS) {
                            VelichamIcons.LocateFixed
                        } else {
                            VelichamIcons.MapPin
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = location?.formattedLabel ?: "Select city",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronDown,
                        contentDescription = "Change city",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        IconButton(
            onClick = onRequestGps,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .testTag("qibla_gps_button")
        ) {
            if (isDetectingGps) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = VelichamIcons.LocateFixed,
                    contentDescription = "Detect current GPS location",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun NorthReferenceSegmentedBar(
    selected: NorthReferenceMode,
    onSelect: (NorthReferenceMode) -> Unit,
    declinationDegrees: Float
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NorthReferenceMode.entries.forEach { mode ->
                    val isSelected = selected == mode
                    val shape = RoundedCornerShape(13.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(
                                if (isSelected) {
                                    Brush.horizontalGradient(listOf(DeepEmerald, EmeraldContainer))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .clickable { onSelect(mode) }
                            .padding(vertical = 10.dp)
                            .testTag("qibla_north_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) CreamWhite else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (selected == NorthReferenceMode.TRUE_NORTH) {
                    "True North uses geographic North (corrected by ${QiblaCompassController.formatDeclination(declinationDegrees)} magnetic declination)"
                } else {
                    "Magnetic North aligns directly to Earth's local magnetic field (${QiblaCompassController.formatDeclination(declinationDegrees)} offset from True North)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun InteractiveQiblaCompassDial(
    hasCompassSensor: Boolean,
    activeHeadingDegrees: Float?,
    activeQiblaBearingDegrees: Double,
    northReferenceMode: NorthReferenceMode,
    declinationDegrees: Float,
    isAligned: Boolean
) {
    // Track continuous dial angle to avoid 359 <-> 0 wrap jumps
    var continuousTargetDialDeg by remember { mutableFloatStateOf(0f) }
    var lastNormalizedDialDeg by remember { mutableFloatStateOf(0f) }

    val desiredDialDeg = if (hasCompassSensor && activeHeadingDegrees != null) {
        QiblaMath.normalizeDegrees(-activeHeadingDegrees)
    } else {
        0f
    }

    LaunchedEffect(desiredDialDeg) {
        val delta = QiblaMath.shortestAngleDelta(lastNormalizedDialDeg, desiredDialDeg)
        continuousTargetDialDeg += delta
        lastNormalizedDialDeg = desiredDialDeg
    }

    val animatedDialRotation by animateFloatAsState(
        targetValue = continuousTargetDialDeg,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "qibla_dial_rotation"
    )

    val emerald = DeepEmerald
    val emeraldDark = DeepEmeraldDark
    val gold = WarmGold
    val goldBright = WarmGoldBright
    val secondaryNorthOffset = if (northReferenceMode == NorthReferenceMode.TRUE_NORTH) {
        declinationDegrees
    } else {
        -declinationDegrees
    }

    Box(
        modifier = Modifier
            .size(264.dp)
            .testTag("qibla_compass_dial"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Alignment ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isAligned) goldBright.copy(alpha = 0.34f) else gold.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Fixed top device heading lubber indicator (12 o'clock)
            if (hasCompassSensor) {
                val lubberPath = Path().apply {
                    moveTo(center.x, 4.dp.toPx())
                    lineTo(center.x - 6.dp.toPx(), 13.dp.toPx())
                    lineTo(center.x + 6.dp.toPx(), 13.dp.toPx())
                    close()
                }
                drawPath(
                    path = lubberPath,
                    color = if (isAligned) goldBright else emerald
                )
            }

            val dialRadius = radius * 0.87f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(emerald, emeraldDark),
                    center = center,
                    radius = dialRadius
                ),
                radius = dialRadius,
                center = center
            )

            // Outer bezel ring
            drawCircle(
                color = if (isAligned) goldBright else gold.copy(alpha = 0.55f),
                radius = dialRadius - 2.dp.toPx(),
                center = center,
                style = Stroke(width = if (isAligned) 3.dp.toPx() else 1.5.dp.toPx())
            )
            // Inner concentric guide ring
            drawCircle(
                color = goldBright.copy(alpha = 0.22f),
                radius = dialRadius * 0.68f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Rotating compass ring (North = 0 on ring)
            rotate(degrees = animatedDialRotation, pivot = center) {
                for (deg in 0 until 360 step 10) {
                    rotate(degrees = deg.toFloat(), pivot = center) {
                        val isCardinal = deg % 90 == 0
                        val isMajor = deg % 30 == 0
                        val tickColor = when {
                            deg == 0 -> goldBright
                            isCardinal -> CreamWhite.copy(alpha = 0.90f)
                            isMajor -> CreamWhite.copy(alpha = 0.45f)
                            else -> CreamWhite.copy(alpha = 0.18f)
                        }
                        val tickLength = when {
                            isCardinal -> 14.dp.toPx()
                            isMajor -> 9.dp.toPx()
                            else -> 5.dp.toPx()
                        }
                        drawLine(
                            color = tickColor,
                            start = Offset(center.x, center.y - dialRadius + 6.dp.toPx()),
                            end = Offset(center.x, center.y - dialRadius + 6.dp.toPx() + tickLength),
                            strokeWidth = if (isCardinal) 2.4.dp.toPx() else 1.1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Secondary North reference marker (shows Magnetic North when in True North mode, or vice versa)
                if (abs(secondaryNorthOffset) >= 0.4f) {
                    rotate(degrees = secondaryNorthOffset, pivot = center) {
                        drawLine(
                            color = Color(0xFF8CD3B0).copy(alpha = 0.85f),
                            start = Offset(center.x, center.y - dialRadius + 4.dp.toPx()),
                            end = Offset(center.x, center.y - dialRadius + 24.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Primary North marker arrow at 0°
                val northArrow = Path().apply {
                    moveTo(center.x, center.y - dialRadius + 2.dp.toPx())
                    lineTo(center.x - 5.dp.toPx(), center.y - dialRadius + 13.dp.toPx())
                    lineTo(center.x + 5.dp.toPx(), center.y - dialRadius + 13.dp.toPx())
                    close()
                }
                drawPath(path = northArrow, color = goldBright)

                // Golden Qibla pointer + stylized Kaaba icon along activeQiblaBearingDegrees
                rotate(degrees = activeQiblaBearingDegrees.toFloat(), pivot = center) {
                    // Pointer beam
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(goldBright, gold.copy(alpha = 0.2f)),
                            startY = center.y - dialRadius * 0.72f,
                            endY = center.y
                        ),
                        start = Offset(center.x, center.y - dialRadius * 0.72f),
                        end = Offset(center.x, center.y),
                        strokeWidth = 3.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Kaaba badge near rim
                    val kaabaCenterY = center.y - dialRadius * 0.76f
                    val boxSize = 19.dp.toPx()
                    drawCircle(
                        color = if (isAligned) goldBright else gold,
                        radius = 14.dp.toPx(),
                        center = Offset(center.x, kaabaCenterY)
                    )
                    drawRoundRect(
                        color = Color(0xFF131815),
                        topLeft = Offset(center.x - boxSize / 2f, kaabaCenterY - boxSize / 2f),
                        size = Size(boxSize, boxSize),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    // Golden Kiswah band on Kaaba icon
                    drawRect(
                        color = goldBright,
                        topLeft = Offset(center.x - boxSize / 2f, kaabaCenterY - boxSize * 0.18f),
                        size = Size(boxSize, 2.4.dp.toPx())
                    )
                }

                // Center hub
                drawCircle(
                    color = CreamWhite,
                    radius = 5.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = emeraldDark,
                    radius = 2.2.dp.toPx(),
                    center = center
                )
            }
        }

        // Cardinal letters positioned along rotated dial ring
        val ringRadOffset = 82.dp
        val cardinals = listOf(
            "N" to 0f,
            "E" to 90f,
            "S" to 180f,
            "W" to 270f
        )
        cardinals.forEach { (label, baseDeg) ->
            val angleRad = Math.toRadians((baseDeg + animatedDialRotation - 90f).toDouble())
            val dx = (cos(angleRad) * ringRadOffset.value).dp
            val dy = (sin(angleRad) * ringRadOffset.value).dp
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (label == "N") WarmGoldBright else CreamWhite.copy(alpha = 0.85f),
                modifier = Modifier.offset(x = dx, y = dy)
            )
        }
    }
}

@Composable
private fun AlignmentGuidancePill(
    hasCompassSensor: Boolean,
    activeQiblaBearing: Double,
    turnDeltaDegrees: Float?,
    isAligned: Boolean,
    northReferenceMode: NorthReferenceMode
) {
    val label = when {
        !hasCompassSensor -> {
            "Point ${activeQiblaBearing.roundToInt()}° ${QiblaMath.cardinalDirection(activeQiblaBearing)} (${northReferenceMode.label})"
        }
        turnDeltaDegrees == null -> {
            "Reading compass orientation..."
        }
        isAligned -> {
            "Facing Qibla · Aligned"
        }
        turnDeltaDegrees > 0f -> {
            "Turn right ${abs(turnDeltaDegrees).roundToInt()}° toward Qibla"
        }
        else -> {
            "Turn left ${abs(turnDeltaDegrees).roundToInt()}° toward Qibla"
        }
    }

    val containerColor = when {
        isAligned -> WarmGold.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    }
    val contentColor = when {
        isAligned -> DeepEmeraldDark
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = Modifier.testTag("qibla_alignment_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isAligned) VelichamIcons.CheckCircle else VelichamIcons.Compass,
                contentDescription = null,
                tint = if (isAligned) WarmGold else contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun QiblaTelemetryCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier.shadow(
            elevation = 4.dp,
            shape = shape,
            ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
        ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QiblaMagneticDetailsCard(
    sensorState: CompassSensorState,
    northMode: NorthReferenceMode,
    activeHeadingDeg: Float?,
    onOpenCalibrationGuide: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Compass Telemetry",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onOpenCalibrationGuide) {
                    Text("Calibration Tips")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Current Heading (${northMode.label})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (!sensorState.hasCompassSensor) {
                        "Sensor unavailable"
                    } else if (activeHeadingDeg == null) {
                        "Waiting..."
                    } else {
                        "${activeHeadingDeg.roundToInt()}° ${QiblaMath.cardinalDirection(activeHeadingDeg.toDouble())}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Magnetic Declination",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = QiblaCompassController.formatDeclination(sensorState.magneticDeclinationDegrees),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sensor Source",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        !sensorState.hasCompassSensor -> "None"
                        sensorState.usingRotationVector -> "Rotation Vector (Fused)"
                        else -> "Magnetometer + Accelerometer"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun AccuracyStatusPill(
    accuracyLevel: CompassAccuracyLevel,
    onClick: () -> Unit
) {
    val isWarning = accuracyLevel == CompassAccuracyLevel.LOW || accuracyLevel == CompassAccuracyLevel.UNRELIABLE
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isWarning) {
            WarmGold.copy(alpha = 0.2f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        },
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isWarning) VelichamIcons.AlertTriangle else VelichamIcons.CheckCircle,
                contentDescription = accuracyLevel.label,
                tint = if (isWarning) WarmGold else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = accuracyLevel.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CompassSensorUnavailableBanner() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("qibla_no_sensor_banner"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = VelichamIcons.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Compass Sensor Unavailable",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "This device does not have the required magnetometer or rotation sensor for live orientation. The diagram below displays the exact True North Qibla bearing for your location.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CalibrationAlertBanner(
    accuracyLevel: CompassAccuracyLevel,
    onOpenGuide: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenGuide)
            .testTag("qibla_calibration_banner"),
        shape = RoundedCornerShape(18.dp),
        color = WarmGold.copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = VelichamIcons.AlertTriangle,
                contentDescription = null,
                tint = WarmGold,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${accuracyLevel.label} · Calibration Needed",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Move your phone in a gentle figure-8 motion away from metal or magnetic cases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Guide",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CalibrationGuideDialog(
    sensorState: CompassSensorState,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Compass Calibration",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current accuracy: ${sensorState.accuracyLevel.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "1. Hold your phone flat and rotate your wrist in a smooth figure-8 (∞) pattern several times.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "2. Tilt the phone forward, backward, and side-to-side along all three axes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "3. Keep away from magnetic phone mounts, MagSafe wallets, laptops, and large metal frames.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun QiblaLocationRequiredCard(
    isDetectingGps: Boolean,
    onRequestGps: () -> Unit,
    onOpenLocationPicker: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 5.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VelichamIcons.Compass,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Location Required for Qibla",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Detect your location with GPS or choose your city to calculate the exact great-circle direction and distance to the Kaaba in Makkah.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onRequestGps,
                enabled = !isDetectingGps,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("qibla_empty_gps_button")
            ) {
                if (isDetectingGps) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = CreamWhite
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Detecting GPS...")
                } else {
                    Icon(
                        imageVector = VelichamIcons.LocateFixed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Detect My Location")
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenLocationPicker,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("qibla_empty_city_button")
            ) {
                Icon(
                    imageVector = VelichamIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select City Manually")
            }
        }
    }
}

@Composable
private fun QiblaLocationNoticeBanner(
    errorMessage: String?,
    permissionDenied: Boolean,
    permissionPermanentlyDenied: Boolean,
    onRetryGps: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectCity: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = if (permissionDenied) "Location permission needed" else "Location notice",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage ?: "Allow location permission for automatic Qibla calculation, or choose your city manually.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = if (permissionPermanentlyDenied) onOpenSettings else onRetryGps
                ) {
                    Text(if (permissionPermanentlyDenied) "App Settings" else "Retry GPS")
                }
                TextButton(onClick = onSelectCity) {
                    Text("Search City")
                }
                if (errorMessage != null) {
                    TextButton(onClick = onDismiss) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}

private fun formatDistanceKm(km: Double): String {
    val formatter = NumberFormat.getIntegerInstance(Locale.ENGLISH)
    return "${formatter.format(km.roundToInt())} km"
}

private fun formatDistanceMiles(km: Double): String {
    val miles = (km * 0.621371).roundToInt()
    val formatter = NumberFormat.getIntegerInstance(Locale.ENGLISH)
    return "${formatter.format(miles)} mi to Makkah"
}
