package com.android.catboxclient

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.android.catboxclient.common.FileType
import com.android.catboxclient.history.HistoryEntry
import com.android.catboxclient.history.HistoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger


private const val MILLIS_PER_SECOND = 1_000L
private const val PERCENT_MAX = 100
private const val ESTIMATED_RESPONSE_BYTES = 1024L // 預估的伺服器回應大小

// ───────── 資料與狀態 ─────────

data class UploadRequest(
    val uris: List<Uri>,
    val service: ServiceType,
    val time: LitterboxTime,
    val accountMode: CatboxAccountMode
)

object UploadStateHolder {
    private val _state = MutableStateFlow<UploadState>(UploadState.Idle)
    val state: StateFlow<UploadState> = _state.asStateFlow()

    fun set(state: UploadState) {
        _state.value = state
    }

    fun reset() = set(UploadState.Idle)
}

// ───────── 通知 ─────────

object UploadNotifications {
    private const val CHANNEL_ID = "uploads"
    const val PROGRESS_ID = 2001
    private const val ERROR_ID = 2002
    private val nextSuccessId =
        AtomicInteger((System.currentTimeMillis() / MILLIS_PER_SECOND).toInt())

    private fun ensureChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(
            CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW
        ).setName(context.getString(R.string.notification_channel_name)).build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** 進度通知 */
    fun progress(context: Context, percent: Int): Notification {
        ensureChannel(context)
        val cancel = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, UploadCancelReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(context.getString(R.string.state_uploading))
            .setContentText(context.getString(R.string.notification_progress, percent))
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent(context))
            .addAction(0, context.getString(R.string.action_cancel), cancel)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun notifyResult(
        context: Context,
        title: String,
        text: String?,
        success: Boolean,
        copyUrl: String? = null,
        subText: String? = null
    ) {
        ensureChannel(context)
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val notificationId = if (success) nextSuccessId.getAndIncrement() else ERROR_ID
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(
                if (success) android.R.drawable.stat_sys_upload_done
                else android.R.drawable.stat_notify_error
            )
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(subText)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))

        if (text != null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(text))
        }

        if (copyUrl != null) {
            val copy = PendingIntent.getBroadcast(
                context, notificationId,
                Intent(context, UploadCopyReceiver::class.java)
                    .putExtra(UploadCopyReceiver.EXTRA_URL, copyUrl),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, context.getString(R.string.action_copy), copy)
        }
        nm.notify(notificationId, builder.build())
    }
}

class UploadCopyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val url = intent.getStringExtra(EXTRA_URL) ?: return
        context.copyToClipboard(url)
    }

    companion object {
        const val EXTRA_URL = "extra_url"
    }
}

class UploadCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        UploadScheduler.cancel(context)
    }
}

// ───────── 共用的上傳流程 ─────────

object UploadRunner {
    suspend fun run(
        context: Context,
        request: UploadRequest,
        onPercent: (Int) -> Unit = {}
    ): Boolean {
        val app = context.applicationContext
        val userHash = PreferenceRepository(app).getUserHash()

        val items = withContext(Dispatchers.IO) {
            request.uris.mapIndexed { index, uri ->
                val name = NativeUploader.queryFileName(app.contentResolver, uri)
                UploadItem(
                    id = index,
                    fileName = name,
                    fileType = FileType.fromFileName(name),
                    sizeBytes = NativeUploader.queryFileSize(app.contentResolver, uri),
                    status = ItemStatus.Waiting
                )
            }
        }
        val tracker = SessionTracker(items, SystemClock.elapsedRealtime())
        var lastPercent = -1
        var allSucceeded = true

        for ((index, uri) in request.uris.withIndex()) {
            val fileName = items[index].fileName
            tracker.update(index, ItemStatus.Uploading(0f))
            try {
                val url = withContext(Dispatchers.IO) {
                    val uploadScope = this
                    NativeUploader.upload(
                        contentResolver = app.contentResolver,
                        uri = uri,
                        serviceType = request.service,
                        time = request.time,
                        accountMode = request.accountMode,
                        userHash = userHash,
                        onProgress = { progress ->
                            if (uploadScope.isActive) {
                                tracker.update(index, ItemStatus.Uploading(progress))
                                val percent = (tracker.overallProgress * PERCENT_MAX).toInt()
                                if (percent != lastPercent) { // 避免過度更新通知
                                    lastPercent = percent
                                    onPercent(percent)
                                }
                            }
                        }
                    )
                }
                HistoryRepository.getInstance(app).add(
                    HistoryEntry.create(fileName = fileName, url = url, service = request.service)
                )
                tracker.update(index, ItemStatus.Done(url))
                UploadNotifications.notifyResult(
                    app,
                    title = app.getString(R.string.state_success),
                    text = fileName,
                    success = true,
                    copyUrl = url,
                    subText = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: UploadException) {
                allSucceeded = false
                failItem(app, tracker, index, fileName, e.messageRes, e.args)
            } catch (e: IOException) {
                allSucceeded = false
                failItem(
                    app,
                    tracker,
                    index,
                    fileName,
                    R.string.error_network,
                    listOf(e.message.orEmpty())
                )
            } catch (_: Exception) {
                allSucceeded = false
                failItem(app, tracker, index, fileName, R.string.error_unknown)
            }
        }
        return allSucceeded
    }

    private fun failItem(
        app: Context,
        tracker: SessionTracker,
        index: Int,
        fileName: String,
        @StringRes resId: Int,
        args: List<Any> = emptyList()
    ) {
        tracker.update(index, ItemStatus.Failed(resId, args))
        UploadNotifications.notifyResult(
            app,
            title = app.getString(resId, *args.toTypedArray()),
            text = fileName,
            success = false,
            subText = null
        )
    }

    fun rejectInvalidRequest(context: Context) {
        fail(context.applicationContext, R.string.error_unknown)
    }

    private fun fail(app: Context, resId: Int, args: List<Any> = emptyList()): Boolean {
        UploadStateHolder.reset()
        UploadNotifications.notifyResult(
            app,
            app.getString(R.string.state_failed),
            app.getString(resId, *args.toTypedArray()),
            false
        )
        return false
    }
}

// ───────── 排程（依 API 等級選擇） ─────────

object UploadScheduler {
    private const val JOB_ID = 1001
    private const val WORK_NAME = "catbox_upload"

    const val KEY_URIS = "uris"
    const val KEY_SERVICE = "service"
    const val KEY_TIME = "time"
    const val KEY_ACCOUNT_MODE = "account_mode"

    fun enqueue(context: Context, request: UploadRequest): Boolean {
        val app = context.applicationContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            scheduleUserInitiatedJob(app, request)
        } else {
            scheduleWorker(app, request)
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            app.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
        } else {
            WorkManager.getInstance(app).cancelUniqueWork(WORK_NAME)
        }
        UploadStateHolder.reset()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun scheduleUserInitiatedJob(app: Context, request: UploadRequest): Boolean {
        val sizes = request.uris.map { NativeUploader.queryFileSize(app.contentResolver, it) }
        val totalSize = if (sizes.any { it < 0 }) -1L else sizes.sum()
        val clipData = ClipData.newRawUri(null, request.uris.first()).apply {
            request.uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }

        val extras = PersistableBundle().apply {
            putString(KEY_SERVICE, request.service.name)
            putString(KEY_TIME, request.time.name)
            putString(KEY_ACCOUNT_MODE, request.accountMode.name)
        }
        val network = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        val jobInfo = JobInfo.Builder(JOB_ID, ComponentName(app, UploadJobService::class.java))
            .setUserInitiated(true)
            .setRequiredNetwork(network)
            .setExtras(extras)
            .setClipData(clipData, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // 預估流量
            .setEstimatedNetworkBytes(
                ESTIMATED_RESPONSE_BYTES,
                if (totalSize >= 0) totalSize else JobInfo.NETWORK_BYTES_UNKNOWN.toLong()
            )
            .build()

        val scheduler = app.getSystemService(JobScheduler::class.java)
        return scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
    }

    private fun scheduleWorker(app: Context, request: UploadRequest): Boolean {
        try {
            val work = OneTimeWorkRequestBuilder<UploadWorker>()
                .setInputData(
                    workDataOf(
                        KEY_URIS to request.uris.map { it.toString() }.toTypedArray(),
                        KEY_SERVICE to request.service.name,
                        KEY_TIME to request.time.name,
                        KEY_ACCOUNT_MODE to request.accountMode.name
                    )
                )
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(app)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, work)
        } catch (_: IllegalStateException) {
            return false
        }
        return true
    }
}

// ───────── Android 14+：User-Initiated Data Transfer Job ─────────

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class UploadJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = ConcurrentHashMap<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        val uris = params.clipData
            ?.let { clip -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }
            .orEmpty()
            .ifEmpty {
                UploadRunner.rejectInvalidRequest(applicationContext)
                return false
            }
        val service = params.extras.getString(UploadScheduler.KEY_SERVICE)
            ?.let { ServiceType.valueOf(it) } ?: run {
            UploadRunner.rejectInvalidRequest(applicationContext)
            return false
        }
        val time = params.extras.getString(UploadScheduler.KEY_TIME)
            ?.let { LitterboxTime.valueOf(it) } ?: LitterboxTime.HOUR_1
        val accountMode = params.extras.getString(UploadScheduler.KEY_ACCOUNT_MODE)
            ?.let { CatboxAccountMode.valueOf(it) } ?: CatboxAccountMode.ANONYMOUS

        setNotification(
            params, UploadNotifications.PROGRESS_ID,
            UploadNotifications.progress(this, 0),
            JOB_END_NOTIFICATION_POLICY_REMOVE
        )

        running[params.jobId] = scope.launch {
            UploadRunner.run(
                applicationContext,
                UploadRequest(uris, service, time, accountMode)
            ) { percent ->
                setNotification(
                    params, UploadNotifications.PROGRESS_ID,
                    UploadNotifications.progress(applicationContext, percent),
                    JOB_END_NOTIFICATION_POLICY_REMOVE
                )
            }
            running.remove(params.jobId)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        return params.stopReason != JobParameters.STOP_REASON_CANCELLED_BY_APP
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

// ───────── Android 13 以下：WorkManager + Foreground Service ─────────

class UploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(0)

    override suspend fun doWork(): Result {
        val uris = inputData.getStringArray(UploadScheduler.KEY_URIS)
            ?.map(Uri::parse)
            .orEmpty()
            .ifEmpty {
                UploadRunner.rejectInvalidRequest(applicationContext)
                return Result.failure()
            }
        val service = inputData.getString(UploadScheduler.KEY_SERVICE)
            ?.let { ServiceType.valueOf(it) } ?: run {
            UploadRunner.rejectInvalidRequest(applicationContext)
            return Result.failure()
        }
        val time = inputData.getString(UploadScheduler.KEY_TIME)
            ?.let { LitterboxTime.valueOf(it) } ?: LitterboxTime.HOUR_1
        val accountMode = inputData.getString(UploadScheduler.KEY_ACCOUNT_MODE)
            ?.let { CatboxAccountMode.valueOf(it) } ?: CatboxAccountMode.ANONYMOUS

        try {
            setForeground(foregroundInfo(0))
        } catch (_: IllegalStateException) {
        }

        val ok =
            UploadRunner.run(
                applicationContext,
                UploadRequest(uris, service, time, accountMode)
            ) { percent ->
                setForegroundAsync(foregroundInfo(percent))
            }
        return if (ok) Result.success() else Result.failure()
    }

    private fun foregroundInfo(percent: Int): ForegroundInfo {
        val notification = UploadNotifications.progress(applicationContext, percent)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                UploadNotifications.PROGRESS_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(UploadNotifications.PROGRESS_ID, notification)
        }
    }
}

private class SessionTracker(items: List<UploadItem>, private val startedAt: Long) {
    private var session = UploadSession(items)

    init {
        UploadStateHolder.set(UploadState.Active(session))
    }

    val overallProgress: Float
        @Synchronized get() = session.overallProgress

    @Synchronized
    fun update(index: Int, status: ItemStatus) {
        val previous = session.items[index].status
        val resolved = if (status is ItemStatus.Failed && previous is ItemStatus.Uploading) {
            status.copy(progress = previous.progress)
        } else {
            status
        }
        val updatedItems = session.items.toMutableList().also {
            it[index] = it[index].copy(status = resolved)
        }
        val withStatus = session.copy(items = updatedItems)
        val elapsed = SystemClock.elapsedRealtime() - startedAt
        session = withStatus.copy(
            bytesPerSecond = if (elapsed > 0) {
                withStatus.uploadedBytes * MILLIS_PER_SECOND / elapsed
            } else {
                0L
            }
        )
        UploadStateHolder.set(UploadState.Active(session))
    }
}