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
            bestVoice(t)?.let { t.voice = it }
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

    fun setRate(value: Float) {
        rate = value
        tts?.setSpeechRate(value)
    }

    fun speak(text: String, slow: Boolean = false) {
        val t = tts ?: return
        if (_status.value != Status.READY) return
        t.setSpeechRate(if (slow) rate * 0.6f else rate)
        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, text.hashCode().toString())
    }

    fun stop() {
        tts?.stop()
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
