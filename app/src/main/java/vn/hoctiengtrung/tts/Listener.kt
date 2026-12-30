package vn.hoctiengtrung.tts

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Nhận giọng nói tiếng Trung có sẵn của máy, không mở hộp thoại (Đóng vai). Bản web: web/src/data/listen.ts
 * Mọi hàm gọi từ luồng chính, sau khi đã có quyền micro.
 */
class Listener(private val context: Context) {
    interface Events {
        /** Các phương án nghe được, phương án chắc nhất đứng đầu. */
        fun heard(alts: List<String>)
        /** [fatal]: máy hiện không nhận giọng nói được (chưa cho phép, mất mạng), thử lại ngay cũng vô ích. */
        fun error(message: String, fatal: Boolean)
    }

    private var rec: SpeechRecognizer? = null

    /** Nghe một câu. Gọi lại đúng một trong hai hàm của [on], trừ khi bị [stop]. */
    fun listen(on: Events) {
        stop()
        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull() ?: return on.error(NONE, true)
        rec = r
        fun finish(then: () -> Unit) {
            if (rec !== r) return
            stop()
            then()
        }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) {
                val alts = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
                finish { if (alts.isEmpty()) on.error(UNCLEAR, false) else on.heard(alts) }
            }
            override fun onError(code: Int) = finish {
                when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> on.error("Chưa cho phép dùng micro. Hãy bật quyền micro cho app trong cài đặt của máy.", true)
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER, ERROR_SERVER_DISCONNECTED ->
                        on.error("Nhận giọng nói cần có mạng, hoặc gói tiếng Trung ngoại tuyến trong cài đặt giọng nói của máy.", true)
                    ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> on.error("Máy chưa có gói nhận giọng nói tiếng Trung.", true)
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> on.error("Không nghe thấy gì, hãy thử lại.", false)
                    SpeechRecognizer.ERROR_NO_MATCH -> on.error(UNCLEAR, false)
                    else -> on.error("Không nhận được giọng nói, hãy thử lại.", false)
                }
            }
            override fun onReadyForSpeech(b: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(b: Bundle?) {}
            override fun onEvent(type: Int, b: Bundle?) {}
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5),
        )
    }

    fun stop() { rec?.let { r -> rec = null; runCatching { r.cancel() }; runCatching { r.destroy() } } }

    companion object {
        fun available(context: Context) = SpeechRecognizer.isRecognitionAvailable(context)
        private const val NONE = "Máy chưa có dịch vụ nhận giọng nói."
        private const val UNCLEAR = "Không nghe rõ, hãy thử lại."
        // Các mã lỗi thêm từ Android 12; ghi số để chạy được trên máy cũ hơn.
        private const val ERROR_SERVER_DISCONNECTED = 11
        private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        private const val ERROR_LANGUAGE_UNAVAILABLE = 13
    }
}
