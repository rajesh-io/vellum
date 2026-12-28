package app.vellum.reader.feature.tts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class TtsPlaybackState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val bookId: String? = null,
    val bookTitle: String = "",
    val chapterTitle: String = "",
    val chapterIndex: Int = 0,
    val paragraphs: List<String> = emptyList(),
    val currentParagraphIndex: Int = 0,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val selectedVoiceName: String? = null,
    val availableVoices: List<String> = emptyList(),
    val error: String? = null,
) {
    val currentParagraphText: String
        get() = paragraphs.getOrNull(currentParagraphIndex).orEmpty()

    val isActive: Boolean
        get() = isPlaying || isPaused
}

/**
 * Foreground Android TextToSpeech service supporting background narration,
 * audio focus management, lock-screen MediaSession controls, speed/voice selection,
 * and paragraph-level navigation.
 */
@AndroidEntryPoint
class VellumTtsService : Service(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var mediaSession: MediaSessionCompat? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val binder = LocalBinder()

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    var onChapterFinished: ((bookId: String, chapterIndex: Int) -> Unit)? = null
    var onParagraphChanged: ((bookId: String, chapterIndex: Int, paragraphIndex: Int, text: String) -> Unit)? = null

    inner class LocalBinder : Binder() {
        fun getService(): VellumTtsService = this@VellumTtsService
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()
        tts = TextToSpeech(this, this)
        setupMediaSession()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> if (_state.value.isPlaying) pause() else resume()
            ACTION_PREV -> previousParagraph()
            ACTION_NEXT -> nextParagraph()
            ACTION_STOP -> stopNarration()
        }
        return START_NOT_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            engine.language = Locale.getDefault()
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    val idx = utteranceId?.removePrefix("p_")?.toIntOrNull() ?: return
                    val cur = _state.value
                    _state.update { it.copy(currentParagraphIndex = idx, isPlaying = true, isPaused = false) }
                    cur.bookId?.let { bid ->
                        onParagraphChanged?.invoke(bid, cur.chapterIndex, idx, cur.paragraphs.getOrNull(idx).orEmpty())
                    }
                    updateNotificationAndSession()
                }

                override fun onDone(utteranceId: String?) {
                    val idx = utteranceId?.removePrefix("p_")?.toIntOrNull() ?: return
                    val cur = _state.value
                    if (!cur.isPlaying) return
                    val nextIdx = idx + 1
                    if (nextIdx < cur.paragraphs.size) {
                        speakParagraph(nextIdx)
                    } else {
                        _state.update { it.copy(isPlaying = false, isPaused = false) }
                        cur.bookId?.let { onChapterFinished?.invoke(it, cur.chapterIndex) }
                        updateNotificationAndSession()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.update { it.copy(isPlaying = false, error = "Text-to-speech encountered an audio error.") }
                    updateNotificationAndSession()
                }
            })
            val voices = runCatching {
                engine.voices?.filter { !it.isNetworkConnectionRequired }
                    ?.map { it.name }
                    ?.sorted()
                    .orEmpty()
            }.getOrDefault(emptyList())
            _state.update { it.copy(isReady = true, availableVoices = voices, error = null) }
        } else {
            _state.update {
                it.copy(
                    isReady = false,
                    error = "No Text-to-Speech engine is available on this device.",
                )
            }
        }
    }

    fun startReading(
        bookId: String,
        bookTitle: String,
        chapterTitle: String,
        chapterIndex: Int,
        paragraphs: List<String>,
        startIndex: Int = 0,
        speed: Float = 1.0f,
        voiceName: String? = null,
    ) {
        if (paragraphs.isEmpty()) {
            _state.update { it.copy(error = "No readable text found in this chapter.") }
            return
        }
        val clamped = startIndex.coerceIn(0, paragraphs.lastIndex)
        _state.update {
            it.copy(
                bookId = bookId,
                bookTitle = bookTitle,
                chapterTitle = chapterTitle,
                chapterIndex = chapterIndex,
                paragraphs = paragraphs,
                currentParagraphIndex = clamped,
                speed = speed.coerceIn(0.5f, 2.5f),
                selectedVoiceName = voiceName,
                error = null,
            )
        }
        applySpeedAndVoice(speed, voiceName)
        if (requestAudioFocus()) {
            startForeground(NOTIFICATION_ID, buildNotification())
            speakParagraph(clamped)
        } else {
            _state.update { it.copy(isPlaying = false, isPaused = true, error = "Audio focus unavailable.") }
        }
    }

    fun pause() {
        tts?.stop()
        _state.update { it.copy(isPlaying = false, isPaused = true) }
        updateNotificationAndSession()
    }

    fun resume() {
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return
        if (requestAudioFocus()) {
            _state.update { it.copy(isPlaying = true, isPaused = false, error = null) }
            speakParagraph(cur.currentParagraphIndex)
        }
    }

    fun nextParagraph() {
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return
        val next = (cur.currentParagraphIndex + 1).coerceAtMost(cur.paragraphs.lastIndex)
        _state.update { it.copy(currentParagraphIndex = next) }
        if (cur.isPlaying) speakParagraph(next) else updateNotificationAndSession()
    }

    fun previousParagraph() {
        val cur = _state.value
        if (cur.paragraphs.isEmpty()) return
        val prev = (cur.currentParagraphIndex - 1).coerceAtLeast(0)
        _state.update { it.copy(currentParagraphIndex = prev) }
        if (cur.isPlaying) speakParagraph(prev) else updateNotificationAndSession()
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(speed = clamped) }
        tts?.setSpeechRate(clamped)
        if (_state.value.isPlaying) speakParagraph(_state.value.currentParagraphIndex)
    }

    fun setVoice(voiceName: String?) {
        _state.update { it.copy(selectedVoiceName = voiceName) }
        applySpeedAndVoice(_state.value.speed, voiceName)
        if (_state.value.isPlaying) speakParagraph(_state.value.currentParagraphIndex)
    }

    fun stopNarration() {
        tts?.stop()
        abandonAudioFocus()
        _state.update { it.copy(isPlaying = false, isPaused = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun applySpeedAndVoice(speed: Float, voiceName: String?) {
        val engine = tts ?: return
        engine.setSpeechRate(speed.coerceIn(0.5f, 2.5f))
        if (!voiceName.isNullOrBlank()) {
            engine.voices?.firstOrNull { it.name == voiceName }?.let { engine.voice = it }
        }
    }

    private fun speakParagraph(index: Int) {
        val text = _state.value.paragraphs.getOrNull(index) ?: return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "p_$index")
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return false
        val listener = AudioManager.OnAudioFocusChangeListener { focus ->
            when (focus) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                -> if (_state.value.isPlaying) pause()
                AudioManager.AUDIOFOCUS_GAIN -> if (_state.value.isPaused) resume()
            }
        }
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener(listener)
            .build()
        audioFocusRequest = req
        return am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
    }

    private fun setupMediaSession() {
        mediaSession = MediaSessionCompat(this, "VellumTtsSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSkipToNext() = nextParagraph()
                override fun onSkipToPrevious() = previousParagraph()
                override fun onStop() = stopNarration()
            })
            isActive = true
        }
    }

    private fun updateNotificationAndSession() {
        val cur = _state.value
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_STOP,
            )
            .setState(
                when {
                    cur.isPlaying -> PlaybackStateCompat.STATE_PLAYING
                    cur.isPaused -> PlaybackStateCompat.STATE_PAUSED
                    else -> PlaybackStateCompat.STATE_STOPPED
                },
                cur.currentParagraphIndex.toLong(),
                cur.speed,
            )
            .build()
        mediaSession?.setPlaybackState(playbackState)
        mediaSession?.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, cur.bookTitle.ifBlank { "Vellum Reader" })
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, cur.chapterTitle.ifBlank { "Read Aloud" })
                .build(),
        )
        val nm = getSystemService(NotificationManager::class.java)
        if (cur.isActive) nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val cur = _state.value
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val prevIntent = PendingIntent.getService(this, 1, Intent(this, VellumTtsService::class.java).setAction(ACTION_PREV), flags)
        val toggleIntent = PendingIntent.getService(this, 2, Intent(this, VellumTtsService::class.java).setAction(ACTION_TOGGLE_PLAY_PAUSE), flags)
        val nextIntent = PendingIntent.getService(this, 3, Intent(this, VellumTtsService::class.java).setAction(ACTION_NEXT), flags)
        val stopIntent = PendingIntent.getService(this, 4, Intent(this, VellumTtsService::class.java).setAction(ACTION_STOP), flags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(cur.bookTitle.ifBlank { "Vellum" })
            .setContentText(cur.chapterTitle.ifBlank { "Paragraph ${cur.currentParagraphIndex + 1} of ${cur.paragraphs.size}" })
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(cur.isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(
                if (cur.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (cur.isPlaying) "Pause" else "Play",
                toggleIntent,
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Read Aloud Narration",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Playback controls for Vellum Text-to-Speech narration."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        mediaSession?.release()
        abandonAudioFocus()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "vellum_tts_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_TOGGLE_PLAY_PAUSE = "app.vellum.reader.tts.TOGGLE"
        const val ACTION_PREV = "app.vellum.reader.tts.PREV"
        const val ACTION_NEXT = "app.vellum.reader.tts.NEXT"
        const val ACTION_STOP = "app.vellum.reader.tts.STOP"
    }
}
