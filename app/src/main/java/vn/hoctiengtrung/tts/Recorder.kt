package vn.hoctiengtrung.tts

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Ghi âm giọng người học ở phần Thi nói. Bản ghi nằm trong thư mục tạm của app và bị xoá khi rời đề.
 * Bản web: web/src/data/recorder.ts
 */
class Recorder(private val context: Context) {
    private val dir = File(context.cacheDir, "speak")
    private var rec: MediaRecorder? = null
    private var file: File? = null
    private var player: MediaPlayer? = null

    /** Bắt đầu ghi vào bản ghi mang tên [name]; false nếu không mở được micro. */
    fun start(name: String): Boolean {
        dir.mkdirs()
        val out = File(dir, "$name.m4a")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(96000)
            r.setOutputFile(out.absolutePath)
            r.prepare()
            r.start()
            rec = r; file = out
        }.onFailure { runCatching { r.release() } }.isSuccess
    }

    /** Dừng ghi; trả về bản ghi, hoặc null nếu chưa ghi được gì (bấm dừng quá nhanh). */
    fun stop(): File? {
        val r = rec ?: return null
        rec = null
        val ok = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        return file?.takeIf { ok && it.length() > 0 }
    }

    fun play(f: File) {
        stopPlaying()
        val p = MediaPlayer()
        player = p
        runCatching {
            p.setDataSource(f.absolutePath)
            p.setOnCompletionListener { stopPlaying() }
            p.prepare()
            p.start()
        }.onFailure { stopPlaying() }
    }

    fun stopPlaying() { runCatching { player?.release() }; player = null }

    /** Dừng mọi thứ và xoá các bản ghi. */
    fun clear() { stop(); stopPlaying(); dir.deleteRecursively() }
}
