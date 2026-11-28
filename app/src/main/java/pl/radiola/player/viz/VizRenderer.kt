package pl.radiola.player.viz

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VizPreset(val file: String, val name: String)

object VizPresets {
    val all = listOf(
        VizPreset("p01_tunnel.glsl", "Tunel widma"),
        VizPreset("p02_kaleido.glsl", "Kalejdoskop"),
        VizPreset("p03_plasma.glsl", "Plazma basowa"),
        VizPreset("p04_warp.glsl", "Hipernapęd"),
        VizPreset("p05_metaballs.glsl", "Ciekły metal"),
        VizPreset("p06_aurora.glsl", "Zorza polarna"),
        VizPreset("p07_ring.glsl", "Pierścień oscyloskopu"),
        VizPreset("p08_julia.glsl", "Fraktal Julii"),
        VizPreset("p09_synthgrid.glsl", "Synthwave"),
        VizPreset("p10_bars.glsl", "Analizator Pro"),
    )
}

/**
 * Renderer wizualizacji (OpenGL ES 2.0).
 * Każdy preset to shader fragmentów, który dostaje poprzednią klatkę (feedback — smugi, zoom,
 * obrót jak w Milkdrop), teksturę widma (64 pasma + szczyty), przebieg (128 próbek),
 * bas/środek/górę, energię i impuls beatu. Render odbywa się w obniżonej rozdzielczości
 * do bufora ping-pong, a potem na ekran z lekką aberracją chromatyczną i winietą.
 */
class VizRenderer(private val ctx: Context) : GLSurfaceView.Renderer {

    @Volatile var requestedPreset = 0
    @Volatile var autoCycle = true
    /** Wywoływane (z wątku GL) gdy preset się zmienił — do pokazania nazwy w UI. */
    var onPresetChanged: ((Int) -> Unit)? = null

    private var common = ""
    private var footer = ""
    private var vert = ""
    private val programs = HashMap<Int, Int>()
    private val broken = HashSet<Int>()
    private var blitProg = 0
    private lateinit var quad: FloatBuffer

    private val fbo = IntArray(2)
    private val fboTex = IntArray(2)
    private var cur = 0
    private var fw = 0
    private var fh = 0
    private var sw = 0
    private var sh = 0

    private var specTex = 0
    private var waveTex = 0
    private val specBuf: ByteBuffer = ByteBuffer.allocateDirect(AudioAnalyzer.BANDS * 2).order(ByteOrder.nativeOrder())
    private val waveBuf: ByteBuffer = ByteBuffer.allocateDirect(AudioAnalyzer.WAVE).order(ByteOrder.nativeOrder())

    private var activePreset = -1
    private var presetStart = 0L
    private var startTime = 0L
    private var lastBeatCount = 0
    private var sBass = 0f
    private var sMid = 0f
    private var sTreble = 0f
    private var sLevel = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        programs.clear(); broken.clear()
        common = asset("shaders/common.glsl")
        footer = asset("shaders/footer.glsl")
        vert = asset("shaders/quad.vert")
        blitProg = link(vert, asset("shaders/blit.frag"))

        quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        quad.put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)).position(0)

        specTex = makeTex(AudioAnalyzer.BANDS, 2, GLES20.GL_LUMINANCE, null)
        waveTex = makeTex(AudioAnalyzer.WAVE, 1, GLES20.GL_LUMINANCE, null)
        startTime = SystemClock.elapsedRealtime()
        activePreset = -1
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        sw = width; sh = height
        // obniżona rozdzielczość wewnętrzna: płynność na telefonach, miękkie rozmycie smug
        val scale = min(0.6f, 900f / max(width, height).toFloat())
        fw = max(64, (width * scale).roundToInt())
        fh = max(64, (height * scale).roundToInt())
        if (fboTex[0] != 0) {
            GLES20.glDeleteTextures(2, fboTex, 0)
            GLES20.glDeleteFramebuffers(2, fbo, 0)
        }
        GLES20.glGenFramebuffers(2, fbo, 0)
        for (i in 0..1) {
            fboTex[i] = makeTex(fw, fh, GLES20.GL_RGBA, null)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[i])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTex[i], 0)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.elapsedRealtime()
        val t = (now - startTime) / 1000f
        val n = VizPresets.all.size

        // automatyczna zmiana presetu: co ~28 s, najlepiej na uderzeniu
        val beatCount = AudioAnalyzer.beatCount
        if (autoCycle && activePreset >= 0 && now - presetStart > 28000 &&
            (beatCount != lastBeatCount || now - presetStart > 34000)
        ) {
            requestedPreset = (activePreset + 1) % n
        }
        lastBeatCount = beatCount

        var want = requestedPreset.mod(n)
        var guard = 0
        while (want in broken && guard < n) { want = (want + 1) % n; guard++ }
        if (want != activePreset) {
            activePreset = want
            presetStart = now
            requestedPreset = want
            onPresetChanged?.invoke(want)
        }
        val prog = programFor(activePreset)
        if (prog == 0) return

        // dane audio → tekstury
        specBuf.position(0)
        for (i in 0 until AudioAnalyzer.BANDS) specBuf.put((AudioAnalyzer.bands[i].coerceIn(0f, 1f) * 255f).toInt().toByte())
        for (i in 0 until AudioAnalyzer.BANDS) specBuf.put((AudioAnalyzer.peaks[i].coerceIn(0f, 1f) * 255f).toInt().toByte())
        specBuf.position(0)
        waveBuf.position(0)
        for (i in 0 until AudioAnalyzer.WAVE) waveBuf.put(((AudioAnalyzer.wave[i].coerceIn(-1f, 1f) * 0.5f + 0.5f) * 255f).toInt().toByte())
        waveBuf.position(0)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, specTex)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, AudioAnalyzer.BANDS, 2, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, specBuf)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, waveTex)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, AudioAnalyzer.WAVE, 1, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, waveBuf)

        sBass += (AudioAnalyzer.bass - sBass) * 0.35f
        sMid += (AudioAnalyzer.mid - sMid) * 0.3f
        sTreble += (AudioAnalyzer.treble - sTreble) * 0.3f
        sLevel += (AudioAnalyzer.level - sLevel) * 0.3f
        val mix = ((now - presetStart) / 1600f).coerceIn(0.04f, 1f)

        // przebieg 1: preset → FBO (z poprzednią klatką jako wejściem)
        val nxt = 1 - cur
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[nxt])
        GLES20.glViewport(0, 0, fw, fh)
        GLES20.glUseProgram(prog)
        bindQuad(prog)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[cur])
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uPrev"), 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, specTex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uSpec"), 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, waveTex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uWave"), 2)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(prog, "uRes"), fw.toFloat(), fh.toFloat())
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uAspect"), fw.toFloat() / fh.toFloat())
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTime"), t % 3600f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uBass"), sBass)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uMid"), sMid)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uTreble"), sTreble)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uLevel"), sLevel)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uBeat"), AudioAnalyzer.beat)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uBeatCount"), (beatCount % 10000).toFloat())
        GLES20.glUniform1f(GLES20.glGetUniformLocation(prog, "uMix"), mix)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        // przebieg 2: FBO → ekran
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, sw, sh)
        GLES20.glUseProgram(blitProg)
        bindQuad(blitProg)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTex[nxt])
        GLES20.glUniform1i(GLES20.glGetUniformLocation(blitProg, "uTex"), 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(blitProg, "uBeat"), AudioAnalyzer.beat)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(blitProg, "uAspect"), sw.toFloat() / max(1, sh).toFloat())
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        cur = nxt
    }

    private fun bindQuad(prog: Int) {
        val loc = GLES20.glGetAttribLocation(prog, "aPos")
        if (loc < 0) return
        quad.position(0)
        GLES20.glEnableVertexAttribArray(loc)
        GLES20.glVertexAttribPointer(loc, 2, GLES20.GL_FLOAT, false, 0, quad)
    }

    private fun programFor(index: Int): Int {
        programs[index]?.let { return it }
        val p = VizPresets.all[index]
        val src = common + "\n" + asset("shaders/" + p.file) + "\n" + footer
        val prog = link(vert, src)
        if (prog == 0) { broken += index; return 0 }
        programs[index] = prog
        return prog
    }

    private fun asset(path: String): String =
        try { ctx.assets.open(path).bufferedReader().use { it.readText() } } catch (e: Throwable) { "" }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e("VizRenderer", "Shader error: " + GLES20.glGetShaderInfoLog(s))
            GLES20.glDeleteShader(s)
            return 0
        }
        return s
    }

    private fun link(vs: String, fs: String): Int {
        val v = compile(GLES20.GL_VERTEX_SHADER, vs)
        val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
        if (v == 0 || f == 0) return 0
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glBindAttribLocation(p, 0, "aPos")
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e("VizRenderer", "Link error: " + GLES20.glGetProgramInfoLog(p))
            GLES20.glDeleteProgram(p)
            return 0
        }
        return p
    }

    private fun makeTex(w: Int, h: Int, format: Int, data: ByteBuffer?): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, format, w, h, 0, format, GLES20.GL_UNSIGNED_BYTE, data)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }
}
