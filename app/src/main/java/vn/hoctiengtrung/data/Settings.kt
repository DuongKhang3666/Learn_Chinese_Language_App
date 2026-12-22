package vn.hoctiengtrung.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Chiều ôn tập: hiện mặt nào trước. */
enum class ReviewMode(val label: String) {
    ZH_TO_VI("Chữ Hán → Nghĩa"),
    VI_TO_ZH("Nghĩa → Chữ Hán"),
    LISTEN("Nghe → Nghĩa"),
    MIXED("Trộn cả ba chiều"),
}

data class AppSettings(
    val newPerDay: Int = 10,
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val ttsRate: Float = 0.9f,
    /** Tên giọng đọc đã chọn; rỗng = tự chọn giọng tốt nhất. */
    val ttsVoice: String = "",
    /** 0 = theo hệ thống, 1 = sáng, 2 = tối. */
    val theme: Int = 0,
    val autoPlayAudio: Boolean = true,
    val showHanViet: Boolean = true,
    val toneColors: Boolean = true,
    val reviewMode: ReviewMode = ReviewMode.ZH_TO_VI,
    val retention: Float = 0.9f,
    /** Ôn tập: gõ pinyin trước khi xem đáp án. */
    val typePinyin: Boolean = false,
    /** Rung nhẹ khi trả lời đúng/sai và khi xong bài. */
    val haptics: Boolean = true,
    /** Dùng bản ghi âm người thật cho từ vựng (tắt = luôn dùng giọng máy). */
    val humanVoice: Boolean = true,
    val onboarded: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private object K {
        val newPerDay = intPreferencesKey("new_per_day")
        val reminderEnabled = booleanPreferencesKey("reminder_enabled")
        val reminderHour = intPreferencesKey("reminder_hour")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val ttsRate = floatPreferencesKey("tts_rate")
        val ttsVoice = stringPreferencesKey("tts_voice")
        val theme = intPreferencesKey("theme")
        val autoPlay = booleanPreferencesKey("auto_play")
        val showHanViet = booleanPreferencesKey("show_han_viet")
        val toneColors = booleanPreferencesKey("tone_colors")
        val reviewMode = stringPreferencesKey("review_mode")
        val retention = floatPreferencesKey("retention")
        val onboarded = booleanPreferencesKey("onboarded")
        val typePinyin = booleanPreferencesKey("type_pinyin")
        val haptics = booleanPreferencesKey("haptics")
        val humanVoice = booleanPreferencesKey("human_voice")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        newPerDay = this[K.newPerDay] ?: 10,
        reminderEnabled = this[K.reminderEnabled] ?: true,
        reminderHour = this[K.reminderHour] ?: 20,
        reminderMinute = this[K.reminderMinute] ?: 0,
        ttsRate = this[K.ttsRate] ?: 0.9f,
        ttsVoice = this[K.ttsVoice] ?: "",
        theme = this[K.theme] ?: 0,
        autoPlayAudio = this[K.autoPlay] ?: true,
        showHanViet = this[K.showHanViet] ?: true,
        toneColors = this[K.toneColors] ?: true,
        reviewMode = runCatching { ReviewMode.valueOf(this[K.reviewMode] ?: "") }.getOrDefault(ReviewMode.ZH_TO_VI),
        retention = this[K.retention] ?: 0.9f,
        onboarded = this[K.onboarded] ?: false,
        typePinyin = this[K.typePinyin] ?: false,
        haptics = this[K.haptics] ?: true,
        humanVoice = this[K.humanVoice] ?: true,
    )

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val s = transform(p.toSettings())
            p[K.newPerDay] = s.newPerDay
            p[K.reminderEnabled] = s.reminderEnabled
            p[K.reminderHour] = s.reminderHour
            p[K.reminderMinute] = s.reminderMinute
            p[K.ttsRate] = s.ttsRate
            p[K.ttsVoice] = s.ttsVoice
            p[K.theme] = s.theme
            p[K.autoPlay] = s.autoPlayAudio
            p[K.showHanViet] = s.showHanViet
            p[K.toneColors] = s.toneColors
            p[K.reviewMode] = s.reviewMode.name
            p[K.retention] = s.retention
            p[K.onboarded] = s.onboarded
            p[K.typePinyin] = s.typePinyin
            p[K.haptics] = s.haptics
            p[K.humanVoice] = s.humanVoice
        }
    }
}
