package vn.hoctiengtrung.tts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Phát âm tiếng Trung bằng Text-to-Speech có sẵn trên máy (chạy offline khi đã tải giọng).
 * Ưu tiên engine "Dịch vụ lời nói của Google" — giọng tự nhiên và phổ biến nhất trên Android.
 */
class Speaker(private val context: Context) {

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

    data class VoiceInfo(val name: String, val label: String)

    init {
        start()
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
        val result = t.setLanguage(Locale.SIMPLIFIED_CHINESE)
        _status.value = when (result) {
            TextToSpeech.LANG_MISSING_DATA -> Status.MISSING_DATA
            TextToSpeech.LANG_NOT_SUPPORTED -> Status.MISSING_DATA
            else -> Status.READY
        }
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
        val t = tts ?: return
        if (_status.value != Status.READY) return
        if (!slow) {
            t.setSpeechRate(rate)
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, text.hashCode().toString())
            return
        }
        // Đọc chậm: tách theo dấu câu, nghỉ giữa các vế cho dễ nghe từng cụm.
        t.setSpeechRate(rate * 0.65f)
        val parts = text.split(Regex("(?<=[，。！？；：、,.!?;:])")).map { it.trim() }.filter { it.isNotEmpty() }
        parts.forEachIndexed { i, p ->
            t.speak(p, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "slow$i")
            if (i < parts.size - 1) t.playSilentUtterance(400, TextToSpeech.QUEUE_ADD, "sgap$i")
        }
    }

    fun stop() {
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
        val t = tts ?: return
        if (_status.value != Status.READY || lines.isEmpty()) return
        val voices = zhVoices(t)
        val default = t.voice
        val order = lines.map { it.first }.distinct()
        t.setSpeechRate(rate)
        lines.forEachIndexed { i, (sp, text) ->
            val k = order.indexOf(sp).coerceAtLeast(0)
            if (voices.size > 1) t.voice = voices[k % voices.size]
            t.setPitch(if (voices.size > 1) 1f else listOf(1f, 0.72f, 1.25f, 0.9f)[k % 4])
            t.speak(text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "dlg$i")
            t.playSilentUtterance(350, TextToSpeech.QUEUE_ADD, "gap$i")
        }
        t.setPitch(1f)
        default?.let { t.voice = it }
        // Giọng của câu cuối được đặt trước khi đọc xong; đặt lại giọng đã chọn cho lần sau.
        applyVoice(t)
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
