package com.music.pikamusic.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.music.pikamusic.playback.AudioCache
import com.music.pikamusic.data.settings.AccentColor
import com.music.pikamusic.data.settings.AppSettings
import com.music.pikamusic.data.settings.AudioQuality
import com.music.pikamusic.data.settings.BitPerfectMode
import com.music.pikamusic.data.settings.DownloadQuality
import com.music.pikamusic.data.settings.OutputPcmMode
import com.music.pikamusic.playback.EqualizerPreset
import com.music.pikamusic.ui.components.DynamicIslandOverlayPermissionDialog
import com.music.pikamusic.ui.components.FloatingDynamicIsland
import com.music.pikamusic.ui.theme.NothingBrandPill
import com.music.pikamusic.ui.theme.NothingTokens
import com.music.pikamusic.ui.theme.nothingCard
import com.music.pikamusic.widget.MediaWidgetSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class NoiseMode { NONE, WHITE, PINK, BROWN }
private enum class ChannelTest { NONE, LEFT, RIGHT, CENTER }

/**
 * Kurofy Lab — 42 Nothing-OS-styled audio, focus, UI, and diagnostic tools.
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
    val eqBalance by AppSettings.equalizerBalance.collectAsStateWithLifecycle()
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

    val bitPerfect by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val pcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val dlQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val wifiOnlyDl by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val dynamicIsland by AppSettings.dynamicIsland.collectAsStateWithLifecycle()
    val dynamicIslandGlass by AppSettings.dynamicIslandGlass.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerf by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val swipePlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeat by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val squareVideoThumbs by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val canvasCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val fullBleedArt by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val showTotalDur by AppSettings.showTotalDuration.collectAsStateWithLifecycle()

    var showOverlayPermissionDialog by remember { mutableStateOf(false) }

    // 1. Sleep timer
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
        } else null
        onDispose {
            running = false
            runCatching { thread?.join(150) }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    // 3. Ambient Noise Generator (White / Pink / Brown)
    var noiseMode by remember { mutableStateOf(NoiseMode.NONE) }
    DisposableEffect(noiseMode) {
        var track: AudioTrack? = null
        var running = true
        val thread = if (noiseMode != NoiseMode.NONE) {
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
                var b0 = 0.0
                var b1 = 0.0
                var b2 = 0.0
                var lastBrown = 0.0
                while (running) {
                    for (i in buf.indices) {
                        val white = Random.nextDouble(-1.0, 1.0)
                        val sample = when (noiseMode) {
                            NoiseMode.WHITE -> white * 0.25
                            NoiseMode.PINK -> {
                                b0 = 0.99765 * b0 + white * 0.099046
                                b1 = 0.96300 * b1 + white * 0.296516
                                b2 = 0.57000 * b2 + white * 1.052691
                                (b0 + b1 + b2 + white * 0.1848) * 0.08
                            }
                            NoiseMode.BROWN -> {
                                lastBrown = (lastBrown + 0.02 * white) / 1.02
                                (lastBrown * 2.4).coerceIn(-1.0, 1.0)
                            }
                            NoiseMode.NONE -> 0.0
                        }
                        buf[i] = (sample * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
                    }
                    t.write(buf, 0, buf.size)
                }
            }.apply { start() }
        } else null
        onDispose {
            running = false
            runCatching { thread?.join(150) }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    // 4. Stereo Channel Test (Left / Right / Center)
    var channelTest by remember { mutableStateOf(ChannelTest.NONE) }
    DisposableEffect(channelTest) {
        var track: AudioTrack? = null
        var running = true
        val thread = if (channelTest != ChannelTest.NONE) {
            Thread {
                val sampleRate = 44100
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(4096)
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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track = t
                t.play()
                val buf = ShortArray(1024)
                var phase = 0.0
                val step = 2.0 * PI * 520.0 / sampleRate
                while (running) {
                    var i = 0
                    while (i < buf.size) {
                        val v = (sin(phase) * 9000.0).toInt().toShort()
                        phase += step
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI
                        buf[i] = if (channelTest == ChannelTest.LEFT || channelTest == ChannelTest.CENTER) v else 0
                        buf[i + 1] = if (channelTest == ChannelTest.RIGHT || channelTest == ChannelTest.CENTER) v else 0
                        i += 2
                    }
                    t.write(buf, 0, buf.size)
                }
            }.apply { start() }
        } else null
        onDispose {
            running = false
            runCatching { thread?.join(150) }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    // 5. Binaural Beats (Stereo L=200Hz, R=200+beatHz)
    var binauralBeatHz by remember { mutableFloatStateOf(0f) }
    DisposableEffect(binauralBeatHz) {
        var track: AudioTrack? = null
        var running = true
        val thread = if (binauralBeatHz > 0f) {
            Thread {
                val sampleRate = 44100
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(4096)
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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track = t
                t.play()
                val buf = ShortArray(1024)
                var pL = 0.0
                var pR = 0.0
                val sL = 2.0 * PI * 200.0 / sampleRate
                val sR = 2.0 * PI * (200.0 + binauralBeatHz) / sampleRate
                while (running) {
                    var i = 0
                    while (i < buf.size) {
                        buf[i] = (sin(pL) * 7500.0).toInt().toShort()
                        buf[i + 1] = (sin(pR) * 7500.0).toInt().toShort()
                        pL += sL
                        pR += sR
                        if (pL >= 2.0 * PI) pL -= 2.0 * PI
                        if (pR >= 2.0 * PI) pR -= 2.0 * PI
                        i += 2
                    }
                    t.write(buf, 0, buf.size)
                }
            }.apply { start() }
        } else null
        onDispose {
            running = false
            runCatching { thread?.join(150) }
            runCatching { track?.stop() }
            runCatching { track?.release() }
        }
    }

    // 6. Tap BPM
    val tapTimes = remember { mutableStateListOf<Long>() }
    var measuredBpm by remember { mutableIntStateOf(0) }

    // 7. Metronome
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

    // 8. Pomodoro Focus Timer (25m / 5m)
    var pomodoroRunning by remember { mutableStateOf(false) }
    var pomodoroWork by remember { mutableStateOf(true) }
    var pomodoroSec by remember { mutableIntStateOf(25 * 60) }
    LaunchedEffect(pomodoroRunning) {
        while (pomodoroRunning && isActive) {
            delay(1000L)
            if (pomodoroSec <= 1) {
                pomodoroWork = !pomodoroWork
                pomodoroSec = if (pomodoroWork) 25 * 60 else 5 * 60
                if (!pomodoroWork) onPausePlayback()
                Toast.makeText(
                    context,
                    if (pomodoroWork) "Pomodoro: Back to Focus (25m)" else "Pomodoro: Break Time (5m)",
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                pomodoroSec -= 1
            }
        }
    }

    // 9. Practice Lap Counter
    val laps = remember { mutableStateListOf<String>() }
    var lapStartMs by remember { mutableStateOf(System.currentTimeMillis()) }

    // 10. Cache Inspector
    var cacheMb by remember { mutableStateOf(0f) }
    fun refreshCacheMb() {
        val bytes = context.cacheDir.walkTopDown().filter(File::isFile).sumOf { it.length() }
        cacheMb = bytes / (1024f * 1024f)
    }
    LaunchedEffect(Unit) { refreshCacheMb() }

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
                    text = "42 TOOLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // #01–02 Sleep Timer & Fade Out
        item {
            LabCard(title = "01–02 • SLEEP TIMER") {
                val label = if (sleepRemainingSec > 0) {
                    "ACTIVE: %02d:%02d".format(sleepRemainingSec / 60, sleepRemainingSec % 60)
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

        // #03 Playback Speed Presets
        item {
            LabCard(title = "03 • PLAYBACK SPEED (${String.format("%.2fx", playbackSpeed)})") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.75f, 0.85f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { spd ->
                        LabChip("${spd}x", selected = abs(playbackSpeed - spd) < 0.01f) {
                            AppSettings.setPlaybackSpeed(spd)
                        }
                    }
                }
            }
        }

        // #04–05 Focus Tones & 440Hz Tuner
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
                        val on = abs(activeToneHz - hz) < 0.5f
                        LabChip(name, selected = on) { activeToneHz = if (on) 0f else hz }
                    }
                    if (activeToneHz > 0f) LabChip("STOP", selected = true) { activeToneHz = 0f }
                }
            }
        }

        // #06–07 Tap BPM & Visual Metronome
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
                            if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2500L) tapTimes.clear()
                            tapTimes.add(now)
                            if (tapTimes.size > 6) tapTimes.removeAt(0)
                            if (tapTimes.size >= 2) {
                                val avgMs = (tapTimes.last() - tapTimes.first()).toFloat() / (tapTimes.size - 1)
                                if (avgMs > 0f) measuredBpm = (60_000f / avgMs).roundToInt().coerceIn(30, 260)
                            }
                        },
                    )
                    if (measuredBpm > 0) {
                        Text("${60_000 / measuredBpm}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Text("METRONOME ${metronomeBpm.roundToInt()} BPM", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    LabChip(if (metronomeOn) "STOP" else "START", selected = metronomeOn) { metronomeOn = !metronomeOn }
                }
                Slider(
                    value = metronomeBpm,
                    onValueChange = { metronomeBpm = it },
                    valueRange = 40f..200f,
                    colors = SliderDefaults.colors(thumbColor = NothingTokens.Red, activeTrackColor = NothingTokens.Red),
                )
            }
        }

        // #08–12 Playback & Transitions
        item {
            LabCard(title = "08–12 • PLAYBACK & TRANSITIONS") {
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
                        LabChip("${sec}S", selected = seekStep == sec) { AppSettings.setSeekStepSeconds(sec) }
                    }
                }
                LabSwitchRow("09 • Smart Automix Fade", smartFadeEnabled) { AppSettings.setSmartFadeEnabled(it) }
                LabSwitchRow("11 • Skip Silence", skipSilence) { AppSettings.setSkipSilence(it) }
                LabSwitchRow("12 • Autoplay Queue Refill", autoplay) { AppSettings.setAutoplay(it) }
            }
        }

        // #13–17 Audio Engine & DSP
        item {
            LabCard(title = "13–17 • AUDIO ENGINE & DSP") {
                LabSwitchRow("13 • Equalizer Enabled", eqEnabled) { AppSettings.setEqualizerEnabled(it) }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EqualizerPreset.entries.take(6).forEach { preset ->
                        LabChip(preset.name.replace('_', ' '), selected = eqPreset == preset) {
                            AppSettings.setEqualizerEnabled(true)
                            AppSettings.setEqualizerPreset(preset)
                        }
                    }
                }
                LabSwitchRow("14 • Loudness Normalization", loudnessNorm) { AppSettings.setLoudnessNormalization(it) }
                LabSwitchRow("15 • Dolby Atmos", dolbyAtmos) { AppSettings.setDolbyAtmos(it) }
                LabSwitchRow("16 • Spatial Audio", spatialAudio) { AppSettings.setSpatialAudio(it) }
                LabSwitchRow("17 • Direct Source Stream", directSource) { AppSettings.setDirectSourceStream(it) }
            }
        }

        // #18–22 Display, Chrome & Diagnostics
        item {
            LabCard(title = "18–22 • DISPLAY, CHROME & VOLUME") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccentColor.entries.forEach { acc ->
                        LabChip(acc.label.uppercase(), selected = accentColor == acc) { AppSettings.setAccentColor(acc) }
                    }
                }
                LabSwitchRow("18 • AMOLED Pure Black", amoledBlack) { AppSettings.setAmoledPureBlack(it) }
                LabSwitchRow("19 • Nerd Stats Telemetry", showNerdStats) { AppSettings.setShowNerdStats(it) }
                LabSwitchRow("20 • Best Part Badge", showBestPart) { AppSettings.setShowBestPart(it) }
                LabSwitchRow("21 • Keep Screen On (Player)", keepScreenOn) { AppSettings.setKeepScreenOnInPlayer(it) }
                LabSwitchRow("22 • Listen Together Quick Pill", showListenTogether) { AppSettings.setShowListenTogetherButton(it) }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "MEDIA VOLUME: $volPct% • ${if (volPct > 80) "HIGH (LIMIT EXPOSURE)" else "SAFE"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (volPct > 80) NothingTokens.Red else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // #23–25 Ambient Noise, Stereo Balance & Speaker Channel Test
        item {
            LabCard(title = "23–25 • ACOUSTICS, NOISE & BALANCE") {
                Text("23 • AMBIENT FOCUS NOISE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "OFF" to NoiseMode.NONE,
                        "WHITE" to NoiseMode.WHITE,
                        "PINK" to NoiseMode.PINK,
                        "BROWN" to NoiseMode.BROWN,
                    ).forEach { (lbl, m) ->
                        LabChip(lbl, selected = noiseMode == m) { noiseMode = m }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val balLabel = when {
                    eqBalance < -0.05f -> "L ${(abs(eqBalance) * 100).roundToInt()}%"
                    eqBalance > 0.05f -> "R ${(eqBalance * 100).roundToInt()}%"
                    else -> "CENTER"
                }
                Text("24 • STEREO L/R BALANCE ($balLabel)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = eqBalance,
                    onValueChange = { AppSettings.setEqualizerBalance(it) },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(thumbColor = NothingTokens.Red, activeTrackColor = NothingTokens.Red),
                )
                Text("25 • SPEAKER / EARPHONE CHANNEL TEST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "STOP" to ChannelTest.NONE,
                        "LEFT" to ChannelTest.LEFT,
                        "CENTER" to ChannelTest.CENTER,
                        "RIGHT" to ChannelTest.RIGHT,
                    ).forEach { (lbl, ch) ->
                        LabChip(lbl, selected = channelTest == ch) { channelTest = ch }
                    }
                }
            }
        }

        // #26–28 Pomodoro Focus, Binaural Beats & Practice Laps
        item {
            LabCard(title = "26–28 • POMODORO, BINAURAL & PRACTICE") {
                val pMin = pomodoroSec / 60
                val pSec = pomodoroSec % 60
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "26 • ${if (pomodoroWork) "FOCUS" else "BREAK"} %02d:%02d".format(pMin, pSec),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (pomodoroRunning) NothingTokens.Red else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    LabChip(if (pomodoroRunning) "PAUSE" else "START", selected = pomodoroRunning) {
                        pomodoroRunning = !pomodoroRunning
                    }
                    Spacer(Modifier.width(6.dp))
                    LabChip("RESET", selected = false) {
                        pomodoroRunning = false
                        pomodoroWork = true
                        pomodoroSec = 25 * 60
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("27 • BINAURAL BEATS (HEADPHONES)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("OFF" to 0f, "THETA 6HZ" to 6f, "ALPHA 10HZ" to 10f, "BETA 18HZ" to 18f, "GAMMA 40HZ" to 40f).forEach { (lbl, hz) ->
                        val on = abs(binauralBeatHz - hz) < 0.2f
                        LabChip(lbl, selected = on) { binauralBeatHz = if (on && hz > 0f) 0f else hz }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("28 • PRACTICE LAPS (${laps.size})", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LabChip("MARK LAP", selected = false) {
                        val elapsed = (System.currentTimeMillis() - lapStartMs) / 1000f
                        laps.add(0, "#${laps.size + 1} • ${String.format("%.1fs", elapsed)}")
                        lapStartMs = System.currentTimeMillis()
                    }
                    if (laps.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        LabChip("CLEAR", selected = false) { laps.clear() }
                    }
                }
                if (laps.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(laps.take(4).joinToString("   "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // #29–33 Hi-Res DAC, PCM & Streaming Ceilings
        item {
            LabCard(title = "29–33 • HI-RES DAC & STREAM QUALITY") {
                Text("29 • BIT-PERFECT USB DAC MODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BitPerfectMode.entries.forEach { mode ->
                        LabChip(mode.name, selected = bitPerfect == mode) { AppSettings.setBitPerfectMode(mode) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("30 • OUTPUT PCM PRECISION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutputPcmMode.entries.forEach { mode ->
                        LabChip(mode.label.uppercase(), selected = pcmMode == mode) { AppSettings.setOutputPcmMode(mode) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("31 • WI-FI AUDIO CEILING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioQuality.entries.forEach { q ->
                        LabChip(q.name, selected = wifiQuality == q) { AppSettings.setAudioQualityWifi(q) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("32 • CELLULAR AUDIO CEILING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioQuality.entries.forEach { q ->
                        LabChip(q.name, selected = cellQuality == q) { AppSettings.setAudioQualityCellular(q) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("33 • DOWNLOAD QUALITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DownloadQuality.entries.forEach { q ->
                        LabChip(q.label.uppercase(), selected = dlQuality == q) { AppSettings.setDownloadQuality(q) }
                    }
                }
                LabSwitchRow("Wi-Fi Only Downloads", wifiOnlyDl) { AppSettings.setWifiOnlyDownloads(it) }
            }
        }

        // #34–38 Dynamic Island, Liquid Glass & Player UI
        item {
            LabCard(title = "34–38 • DYNAMIC ISLAND & LIQUID GLASS") {
                LabSwitchRow("34 • Dynamic Island", dynamicIsland) { enabled ->
                    AppSettings.setDynamicIsland(enabled)
                    if (enabled && !FloatingDynamicIsland.canDrawOverlays(context)) {
                        showOverlayPermissionDialog = true
                    } else {
                        FloatingDynamicIsland.sync(context, MediaWidgetSnapshot.load(context))
                    }
                }
                LabSwitchRow("35 • Dynamic Island Liquid Glass", dynamicIslandGlass) { AppSettings.setDynamicIslandGlass(it) }
                LabSwitchRow("36 • Liquid Glass Engine", liquidGlass) { AppSettings.setLiquidGlass(it) }
                LabSwitchRow("37 • Glass Performance Mode", glassPerf) { AppSettings.setGlassPerformance(it) }
                LabSwitchRow("38 • Progressive Top Blur", progressiveBlur) { AppSettings.setProgressiveBlur(it) }
                LabSwitchRow("Full-Bleed Player Artwork", fullBleedArt) { AppSettings.setFullBleedArtwork(it) }
                LabSwitchRow("Show Total Track Duration", showTotalDur) { AppSettings.setShowTotalDuration(it) }
                LabSwitchRow("Minimal Player (Hide Volume)", hideVolumeBar) { AppSettings.setHideVolumeBar(it) }
                LabSwitchRow("Immersive Player (Hide Status)", hideStatusBar) { AppSettings.setHideStatusBarInPlayer(it) }
            }
        }

        // #39–42 Lyrics, Queue, Feed & Diagnostics
        item {
            LabCard(title = "39–42 • LYRICS, FEED, CACHE & DIAGNOSTICS") {
                LabSwitchRow("39 • Synced Lyrics & Blur", syncedLyrics && lyricsBlur) {
                    AppSettings.setSyncedLyrics(it)
                    AppSettings.setLyricsBlur(it)
                }
                LabSwitchRow("40 • Swipe to Play Next & No Repeat", swipePlayNext && dontRepeat) {
                    AppSettings.setSwipeToPlayNext(it)
                    AppSettings.setDontRepeatSuggestions(it)
                }
                LabSwitchRow("Music-Only Mode (Skip Videos)", preferMusicOnly) { AppSettings.setPreferMusicOnly(it) }
                LabSwitchRow("Square Video Thumbnails", squareVideoThumbs) { AppSettings.setSquareVideoThumbnails(it) }
                LabSwitchRow("Animated Canvas & Cellular", animatedCanvas && canvasCellular) {
                    AppSettings.setAnimatedCanvas(it)
                    AppSettings.setCanvasOverCellular(it)
                }
                LabSwitchRow("Hide Home Recents / Videos / Moods", hideRecents && hideHomeVideos && hideHomeMoods) {
                    AppSettings.setHideRecents(it)
                    AppSettings.setHideHomeVideos(it)
                    AppSettings.setHideHomeMoods(it)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "41 • CACHE SIZE: ${String.format("%.1f MB", cacheMb)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LabChip("CLEAR AUDIO CACHE", selected = false) {
                        AudioCache.clear {
                            refreshCacheMb()
                            Toast.makeText(context, "Audio cache cleared", Toast.LENGTH_SHORT).show()
                        }
                    }
                    LabChip("42 • COPY DIAGNOSTICS", selected = false) {
                        val report = buildString {
                            appendLine("Kurofy v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})")
                            appendLine("Dynamic Island: $dynamicIsland (overlay=${FloatingDynamicIsland.canDrawOverlays(context)})")
                            appendLine("Liquid Glass: $liquidGlass | BitPerfect: $bitPerfect | PCM: $pcmMode")
                            appendLine("WiFi Quality: $wifiQuality | Cell Quality: $cellQuality | Cache: ${String.format("%.1f MB", cacheMb)}")
                        }
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("Kurofy Diagnostics", report))
                        Toast.makeText(context, "Diagnostics copied to clipboard", Toast.LENGTH_SHORT).show()
                    }
                }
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

    if (showOverlayPermissionDialog) {
        DynamicIslandOverlayPermissionDialog(
            onGrant = {
                showOverlayPermissionDialog = false
                AppSettings.setDynamicIslandOverlayPrompted()
                FloatingDynamicIsland.openOverlayPermissionSettings(context)
            },
            onDismiss = {
                showOverlayPermissionDialog = false
                AppSettings.setDynamicIslandOverlayPrompted()
            },
        )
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
