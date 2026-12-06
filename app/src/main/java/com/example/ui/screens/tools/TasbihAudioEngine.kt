package com.example.ui.screens.tools

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.view.SoundEffectConstants
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.TasbihSoundCue
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

enum class AcousticToneId(val cacheFileName: String) {
    WOODEN_BEAD("tasbih_wooden_bead_v2.wav"),
    CYCLE_COMPLETE_CHIME("tasbih_cycle_chime_v2.wav")
}

/**
 * 100% offline procedural PCM-16 synthesizer producing crisp, warm, low-latency wooden bead
 * and cycle-completion chime acoustic cues for Digital Tasbih.
 */
object TasbihSoundSynthesizer {
    const val SAMPLE_RATE_HZ: Int = 44_100

    fun createAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun resolveTapAcousticTone(cue: TasbihSoundCue): AcousticToneId? = when (cue) {
        TasbihSoundCue.OFF, TasbihSoundCue.SYSTEM_CLICK -> null
        TasbihSoundCue.WOODEN_BEAD -> AcousticToneId.WOODEN_BEAD
    }

    fun synthesizePcm16(tone: AcousticToneId): ShortArray = when (tone) {
        AcousticToneId.WOODEN_BEAD -> synthesizeWoodenBead()
        AcousticToneId.CYCLE_COMPLETE_CHIME -> synthesizeCycleCompleteChime()
    }

    /**
     * Encodes a mono 16-bit PCM waveform into a standard RIFF/WAVE byte array for SoundPool.
     */
    fun encodeWavPcm16(pcm: ShortArray, sampleRateHz: Int = SAMPLE_RATE_HZ): ByteArray {
        val dataSize = pcm.size * 2
        val byteRate = sampleRateHz * 2
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeAscii(text: String) {
            text.forEach { out.write(it.code) }
        }
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(36 + dataSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16) // PCM fmt chunk size
        writeShortLE(1) // PCM format
        writeShortLE(1) // Mono
        writeIntLE(sampleRateHz)
        writeIntLE(byteRate)
        writeShortLE(2) // Block align
        writeShortLE(16) // Bits per sample
        writeAscii("data")
        writeIntLE(dataSize)
        for (sample in pcm) {
            writeShortLE(sample.toInt())
        }
        return out.toByteArray()
    }

    private fun synthesizeWoodenBead(): ShortArray {
        val durationSec = 0.095
        val sampleCount = (SAMPLE_RATE_HZ * durationSec).roundToInt()
        return ShortArray(sampleCount) { i ->
            val t = i.toDouble() / SAMPLE_RATE_HZ
            val progress = (t / durationSec).coerceIn(0.0, 1.0)
            val tailFade = if (progress > 0.80) {
                0.5 * (1.0 + cos(PI * (progress - 0.80) / 0.20))
            } else {
                1.0
            }
            val attack = (t / 0.0014).coerceAtMost(1.0)
            val envBody = exp(-t / 0.0175)
            val envTap = exp(-t / 0.0045)
            val body = 0.58 * sin(2.0 * PI * 720.0 * t) +
                0.30 * sin(2.0 * PI * 1_310.0 * t) +
                0.15 * sin(2.0 * PI * 2_180.0 * t)
            val clickTransient = (0.34 * sin(2.0 * PI * 2_860.0 * t) +
                0.16 * sin(2.0 * PI * 4_120.0 * t)) * envTap
            val sample = (body * envBody + clickTransient) * attack * tailFade * 0.72
            toPcm16(sample)
        }
    }

    private fun synthesizeCycleCompleteChime(): ShortArray {
        val durationSec = 0.520
        val sampleCount = (SAMPLE_RATE_HZ * durationSec).roundToInt()
        val secondNoteStart = 0.140
        return ShortArray(sampleCount) { i ->
            val t = i.toDouble() / SAMPLE_RATE_HZ
            val progress = (t / durationSec).coerceIn(0.0, 1.0)
            val tailFade = if (progress > 0.86) {
                0.5 * (1.0 + cos(PI * (progress - 0.86) / 0.14))
            } else {
                1.0
            }

            // First serene bell tone (C5 = 523.25 Hz)
            val n1Attack = (t / 0.008).coerceAtMost(1.0)
            val note1 = (0.76 * sin(2.0 * PI * 523.25 * t) * exp(-t / 0.140) +
                0.22 * sin(2.0 * PI * 1_046.50 * t) * exp(-t / 0.080)) * n1Attack

            // Second gentle harmonic lift (E5 = 659.25 Hz + soft octave shimmer)
            val note2 = if (t >= secondNoteStart) {
                val t2 = t - secondNoteStart
                val n2Attack = (t2 / 0.009).coerceAtMost(1.0)
                (0.74 * sin(2.0 * PI * 659.25 * t2) * exp(-t2 / 0.160) +
                    0.20 * sin(2.0 * PI * 1_318.50 * t2) * exp(-t2 / 0.095)) * n2Attack
            } else {
                0.0
            }

            toPcm16((note1 + note2) * tailFade * 0.58)
        }
    }

    private fun toPcm16(normalized: Double): Short {
        val clamped = normalized.coerceIn(-0.92, 0.92)
        return (clamped * Short.MAX_VALUE).roundToInt().toShort()
    }
}

interface TasbihAudioPerformer {
    fun playTap(cue: TasbihSoundCue)
    fun playCycleChime(cue: TasbihSoundCue)
    fun release()
}

class AndroidTasbihAudioEngine(
    private val context: Context,
    private val view: View
) : TasbihAudioPerformer {

    private val pcmCache = ConcurrentHashMap<AcousticToneId, ShortArray>()
    private val soundIds = ConcurrentHashMap<AcousticToneId, Int>()
    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "velicham-tasbih-audio").apply { isDaemon = true }
    }
    @Volatile
    private var soundPool: SoundPool? = null
    @Volatile
    private var activeFallbackTrack: AudioTrack? = null
    @Volatile
    private var released = false

    init {
        preloadSoundPoolAsync()
    }

    private fun preloadSoundPoolAsync() {
        runCatching {
            executor.execute {
                if (released) return@execute
                runCatching {
                    val pool = SoundPool.Builder()
                        .setMaxStreams(4)
                        .setAudioAttributes(TasbihSoundSynthesizer.createAudioAttributes())
                        .build()
                    pool.setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) {
                            loadedSoundIds.add(sampleId)
                        }
                    }
                    val audioDir = File(context.cacheDir, "tasbih_audio").apply { mkdirs() }
                    AcousticToneId.entries.forEach { tone ->
                        val pcm = pcmCache.getOrPut(tone) {
                            TasbihSoundSynthesizer.synthesizePcm16(tone)
                        }
                        val wavBytes = TasbihSoundSynthesizer.encodeWavPcm16(pcm)
                        val wavFile = File(audioDir, tone.cacheFileName)
                        if (!wavFile.exists() || wavFile.length() != wavBytes.size.toLong()) {
                            wavFile.writeBytes(wavBytes)
                        }
                        val loadedId = pool.load(wavFile.absolutePath, 1)
                        if (loadedId > 0) {
                            soundIds[tone] = loadedId
                        }
                    }
                    if (released) {
                        pool.release()
                    } else {
                        soundPool = pool
                    }
                }
            }
        }
    }

    override fun playTap(cue: TasbihSoundCue) {
        if (released || !cue.isEnabled) return
        if (cue == TasbihSoundCue.SYSTEM_CLICK) {
            runCatching { view.playSoundEffect(SoundEffectConstants.CLICK) }
            return
        }
        val tone = TasbihSoundSynthesizer.resolveTapAcousticTone(cue) ?: return
        playToneAsync(tone)
    }

    override fun playCycleChime(cue: TasbihSoundCue) {
        if (released || !cue.isEnabled) return
        playToneAsync(AcousticToneId.CYCLE_COMPLETE_CHIME)
    }

    private fun playToneAsync(tone: AcousticToneId) {
        if (released) return
        runCatching {
            executor.execute {
                if (released) return@execute
                val pool = soundPool
                val soundId = soundIds[tone]
                if (pool != null && soundId != null && loadedSoundIds.contains(soundId)) {
                    val streamId = runCatching {
                        pool.play(soundId, 1f, 1f, 1, 0, 1f)
                    }.getOrDefault(0)
                    if (streamId > 0) return@execute
                }
                val pcm = pcmCache.getOrPut(tone) {
                    TasbihSoundSynthesizer.synthesizePcm16(tone)
                }
                playFallbackStreamTrack(pcm)
            }
        }
    }

    private fun playFallbackStreamTrack(pcm: ShortArray) {
        runCatching {
            activeFallbackTrack?.let { prev ->
                runCatching { prev.stop() }
                runCatching { prev.release() }
            }
            activeFallbackTrack = null

            // Pad with brief leading and trailing silence so hardware audio HAL wakes cleanly
            // without clipping the short wooden-bead transient.
            val leadSamples = (TasbihSoundSynthesizer.SAMPLE_RATE_HZ * 0.008).roundToInt()
            val tailSamples = (TasbihSoundSynthesizer.SAMPLE_RATE_HZ * 0.045).roundToInt()
            val padded = ShortArray(leadSamples + pcm.size + tailSamples)
            pcm.copyInto(padded, destinationOffset = leadSamples)

            val minBuf = AudioTrack.getMinBufferSize(
                TasbihSoundSynthesizer.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val bufferBytes = maxOf(minBuf, padded.size * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(TasbihSoundSynthesizer.createAudioAttributes())
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(TasbihSoundSynthesizer.SAMPLE_RATE_HZ)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                activeFallbackTrack = track
                track.write(padded, 0, padded.size, AudioTrack.WRITE_NON_BLOCKING)
                track.play()
            } else {
                track.release()
            }
        }
    }

    override fun release() {
        released = true
        runCatching {
            soundPool?.release()
            soundPool = null
            soundIds.clear()
            loadedSoundIds.clear()
        }
        runCatching {
            activeFallbackTrack?.let { prev ->
                runCatching { prev.stop() }
                runCatching { prev.release() }
            }
            activeFallbackTrack = null
        }
        runCatching { executor.shutdownNow() }
    }
}

@Composable
fun soundCueLabel(cue: TasbihSoundCue): String = when (cue) {
    TasbihSoundCue.OFF -> stringResource(R.string.tasbih_sound_off)
    TasbihSoundCue.SYSTEM_CLICK -> stringResource(R.string.tasbih_sound_click)
    TasbihSoundCue.WOODEN_BEAD -> stringResource(R.string.tasbih_sound_bead)
}

/**
 * Shared 3-option sound cue selector (Off, Click, Bead) with >=48dp touch targets.
 */
@Composable
fun TasbihSoundCueSelector(
    selectedCue: TasbihSoundCue,
    onSelectCue: (TasbihSoundCue) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (selectedCue.isEnabled) VelichamIcons.Volume2 else VelichamIcons.VolumeX,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.tasbih_sound_cue_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = soundCueLabel(selectedCue),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TasbihSoundCue.entries.forEach { cue ->
                    val isSelected = cue == selectedCue
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            }
                            .clickable { onSelectCue(cue) }
                            .testTag("tasbih_sound_${cue.storageKey}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = soundCueLabel(cue),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Optional toggle controlling the gentle cycle-completion chime & milestone summary banner.
 */
@Composable
fun TasbihCycleMilestoneToggle(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onToggle(!enabled) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tasbih_cycle_milestone_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.tasbih_cycle_milestone_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("tasbih_cycle_milestone_toggle")
        )
    }
}

/**
 * Serene, non-intrusive visual milestone banner displayed at the end of a completed Digital Tasbih
 * round summarizing session rounds, today's cycles, and total dhikr count.
 */
@Composable
fun TasbihMilestoneBanner(
    phraseTransliteration: String,
    targetCount: Int,
    sessionRoundsCompleted: Int,
    todayCyclesCompleted: Int,
    dailyCount: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF06251C).copy(alpha = 0.92f),
        border = BorderStroke(1.dp, WarmGoldBright.copy(alpha = 0.62f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tasbih_milestone_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = WarmGold.copy(alpha = 0.22f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = VelichamIcons.Sparkles,
                        contentDescription = null,
                        tint = WarmGoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.tasbih_milestone_banner_title,
                        targetCount,
                        phraseTransliteration
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = WarmGoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("tasbih_milestone_title")
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        R.string.tasbih_milestone_banner_summary,
                        sessionRoundsCompleted.coerceAtLeast(1),
                        todayCyclesCompleted.coerceAtLeast(1),
                        dailyCount
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = CreamWhite.copy(alpha = 0.84f),
                    modifier = Modifier.testTag("tasbih_milestone_summary")
                )
            }
            Surface(
                shape = CircleShape,
                color = CreamWhite.copy(alpha = 0.08f),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss)
                    .testTag("tasbih_milestone_dismiss")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = VelichamIcons.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = CreamWhite.copy(alpha = 0.82f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
