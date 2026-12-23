package vn.hoctiengtrung

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import vn.hoctiengtrung.reminder.Reminder
import vn.hoctiengtrung.tts.Speaker
import vn.hoctiengtrung.ui.AppNav
import vn.hoctiengtrung.ui.components.LocalContainer
import vn.hoctiengtrung.ui.components.LocalSettings
import vn.hoctiengtrung.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as App).container
        setContent {
            val settings by container.settings.settings.collectAsState(initial = null)
            val s = settings ?: return@setContent
            val startOnboarding = remember { !s.onboarded }
            LaunchedEffect(s.reminderEnabled, s.reminderHour, s.reminderMinute) {
                Reminder.schedule(applicationContext, s.reminderEnabled, s.reminderHour, s.reminderMinute)
            }
            LaunchedEffect(s.ttsRate) { container.speaker.setRate(s.ttsRate) }
            LaunchedEffect(s.humanVoice) { container.speaker.setHumanVoice(s.humanVoice) }
            LaunchedEffect(s.ttsVoice) { container.speaker.setVoice(s.ttsVoice) }
            CompositionLocalProvider(LocalContainer provides container, LocalSettings provides s) {
                AppTheme(themeMode = s.theme) { AppNav(startOnboarding = startOnboarding) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Người dùng có thể vừa tải giọng đọc trong Cài đặt rồi quay lại.
        val speaker = (application as App).container.speaker
        val st = speaker.status.value
        if (st == Speaker.Status.MISSING_DATA || st == Speaker.Status.UNAVAILABLE || speaker.networkOnly.value) speaker.restart()
    }
}
