package vn.hoctiengtrung.tts

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import vn.hoctiengtrung.data.ClipState
import vn.hoctiengtrung.data.RATE
import vn.hoctiengtrung.data.clipState
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Ghi một từ ngắn để đo thanh điệu, nói xong thì tự dừng. Bản web: web/src/data/clip.ts
 * Lấy thẳng mẫu âm thanh từ micro (không qua nén) để đo được cao độ; bản ghi chỉ nằm trong bộ nhớ.
 */
class ClipRecorder {
    @Volatile private var stopNow = false
    private var track: AudioTrack? = null

    /** Dừng ngay và giữ phần đã ghi. */
    fun stop() { stopNow = true }

    /** null: không nghe thấy gì. Ném [IllegalStateException] khi không mở được micro. Huỷ coroutine là bỏ bản ghi. */
    @SuppressLint("MissingPermission") // Màn hình đã xin quyền trước khi gọi.
    suspend fun record(): FloatArray? = withContext(Dispatchers.IO) {
        stopNow = false
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(min > 0) { "no mic" }
        // VOICE_RECOGNITION: máy không tự chỉnh âm lượng và lọc ồn, hai thứ làm méo cao độ.
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(min, STEP * 8))
        }.getOrElse { throw IllegalStateException(it) }
        try {
            check(rec.state == AudioRecord.STATE_INITIALIZED) { "no mic" }
            rec.startRecording()
            check(rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "mic busy" }
            val parts = ArrayList<ShortArray>()
            val levels = ArrayList<Double>()
            while (true) {
                coroutineContext.ensureActive()
                val b = ShortArray(STEP)
                var n = 0
                while (n < STEP) { val r = rec.read(b, n, STEP - n); check(r > 0) { "mic lost" }; n += r }
                parts += b
                levels += sqrt(b.sumOf { (it / 32768.0) * (it / 32768.0) } / STEP)
                val st = clipState(levels, STEP * 1000.0 / RATE)
                if (st == ClipState.SILENT) return@withContext null
                if (st == ClipState.END || stopNow) break
            }
            FloatArray(parts.size * STEP) { parts[it / STEP][it % STEP] / 32768f }
        } finally {
            runCatching { rec.stop() }
            rec.release()
        }
    }

    fun play(pcm: FloatArray) {
        stopPlaying()
        // Bản ghi thường nhỏ: nâng lên cho dễ nghe lại.
        val top = max(0.05f, pcm.maxOf { abs(it) })
        val data = ShortArray(pcm.size) { (pcm[it] / top * 29000).toInt().toShort() }
        runCatching {
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(data.size * 2).build()
            t.write(data, 0, data.size)
            t.play()
            track = t
        }
    }

    fun stopPlaying() { runCatching { track?.release() }; track = null }

    private companion object { /** 50 ms mỗi khúc. */ const val STEP = RATE / 20 }
}
