/*
 * Artha - SettingsScreen.kt
 *
 * Settings: appearance, app lock, home privacy, SMS and reminder options, backup import and export, and version information.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val scope = rememberCoroutineScope()
    val v = Store.version
    val prefs = remember { Prefs(ctx) }
    val accounts = remember(v) { Store.db.accounts() }
    var pinFlow by remember { mutableStateOf<PinFlowKind?>(null) }
    var lockOn by remember { mutableStateOf(AppLock.isSet(ctx)) }
    var bioOn by remember { mutableStateOf(prefs.useBiometric) }
    val bioAvailable = remember { AppLock.biometricAvailable(ctx) }
    var senders by remember { mutableStateOf(prefs.senders) }
    var remOn by remember { mutableStateOf(prefs.reminderOn) }
    var showExport by remember { mutableStateOf(false) }
    var quickOn by remember { mutableStateOf(prefs.quickAdd) }
    var bkTree by remember { mutableStateOf(prefs.backupTree) }
    var bkFreq by remember { mutableIntStateOf(prefs.backupFreq) }
    var bkLast by remember { mutableStateOf(prefs.backupLast) }
    var monthSum by remember { mutableStateOf(prefs.monthlySummary) }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            prefs.backupTree = uri.toString(); bkTree = uri.toString()
            if (prefs.backupFreq == 0) { prefs.backupFreq = 1; bkFreq = 1 }
            scope.launch(Dispatchers.IO) {
                val m = AutoBackup.run(ctx)
                withContext(Dispatchers.Main) { bkLast = prefs.backupLast; toast(ctx, m) }
            }
        }
    }

    fun has(p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    val smsOk = has(Manifest.permission.READ_SMS) && has(Manifest.permission.RECEIVE_SMS)
    val notifOk = Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Store.bump() }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val msg = try {
                val text = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                val r = MbakCodec.importText(Store.db, text)
                "Imported ${r.records} transactions (${r.skipped} already there), ${r.accounts} new accounts, ${r.categories} new categories"
            } catch (e: Exception) {
                "Import failed: ${e.message}"
            }
            withContext(Dispatchers.Main) { toast(ctx, msg); Store.bump() }
        }
    }
    val statementLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            var draft: StmtDraft? = null
            val msg = try {
                val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                val rows = Statement.read(bytes)
                if (rows.isEmpty()) "That file looks empty" else { draft = StmtDraft(uri.lastPathSegment?.substringAfterLast('/') ?: "Statement", rows); "" }
            } catch (e: Statement.Unsupported) {
                e.message ?: "Can't read that file"
            } catch (e: Exception) {
                "Couldn't read that file"
            }
            withContext(Dispatchers.Main) { if (msg.isNotEmpty()) toast(ctx, msg) else Store.statement = draft }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val msg = try {
                val text = MbakCodec.exportText(Store.db)
                ctx.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
                "Backup saved"
            } catch (e: Exception) {
                "Export failed: ${e.message}"
            }
            withContext(Dispatchers.Main) { toast(ctx, msg) }
        }
    }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    SubScreen("Settings", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                GroupCard("Security") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Lock Artha with a PIN", style = ArthaType.body, color = c.ink600)
                            Text("Asked every time the app opens", style = ArthaType.label, color = c.ink400)
                        }
                        Switch(
                            checked = lockOn, onCheckedChange = { pinFlow = if (it) PinFlowKind.Create else PinFlowKind.Remove },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                            )
                        )
                    }
                    if (lockOn) {
                        Divider()
                        InfoRow("Change PIN", "", onClick = { pinFlow = PinFlowKind.Change }, trailing = Ic.KeyRound)
                        if (bioAvailable) {
                            Divider()
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Unlock with fingerprint", style = ArthaType.body, color = c.ink600, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = bioOn,
                                    onCheckedChange = { want ->
                                        if (!want) { bioOn = false; prefs.useBiometric = false }
                                        else AppLock.promptBiometric(ctx, "Confirm to turn on") { bioOn = true; prefs.useBiometric = true }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                        uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                                    )
                                )
                            }
                        }
                    }
                    Text(
                        "There is no way to recover a forgotten PIN, because your data lives only on this phone. Export a backup first.",
                        style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            item {
                val balPrefs = remember { Prefs(ctx) }
                var hideBal by remember { mutableStateOf(balPrefs.balanceHidden) }
                GroupCard("Privacy on Home") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide balances until I tap the eye", style = ArthaType.body, color = c.ink600, modifier = Modifier.weight(1f))
                        Switch(
                            checked = hideBal, onCheckedChange = { hideBal = it; balPrefs.balanceHidden = it; Store.bump() },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                            )
                        )
                    }
                    Divider()
                    PickerRow(
                        "Balance shown on Home",
                        accounts.firstOrNull { it.id == balPrefs.balanceAccount }?.name ?: "All accounts",
                        listOf(0L to "All accounts") + accounts.map { it.id to it.name }, { balPrefs.balanceAccount = it; Store.bump() }
                    )
                }
            }
            item {
                GroupCard("SMS and reminders") {
                    InfoRow(
                        "SMS and notifications", if (smsOk && notifOk) "Allowed" else "Allow", onClick = {
                            if (!(smsOk && notifOk)) {
                                val perms = mutableListOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
                                if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
                                permLauncher.launch(perms.toTypedArray())
                            }
                        }
                    )
                    Divider()
                    InfoRow("Battery", "Let Artha run in background", onClick = {
                        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    })
                    Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Daily review reminder", style = ArthaType.body, color = c.ink600, modifier = Modifier.weight(1f))
                        Switch(
                            checked = remOn, onCheckedChange = {
                                remOn = it; prefs.reminderOn = it; Reminder.schedule(ctx)
                                if (it && Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
                                    permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                            )
                        )
                    }
                    Divider()
                    InfoRow(
                        "Send a test reminder",
                        if (Reminder.canNotify(ctx)) "Check it shows up" else "Notifications are off",
                        onClick = {
                            if (Reminder.canNotify(ctx)) {
                                Reminder.post(ctx, Store.db.pendingCount()); toast(ctx, "Sent. Check your notifications.")
                            } else if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) {
                                permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                            } else {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                    Divider()
                    InfoRow("Review time", "%02d:%02d".format(prefs.hour, prefs.minute), onClick = {
                        val start = java.util.Calendar.getInstance().apply {
                            set(java.util.Calendar.HOUR_OF_DAY, prefs.hour); set(java.util.Calendar.MINUTE, prefs.minute)
                        }.timeInMillis
                        pickTime(ctx, start) { ms ->
                            val t = java.util.Calendar.getInstance().apply { timeInMillis = ms }
                            prefs.hour = t.get(java.util.Calendar.HOUR_OF_DAY); prefs.minute = t.get(java.util.Calendar.MINUTE)
                            Reminder.schedule(ctx); Store.bump()
                        }
                    })
                    Divider()
                    Column(Modifier.padding(top = 12.dp)) {
                        ArthaField(
                            senders, { senders = it; prefs.senders = it }, "Only these senders (optional)",
                            supporting = "Comma-separated, e.g. BANDHN, HDFCBK. Empty means every bank SMS."
                        )
                    }
                }
            }
            item {
                GroupCard("Your data") {
                    InfoRow("Import statement", "CSV or Excel", onClick = { statementLauncher.launch(arrayOf("*/*")) }, trailing = Ic.Download)
                    Divider()
                    InfoRow("Import backup", ".mbak", onClick = { importLauncher.launch(arrayOf("*/*")) }, trailing = Ic.Download)
                    Divider()
                    InfoRow("Export backup", ".mbak", onClick = { exportLauncher.launch("Artha_Backup.mbak") }, trailing = Ic.Upload)
                    Divider()
                    InfoRow("Export", "Spreadsheet or PDF report", onClick = { showExport = true }, trailing = Ic.Upload)
                    Divider()
                    InfoRow("Relearn categories", "From history", onClick = {
                        val n = Store.db.relearnFromHistory(); toast(ctx, "Learned $n payees from your history"); Store.bump()
                    }, trailing = Ic.RotateCcw)
                }
            }
            item {
                GroupCard("Shortcuts") {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Quick-add notification", style = ArthaType.body, color = c.ink600, modifier = Modifier.weight(1f))
                        Switch(
                            checked = quickOn,
                            onCheckedChange = {
                                if (it && !Reminder.canNotify(ctx)) {
                                    toast(ctx, "Allow notifications first")
                                } else {
                                    quickOn = it; prefs.quickAdd = it
                                    if (it) QuickAdd.post(ctx) else QuickAdd.cancel(ctx)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                            )
                        )
                    }
                    Text(
                        "Keeps a notification you can type into, like 250 chai, to log an expense without opening Artha. You can also add the Artha widget to your Home screen.",
                        style = ArthaType.label, color = c.ink400
                    )
                }
            }
            item {
                GroupCard("Automatic backup") {
                    InfoRow(
                        "Folder", if (bkTree.isBlank()) "Choose a folder" else "Chosen",
                        onClick = { folderLauncher.launch(null) }, trailing = Ic.Upload
                    )
                    Divider()
                    PickerRow(
                        "How often", when (bkFreq) { 1 -> "Every day"; 2 -> "Every week"; else -> "Off" },
                        listOf(0L to "Off", 1L to "Every day", 2L to "Every week"), { bkFreq = it.toInt(); prefs.backupFreq = it.toInt() }
                    )
                    if (bkTree.isNotBlank()) {
                        Divider()
                        InfoRow(
                            "Back up now", if (bkLast > 0) "Last: " + Dates.dayShort(bkLast) + ", " + Dates.time(bkLast) else "Not yet",
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val m = AutoBackup.run(ctx)
                                    withContext(Dispatchers.Main) { bkLast = prefs.backupLast; toast(ctx, m) }
                                }
                            }, trailing = Ic.RefreshCw
                        )
                    }
                    Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Monthly summary on the 1st", style = ArthaType.body, color = c.ink600, modifier = Modifier.weight(1f))
                        Switch(
                            checked = monthSum, onCheckedChange = { monthSum = it; prefs.monthlySummary = it },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                            )
                        )
                    }
                    Text(
                        "Backups use the .mbak format so Import backup can read them. They keep the newest ${AutoBackup.KEEP}. Keep the folder somewhere private, because anyone holding a .mbak file can open it.",
                        style = ArthaType.label, color = c.ink400
                    )
                }
            }
            item {
                GroupCard("About") {
                    InfoRow("Version", Updater.installedVersion(ctx), onClick = {}, trailing = Ic.Info)
                    Divider()
                    InfoRow("Category icons", "Streamline, CC BY 4.0", onClick = {}, trailing = Ic.Info)
                    Divider()
                    InfoRow(
                        "Check for update", if (UpdateState.checking) "Checking…" else "",
                        onClick = { UpdateState.check(ctx, scope, manual = true) }, trailing = Ic.RotateCcw
                    )
                }
            }
            item {
                Text(
                    "Your transactions never leave this phone. Artha only goes online to look for new versions of itself on GitHub. Export a backup now and then.",
                    style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
    if (showExport) ExportDialog { showExport = false }
    pinFlow?.let { kind ->
        PinFlow(kind) { done ->
            pinFlow = null
            lockOn = AppLock.isSet(ctx)
            if (!lockOn) bioOn = false
            if (done && kind == PinFlowKind.Create && bioAvailable) toast(ctx, "PIN is on. You can add fingerprint unlock below.")
        }
    }
    }
}

