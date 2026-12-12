/*
 * Artha - Updater.kt
 *
 * In-app updates: checks the public GitHub Releases page, downloads the APK and installs it in place with Android's package installer.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String, val notes: List<String>, val optional: Boolean, val apkUrl: String, val size: Long
)

/**
 * Looks for a newer Artha on the public GitHub Releases page and installs it in place.
 * No account or token is needed. Same package name and same signing key mean Android updates
 * the app and keeps all data. The only host contacted is GitHub.
 */
object Updater {
    private const val REPO = "oushnikbhaduri/Artha"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    const val ACTION_RESULT = "com.artha.app.UPDATE_RESULT"

    fun installedVersion(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0.0.0"

    /** "v1.2.3-beta+4" becomes [1, 2, 3]. */
    private fun parts(v: String): List<Int> {
        val core = v.trim().trimStart('v', 'V').substringBefore('-').substringBefore('+')
        val p = core.split('.').map { it.toIntOrNull() ?: 0 }
        return (p + listOf(0, 0, 0)).take(3)
    }

    fun isNewer(candidate: String, installed: String): Boolean {
        val a = parts(candidate)
        val b = parts(installed)
        for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    private fun open(url: String, accept: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("Accept", accept)
        c.setRequestProperty("User-Agent", "Artha-Android")
        return c
    }

    /** The release notes become short lines: headings stay, bullets get a dot. */
    private fun noteLines(body: String): List<String> =
        body.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("[optional]", true) }.map {
            when {
                it.startsWith("#") -> it.trimStart('#').trim()
                it.startsWith("- ") || it.startsWith("* ") -> "•  " + it.drop(2).trim()
                else -> it
            }
        }

    /** Blocking. Returns the newer release, or null if this build is the latest. */
    fun check(ctx: Context): UpdateInfo? {
        val c = open(LATEST, "application/vnd.github+json")
        try {
            when (val code = c.responseCode) {
                200 -> {}
                404 -> return null // no release published yet
                403, 429 -> throw IllegalStateException("GitHub is busy right now. Try again in a little while.")
                else -> throw IllegalStateException("Could not check for updates (error $code)")
            }
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val tag = j.optString("tag_name")
            if (!isNewer(tag, installedVersion(ctx))) return null
            val assets = j.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    val body = j.optString("body")
                    return UpdateInfo(
                        tag.trimStart('v', 'V'), noteLines(body), body.contains("[optional]", true),
                        a.getString("browser_download_url"), a.optLong("size")
                    )
                }
            }
            return null
        } finally {
            c.disconnect()
        }
    }

    /** Blocking. Downloads the APK into the app's cache folder. */
    fun download(ctx: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File {
        val conn = open(info.apkUrl, "application/octet-stream")
        if (conn.responseCode != 200) throw IllegalStateException("Download failed (error ${conn.responseCode})")
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "Artha.apk")
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.size
        conn.inputStream.use { input ->
            out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val r = input.read(buf)
                    if (r < 0) break
                    o.write(buf, 0, r)
                    done += r
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        conn.disconnect()
        if (out.length() < 100_000) throw IllegalStateException("The download looks incomplete. Please try again.")
        return out
    }

    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()

    fun askInstallPermission(ctx: Context) {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Hands the APK to Android's installer. Android shows its own confirm button when it needs one. */
    fun install(ctx: Context, apk: File) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            apk.inputStream().use { i ->
                s.openWrite("artha", 0, apk.length()).use { o ->
                    i.copyTo(o)
                    s.fsync(o)
                }
            }
            val intent = Intent(ctx, UpdateReceiver::class.java).setAction(ACTION_RESULT)
            val pending = PendingIntent.getBroadcast(ctx, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            s.commit(pending.intentSender)
        }
    }
}

/** Receives the installer's progress. If Android needs a tap from the user, it opens that screen. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> UpdateState.installing = false
            else -> {
                UpdateState.installing = false
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Update could not be installed"
                toast(ctx, msg)
            }
        }
    }
}

/** What the screens observe. */
object UpdateState {
    var available by mutableStateOf<UpdateInfo?>(null)
    var checking by mutableStateOf(false)
    var progress by mutableStateOf(-1f)      // -1 = not downloading
    var installing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    private var lastCheck = 0L

    /** [manual] shows a message even when there is nothing new. Automatic checks run at most hourly. */
    fun check(ctx: Context, scope: CoroutineScope, manual: Boolean) {
        if (checking || progress >= 0f || installing) return
        val now = System.currentTimeMillis()
        if (!manual && now - lastCheck < 3_600_000L) return
        lastCheck = now
        checking = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Updater.check(ctx) } }
            checking = false
            r.onSuccess {
                available = it
                error = null
                if (manual && it == null) toast(ctx, "You're on the latest version")
            }.onFailure { if (manual) toast(ctx, it.message ?: "Could not check for updates") }
        }
    }

    fun start(ctx: Context, scope: CoroutineScope, info: UpdateInfo) {
        if (!Updater.canInstall(ctx)) {
            error = "Allow Artha to install updates in the screen that just opened, then come back and tap Update."
            Updater.askInstallPermission(ctx)
            return
        }
        error = null
        progress = 0f
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val f = Updater.download(ctx, info) { p -> progress = p }
                    installing = true
                    Updater.install(ctx, f)
                }
            }
            progress = -1f
            r.onFailure { installing = false; error = it.message ?: "The update did not work. Please try again." }
        }
    }
}
