/*
 * Artha - Lock.kt
 *
 * Optional app lock: a 4-digit PIN (stored only as a salted hash) with fingerprint as a shortcut.
 * Contains the lock screen, the PIN pad and the set / change / remove flows.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.roundToInt

object AppLock {
    const val PIN_LENGTH = 4
    private const val MAX_TRIES = 5
    private const val COOLDOWN_MS = 30_000L
    private const val GRACE_MS = 30_000L

    /** True while the lock screen is covering the app. */
    var locked by mutableStateOf(false)
    private var leftAt = 0L

    fun isSet(ctx: Context) = Prefs(ctx).pinHash.isNotEmpty()

    private fun hash(pin: String, salt: ByteArray): String {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return Base64.encodeToString(f.generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded, Base64.NO_WRAP)
    }

    fun setPin(ctx: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        Prefs(ctx).apply { pinSalt = Base64.encodeToString(salt, Base64.NO_WRAP); pinHash = hash(pin, salt); pinFails = 0; pinLockedUntil = 0L }
    }

    fun clear(ctx: Context) {
        Prefs(ctx).apply { pinHash = ""; pinSalt = ""; useBiometric = false; pinFails = 0; pinLockedUntil = 0L }
        locked = false
    }

    /** Seconds left of a cooldown after too many wrong tries, or 0. */
    fun cooldownSeconds(ctx: Context): Int {
        val left = Prefs(ctx).pinLockedUntil - System.currentTimeMillis()
        return if (left > 0) ((left + 999) / 1000).toInt() else 0
    }

    fun verify(ctx: Context, pin: String): Boolean {
        val p = Prefs(ctx)
        if (cooldownSeconds(ctx) > 0) return false
        val ok = p.pinHash.isNotEmpty() &&
            MessageDigest.isEqual(hash(pin, Base64.decode(p.pinSalt, Base64.NO_WRAP)).toByteArray(), p.pinHash.toByteArray())
        if (ok) {
            p.pinFails = 0
        } else {
            p.pinFails += 1
            if (p.pinFails >= MAX_TRIES) { p.pinFails = 0; p.pinLockedUntil = System.currentTimeMillis() + COOLDOWN_MS }
        }
        return ok
    }

    /** Called when the app opens from scratch. */
    fun onColdStart(ctx: Context) { locked = isSet(ctx) }

    fun onStop() { leftAt = System.currentTimeMillis() }

    /** Locks again if the app was away for more than a short grace period (so pickers and permission pop-ups don't lock you out). */
    fun onStart(ctx: Context) {
        if (isSet(ctx) && leftAt > 0 && System.currentTimeMillis() - leftAt > GRACE_MS) locked = true
        leftAt = 0
    }

    @Suppress("DEPRECATION")
    fun biometricAvailable(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val bm = ctx.getSystemService(BiometricManager::class.java) ?: return false
        val result = if (Build.VERSION.SDK_INT >= 30) bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) else bm.canAuthenticate()
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun promptBiometric(ctx: Context, subtitle: String, onOk: () -> Unit) {
        if (Build.VERSION.SDK_INT < 29) return
        val ex = ctx.mainExecutor
        val b = BiometricPrompt.Builder(ctx).setTitle("Unlock Artha").setSubtitle(subtitle).setNegativeButton("Use PIN", ex) { _, _ -> }
        if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        b.build().authenticate(CancellationSignal(), ex, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onOk() }
        })
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** Dots, message and number pad. [onPin] gets every complete PIN; bump [errorTick] to shake and clear after a wrong one. */
@Composable
fun PinPad(
    title: String, message: String, errorTick: Int, isError: Boolean, onPin: (String) -> Unit,
    modifier: Modifier = Modifier, bioButton: (() -> Unit)? = null
) {
    var pin by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(errorTick) {
        if (errorTick > 0) {
            if (isError) for (t in listOf(14f, -12f, 9f, -6f, 0f)) shake.animateTo(t, tween(55))
            pin = ""
        }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = ArthaType.title, color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            message, style = ArthaType.body, textAlign = TextAlign.Center,
            color = if (isError) Color(0xFFFFC2B8) else Color.White.copy(alpha = 0.78f), modifier = Modifier.height(44.dp)
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(AppLock.PIN_LENGTH) { i ->
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (i < pin.length) Color.White else Color.White.copy(alpha = 0.22f))
                )
            }
        }
        Spacer(Modifier.height(36.dp))
        fun press(d: String) {
            if (pin.length >= AppLock.PIN_LENGTH) return
            pin += d
            if (pin.length == AppLock.PIN_LENGTH) onPin(pin)
        }
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) { r.forEach { d -> Key(d) { press(d) } } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                if (bioButton != null) KeyIcon(Ic.FingerprintPattern, "Use fingerprint", bioButton) else Spacer(Modifier.size(72.dp))
                Key("0") { press("0") }
                KeyIcon(Ic.Delete, "Delete") { if (pin.isNotEmpty()) pin = pin.dropLast(1) }
            }
        }
    }
}

@Composable
private fun Key(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).pressable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 28.sp, color = Color.White, style = ArthaType.title) }
}

@Composable
private fun KeyIcon(icon: Int, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(72.dp).clip(CircleShape).pressable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), desc, Modifier.size(28.dp), tint = Color.White)
    }
}

/** Full-screen maroon backdrop used by the lock screen and the PIN flows. */
@Composable
private fun PinBackdrop(content: @Composable () -> Unit) {
    HeaderBand(Modifier.fillMaxSize().pressable(haptic = false, onClick = {})) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) { content() }
    }
}

/** Covers the whole app until the right PIN (or fingerprint) is given. */
@Composable
fun LockScreen() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val bio = remember { prefs.useBiometric && AppLock.biometricAvailable(ctx) }
    var tick by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("Enter your PIN") }
    var err by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(AppLock.cooldownSeconds(ctx)) }

    fun unlock() { AppLock.locked = false; Store.revealed = false }
    LaunchedEffect(Unit) { if (bio && cooldown == 0) AppLock.promptBiometric(ctx, "Confirm it's you") { unlock() } }
    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            msg = "Too many tries. Wait $cooldown seconds."; err = true
            delay(1000); cooldown = AppLock.cooldownSeconds(ctx)
            if (cooldown == 0) { msg = "Enter your PIN"; err = false }
        }
    }
    BackHandler(true) { /* the lock cannot be dismissed with Back */ }
    PinBackdrop {
        Box(Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(Ic.LockKeyhole), null, Modifier.size(30.dp), tint = Color.White)
        }
        Spacer(Modifier.height(20.dp))
        PinPad(
            title = "Artha is locked", message = msg, errorTick = tick, isError = err,
            onPin = { pin ->
                if (cooldown > 0) { tick++ }
                else if (AppLock.verify(ctx, pin)) unlock()
                else { cooldown = AppLock.cooldownSeconds(ctx); if (cooldown == 0) { msg = "That PIN isn't right. Try again."; err = true }; tick++ }
            },
            bioButton = if (bio) ({ AppLock.promptBiometric(ctx, "Confirm it's you") { unlock() } }) else null
        )
    }
}

enum class PinFlowKind { Create, Remove, Change }

/** Set, change or remove the PIN. Calls [onDone] with true when the change was made. */
@Composable
fun PinFlow(kind: PinFlowKind, onDone: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    // Steps: 0 = enter current, 1 = enter new, 2 = confirm new
    var step by remember { mutableIntStateOf(if (kind == PinFlowKind.Create) 1 else 0) }
    var first by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var err by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val title = when (step) {
        0 -> "Enter your current PIN"
        1 -> if (kind == PinFlowKind.Change) "Choose a new PIN" else "Create a PIN"
        else -> "Enter it once more"
    }
    val hint = when {
        err -> msg
        step == 0 -> if (kind == PinFlowKind.Remove) "This turns the app lock off." else "Then you can pick a new one."
        step == 1 -> "${AppLock.PIN_LENGTH} digits. You'll use it every time Artha opens."
        else -> "To make sure you typed what you meant."
    }
    BackHandler(true) { onDone(false) }
    PinBackdrop {
        PinPad(
            title = title, message = hint, errorTick = tick, isError = err,
            onPin = { pin ->
                when (step) {
                    0 -> if (AppLock.verify(ctx, pin)) {
                        err = false
                        if (kind == PinFlowKind.Remove) { AppLock.clear(ctx); onDone(true) } else step = 1
                    } else { err = true; msg = if (AppLock.cooldownSeconds(ctx) > 0) "Too many tries. Wait a little." else "That isn't your current PIN."; tick++ }
                    1 -> { first = pin; err = false; step = 2; tick++; }
                    else -> if (pin == first) { AppLock.setPin(ctx, pin); onDone(true) }
                    else { err = true; msg = "The two PINs didn't match. Start again."; step = 1; first = ""; tick++ }
                }
            }
        )
        Spacer(Modifier.height(20.dp))
        ArthaButton("Cancel", { onDone(false) }, style = BtnStyle.Text)
    }
}
