/*
 * Artha - Drawer.kt
 *
 * The left menu: profile, accounts, categories, feedback, update check, and profile and settings at the bottom.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Full-screen pages opened from the menu. */
enum class Dest { Accounts, Categories, Recurring, Goals, People, Recaps, Appearance, Profile, Settings }

@Composable
fun ArthaDrawer(onOpen: (Dest) -> Unit, onFeedback: () -> Unit, onCheckUpdate: () -> Unit) {
    val ctx = LocalContext.current
    val c = Artha.c
    val v = Store.version
    val name = remember(v) { Prefs(ctx).name }
    val email = remember(v) { Prefs(ctx).email }

    ModalDrawerSheet(
        modifier = Modifier.width(312.dp),
        drawerContainerColor = c.bg,
        drawerShape = RoundedCornerShape(topEnd = Radius.xl, bottomEnd = Radius.xl),
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Column(Modifier.fillMaxSize()) {
            HeaderBand(Modifier.fillMaxWidth().pressable(onClick = { onOpen(Dest.Profile) })) {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 20.dp)) {
                    AvatarView(64.dp, name)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        name.ifBlank { "Welcome" }, style = ArthaType.title, color = Color.White,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        email.ifBlank { "View your profile" }, style = ArthaType.label, color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            DrawerItem(Ic.Wallet, "Accounts", onClick = { onOpen(Dest.Accounts) })
            DrawerItem(Ic.Tags, "Categories", onClick = { onOpen(Dest.Categories) })
            DrawerItem(Ic.Repeat, "Recurring", onClick = { onOpen(Dest.Recurring) })
            DrawerItem(Ic.Users, "People", sub = "Lent and borrowed", onClick = { onOpen(Dest.People) })
            DrawerItem(Ic.Sparkles, "Recaps", sub = "Week, month, year", onClick = { onOpen(Dest.Recaps) })
            DrawerItem(Ic.PiggyBank, "Savings goals", onClick = { onOpen(Dest.Goals) })
            DrawerItem(Ic.Palette, "Appearance", sub = if (Store.themeId == 0) "Auto" else Themes.all[Store.themeId - 1].name, onClick = { onOpen(Dest.Appearance) })
            DrawerItem(Ic.MessageSquareHeart, "Feedback", tag = "Coming soon", onClick = onFeedback)
            DrawerItem(
                Ic.RefreshCw, "Check for updates",
                sub = if (UpdateState.checking) "Checking…" else "You have ${Updater.installedVersion(ctx)}", onClick = onCheckUpdate
            )
            Spacer(Modifier.weight(1f))
            Box1()
            DrawerItem(Ic.CircleUser, "Profile", onClick = { onOpen(Dest.Profile) })
            DrawerItem(Ic.Settings, "Settings", onClick = { onOpen(Dest.Settings) })
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
}

@Composable
private fun Box1() {
    androidx.compose.foundation.layout.Box(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(Artha.c.line)
    )
}

@Composable
private fun DrawerItem(icon: Int, label: String, onClick: () -> Unit, sub: String? = null, tag: String? = null) {
    val c = Artha.c
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(Radius.m))
            .pressable(haptic = false, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(Radius.s)).background(c.forest100), contentAlignment = Alignment.Center
        ) { Icon(painterResource(icon), null, Modifier.size(22.dp), tint = c.accent) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = ArthaType.bodyStrong, color = c.ink900)
            if (sub != null) Text(sub, style = ArthaType.label, color = c.ink400)
        }
        if (tag != null) {
            Text(
                tag, style = ArthaType.overline, color = if (c.dark) c.gold500 else androidx.compose.ui.graphics.Color(0xFF8A6417),
                modifier = Modifier.clip(RoundedCornerShape(Radius.s)).background(c.gold100).padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
