package mihon.feature.social

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import logcat.LogPriority
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Pause
import mihon.icons.materialsymbols.rounded.PlayArrow
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.io.File
import java.io.IOException

/** At this length and quality it always fits in one record. */
internal const val MAX_VOICE_SECONDS = 120
private const val VOICE_BIT_RATE = 32_000

/** Records one voice message. Nothing of it stays on the device. */
internal class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var startedAt = 0L
    private val file = File(context.cacheDir, "voice.m4a")

    val millis get() = if (recorder == null) 0 else SystemClock.elapsedRealtime() - startedAt

    /** How loud it is since the last time this was asked, from 0 to 1. */
    fun level(): Float = try {
        (recorder?.maxAmplitude ?: 0) / 12_000f
    } catch (_: IllegalStateException) {
        0f
    }.coerceIn(0f, 1f)

    /** @return whether it's recording, which it can't while a call or another app has the microphone. */
    fun start(): Boolean {
        val new = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            new.setAudioSource(MediaRecorder.AudioSource.MIC)
            new.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            new.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            new.setAudioChannels(1)
            new.setAudioSamplingRate(44_100)
            new.setAudioEncodingBitRate(VOICE_BIT_RATE)
            new.setOutputFile(file)
            new.prepare()
            new.start()
            startedAt = SystemClock.elapsedRealtime()
            recorder = new
            true
        } catch (e: IOException) {
            failed(new, e)
        } catch (e: RuntimeException) {
            failed(new, e)
        }
    }

    private fun failed(recorder: MediaRecorder, e: Exception): Boolean {
        logcat(LogPriority.WARN, e)
        recorder.release()
        file.delete()
        return false
    }

    /** What was recorded, null if there's nothing to hear. */
    fun stop(): ChatFile? {
        val current = recorder ?: return null
        val seconds = (millis / 1000).toInt().coerceAtMost(MAX_VOICE_SECONDS)
        recorder = null
        return try {
            current.stop()
            val bytes = file.readBytes()
            if (seconds < 1 || bytes.size > MAX_BYTES) {
                null
            } else {
                ChatFile(Base64.encodeToString(bytes, Base64.NO_WRAP), voiceText(seconds))
            }
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e)
            null
        } catch (e: RuntimeException) {
            // How it says that nothing was recorded
            logcat(LogPriority.WARN, e)
            null
        } finally {
            current.release()
            file.delete()
        }
    }

    fun cancel() {
        stop()
    }
}

/**
 * Records for as long as it's shown, in place of the text field.
 *
 * @param onSend gets null if there was nothing to hear.
 */
@Composable
internal fun VoiceRecording(isBusy: Boolean, onSend: (ChatFile?) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context) }
    val levels = remember { mutableStateListOf<Float>() }
    var seconds by remember { mutableIntStateOf(0) }
    // Once it's as long as it can be, it waits here
    var full by remember { mutableStateOf<ChatFile?>(null) }

    LaunchedEffect(Unit) {
        if (!recorder.start()) {
            onSend(null)
            return@LaunchedEffect
        }
        while (recorder.millis < MAX_VOICE_SECONDS * 1000L) {
            seconds = (recorder.millis / 1000).toInt()
            levels += recorder.level()
            if (levels.size > BARS) levels.removeAt(0)
            delay(80)
        }
        seconds = MAX_VOICE_SECONDS
        full = recorder.stop()
    }
    // Never records while it can't be seen
    LifecycleStartEffect(Unit) {
        onStopOrDispose {
            recorder.cancel()
            onCancel()
        }
    }
    VoiceRecordingBar(seconds, levels, isBusy, onSend = { onSend(full ?: recorder.stop()) }, onCancel = onCancel)
}

private const val BARS = 40

@Composable
internal fun VoiceRecordingBar(
    seconds: Int,
    levels: List<Float>,
    isBusy: Boolean,
    onSend: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(onClick = onCancel) {
            Icon(MaterialSymbols.Rounded.Delete, stringResource(MR.strings.social_voice_cancel))
        }
        Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
        Text(clock(seconds))
        Row(
            modifier = Modifier.weight(1f).height(36.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            levels.forEach {
                Box(
                    Modifier
                        .width(3.dp)
                        .height((4 + 32 * it).dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
        FilledIconButton(onClick = onSend, enabled = !isBusy) {
            Icon(MaterialSymbols.AutoMirroredRounded.ArrowForward, stringResource(MR.strings.social_send))
        }
    }
}

/** Plays the voice messages of a chat, one at a time. */
@Stable
internal class VoicePlayer(context: Context) {
    private val audio = context.getSystemService<AudioManager>()
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    // Music goes quiet for as long as it takes
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) stop() }
        .build()
    private var player: MediaPlayer? = null
    private var isReady = false

    /** The message that [progress] is about, also while it's paused. */
    var current by mutableStateOf<String?>(null)
        private set

    /** The message that's playing. */
    var playing by mutableStateOf<String?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set

    fun toggle(messageId: String, voice: ByteArray) {
        if (current == messageId) {
            pauseOrGoOn(messageId)
            return
        }
        stop()
        val new = MediaPlayer()
        try {
            new.setAudioAttributes(attributes)
            new.setDataSource(Voice(voice))
            new.setOnPreparedListener {
                isReady = true
                if (playing != null) it.start()
            }
            new.setOnCompletionListener { stop() }
            new.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            new.prepareAsync()
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e)
            new.release()
            return
        }
        audio?.requestAudioFocus(focus)
        player = new
        current = messageId
        playing = messageId
    }

    private fun pauseOrGoOn(messageId: String) {
        val isPausing = playing != null
        playing = messageId.takeUnless { isPausing }
        if (isPausing) audio?.abandonAudioFocusRequest(focus) else audio?.requestAudioFocus(focus)
        // Otherwise it does so once it's ready
        if (isReady) player?.run { if (isPausing) pause() else start() }
    }

    fun update() {
        val playing = player?.takeIf { isReady && it.isPlaying } ?: return
        progress = playing.currentPosition / playing.duration.coerceAtLeast(1).toFloat()
    }

    fun stop() {
        player?.release()
        player = null
        isReady = false
        current = null
        playing = null
        progress = 0f
        audio?.abandonAudioFocusRequest(focus)
    }

    private class Voice(private val bytes: ByteArray) : MediaDataSource() {
        override fun getSize() = bytes.size.toLong()

        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position >= bytes.size) return -1
            val count = minOf(size, bytes.size - position.toInt())
            bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
            return count
        }

        override fun close() = Unit
    }
}

@Composable
internal fun rememberVoicePlayer(): VoicePlayer {
    val context = LocalContext.current
    val player = remember { VoicePlayer(context) }
    LifecycleStartEffect(player) { onStopOrDispose { player.stop() } }
    LaunchedEffect(player.playing) {
        while (player.playing != null) {
            player.update()
            delay(50)
        }
    }
    return player
}

/** @param onPlay null while it's loading, or when it can't be played. */
@Composable
internal fun VoiceMessage(seconds: Int, isPlaying: Boolean, progress: () -> Float, onPlay: (() -> Unit)?) {
    Row(
        modifier = Modifier.width(220.dp).padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(onClick = { onPlay?.invoke() }, enabled = onPlay != null) {
            Icon(
                imageVector = if (isPlaying) MaterialSymbols.Rounded.Pause else MaterialSymbols.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) MR.strings.action_pause else MR.strings.social_voice_play,
                ),
            )
        }
        LinearProgressIndicator(
            progress = progress,
            modifier = Modifier.weight(1f),
            color = LocalContentColor.current,
            trackColor = LocalContentColor.current.copy(alpha = 0.25f),
            drawStopIndicator = {},
        )
        Text(clock(seconds), style = MaterialTheme.typography.labelMedium)
    }
}
