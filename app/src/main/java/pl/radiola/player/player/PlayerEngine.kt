package pl.radiola.player.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import pl.radiola.player.AppExit
import pl.radiola.player.Prefs
import pl.radiola.player.radio.RadioBrowser
import pl.radiola.player.radio.Reception
import pl.radiola.player.viz.AudioAnalyzer
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Centralny silnik odtwarzania oparty o libVLC.
 * VLC obsługuje praktycznie każdy format: MP3, AAC, FLAC, ALAC, OGG/Opus, WMA, APE, WV, DSD,
 * MIDI*, MKV, AVI, MP4, MOV, WMV, FLV, TS, WebM, HLS/DASH, Icecast/Shoutcast i wiele innych.
 */
object PlayerEngine {
    private const val TAG = "PlayerEngine"

    enum class Repeat { OFF, ALL, ONE }

    data class State(
        val queue: List<Track> = emptyList(),
        val index: Int = -1,
        val playing: Boolean = false,
        val buffering: Boolean = false,
        val stopped: Boolean = true,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val volume: Int = 80,
        val shuffle: Boolean = false,
        val repeat: Repeat = Repeat.OFF,
        val nowPlaying: String = "",
        val error: String? = null,
        val hasVideo: Boolean = false,
    ) {
        val current: Track? get() = queue.getOrNull(index)
        val progress: Float
            get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        val isRadio: Boolean get() = current?.isStream == true
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private lateinit var app: Context
    private var libVlc: LibVLC? = null
    private var player: MediaPlayer? = null
    private var currentMedia: Media? = null
    private var currentPfd: ParcelFileDescriptor? = null
    var audioSessionId: Int = 0
        private set

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var metaJob: Job? = null
    private var lastPosEmit = 0L
    private var streamRetries = 0

    @Volatile private var receptionGain = 1f
    private var duck = 1f
    private var lastAppliedVolume = -1

    fun init(ctx: Context) {
        app = ctx.applicationContext
        _state.update { it.copy(volume = Prefs.volume.value) }
    }

    // ---------------------------------------------------------------- VLC

    private fun ensurePlayer(): MediaPlayer {
        player?.let { return it }
        val am = app.getSystemService(AudioManager::class.java)
        audioSessionId = try { am.generateAudioSessionId() } catch (e: Throwable) { 0 }
        val base = arrayListOf(
            "--http-reconnect",
            "--audio-time-stretch",
            "--no-drop-late-frames",
            "--no-skip-frames",
        )
        val vlc: LibVLC = try {
            if (audioSessionId > 0) {
                LibVLC(app, ArrayList(base + "--audiotrack-session-id=$audioSessionId"))
            } else LibVLC(app, base)
        } catch (e: Throwable) {
            Log.w(TAG, "LibVLC init with session id failed, fallback", e)
            audioSessionId = 0
            try { LibVLC(app, base) } catch (e2: Throwable) { LibVLC(app) }
        }
        libVlc = vlc
        val mp = MediaPlayer(vlc)
        mp.setEventListener(MediaPlayer.EventListener { ev -> onVlcEvent(ev) })
        player = mp
        applyTone(Prefs.tone.value)
        return mp
    }

    private fun onVlcEvent(ev: MediaPlayer.Event) {
        if (AppExit.quitting) return
        when (ev.type) {
            MediaPlayer.Event.Playing -> {
                streamRetries = 0
                _state.update { it.copy(playing = true, buffering = false, stopped = false, error = null) }
                PlaybackService.refresh()
            }
            MediaPlayer.Event.Paused -> {
                _state.update { it.copy(playing = false) }
                PlaybackService.refresh()
            }
            MediaPlayer.Event.Stopped -> {
                _state.update { it.copy(playing = false, buffering = false) }
                PlaybackService.refresh()
            }
            MediaPlayer.Event.Buffering -> {
                val b = ev.buffering
                _state.update { it.copy(buffering = b < 100f) }
            }
            MediaPlayer.Event.TimeChanged -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastPosEmit > 200) {
                    lastPosEmit = now
                    val t = ev.timeChanged
                    _state.update { it.copy(positionMs = t) }
                }
            }
            MediaPlayer.Event.LengthChanged -> {
                val l = ev.lengthChanged
                if (l > 0) _state.update { it.copy(durationMs = l) }
            }
            MediaPlayer.Event.Vout -> {
                val c = ev.voutCount
                _state.update { it.copy(hasVideo = c > 0 || (it.current?.isVideo == true)) }
            }
            MediaPlayer.Event.EndReached -> main.post { onEnded() }
            MediaPlayer.Event.EncounteredError -> main.post {
                val cur = _state.value.current
                _state.update { it.copy(playing = false, buffering = false, error = "Nie udało się odtworzyć: ${cur?.title ?: ""}") }
                if (cur != null && !cur.isStream && _state.value.queue.size > 1) {
                    main.postDelayed({ next(auto = true) }, 900)
                }
            }
            else -> Unit
        }
    }

    private fun buildMedia(vlc: LibVLC, t: Track): Media {
        val uri = Uri.parse(t.uri)
        return if (uri.scheme == "content") {
            val pfd = app.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Brak dostępu do pliku")
            val old = currentPfd
            currentPfd = pfd
            main.postDelayed({ try { old?.close() } catch (_: Throwable) {} }, 1500)
            Media(vlc, pfd.fileDescriptor)
        } else {
            Media(vlc, uri)
        }
    }

    private fun startCurrent() {
        if (AppExit.quitting) return
        val t = _state.value.current ?: return
        val mp = ensurePlayer()
        val vlc = libVlc ?: return
        val media = try {
            buildMedia(vlc, t)
        } catch (e: Throwable) {
            _state.update { it.copy(error = "Nie można otworzyć: ${e.message}", playing = false) }
            return
        }
        try {
            media.setHWDecoderEnabled(true, false)
            if (t.isStream) {
                media.addOption(":network-caching=2500")
            } else {
                media.addOption(":file-caching=600")
            }
            if (!t.isVideo && !t.isStream) media.addOption(":no-video-title-show")
        } catch (_: Throwable) {}

        mp.setMedia(media)
        media.release() // odtwarzacz trzyma własną referencję
        currentMedia = media

        _state.update {
            it.copy(
                positionMs = 0L, durationMs = t.durationMs, nowPlaying = "", error = null,
                hasVideo = t.isVideo, buffering = true, stopped = false,
            )
        }
        if (requestFocus()) {
            mp.play()
        }
        applyVolume(force = true)
        PlaybackService.start(app)
        Reception.onTrackChanged(t)
        AudioAnalyzer.ensureStarted(app, audioSessionId)
        if (t.isStream && t.stationUuid != null) RadioBrowser.click(t.stationUuid)
        startMetaPolling()
    }

    private fun startMetaPolling() {
        metaJob?.cancel()
        metaJob = scope.launch {
            while (isActive) {
                delay(2000)
                val m = currentMedia ?: continue
                val np = try {
                    m.getMeta(IMedia.Meta.NowPlaying)
                } catch (_: Throwable) { null }
                val title = try { m.getMeta(IMedia.Meta.Title) } catch (_: Throwable) { null }
                val artist = try { m.getMeta(IMedia.Meta.Artist) } catch (_: Throwable) { null }
                val cur = _state.value.current ?: continue
                if (!np.isNullOrBlank() && np != _state.value.nowPlaying) {
                    _state.update { it.copy(nowPlaying = np.trim()) }
                    PlaybackService.refresh()
                }
                // Uzupełnij metadane plików, które przyszły bez tytułu (np. otwarte przez URL)
                if (!cur.isStream && (cur.title.isBlank() || cur.title == cur.uri.substringAfterLast('/')) && !title.isNullOrBlank()) {
                    val fixed = cur.copy(title = title, artist = artist ?: cur.artist)
                    _state.update { s ->
                        s.copy(queue = s.queue.toMutableList().also { q -> if (s.index in q.indices) q[s.index] = fixed })
                    }
                    PlaybackService.refresh()
                }
            }
        }
    }

    private fun onEnded() {
        if (AppExit.quitting) return
        val cur = _state.value.current
        if (cur?.isStream == true) {
            // strumień zerwany: spróbuj ponownie kilka razy
            if (streamRetries < 4) {
                streamRetries++
                main.postDelayed({ startCurrent() }, 1500L * streamRetries)
            } else {
                _state.update { it.copy(playing = false, error = "Stacja przestała nadawać") }
            }
            return
        }
        next(auto = true)
    }

    // ---------------------------------------------------------------- API

    fun playQueue(tracks: List<Track>, start: Int = 0) {
        if (tracks.isEmpty()) return
        _state.update { it.copy(queue = tracks, index = start.coerceIn(0, tracks.lastIndex)) }
        startCurrent()
    }

    fun playTrack(t: Track) = playQueue(listOf(t), 0)

    fun enqueue(t: Track) {
        val s = _state.value
        if (s.queue.isEmpty()) { playTrack(t); return }
        _state.update { it.copy(queue = it.queue + t) }
    }

    fun playAt(index: Int) {
        if (index !in _state.value.queue.indices) return
        _state.update { it.copy(index = index) }
        startCurrent()
    }

    fun removeAt(index: Int) {
        val s = _state.value
        if (index !in s.queue.indices) return
        if (index == s.index) {
            val q = s.queue.toMutableList().also { it.removeAt(index) }
            if (q.isEmpty()) { stop(); _state.update { it.copy(queue = emptyList(), index = -1) }; return }
            _state.update { it.copy(queue = q, index = index.coerceAtMost(q.lastIndex)) }
            startCurrent()
        } else {
            val q = s.queue.toMutableList().also { it.removeAt(index) }
            _state.update { it.copy(queue = q, index = if (index < s.index) s.index - 1 else s.index) }
        }
    }

    fun togglePlay() {
        val s = _state.value
        if (s.current == null) return
        if (s.playing) pause() else play()
    }

    fun play() {
        if (AppExit.quitting) return
        val s = _state.value
        val mp = player
        if (s.current == null) return
        if (mp == null || s.stopped || currentMedia == null) { startCurrent(); return }
        if (requestFocus()) {
            mp.play()
            PlaybackService.start(app)
            Reception.onTrackChanged(s.current)
        }
    }

    fun pause() {
        val mp = player ?: return
        if (_state.value.isRadio) {
            // radio nie pauzujemy (strumień "na żywo") — zatrzymujemy
            mp.stop()
            _state.update { it.copy(playing = false, stopped = true) }
            Reception.stop()
            PlaybackService.refresh()
            return
        }
        mp.pause()
    }

    fun stop() {
        player?.stop()
        metaJob?.cancel()
        Reception.stop()
        _state.update { it.copy(playing = false, buffering = false, stopped = true, positionMs = 0L) }
        abandonFocus()
        PlaybackService.stopService()
    }

    fun next(auto: Boolean = false) {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (auto && s.repeat == Repeat.ONE) { startCurrent(); return }
        val n = when {
            s.shuffle && s.queue.size > 1 -> {
                var r: Int
                do { r = Random.nextInt(s.queue.size) } while (r == s.index)
                r
            }
            s.index + 1 < s.queue.size -> s.index + 1
            s.repeat == Repeat.ALL || !auto -> 0
            else -> { stop(); return }
        }
        _state.update { it.copy(index = n) }
        startCurrent()
    }

    fun prev() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (s.positionMs > 4000 && s.current?.isStream != true) { seekTo(0); return }
        val p = if (s.index - 1 >= 0) s.index - 1 else s.queue.lastIndex
        _state.update { it.copy(index = p) }
        startCurrent()
    }

    fun seekTo(ms: Long) {
        val mp = player ?: return
        val s = _state.value
        if (s.current?.isStream == true) return
        val target = ms.coerceIn(0L, if (s.durationMs > 0) s.durationMs else Long.MAX_VALUE)
        mp.setTime(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun seekFraction(f: Float) {
        val d = _state.value.durationMs
        if (d > 0) seekTo((d * f.coerceIn(0f, 1f)).toLong())
    }

    fun setVolume(v: Int) {
        val vol = v.coerceIn(0, 100)
        _state.update { it.copy(volume = vol) }
        Prefs.setVolume(vol)
        applyVolume()
    }

    fun toggleShuffle() = _state.update { it.copy(shuffle = !it.shuffle) }

    fun cycleRepeat() = _state.update {
        it.copy(repeat = when (it.repeat) { Repeat.OFF -> Repeat.ALL; Repeat.ALL -> Repeat.ONE; Repeat.ONE -> Repeat.OFF })
    }

    /** Wywoływane przez symulator odbioru (akcelerometr) ~20 razy na sekundę. */
    fun setReceptionGain(g: Float) {
        receptionGain = g.coerceIn(0f, 1f)
        main.post { applyVolume() }
    }

    private fun applyVolume(force: Boolean = false) {
        val mp = player ?: return
        val v = (_state.value.volume * receptionGain * duck).roundToInt().coerceIn(0, 100)
        if (force || v != lastAppliedVolume) {
            lastAppliedVolume = v
            try { mp.setVolume(v) } catch (_: Throwable) {}
        }
    }

    /**
     * Suwak BARWA: korektor VLC przechylony między basem a sopranami.
     * 0 = ciepło (więcej basu), 0.5 = płasko, 1 = jasno (więcej góry).
     */
    fun setTone(v: Float) {
        val t = v.coerceIn(0f, 1f)
        Prefs.setTone(t)
        applyTone(t)
    }

    private fun applyTone(v: Float) {
        val mp = player ?: return
        try {
            val tilt = (v - 0.5f) * 2f // -1..1
            if (kotlin.math.abs(tilt) < 0.03f) { mp.setEqualizer(null); return }
            val eq = MediaPlayer.Equalizer.create()
            val n = MediaPlayer.Equalizer.getBandCount()
            for (i in 0 until n) {
                val pos = if (n > 1) i.toFloat() / (n - 1) * 2f - 1f else 0f // -1 (bas) .. 1 (góra)
                eq.setAmp(i, (tilt * pos * 9f).coerceIn(-12f, 12f))
            }
            eq.setPreAmp(-kotlin.math.abs(tilt) * 4f)
            mp.setEqualizer(eq)
        } catch (_: Throwable) { }
    }

    /** Pełne zwolnienie VLC i zasobów (przy zamykaniu aplikacji). */
    fun shutdown() {
        metaJob?.cancel()
        scope.cancel()
        main.removeCallbacksAndMessages(null) // zaplanowane ponowienia strumienia / „następny”
        val mp = player
        player = null
        try { mp?.setEventListener(null as MediaPlayer.EventListener?) } catch (_: Throwable) {}
        try { mp?.setVolume(0) } catch (_: Throwable) {}
        try { mp?.stop() } catch (_: Throwable) {}
        // widoki wideo wolno odpinać tylko z wątku głównego (przy zamykaniu działamy w tle)
        if (Looper.myLooper() == Looper.getMainLooper()) try { mp?.detachViews() } catch (_: Throwable) {}
        try { mp?.release() } catch (_: Throwable) {}
        try { libVlc?.release() } catch (_: Throwable) {}
        libVlc = null
        currentMedia = null
        try { currentPfd?.close() } catch (_: Throwable) {}
        currentPfd = null
        abandonFocus()
        _state.update { State(volume = it.volume, queue = it.queue, index = it.index) }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    // ---------------------------------------------------------------- wideo

    fun attachVideo(layout: VLCVideoLayout) {
        if (AppExit.quitting) return
        val mp = ensurePlayer()
        try { mp.detachViews() } catch (_: Throwable) {}
        try {
            mp.attachViews(layout, null, true, false)
            mp.setVideoTrackEnabled(true)
        } catch (e: Throwable) { Log.w(TAG, "attachViews", e) }
    }

    fun detachVideo() {
        val mp = player ?: return
        try {
            mp.detachViews()
            if (_state.value.hasVideo) mp.setVideoTrackEnabled(false)
        } catch (_: Throwable) {}
    }

    // ---------------------------------------------------------------- audio focus

    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnGain = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> { resumeOnGain = false; pause() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.playing && !_state.value.isRadio) { resumeOnGain = true; pause() }
                else if (_state.value.isRadio) { duck = 0f; applyVolume() }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> { duck = 0.3f; applyVolume() }
            AudioManager.AUDIOFOCUS_GAIN -> {
                duck = 1f; applyVolume()
                if (resumeOnGain) { resumeOnGain = false; play() }
            }
        }
    }

    private fun requestFocus(): Boolean {
        val am = app.getSystemService(AudioManager::class.java)
        val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener, main)
            .setWillPauseWhenDucked(false)
            .build().also { focusRequest = it }
        duck = 1f
        return am.requestAudioFocus(req) != AudioManager.AUDIOFOCUS_REQUEST_FAILED
    }

    private fun abandonFocus() {
        val am = app.getSystemService(AudioManager::class.java)
        focusRequest?.let { am.abandonAudioFocusRequest(it) }
    }
}
