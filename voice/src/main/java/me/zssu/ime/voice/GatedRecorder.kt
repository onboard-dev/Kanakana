package me.zssu.ime.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Records the microphone and feeds the recognizer only while there is sound that looks like speech.
 * Quiet stretches (room noise, the seconds after the last word) are never given to the model, because
 * it turns them into nonsense words. A short run of true silence is fed once after each stretch of speech
 * so the recognizer can still close the sentence.
 */
class GatedRecorder(
    private val recognizer: Recognizer,
    private val sampleRate: Int,
    private val listener: RecognitionListener,
    private val main: Handler,
) {
    @Volatile private var stopRequested = false
    @Volatile private var cancelled = false
    private var record: AudioRecord? = null
    private var thread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        val chunk = sampleRate / 20 // 50 ms
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return false
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, sampleRate, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, max(minBuffer, chunk * 2 * 8))
        } catch (e: Exception) { return false }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }
        record = rec
        rec.startRecording()
        if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) { rec.release(); record = null; return false }
        thread = Thread({ loop(rec, chunk) }, "voice-recorder").apply { isDaemon = true; start() }
        return true
    }

    fun stop() { stopRequested = true }

    fun cancel() {
        cancelled = true
        stopRequested = true
    }

    private fun loop(rec: AudioRecord, chunk: Int) {
        val buffer = ShortArray(chunk)
        val preRoll = ArrayDeque<ShortArray>()
        var noiseFloor = 0.0
        var hangover = 0
        var spokeSinceFlush = false
        try {
            while (!stopRequested) {
                val read = rec.read(buffer, 0, chunk)
                if (read < 0) { post { listener.onError(IllegalStateException("read $read")) }; return }
                if (read == 0) continue
                val level = rms(buffer, read)
                // The floor follows the quiet frames only, so a voice never raises the bar.
                val voiced = level > max(MIN_LEVEL, noiseFloor * FLOOR_RATIO)
                if (!voiced) noiseFloor = if (noiseFloor == 0.0) level else noiseFloor * 0.95 + level * 0.05
                val frame = buffer.copyOf(read)
                if (voiced) {
                    if (hangover == 0) {
                        // Speech starts: give the model the sound just before it, so the first syllable survives.
                        preRoll.forEach { feed(it) }
                        preRoll.clear()
                    }
                    hangover = HANGOVER_CHUNKS
                    spokeSinceFlush = true
                    feed(frame)
                } else if (hangover > 0) {
                    hangover--
                    feed(frame)
                } else {
                    if (spokeSinceFlush) {
                        // Let the recognizer end the sentence on clean silence, once.
                        feed(ShortArray(sampleRate * 8 / 10))
                        spokeSinceFlush = false
                    }
                    preRoll.addLast(frame)
                    if (preRoll.size > PRE_ROLL_CHUNKS) preRoll.removeFirst()
                }
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
            record = null
        }
        if (!cancelled) {
            val final = runCatching { recognizer.finalResult }.getOrDefault("{}")
            post { listener.onFinalResult(final) }
        }
    }

    private fun feed(samples: ShortArray) {
        if (cancelled) return
        if (recognizer.acceptWaveForm(samples, samples.size)) {
            val result = recognizer.result
            post { listener.onResult(result) }
        } else {
            val partial = recognizer.partialResult
            post { listener.onPartialResult(partial) }
        }
    }

    private fun rms(samples: ShortArray, count: Int): Double {
        var sum = 0.0
        for (i in 0 until count) sum += samples[i].toDouble() * samples[i]
        return sqrt(sum / count)
    }

    private fun post(block: () -> Unit) { if (!cancelled) main.post(block) }

    private companion object {
        /** 16-bit RMS below which a frame is never speech; ordinary room noise sits well under this. */
        const val MIN_LEVEL = 350.0
        /** A frame must also be this many times louder than the running noise floor. */
        const val FLOOR_RATIO = 3.0
        const val HANGOVER_CHUNKS = 10 // 0.5 s kept after the last loud frame, for soft word endings
        const val PRE_ROLL_CHUNKS = 4 // 0.2 s kept before speech starts
    }
}
