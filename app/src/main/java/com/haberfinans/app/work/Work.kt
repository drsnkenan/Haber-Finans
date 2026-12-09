package com.haberfinans.app.work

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
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.haberfinans.app.MainActivity
import com.haberfinans.app.R
import com.haberfinans.app.data.AppSettings
import com.haberfinans.app.data.NetworkState
import com.haberfinans.app.data.NewsService
import com.haberfinans.app.data.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val news: NewsService,
    private val settings: SettingsRepository,
    private val network: NetworkState,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Android Data Saver on: no automatic refresh or pre-loading at all.
        if (network.dataSaverOn) return Result.success()
        val s = settings.current()
        if (!network.isUnmetered && !s.refreshOnMobile) return Result.success()
        val result = runCatching { news.refresh() }.getOrElse { return Result.retry() }
        // Rate-decision alert uses only what this refresh already downloaded.
        if (s.rateNotifications) {
            result.newArticles.filter { news.isRateDecision(it) }.take(3).forEach { Notifier.rateDecision(applicationContext, it.id, it.title, it.sourceName) }
        }
        news.prefetch()
        return Result.success()
    }
}

object Scheduler {
    private const val NAME = "auto-refresh"

    fun apply(context: Context, s: AppSettings) {
        val wm = WorkManager.getInstance(context)
        if (s.refreshMinutes <= 0) { wm.cancelUniqueWork(NAME); return }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (s.refreshOnMobile) NetworkType.CONNECTED else NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .build()
        val req = PeriodicWorkRequestBuilder<RefreshWorker>(s.refreshMinutes.toLong(), TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setInitialDelay(s.refreshMinutes.toLong(), TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

object Notifier {
    const val CHANNEL = "rate_decisions"
    const val EXTRA_ARTICLE = "article_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Merkez Bankası faiz kararları", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun rateDecision(context: Context, id: String, title: String, source: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).putExtra(EXTRA_ARTICLE, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(context, id.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Faiz kararı")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$title\n$source"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), n) }
    }
}
