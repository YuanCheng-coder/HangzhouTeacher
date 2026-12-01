package com.hzedu.recruit.remind

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hzedu.recruit.MainActivity
import com.hzedu.recruit.R
import com.hzedu.recruit.data.DigestBuilder
import com.hzedu.recruit.data.NoticeRepository
import com.hzedu.recruit.data.SettingsStore
import java.time.LocalDate

class DigestWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        val repository = NoticeRepository(applicationContext)
        val report = try {
            repository.sync()
        } catch (_: Exception) {
            null
        }
        val notices = report?.notices ?: repository.load()
        if (settings.reminderEnabled && canNotify(applicationContext)) {
            val picked = repository.forDigest(notices)
            val fresh = picked.filter { it.firstSeenAt > settings.lastDigestAt }
            val shouldNotify = !settings.onlyWhenNew || settings.lastDigestAt == 0L || fresh.isNotEmpty()
            if (shouldNotify) {
                val digest = DigestBuilder.build(if (settings.onlyWhenNew && fresh.isNotEmpty()) fresh else picked, LocalDate.now())
                notify(digest.title, digest.text, digest.bigText)
                settings.lastDigestAt = System.currentTimeMillis()
            }
        }
        ReminderScheduler.chainNext(applicationContext)
        return Result.success()
    }

    private fun notify(title: String, text: String, bigText: String) {
        val manager = NotificationManagerCompat.from(applicationContext)
        val channelId = "daily-teacher-jobs"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                channelId,
                "每日教师招聘",
                android.app.NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "每天汇总杭州教师编制和编外招聘"
            }
            manager.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        if (canNotify(applicationContext)) {
            manager.notify(1001, notification)
        }
    }

    private fun canNotify(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return true
    }
}
