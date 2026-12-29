package vn.hoctiengtrung.tts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import vn.hoctiengtrung.data.content.AudioEntity
import java.text.Normalizer
import java.util.Locale

/** "mǎ" → "ma3", "lǜ" → "lv4", thanh nhẹ → số 5. Cùng quy tắc với tools/audio_pack.py. */
fun syllableKey(pinyin: String): String {
    var tone = 5
    val out = StringBuilder()
    for (c in Normalizer.normalize(pinyin.lowercase(), Normalizer.Form.NFD)) {
        val t = "\u0304\u0301\u030c\u0300".indexOf(c)
        when {
            t >= 0 -> tone = t + 1
            c == '\u0308' -> { out.setLength(out.length - 1); out.append('v') }
            else -> out.append(c)
        }
    }
    return "$out$tone"
}

/**
 * Phát âm tiếng Trung. Từ và âm tiết có bản ghi âm thì phát giọng người thật (nguồn: audio-cmn, CC BY-SA 4.0; các file MP3
 * nối liền trong assets/audio/<gói>.bin, vị trí ở bảng audio của content.db). Còn lại dùng Text-to-Speech có sẵn trên máy (chạy offline khi đã tải giọng).
 * Ưu tiên engine "Dịch vụ lời nói của Google" — giọng tự nhiên và phổ biến nhất trên Android.
 */
class Speaker(private val context: Context, loadAudio: suspend () -> List<AudioEntity>) {

    enum class Status { LOADING, READY, MISSING_DATA, UNAVAILABLE }

    private val _status = MutableStateFlow(Status.LOADING)
    val status: StateFlow<Status> = _status

    private val _engineName = MutableStateFlow("")
    val engineName: StateFlow<String> = _engineName

    private var tts: TextToSpeech? = null
    private var rate = 0.9f
    private var preferredVoice = ""

    /** Các giọng tiếng Trung (giản thể) đã cài trên máy, để chọn trong Cài đặt. */
    private val _voices = MutableStateFlow<List<VoiceInfo>>(emptyList())
    val voices: StateFlow<List<VoiceInfo>> = _voices

    /** Chỉ có giọng tiếng Trung cần mạng: mất mạng là im lặng, nên nhắc tải giọng về máy. */
    private val _networkOnly = MutableStateFlow(false)
    val networkOnly: StateFlow<Boolean> = _networkOnly

    data class VoiceInfo(val name: String, val label: String)

    @Volatile private var recordings: Map<String, AudioEntity> = emptyMap()
    private var humanVoice = true
    private var player: MediaPlayer? = null

    /** Câu đang được đọc trong một bài hội thoại (thứ tự trong lines), -1 khi không đọc. */
    private val _line = MutableStateFlow(-1)
    val line: StateFlow<Int> = _line
    @Volatile private var turn = 0
    @Volatile private var lastLine = -1

    /** Lượt đọc cả bài bị thay hoặc dừng: bỏ dấu câu đang đọc, báo hiệu tới muộn của lượt cũ không còn tác dụng. */
    private fun endDialogue() { turn++; _line.value = -1 }

    private val progress = object : UtteranceProgressListener() {
        private fun lineOf(id: String?) = id?.removePrefix("dlg$turn-")?.takeIf { it != id }?.toIntOrNull()
        override fun onStart(id: String?) { lineOf(id)?.let { _line.value = it } }
        override fun onDone(id: String?) { if (lineOf(id) == lastLine) endDialogue() }
        @Deprecated("Deprecated in Java") override fun onError(id: String?) = onDone(id)
    }
    private val handler = Handler(Looper.getMainLooper())

    init {
        start()
        CoroutineScope(Dispatchers.IO).launch { recordings = runCatching { loadAudio().associateBy { it.text } }.getOrDefault(emptyMap()) }
    }

    fun setHumanVoice(on: Boolean) { humanVoice = on }

    /** Phát được ngay: có bản ghi âm hoặc giọng máy đã sẵn sàng. */
    fun canSpeak(text: String) = _status.value == Status.READY || (humanVoice && text in recordings)

    /** Phát bản ghi âm; trả về false nếu không mở được (để đọc bằng giọng máy). */
    private fun playRecording(row: AudioEntity, slow: Boolean): Boolean = runCatching {
        val p = MediaPlayer()
        player = p
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        context.assets.openFd("audio/${row.pack}.bin").use { p.setDataSource(it.fileDescriptor, it.startOffset + row.start, row.size.toLong()) }
        p.setOnCompletionListener { stopRecording(it) }
        p.setOnErrorListener { mp, _, _ -> stopRecording(mp); true }
        p.prepare()
        if (slow) p.playbackParams = p.playbackParams.setSpeed(0.7f)
        p.start()
    }.onFailure { stopRecording(player) }.isSuccess

    private fun stopRecording(p: MediaPlayer?) {
        if (p == null) return
        if (player === p) player = null
        runCatching { p.release() }
    }

    /** Đọc một âm tiết ("mǎ"): bản ghi âm nếu có, không thì đọc chữ ví dụ bằng giọng máy. */
    fun speakSyllable(pinyin: String, hanzi: String, slowTts: Boolean = false) {
        val row = if (humanVoice) recordings[syllableKey(pinyin)] else null
        stop()
        if (row == null || !playRecording(row, slow = false)) speak(hanzi, slowTts)
    }

    private fun start() {
        val google = "com.google.android.tts"
        val hasGoogle = runCatching { context.packageManager.getPackageInfo(google, 0) }.isSuccess
        val listener = TextToSpeech.OnInitListener { code -> onInit(code) }
        tts = if (hasGoogle) TextToSpeech(context, listener, google) else TextToSpeech(context, listener)
    }

    private fun onInit(code: Int) {
        val t = tts ?: return
        if (code != TextToSpeech.SUCCESS) {
            _status.value = Status.UNAVAILABLE
            return
        }
        _engineName.value = runCatching {
            val pkg = t.defaultEngine
            t.engines.firstOrNull { it.name == pkg }?.label ?: pkg
        }.getOrDefault("")
        t.setOnUtteranceProgressListener(progress)
        val result = t.setLanguage(Locale.SIMPLIFIED_CHINESE)
        _status.value = when (result) {
            TextToSpeech.LANG_MISSING_DATA -> Status.MISSING_DATA
            TextToSpeech.LANG_NOT_SUPPORTED -> Status.MISSING_DATA
            else -> Status.READY
        }
        _networkOnly.value = _status.value == Status.READY && zhVoices(t).isEmpty() &&
            runCatching { t.voices.orEmpty().any { it.locale.language == "zh" } }.getOrDefault(false)
        if (_status.value == Status.READY) {
            _voices.value = zhVoices(t).mapIndexed { i, v ->
                val gender = when {
                    v.name.contains("female", true) -> " · nữ"
                    v.name.contains("male", true) -> " · nam"
                    else -> ""
                }
                VoiceInfo(v.name, "Giọng ${i + 1}$gender")
            }
            applyVoice(t)
            t.setSpeechRate(rate)
        }
    }

    /** Chọn giọng zh-CN chất lượng cao nhất, ưu tiên giọng không cần mạng. */
    private fun bestVoice(t: TextToSpeech): Voice? = runCatching {
        t.voices
            ?.filter { it.locale.language == "zh" && (it.locale.country == "CN" || it.locale.country.isEmpty()) }
            ?.filter { !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            ?.sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }.thenByDescending { it.quality })
            ?.firstOrNull()
    }.getOrNull()

    /** Chọn giọng theo tên (rỗng = tự chọn giọng tốt nhất). */
    fun setVoice(name: String) {
        preferredVoice = name
        tts?.let { if (_status.value == Status.READY) applyVoice(it) }
    }

    private fun applyVoice(t: TextToSpeech) {
        val v = zhVoices(t).firstOrNull { it.name == preferredVoice } ?: bestVoice(t)
        v?.let { t.voice = it }
    }

    fun setRate(value: Float) {
        rate = value
        tts?.setSpeechRate(value)
    }

    fun speak(text: String, slow: Boolean = false) {
        endDialogue()
        stopRecording(player)
        handler.removeCallbacksAndMessages(null)
        val row = if (humanVoice) recordings[text] else null
        if (row != null) {
            tts?.stop()
            if (playRecording(row, slow)) return
        }
        if (_status.value == Status.READY) retrying { speakTts(it, text, slow) }
    }

    /**
     * Android có thể tắt dịch vụ đọc khi app nằm nền; lệnh đầu tiên sau đó bị từ chối trong lúc nối lại.
     * [say] trả về false thì thử lại, lần thứ hai vẫn hỏng thì khởi động lại giọng đọc. Lệnh đọc mới sẽ huỷ lệnh đang chờ.
     */
    private fun retrying(attempt: Int = 1, say: (TextToSpeech) -> Boolean) {
        handler.removeCallbacksAndMessages(null)
        val t = tts ?: return
        if (_status.value == Status.READY && say(t)) return
        if (attempt == 2) restart()
        if (attempt < 10) handler.postDelayed({ retrying(attempt + 1, say) }, 400)
    }

    private fun speakTts(t: TextToSpeech, text: String, slow: Boolean): Boolean {
        if (!slow) {
            t.setSpeechRate(rate)
            return t.speak(text, TextToSpeech.QUEUE_FLUSH, null, text.hashCode().toString()) == TextToSpeech.SUCCESS
        }
        // Đọc chậm: tách theo dấu câu, nghỉ giữa các vế cho dễ nghe từng cụm.
        t.setSpeechRate(rate * 0.65f)
        val parts = text.split(Regex("(?<=[，。！？；：、,.!?;:])")).map { it.trim() }.filter { it.isNotEmpty() }
        parts.forEachIndexed { i, p ->
            val r = t.speak(p, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "slow$i")
            if (r != TextToSpeech.SUCCESS) return false
            if (i < parts.size - 1) t.playSilentUtterance(400, TextToSpeech.QUEUE_ADD, "sgap$i")
        }
        return true
    }

    /** Còn đang đọc (giọng máy hoặc bản ghi âm). */
    val busy: Boolean get() = player != null || runCatching { tts?.isSpeaking == true }.getOrDefault(false)

    fun stop() {
        endDialogue()
        handler.removeCallbacksAndMessages(null)
        stopRecording(player)
        tts?.stop()
    }

    /** Các giọng zh-CN đã cài (để đọc hội thoại nhiều người). */
    private fun zhVoices(t: TextToSpeech): List<Voice> = runCatching {
        t.voices.orEmpty()
            .filter { it.locale.language == "zh" && (it.locale.country == "CN" || it.locale.country.isEmpty()) }
            .filter { !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) && !it.isNetworkConnectionRequired }
            .sortedByDescending { it.quality }
    }.getOrDefault(emptyList())

    /**
     * Đọc lần lượt nhiều câu; [lines] = (người nói, câu). Mỗi người nói một giọng khác
     * (giọng khác nếu máy có nhiều giọng, nếu không thì đổi cao độ).
     */
    fun speakDialogue(lines: List<Pair<String, String>>) {
        endDialogue()
        stopRecording(player)
        if (_status.value == Status.READY && lines.isNotEmpty()) retrying { dialogueTts(it, lines) }
    }

    private fun dialogueTts(t: TextToSpeech, lines: List<Pair<String, String>>): Boolean {
        val voices = zhVoices(t)
        val default = t.voice
        val order = lines.map { it.first }.distinct()
        t.setSpeechRate(rate)
        lastLine = lines.lastIndex
        lines.forEachIndexed { i, (sp, text) ->
            val k = order.indexOf(sp).coerceAtLeast(0)
            // Đề thi ghi rõ 男 / 女: giữ một giọng, đổi cao độ để luôn phân biệt được nam nữ.
            val sex = when (sp) { "男" -> 0.7f; "女" -> 1.15f; else -> 0f }
            if (sex > 0f || sp.isEmpty()) default?.let { t.voice = it } else if (voices.size > 1) t.voice = voices[k % voices.size]
            t.setPitch(if (sex > 0f) sex else if (sp.isEmpty() || voices.size > 1) 1f else listOf(1f, 0.72f, 1.25f, 0.9f)[k % 4])
            if (t.speak(text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "dlg$turn-$i") != TextToSpeech.SUCCESS) return false
            t.playSilentUtterance(350, TextToSpeech.QUEUE_ADD, "gap$i")
        }
        t.setPitch(1f)
        default?.let { t.voice = it }
        // Giọng của câu cuối được đặt trước khi đọc xong; đặt lại giọng đã chọn cho lần sau.
        applyVoice(t)
        return true
    }

    /** Mở màn hình tải dữ liệu giọng nói của engine hiện tại. */
    fun openInstallVoiceData(): Boolean = launch(
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    /** Mở CH Play trang "Dịch vụ lời nói của Google". */
    fun openGoogleTtsInStore(): Boolean =
        launch(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.tts"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) || launch(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.tts"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

    /** Mở cài đặt Chuyển văn bản thành giọng nói của hệ thống. */
    fun openTtsSettings(): Boolean =
        launch(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Khởi động lại engine (sau khi người dùng vừa tải giọng). */
    fun restart() {
        tts?.shutdown()
        _status.value = Status.LOADING
        start()
    }

    private fun launch(intent: Intent): Boolean = try {
        context.startActivity(intent); true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
