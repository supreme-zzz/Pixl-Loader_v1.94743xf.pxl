package com.pixl.app.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pixl.app.BuildConfig
import com.pixl.app.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class ReleaseVersionInfo(
    val sha: String,
    val build: Int,
    val repo: String,
    val builtAt: String
) {
    val shortSha: String
        get() = sha.take(7)
}

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val checkedSha: String) : UpdateStatus
    data class Available(val info: ReleaseVersionInfo) : UpdateStatus
    data class Downloading(val info: ReleaseVersionInfo, val progress: Float) : UpdateStatus
    data class NeedsInstallPermission(val info: ReleaseVersionInfo) : UpdateStatus
    data class ReadyToInstall(val info: ReleaseVersionInfo) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

object Updater {

    private const val WORK_NAME = "pixl_daily_update_check"

    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    fun syncPeriodicWork(context: Context, enabledWifiOnly: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabledWifiOnly) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED) // Wi-Fi / unmetered only
            .build()

        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    suspend fun checkForUpdates(
        prefs: Prefs,
        manualTrigger: Boolean
    ): UpdateStatus {
        val repo = BuildConfig.REPO.trim()
        if (repo.isBlank() || repo == "owner/pixl") {
            val state = if (manualTrigger) {
                UpdateStatus.Error("Repository not configured in BuildConfig.REPO ($repo).")
            } else {
                UpdateStatus.Idle
            }
            _status.value = state
            return state
        }

        _status.value = UpdateStatus.Checking
        val fetched = withContext(Dispatchers.IO) {
            fetchLatestVersionJson(repo)
        }

        val nextState = fetched.fold(
            onSuccess = { remote ->
                val localSha = BuildConfig.COMMIT_SHA.trim()
                val skippedSha = prefs.settings.value.skippedUpdateSha.trim()
                val isDifferent = remote.sha.isNotBlank() &&
                    !remote.sha.equals(localSha, ignoreCase = true)

                if (!isDifferent) {
                    UpdateStatus.UpToDate(localSha.take(7))
                } else if (!manualTrigger && remote.sha.equals(skippedSha, ignoreCase = true)) {
                    UpdateStatus.Idle
                } else {
                    UpdateStatus.Available(remote)
                }
            },
            onFailure = { err ->
                if (manualTrigger) {
                    UpdateStatus.Error(err.message ?: "Could not reach GitHub Releases.")
                } else {
                    UpdateStatus.Idle
                }
            }
        )

        _status.value = nextState
        return nextState
    }

    private fun fetchLatestVersionJson(repo: String): Result<ReleaseVersionInfo> = runCatching {
        val endpoint = "https://github.com/$repo/releases/download/latest/version.json"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("GitHub release check returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            ReleaseVersionInfo(
                sha = json.optString("sha", "").trim(),
                build = json.optInt("build", 0),
                repo = json.optString("repo", repo).trim(),
                builtAt = json.optString("built_at", "").trim()
            )
        } finally {
            conn.disconnect()
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun downloadAndInstall(context: Context, info: ReleaseVersionInfo) {
        val appContext = context.applicationContext
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            _status.value = UpdateStatus.NeedsInstallPermission(info)
            openInstallUnknownAppsSettings(appContext)
            return
        }

        val targetRepo = info.repo.ifBlank { BuildConfig.REPO }
        val apkUrl = "https://github.com/$targetRepo/releases/download/latest/Pixl.apk"
        val downloadsDir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: run {
                _status.value = UpdateStatus.Error("External files directory unavailable.")
                return
            }
        if (!downloadsDir.exists()) downloadsDir.mkdirs()

        val targetFile = File(downloadsDir, "Pixl.apk")
        if (targetFile.exists()) {
            targetFile.delete()
        }

        val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle("Pixl Update (#${info.build})")
            .setDescription("Downloading Pixl.apk (${info.shortSha})")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(
                appContext,
                Environment.DIRECTORY_DOWNLOADS,
                "Pixl.apk"
            )
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val downloadId = runCatching { dm.enqueue(request) }.getOrElse { err ->
            _status.value = UpdateStatus.Error(err.message ?: "Failed to start DownloadManager.")
            return
        }

        _status.value = UpdateStatus.Downloading(info, 0f)

        val succeeded = withContext(Dispatchers.IO) {
            var completed = false
            var ok = false
            while (!completed) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor: Cursor? = dm.query(query)
                cursor?.use { c ->
                    if (c.moveToFirst()) {
                        val statusCol = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val bytesCol = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalCol = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val st = if (statusCol >= 0) c.getInt(statusCol) else DownloadManager.STATUS_RUNNING

                        when (st) {
                            DownloadManager.STATUS_SUCCESSFUL -> {
                                completed = true
                                ok = true
                            }
                            DownloadManager.STATUS_FAILED -> {
                                completed = true
                                ok = false
                            }
                            else -> {
                                val soFar = if (bytesCol >= 0) c.getLong(bytesCol) else 0L
                                val total = if (totalCol >= 0) c.getLong(totalCol) else -1L
                                val p = if (total > 0L) (soFar.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.25f
                                _status.value = UpdateStatus.Downloading(info, p)
                            }
                        }
                    } else {
                        completed = true
                        ok = false
                    }
                }
                if (!completed) delay(300)
            }
            ok
        }

        if (!succeeded || !targetFile.exists()) {
            _status.value = UpdateStatus.Error("Download failed. Please check your connection and try again.")
            return
        }

        _status.value = UpdateStatus.ReadyToInstall(info)
        installApkFile(appContext, targetFile, info)
    }

    private fun installApkFile(context: Context, apkFile: File, info: ReleaseVersionInfo) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            _status.value = UpdateStatus.NeedsInstallPermission(info)
            openInstallUnknownAppsSettings(context)
            return
        }

        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }.onFailure { err ->
            _status.value = UpdateStatus.Error(err.message ?: "Unable to launch package installer.")
        }
    }
}

class UpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.settings.value.autoCheckUpdatesWifi) {
            return Result.success()
        }
        Updater.checkForUpdates(prefs = prefs, manualTrigger = false)
        return Result.success()
    }
}
