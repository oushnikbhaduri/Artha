/*
 * Artha - SettingsScreen.kt
 *
 * Settings: name, appearance, SMS and reminder options, backup import and export, categories and version information.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.Manifest
import android.app.TimePickerDialog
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
fun SettingsScreen(onClose: () -> Unit, onCategories: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val scope = rememberCoroutineScope()
    val v = Store.version
    val prefs = remember { Prefs(ctx) }
    val accounts = remember(v) { Store.db.accounts() }
    var name by remember { mutableStateOf(prefs.name) }
    var senders by remember { mutableStateOf(prefs.senders) }
    var remOn by remember { mutableStateOf(prefs.reminderOn) }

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

    SubScreen("Settings", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                GroupCard("You") {
                    ArthaField(name, { name = it.take(30); prefs.name = name }, "Your name")
                    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Appearance", style = ArthaType.label, color = c.ink400)
                        Segmented(listOf("System", "Light", "Dark"), Store.themeMode, { Store.themeMode = it; prefs.theme = it })
                    }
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
                            checked = remOn, onCheckedChange = { remOn = it; prefs.reminderOn = it; Reminder.schedule(ctx) },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = c.forest500, checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                                uncheckedTrackColor = c.line, uncheckedBorderColor = c.line, uncheckedThumbColor = c.ink400
                            )
                        )
                    }
                    Divider()
                    InfoRow("Review time", "%02d:%02d".format(prefs.hour, prefs.minute), onClick = {
                        TimePickerDialog(ctx, { _, h, m ->
                            prefs.hour = h; prefs.minute = m; Reminder.schedule(ctx); Store.bump()
                        }, prefs.hour, prefs.minute, false).show()
                    })
                    Divider()
                    PickerRow(
                        "SMS goes to", accounts.firstOrNull { it.id == prefs.defaultAccount }?.name ?: "First account",
                        accounts.map { it.id to it.name }, { prefs.defaultAccount = it; Store.bump() }
                    )
                    Column(Modifier.padding(top = 12.dp)) {
                        ArthaField(
                            senders, { senders = it; prefs.senders = it }, "Only these senders (optional)",
                            supporting = "Comma-separated, e.g. BANDHN, HDFCBK. Empty means every bank SMS."
                        )
                    }
                    Divider(Modifier.padding(top = 4.dp))
                    InfoRow("Scan inbox", "Last 30 days", onClick = {
                        if (!smsOk) toast(ctx, "Allow SMS access first")
                        else scope.launch(Dispatchers.IO) {
                            val n = SmsIngest.scan(ctx, 30)
                            withContext(Dispatchers.Main) { toast(ctx, "Found $n new transactions"); Store.bump() }
                        }
                    })
                }
            }
            item {
                GroupCard("Your data") {
                    InfoRow("Import backup", ".mbak", onClick = { importLauncher.launch(arrayOf("*/*")) }, trailing = Ic.Download)
                    Divider()
                    InfoRow("Export backup", ".mbak", onClick = { exportLauncher.launch("Artha_Backup.mbak") }, trailing = Ic.Upload)
                    Divider()
                    InfoRow("Relearn categories", "From history", onClick = {
                        val n = Store.db.relearnFromHistory(); toast(ctx, "Learned $n payees from your history"); Store.bump()
                    }, trailing = Ic.RotateCcw)
                    Divider()
                    InfoRow("Categories", "Add, rename, delete", onClick = onCategories, trailing = Ic.Tags)
                }
            }
            item {
                GroupCard("About") {
                    InfoRow("Version", Updater.installedVersion(ctx), onClick = {}, trailing = Ic.Info)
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
}
