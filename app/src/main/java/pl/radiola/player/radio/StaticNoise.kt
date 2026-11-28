package pl.radiola.player.radio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generator "eteru": szum różowy pasma AM/FM, trzaski i lekki gwizd interferencji.
 * Grany równolegle ze strumieniem przez osobny AudioTrack, poziom sterowany z [Reception].
 */
class StaticNoise {
    @Volatile var level = 0f      // 0..1 ogólna głośność szumu
    @Volatile var crackle = 0f    // 0..1 gęstość trzasków
    @Volatile var whistle = 0f    // 0..1 gwizd heterodynowy
    @Volatile var burst = 0f      // jednorazowy impuls (potrząśnięcie telefonem)

    @Volatile private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "radiola-static").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        try { thread?.join(400) } catch (_: Throwable) {}
        thread = null
    }

    private fun loop() {
        val sr = 22050
        val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sr)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(max(minBuf, 8192))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Throwable) { running = false; return }

        track.play()
        val buf = ShortArray(512)
        val rnd = Random(System.nanoTime())
        var b0 = 0f; var b1 = 0f; var b2 = 0f
        var hp = 0f; var lastWhite = 0f
        var cur = 0f; var crackEnv = 0f; var crackSign = 1f
        var phase = 0.0; var t = 0.0
        var whistleCur = 0f

        while (running) {
            val target = level.coerceIn(0f, 1f)
            val cr = crackle
            val wTarget = whistle
            val wf = 950.0 + 650.0 * sin(t * 0.21) + 120.0 * sin(t * 1.7)
            for (i in buf.indices) {
                cur += (target - cur) * 0.0015f
                whistleCur += (wTarget - whistleCur) * 0.0008f
                val white = rnd.nextFloat() * 2f - 1f
                // szum różowy (Paul Kellet, wersja ekonomiczna)
                b0 = 0.99765f * b0 + white * 0.0990460f
                b1 = 0.96300f * b1 + white * 0.2965164f
                b2 = 0.57000f * b2 + white * 1.0526913f
                val pink = (b0 + b1 + b2 + white * 0.1848f) * 0.2f
                // lekki "syk" (górnoprzepustowy biały)
                hp = 0.6f * (hp + white - lastWhite); lastWhite = white
                var s = pink * 0.75f + hp * 0.18f

                // trzaski: krótkie impulsy z wykładniczym zanikiem
                val b = burst
                if (rnd.nextFloat() < cr * 0.0012f + b * 0.01f) {
                    crackEnv = 0.4f + rnd.nextFloat() * 0.6f
                    crackSign = if (rnd.nextBoolean()) 1f else -1f
                }
                if (crackEnv > 0.002f) {
                    s += crackSign * crackEnv * (0.6f + rnd.nextFloat() * 0.8f)
                    crackEnv *= 0.86f
                }
                if (whistleCur > 0.005f) {
                    phase += 2.0 * PI * wf / sr
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    s += sin(phase).toFloat() * whistleCur * 0.18f
                }
                val v = (s * cur).coerceIn(-1f, 1f)
                buf[i] = (v * 30000f).toInt().toShort()
            }
            burst *= 0.9f
            t += buf.size.toDouble() / sr
            try { track.write(buf, 0, buf.size) } catch (_: Throwable) { break }
        }
        try { track.stop() } catch (_: Throwable) {}
        track.release()
    }
}
