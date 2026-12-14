/*
 * Artha - AccountArt.kt
 *
 * Colourful icons for accounts, picked in the account editor or chosen automatically from the account's name.
 * Streamline illustrations, CC BY 4.0, see THIRD_PARTY_NOTICES.md.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object AccountArt {
    val names = listOf("Bank", "Wallet", "Card", "Cash", "Savings", "Coins", "Locker", "Phone", "Invest", "Gold", "Growth", "Secure")

    private val ids = listOf(
        R.drawable.acc_01, R.drawable.acc_02, R.drawable.acc_03, R.drawable.acc_04, R.drawable.acc_05, R.drawable.acc_06,
        R.drawable.acc_07, R.drawable.acc_08, R.drawable.acc_09, R.drawable.acc_10, R.drawable.acc_11, R.drawable.acc_12
    )

    val count get() = ids.size

    /** 1-based pick from [names] for an account, or a guess from its name when none was picked (art is 0). */
    fun pick(a: Account): Int = if (a.art in 1..ids.size) a.art else guess(a.name)

    fun guess(name: String): Int {
        val n = name.lowercase()
        return when {
            "wallet" in n -> 2
            "cash" in n -> 4
            "card" in n || "credit" in n -> 3
            "saving" in n || "piggy" in n -> 5
            "upi" in n || "paytm" in n || "phonepe" in n || "gpay" in n || "pay" in n -> 8
            "gold" in n -> 10
            "invest" in n || "mutual" in n || "stock" in n || "demat" in n || "fund" in n -> 9
            else -> 1
        }
    }

    fun drawable(pick: Int): Int = ids[(pick - 1).coerceIn(0, ids.size - 1)]
}

/** An account's icon on a soft tile. */
@Composable
fun AccountTile(a: Account, size: Dp = 44.dp, modifier: Modifier = Modifier) = AccountTile(AccountArt.pick(a), size, modifier)

@Composable
fun AccountTile(pick: Int, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val c = Artha.c
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(c.forest100),
        contentAlignment = Alignment.Center
    ) { Image(painterResource(AccountArt.drawable(pick)), null, Modifier.size(size * 0.64f)) }
}
