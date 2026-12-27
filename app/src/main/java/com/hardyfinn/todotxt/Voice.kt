package com.hardyfinn.todotxt

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** whisper.cpp through JNI (see src/main/cpp). */
object Whisper {
    init { System.loadLibrary("todowhisper") }
    @JvmStatic external fun nativeInit(path: String): Long
    @JvmStatic external fun nativeTranscribe(handle: Long, audio: FloatArray, threads: Int): ByteArray
    @JvmStatic external fun nativeFree(handle: Long)
}

/**
 * Speak an item: record from the mic, then transcribe on the phone with Whisper (base.en, bundled).
 * Nothing leaves the phone; the app still has no internet permission.
 */
class Voice(private val context: Context) {
    private var handle = 0L
    private val loadLock = Mutex()
    @Volatile private var recording = false
    private var thread: Thread? = null
    private var buffer = ShortArray(0)
    private var count = 0

    /** Copies the model out of the APK once, then loads it. Safe to call repeatedly. */
    suspend fun prepare(): Boolean = withContext(Dispatchers.IO) {
        loadLock.withLock {
            if (handle != 0L) return@withLock true
            val file = File(context.filesDir, MODEL)
            val assetSize = runCatching { context.assets.openFd(MODEL).use { it.length } }.getOrDefault(-1L)
            if (!file.exists() || (assetSize > 0 && file.length() != assetSize)) {
                val tmp = File(context.filesDir, "$MODEL.tmp")
                context.assets.open(MODEL).use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 20) } }
                tmp.renameTo(file)
            }
            handle = Whisper.nativeInit(file.absolutePath)
            handle != 0L
        }
    }

    @SuppressLint("MissingPermission") // checked by the caller before start()
    fun start(): Boolean {
        if (recording) return true
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return false
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE),
        )
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }
        buffer = ShortArray(RATE * 10)
        count = 0
        recording = true
        rec.startRecording()
        thread = Thread {
            val chunk = ShortArray(RATE / 10)
            while (recording) {
                val n = rec.read(chunk, 0, chunk.size)
                if (n > 0) synchronized(this) {
                    if (count + n > MAX_SAMPLES) { recording = false } else {
                        if (count + n > buffer.size) buffer = buffer.copyOf(minOf(buffer.size * 2, MAX_SAMPLES))
                        System.arraycopy(chunk, 0, buffer, count, n)
                        count += n
                    }
                }
            }
            runCatching { rec.stop() }
            rec.release()
        }.also { it.start() }
        return true
    }

    val isRecording: Boolean get() = recording

    /** Stops recording and returns the audio as floats (-1..1). */
    fun stop(): FloatArray {
        recording = false
        thread?.join(1000)
        thread = null
        synchronized(this) {
            return FloatArray(count) { buffer[it] / 32768f }
        }
    }

    /** Transcribes; returns cleaned text, "" if nothing was heard. */
    suspend fun transcribe(audio: FloatArray): String {
        if (audio.size < RATE / 3) return ""
        if (!prepare()) return ""
        // Whisper wants at least 1 s; pad short clips with silence.
        val padded = if (audio.size < RATE + RATE / 4) audio.copyOf(RATE + RATE / 4) else audio
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
        val raw = withContext(Dispatchers.Default) {
            Whisper.nativeTranscribe(handle, padded, threads).toString(Charsets.UTF_8)
        }
        return clean(raw)
    }

    companion object {
        const val RATE = 16000
        const val MAX_SAMPLES = RATE * 60 // one minute is plenty for a to-do item
        const val MODEL = "ggml-base.en-q8_0.bin"

        /** Tidy Whisper output into one to-do line. "... hash car" or "hashtag car" at the end becomes "#car". */
        fun clean(raw: String): String {
            var s = raw.replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ") // [BLANK_AUDIO], (music) ...
                .replace(Regex("""\s+"""), " ").trim()
            s = s.replace(Regex("""(?i)[,.]?\s+(?:hash\s*tag|hash|tag)\s+([\p{L}\p{N}]+)[.!?]?$""")) { m ->
                " #" + m.groupValues[1].lowercase()
            }
            s = s.trimEnd('.', ' ')
            return s
        }
    }
}
