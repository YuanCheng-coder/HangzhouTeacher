package com.hzedu.recruit.remind

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.hzedu.recruit.data.SettingsStore
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val WORK_NAME = "hz-teacher-daily-digest"

    fun ensure(context: Context) {
        val settings = SettingsStore(context)
        if (!settings.reminderEnabled) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            return
        }
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(WORK_NAME).get()
        val pending = infos.any { info ->
            info.state == WorkInfo.State.ENQUEUED ||
                info.state == WorkInfo.State.RUNNING ||
                info.state == WorkInfo.State.BLOCKED
        }
        if (!pending) enqueue(context, ExistingWorkPolicy.REPLACE)
    }

    fun reschedule(context: Context) {
        val settings = SettingsStore(context)
        val manager = WorkManager.getInstance(context)
        if (!settings.reminderEnabled) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }
        manager.cancelUniqueWork(WORK_NAME)
        enqueue(context, ExistingWorkPolicy.REPLACE)
    }

    fun chainNext(context: Context) {
        if (!SettingsStore(context).reminderEnabled) return
        enqueue(context, ExistingWorkPolicy.APPEND)
    }

    private fun enqueue(context: Context, policy: ExistingWorkPolicy) {
        val settings = SettingsStore(context)
        val request = OneTimeWorkRequestBuilder<DigestWorker>()
            .setInitialDelay(delayUntil(settings.hour, settings.minute), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    private fun delayUntil(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val delay = target.timeInMillis - now.timeInMillis
        return if (delay < 5_000) TimeUnit.DAYS.toMillis(1) else delay
    }

    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<DigestWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }
}
