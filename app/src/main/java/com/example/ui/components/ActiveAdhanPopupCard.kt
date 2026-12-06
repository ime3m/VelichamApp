package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.PrayerName
import com.example.notifications.ActiveAdhanPlayback
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.WarmGoldBright

/**
 * Compact, emerald-and-gold in-app pop-up rendered over the current screen whenever
 * an Adhan playback session is active and has not been dismissed for the current session.
 * Driven strictly by [ActiveAdhanPlayback] from [com.example.notifications.AdhanPlaybackService].
 */
@Composable
fun ActiveAdhanPopupOverlay(
    activePlayback: ActiveAdhanPlayback?,
    onStopAdhan: () -> Unit,
    onKeepListening: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVisible = activePlayback != null && !activePlayback.isCardDismissed

    BackHandler(enabled = isVisible) {
        onKeepListening()
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = fadeOut(animationSpec = tween(durationMillis = 160)),
        modifier = modifier.fillMaxSize()
    ) {
        val playback = activePlayback ?: return@AnimatedVisibility

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("active_adhan_popup_overlay"),
            contentAlignment = Alignment.TopCenter
        ) {
            // Separate sibling backdrop scrim so child text semantics inside the card never merge into the scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF04140F).copy(alpha = 0.42f))
                    .pointerInput(onKeepListening) {
                        detectTapGestures { onKeepListening() }
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .animateEnterExit(
                        enter = slideInVertically(
                            initialOffsetY = { -it / 3 },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(durationMillis = 200)
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { -it / 4 },
                            animationSpec = tween(durationMillis = 150)
                        ) + scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(durationMillis = 150)
                        )
                    ),
                contentAlignment = Alignment.TopCenter
            ) {
                ActiveAdhanPopupCard(
                    playback = playback,
                    onStopAdhan = onStopAdhan,
                    onKeepListening = onKeepListening
                )
            }
        }
    }
}

@Composable
fun ActiveAdhanPopupCard(
    playback: ActiveAdhanPlayback,
    onStopAdhan: () -> Unit,
    onKeepListening: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prayerLabel = localizedAdhanPrayerName(playback.prayer)
    val prayerIcon = adhanPrayerIcon(playback.prayer)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, WarmGoldBright.copy(alpha = 0.52f)),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.45f)
            )
            .pointerInput(Unit) {
                detectTapGestures { /* Consume taps on the card so the backdrop scrim does not dismiss it */ }
            }
            .testTag("active_adhan_popup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            DeepEmeraldDark,
                            DeepEmerald,
                            Color(0xFF0E4938)
                        )
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Prayer icon emblem matching VELICHAM's prayer icons and warm-gold accent
                Surface(
                    shape = CircleShape,
                    color = WarmGoldBright.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, WarmGoldBright.copy(alpha = 0.44f)),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = prayerIcon,
                            contentDescription = prayerLabel,
                            tint = WarmGoldBright,
                            modifier = Modifier
                                .size(26.dp)
                                .testTag("active_adhan_prayer_icon")
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Volume2,
                            contentDescription = null,
                            tint = WarmGoldBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.adhan_popup_playing_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp,
                            color = WarmGoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("active_adhan_status_label")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = prayerLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = CreamWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("active_adhan_prayer_name")
                        )
                        if (playback.scheduledTimeText.isNotBlank()) {
                            Text(
                                text = playback.scheduledTimeText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = WarmGoldBright,
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .testTag("active_adhan_time_text")
                            )
                        }
                    }

                    Text(
                        text = playback.sound.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamWhite.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("active_adhan_reciter_text")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onStopAdhan,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmGoldBright,
                        contentColor = DeepEmeraldDark
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("active_adhan_stop_button")
                ) {
                    Icon(
                        imageVector = VelichamIcons.StopSquare,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_stop_adhan),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onKeepListening,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CreamWhite.copy(alpha = 0.34f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CreamWhite.copy(alpha = 0.08f),
                        contentColor = CreamWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("active_adhan_keep_listening_button")
                ) {
                    Text(
                        text = stringResource(R.string.adhan_action_keep_listening),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun localizedAdhanPrayerName(prayer: PrayerName): String = when (prayer) {
    PrayerName.FAJR -> stringResource(R.string.prayer_fajr)
    PrayerName.DHUHR -> stringResource(R.string.prayer_dhuhr)
    PrayerName.ASR -> stringResource(R.string.prayer_asr)
    PrayerName.MAGHRIB -> stringResource(R.string.prayer_maghrib)
    PrayerName.ISHA -> stringResource(R.string.prayer_isha)
}

private fun adhanPrayerIcon(prayer: PrayerName): ImageVector = when (prayer) {
    PrayerName.FAJR -> VelichamIcons.Sunrise
    PrayerName.DHUHR -> VelichamIcons.Sun
    PrayerName.ASR -> VelichamIcons.SunAfternoon
    PrayerName.MAGHRIB -> VelichamIcons.Sunset
    PrayerName.ISHA -> VelichamIcons.Moon
}

/**
 * Subtle, tap-to-reopen "Adhan playing" pill surfaced across top-level tabs only after
 * the user taps "Keep listening" while an Adhan session is still active. Tapping it
 * reopens the Active Adhan card without restarting audio or pulling down the notification shade.
 */
@Composable
fun AnimatedActiveAdhanStatusPill(
    activePlayback: ActiveAdhanPlayback?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pillTestTag: String = "active_adhan_status_pill",
    textTestTag: String = "active_adhan_status_pill_text"
) {
    val dismissedPlayback = activePlayback?.takeIf { it.isCardDismissed }
    AnimatedVisibility(
        visible = dismissedPlayback != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        dismissedPlayback?.let { playback ->
            ActiveAdhanStatusPill(
                playback = playback,
                onClick = onClick,
                pillTestTag = pillTestTag,
                textTestTag = textTestTag
            )
        }
    }
}

@Composable
fun ActiveAdhanStatusPill(
    playback: ActiveAdhanPlayback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pillTestTag: String = "active_adhan_status_pill",
    textTestTag: String = "active_adhan_status_pill_text"
) {
    val prayerLabel = localizedAdhanPrayerName(playback.prayer)
    val playingLabel = stringResource(R.string.adhan_popup_playing_label)
    val stopLabel = stringResource(R.string.action_stop_adhan)
    val pillSummary = buildString {
        append(playingLabel)
        append(" · ")
        append(prayerLabel)
        if (playback.scheduledTimeText.isNotBlank()) {
            append(" ")
            append(playback.scheduledTimeText)
        }
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = DeepEmeraldDark,
        border = BorderStroke(1.dp, WarmGoldBright.copy(alpha = 0.45f)),
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(999.dp),
                ambientColor = DeepEmeraldDark.copy(alpha = 0.16f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.22f)
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "$pillSummary. $stopLabel"
            }
            .testTag(pillTestTag)
    ) {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(WarmGoldBright)
            )
            Icon(
                imageVector = VelichamIcons.Volume2,
                contentDescription = null,
                tint = WarmGoldBright,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = pillSummary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = CreamWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(textTestTag)
            )
            Icon(
                imageVector = VelichamIcons.ChevronRight,
                contentDescription = null,
                tint = WarmGoldBright.copy(alpha = 0.85f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
