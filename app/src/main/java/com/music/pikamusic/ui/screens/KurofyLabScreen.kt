package com.music.pikamusic.ui.screens

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.pikamusic.BuildConfig
import com.music.pikamusic.data.AppUpdateChecker
import com.music.pikamusic.data.settings.AccentColor
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.data.settings.EqualizerPreset
import com.music.pikamusic.ui.theme.NothingBrandPill
import com.music.pikamusic.ui.theme.NothingTokens
import com.music.pikamusic.ui.theme.nothingCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Kurofy Lab — 22 Nothing-OS-styled audio, player, UI, and diagnostic tools.
 */
@Composable
fun KurofyLabScreen(
    contentPadding: PaddingValues,
    onPausePlayback: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val playbackSpeed by AppSettings.playbackSpeed.collectAsStateWithLifecycle()
    val crossfadeSeconds by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val smartFadeEnabled by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val seekStep by AppSettings.seekStepSeconds.collectAsStateWithLifecycle()
    val eqEnabled by AppSettings.equalizerEnabled.collectAsStateWithLifecycle()
    val eqPreset by AppSettings.equalizerPreset.collectAsStateWithLifecycle()
    val loudnessNorm by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val directSource by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    val amoledBlack by AppSettings.amoledPureBlack.collectAsStateWithLifecycle()
    val accentColor by AppSettings.accentColor.collectAsStateWithLifecycle()
    val showNerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val showBestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val keepScreenOn by AppSettings.keepScreenOnInPlayer.collectAsStateWithLifecycle()
    val showListenTogether by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hideStatusBar by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val autoplay by AppSettings.autoplay.collectAsStateWithLifecycle()

    // 1. Sleep timer state
    var sleepRemainingSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(sleepRemainingSec) {
        if (sleepRemainingSec > 0) {
            delay(1000L)
            if (sleepRemainingSec == 1) {
                sleepRemainingSec = 0
                onPausePlayback()
                Toast.makeText(context, "Kurofy Sleep Timer paused playback", Toast.LENGTH_SHORT).show()
            } else {
                sleepRemainingSec -= 1
            }
        }
    }

    // 2. Focus / Tuner AudioTrack generator
    var activeToneHz by remember { mutableFloatStateOf(0f) }
    DisposableEffect(activeToneHz) {
        var track: AudioTrack? = null
        var running = true
        val thread = if (activeToneHz > 0f) {
            Thread {
                val sampleRate = 44100
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(2048)
                val t = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track = t
                t.play()
                val buf = ShortArray(1024)
                var phase = 0.0
                val step = 2.0 * PI * activeToneHz / sampleRate
                while (running) {
                    for (i in buf.indices) {
                        buf[i] = (sin(phase) * 9000.0).toInt().toShort()
                        phase += step
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI
                    }
                    t.write(buf, 0, buf.size)
                }
            }.apply { start() }
        } else {
            null
        }
        onDispose {
            running = false
            runCatching { thread?.join(150) }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    // 3. Tap BPM state
    val tapTimes = remember { mutableStateListOf<Long>() }
    var measuredBpm by remember { mutableIntStateOf(0) }

    // 4. Metronome state
    var metronomeOn by remember { mutableStateOf(false) }
    var metronomeBpm by remember { mutableFloatStateOf(120f) }
    var metronomeBeat by remember { mutableStateOf(false) }
    LaunchedEffect(metronomeOn, metronomeBpm) {
        if (metronomeOn) {
            while (isActive) {
                metronomeBeat = true
                delay(90L)
                metronomeBeat = false
                val periodMs = (60_000f / metronomeBpm).toLong().coerceAtLeast(150L)
                delay((periodMs - 90L).coerceAtLeast(60L))
            }
        } else {
            metronomeBeat = false
        }
    }

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
    val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
    val volPct = ((curVol * 100f) / maxVol).roundToInt()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                Text(
                    text = "KUROFY LAB",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NothingTokens.Red),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "22 TOOLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // #1 Sleep Timer & #2 Fade Out
        item {
            LabCard(title = "01 • SLEEP TIMER") {
                val label = if (sleepRemainingSec > 0) {
                    val m = sleepRemainingSec / 60
                    val s = sleepRemainingSec % 60
                    "ACTIVE: %02d:%02d".format(m, s)
                } else {
                    "OFF"
                }
                Text(label, style = MaterialTheme.typography.labelMedium, color = NothingTokens.Red)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 15, 30, 45, 60).forEach { mins ->
                        LabChip("${mins}M", selected = false) { sleepRemainingSec = mins * 60 }
                    }
                    if (sleepRemainingSec > 0) {
                        LabChip("CANCEL", selected = true) { sleepRemainingSec = 0 }
                    }
                }
                LabSwitchRow("02 • Sleep Timer Fade-Out", sleepTimerFadeOut) {
                    AppSettings.setSleepTimerFadeOut(it)
                }
            }
        }

        // #3 Playback Speed Presets
        item {
            LabCard(title = "03 • PLAYBACK SPEED (${String.format("%.2fx", playbackSpeed)})") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.75f, 0.85f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { spd ->
                        LabChip("${spd}x", selected = kotlin.math.abs(playbackSpeed - spd) < 0.01f) {
                            AppSettings.setPlaybackSpeed(spd)
                        }
                    }
                }
            }
        }

        // #4 Focus Tone Generator & #5 440Hz Tuner
        item {
            LabCard(title = "04–05 • FOCUS TONES & 440HZ TUNER") {
                val toneStatus = if (activeToneHz > 0f) "PLAYING ${activeToneHz.toInt()} HZ" else "SILENT"
                Text(toneStatus, style = MaterialTheme.typography.labelMedium, color = if (activeToneHz > 0f) NothingTokens.Red else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "40Hz Gamma" to 40f,
                        "174Hz Calm" to 174f,
                        "261Hz C4" to 261.6f,
                        "432Hz" to 432f,
                        "440Hz A4" to 440f,
                        "528Hz" to 528f,
                    ).forEach { (name, hz) ->
                        val on = kotlin.math.abs(activeToneHz - hz) < 0.5f
                        LabChip(name, selected = on) { activeToneHz = if (on) 0f else hz }
                    }
                    if (activeToneHz > 0f) {
                        LabChip("STOP", selected = true) { activeToneHz = 0f }
                    }
                }
            }
        }

        // #6 Tap BPM & #7 Visual Metronome
        item {
            LabCard(title = "06–07 • TAP BPM & METRONOME") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NothingBrandPill(
                        label = if (measuredBpm > 0) "TAP • $measuredBpm BPM" else "TAP BPM",
                        onClick = {
                            val now = System.currentTimeMillis()
                            if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2500L) {
                                tapTimes.clear()
                            }
                            tapTimes.add(now)
                            if (tapTimes.size > 6) tapTimes.removeAt(0)
                            if (tapTimes.size >= 2) {
                                val avgMs = (tapTimes.last() - tapTimes.first()).toFloat() / (tapTimes.size - 1)
                                if (avgMs > 0f) measuredBpm = (60_000f / avgMs).roundToInt().coerceIn(30, 260)
                            }
                        },
                    )
                    if (measuredBpm > 0) {
                        Text(
                            text = "${60_000 / measuredBpm}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (metronomeBeat) NothingTokens.Red else MaterialTheme.colorScheme.outline),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "METRONOME ${metronomeBpm.roundToInt()} BPM",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                    LabChip(if (metronomeOn) "STOP" else "START", selected = metronomeOn) {
                        metronomeOn = !metronomeOn
                    }
                }
                Slider(
                    value = metronomeBpm,
                    onValueChange = { metronomeBpm = it },
                    valueRange = 40f..200f,
                    colors = SliderDefaults.colors(
                        thumbColor = NothingTokens.Red,
                        activeTrackColor = NothingTokens.Red,
                    ),
                )
            }
        }

        // #8 Crossfade, #9 Smart Fade, #10 Seek Step, #11 Skip Silence
        item {
            LabCard(title = "08–11 • PLAYBACK & TRANSITIONS") {
                Text("CROSSFADE (${crossfadeSeconds}S)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 2, 5, 8, 12).forEach { sec ->
                        LabChip(if (sec == 0) "OFF" else "${sec}S", selected = crossfadeSeconds == sec) {
                            AppSettings.setCrossfadeSeconds(sec)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("SEEK STEP (${seekStep}S)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { sec ->
                        LabChip("${sec}S", selected = seekStep == sec) {
                            AppSettings.setSeekStepSeconds(sec)
                        }
                    }
                }
                LabSwitchRow("09 • Smart Automix Fade", smartFadeEnabled) { AppSettings.setSmartFadeEnabled(it) }
                LabSwitchRow("11 • Skip Silence", skipSilence) { AppSettings.setSkipSilence(it) }
                LabSwitchRow("12 • Autoplay Queue Refill", autoplay) { AppSettings.setAutoplay(it) }
            }
        }

        // #13 EQ, #14 Loudness, #15 Atmos, #16 Spatial, #17 Direct Stream
        item {
            LabCard(title = "13–17 • AUDIO ENGINE & DSP") {
                LabSwitchRow("13 • Equalizer Enabled", eqEnabled) { AppSettings.setEqualizerEnabled(it) }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EqualizerPreset.entries.take(6).forEach { preset ->
                        LabChip(preset.label.uppercase(), selected = eqPreset == preset) {
                            AppSettings.setEqualizerEnabled(true)
                            AppSettings.setEqualizerPreset(preset)
                        }
                    }
                }
                LabSwitchRow("14 • Loudness Normalization", loudnessNorm) {
                    // Direct read-only toggle via Settings if setter absent, or update flow
                    AppSettings.loudnessNormalization.value = it
                }
                LabSwitchRow("15 • Dolby Atmos", dolbyAtmos) { AppSettings.setDolbyAtmos(it) }
                LabSwitchRow("16 • Spatial Audio", spatialAudio) { AppSettings.setSpatialAudio(it) }
                LabSwitchRow("17 • Direct Source Stream", directSource) { AppSettings.setDirectSourceStream(it) }
            }
        }

        // #18-21 Display, Nothing UI & Player Chrome
        item {
            LabCard(title = "18–21 • NOTHING UI & PLAYER CHROME") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccentColor.entries.forEach { acc ->
                        LabChip(acc.label.uppercase(), selected = accentColor == acc) {
                            AppSettings.setAccentColor(acc)
                        }
                    }
                }
                LabSwitchRow("18 • AMOLED Pure Black", amoledBlack) { AppSettings.setAmoledPureBlack(it) }
                LabSwitchRow("19 • Nerd Stats Telemetry", showNerdStats) { AppSettings.setShowNerdStats(it) }
                LabSwitchRow("20 • Best Part Badge", showBestPart) { AppSettings.setShowBestPart(it) }
                LabSwitchRow("21 • Keep Screen On (Player)", keepScreenOn) { AppSettings.setKeepScreenOnInPlayer(it) }
                LabSwitchRow("Listen Together Quick Button", showListenTogether) { AppSettings.setShowListenTogetherButton(it) }
                LabSwitchRow("Minimal Player (Hide Volume)", hideVolumeBar) { AppSettings.setHideVolumeBar(it) }
                LabSwitchRow("Immersive Player (Hide Status)", hideStatusBar) { AppSettings.setHideStatusBarInPlayer(it) }
            }
        }

        // #22 Ear Safety, System & Update Diagnostics
        item {
            LabCard(title = "22 • DIAGNOSTICS & UPDATE CHECK") {
                Text(
                    text = "MEDIA VOLUME: $volPct% • ${if (volPct > 80) "HIGH (LIMIT EXPOSURE)" else "SAFE"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (volPct > 80) NothingTokens.Red else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "KUROFY v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ANDROID API ${Build.VERSION.SDK_INT}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                NothingBrandPill(
                    label = "CHECK FOR UPDATES",
                    onClick = {
                        scope.launch {
                            AppUpdateChecker.check()
                            val found = AppUpdateChecker.available.value
                            val msg = if (found != null) "Update v${found.version} available!" else "You are on the latest Kurofy build."
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LabCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .nothingCard(20)
            .padding(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun LabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) NothingTokens.Red else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) NothingTokens.Red else MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun LabSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = NothingTokens.Red,
            ),
        )
    }
}
