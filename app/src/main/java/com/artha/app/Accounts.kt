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
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(Radius.m)).background(c.forest100), contentAlignment = Alignment.Center) {
                            Icon(painterResource(Ic.Wallet), null, Modifier.size(22.dp), tint = c.accent)
                        }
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
                }
            }
        }
    }
    if (adding) AccountDialog(null) { adding = false }
    editing?.let { AccountDialog(it) { editing = null } }
}
