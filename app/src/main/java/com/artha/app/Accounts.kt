/*
 * Artha - Accounts.kt
 *
 * Accounts page: every account with its balance. Add, edit and delete accounts, or jump to an account's transactions.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun AccountsScreen(onClose: () -> Unit, onTransactions: (Account) -> Unit) {
    val c = Artha.c
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val v = Store.version
    val accounts = remember(v) { Store.db.accounts() }
    val bal = remember(v) { Store.db.balances() }
    val counts = remember(v) { Store.db.accountCounts() }
    val hidden = Prefs(ctx).balanceHidden && !Store.revealed
    var editing by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    var adding by remember { mutableStateOf(false) }

    SubScreen("Accounts", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "top") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionLabel("Total across accounts")
                        HideableMoney(bal.values.sum(), hidden, ArthaType.display, c.ink900)
                    }
                    Box(
                        Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c.forest100)
                            .pressable(onClick = { Store.revealed = !Store.revealed }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(if (hidden) Ic.Eye else Ic.EyeOff), if (hidden) "Show balances" else "Hide balances", Modifier.size(22.dp), tint = c.accent)
                    }
                }
            }
            item(key = "add") {
                ArthaButton("Add account", { adding = true }, Modifier.fillMaxWidth(), style = BtnStyle.Secondary, icon = Ic.Plus)
            }
            items(accounts, key = { it.id }) { a ->
                val n = counts[a.id] ?: 0
                ArthaCard(Modifier.fillMaxWidth().entrance("acc-${a.id}", 0), padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountTile(a, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.name, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (n == 1) "1 transaction" else "$n transactions") + if (a.tail.isNotBlank()) " · •••• ${a.tail}" else "",
                                style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        HideableMoney(bal[a.id] ?: 0L, hidden, ArthaType.amountM, c.ink900)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArthaButton("Transactions", { onTransactions(a) }, Modifier.weight(1f), style = BtnStyle.Secondary, icon = Ic.List)
                        ArthaButton("Edit", { editing = a }, Modifier.weight(1f), style = BtnStyle.Secondary, icon = Ic.Pencil)
                    }
                    ArthaButton("Delete account", { deleting = a }, Modifier.fillMaxWidth(), style = BtnStyle.Destructive, icon = Ic.Trash2)
                }
            }
        }
    }
    if (adding) AccountDialog(null) { adding = false }
    editing?.let { AccountDialog(it) { editing = null } }
    deleting?.let { a -> DeleteAccountDialog(a, accounts.filter { it.id != a.id }, counts[a.id] ?: 0) { deleting = null } }
}

/** Asks what to do with an account's transactions before deleting it. */
@Composable
private fun DeleteAccountDialog(a: Account, others: List<Account>, count: Int, onClose: () -> Unit) {
    val c = Artha.c
    var target by remember { mutableStateOf(0L) } // 0 = delete the transactions too
    var menu by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text("Delete ${a.name}?", style = ArthaType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (count == 0) {
                    Text("This account has no transactions.", style = ArthaType.body, color = c.ink600)
                } else {
                    Text(
                        if (count == 1) "It has 1 transaction. What should happen to it?" else "It has $count transactions. What should happen to them?",
                        style = ArthaType.body, color = c.ink600
                    )
                    if (others.isNotEmpty()) {
                        ArthaChip("Move to another account", target != 0L, { target = others.first().id; menu = true }, Modifier.fillMaxWidth())
                    }
                    ArthaChip("Delete them too", target == 0L, { target = 0L }, Modifier.fillMaxWidth())
                    if (target != 0L) {
                        Text("They will move to ${others.firstOrNull { it.id == target }?.name ?: ""}.", style = ArthaType.label, color = c.ink400)
                    }
                }
                ArthaSelect(
                    menu, "Move to", others.map { o -> SelItem(o.id, o.name, { AccountTile(o, 36.dp) }) }, target.takeIf { it != 0L },
                    onPick = { menu = false; target = it }, onClose = { menu = false }
                )
            }
        },
        confirmButton = {
            ArthaButton("Delete", { Store.db.deleteAccountWith(a.id, target); Store.bump(); onClose() }, style = BtnStyle.Destructive)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}
