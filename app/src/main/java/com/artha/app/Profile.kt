/*
 * Artha - Profile.kt
 *
 * Profile picture handling and the Profile screen. Everything here is stored on the phone only.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/** The profile picture, saved as a small square JPEG in the app's private storage. */
object Avatar {
    var stamp by mutableLongStateOf(0L)
    private const val SIZE = 512

    private fun file(ctx: Context) = File(ctx.filesDir, "profile.jpg")

    fun init(ctx: Context) { stamp = file(ctx).lastModified() }

    fun load(ctx: Context): androidx.compose.ui.graphics.ImageBitmap? =
        file(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }

    fun remove(ctx: Context) { file(ctx).delete(); stamp = System.currentTimeMillis() }

    fun save(ctx: Context, uri: Uri): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SIZE && bounds.outHeight / (sample * 2) >= SIZE) sample *= 2
        val raw = ctx.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }!!
        val rotation = try {
            ctx.contentResolver.openInputStream(uri)!!.use {
                when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
                }
            }
        } catch (_: Exception) { 0f }
        val side = minOf(raw.width, raw.height)
        val m = Matrix().apply { postRotate(rotation); postScale(SIZE.toFloat() / side, SIZE.toFloat() / side) }
        val square = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side, m, true)
        file(ctx).outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        stamp = System.currentTimeMillis()
        true
    } catch (_: Exception) {
        false
    }
}

/** Round avatar: the profile picture, or the first letter of the name on a saffron disc. */
@Composable
fun AvatarView(size: Dp, name: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val c = Artha.c
    val img = remember(Avatar.stamp) { Avatar.load(ctx) }
    if (img != null) {
        Image(img, "Profile picture", modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.size(size).clip(CircleShape).background(c.gold500), contentAlignment = Alignment.Center) {
            val letter = name.trim().firstOrNull()?.uppercase()
            if (letter != null) Text(letter, color = c.forest900, style = ArthaType.title, fontSize = (size.value * 0.42f).sp)
            else Icon(painterResource(Ic.UserRound), null, Modifier.size(size * 0.5f), tint = c.forest900)
        }
    }
}

@Composable
fun ProfileScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val v = Store.version
    val prefs = remember { Prefs(ctx) }
    var name by remember { mutableStateOf(prefs.name) }
    var email by remember { mutableStateOf(prefs.email) }
    var phone by remember { mutableStateOf(prefs.phone) }
    var city by remember { mutableStateOf(prefs.city) }
    val all = remember(v) { Store.db.allRecords() }
    val accounts = remember(v) { Store.db.accounts() }
    val hasPhoto = remember(Avatar.stamp) { Avatar.load(ctx) != null }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !Avatar.save(ctx, uri)) toast(ctx, "Could not use that picture")
    }
    // The name shows on Home, so let the rest of the app know when we leave.
    DisposableEffect(Unit) { onDispose { Store.bump() } }

    SubScreen("Profile", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.pressable(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })) {
                        AvatarView(112.dp, name)
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(36.dp).clip(CircleShape).background(c.forest700),
                            contentAlignment = Alignment.Center
                        ) { Icon(painterResource(Ic.Camera), "Change picture", Modifier.size(18.dp), tint = androidx.compose.ui.graphics.Color.White) }
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArthaButton(
                            if (hasPhoto) "Change photo" else "Add a photo",
                            { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            style = BtnStyle.Text, icon = Ic.Image
                        )
                        if (hasPhoto) ArthaButton("Remove", { Avatar.remove(ctx) }, style = BtnStyle.Text)
                    }
                }
            }
            item {
                GroupCard("About you") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArthaField(name, { name = it.take(30); prefs.name = name }, "Name")
                        ArthaField(email, { email = it.take(60); prefs.email = email }, "Email (optional)", keyboardType = KeyboardType.Email)
                        ArthaField(phone, { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(16); prefs.phone = phone }, "Mobile (optional)", keyboardType = KeyboardType.Phone)
                        ArthaField(city, { city = it.take(40); prefs.city = city }, "City (optional)")
                    }
                }
            }
            item {
                GroupCard("Your Artha") {
                    InfoRow("Transactions", all.size.toString(), onClick = {}, trailing = null)
                    Divider()
                    InfoRow("Accounts", accounts.size.toString(), onClick = {}, trailing = null)
                    Divider()
                    InfoRow("Tracking since", all.minOfOrNull { it.time }?.let { Dates.day(it) } ?: "Your first entry", onClick = {}, trailing = null)
                }
            }
            item {
                androidx.compose.material3.Text(
                    "Your profile stays on this phone. Artha never uploads it anywhere.",
                    style = ArthaType.label, color = c.ink400, modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}
