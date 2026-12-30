package vn.hoctiengtrung.reminder

import vn.hoctiengtrung.ui.Routes
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import vn.hoctiengtrung.App
import vn.hoctiengtrung.MainActivity
import vn.hoctiengtrung.R
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Nhắc học hằng ngày bằng WorkManager (không cần mạng, tự chạy lại sau khi khởi động máy). */
object Reminder {
    private const val WORK = "daily_reminder"
    private const val CHANNEL = "reminder"

    fun schedule(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(hour, minute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Nhắc học hằng ngày", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun show(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val intent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1, n)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val repo = app.container.repository
        val due = repo.dueCountNow()
        val next = repo.nextItem()
        val text = when {
            due > 0 -> "Bạn có $due từ cần ôn hôm nay. Chỉ mất vài phút thôi!"
            next != null -> "Học tiếp: ${Routes.label(next)}."
            else -> "Ôn lại một chút để giữ chuỗi ngày học nào!"
        }
        Reminder.show(applicationContext, "Đến giờ học tiếng Trung", text)
        return Result.success()
    }
}

fun levelName(level: Int) = when {
    level == vn.hoctiengtrung.data.WORK_LEVEL -> "Đi làm"
    level == 8 -> "Mở rộng"
    level == 7 -> "HSK 7–9"
    else -> "HSK $level"
}
