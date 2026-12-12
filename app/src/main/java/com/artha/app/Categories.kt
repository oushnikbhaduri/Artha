/*
 * Artha - Categories.kt
 *
 * Category management: a dialog to create a category (used from the editor, the review card and here) and the
 * full Categories screen to add, rename and delete them. Deleting a category in use asks where to move its transactions.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Creates a category of [type]. [onCreated] receives the new id so callers can select it right away. */
@Composable
fun NewCategoryDialog(type: Int, onClose: () -> Unit, onCreated: (Long) -> Unit = {}) {
    val ctx = LocalContext.current
    val c = Artha.c
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(if (type == EXPENSE) "New expense category" else "New income category", style = ArthaType.title) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryTile(name.ifBlank { null })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { ArthaField(name, { name = it.take(24) }, "Name") }
            }
        },
        confirmButton = {
            ArthaButton("Add", {
                val n = name.trim()
                when {
                    n.isEmpty() -> toast(ctx, "Give the category a name")
                    Store.db.categoryByNameType(n, type) != null -> toast(ctx, "That category already exists")
                    else -> {
                        val id = Store.db.addCategory(n, type)
                        Store.bump()
                        onCreated(id)
                        onClose()
                    }
                }
            }, style = BtnStyle.Text)
        },
        dismissButton = { ArthaButton("Cancel", onClose, style = BtnStyle.Text) }
    )
}

@Composable
fun CategoriesScreen(onClose: () -> Unit) {
    val c = Artha.c
    val v = Store.version
    var type by remember { mutableIntStateOf(EXPENSE) }
    val cats = remember(v) { Store.db.categories() }
    val counts = remember(v) { Store.db.categoryCounts() }
    val list = cats.filter { it.type == type }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    SubScreen("Categories", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "seg") { Segmented(listOf("Expense", "Income"), if (type == EXPENSE) 0 else 1, { type = if (it == 0) EXPENSE else INCOME }) }
            item(key = "add") {
                ArthaButton("Add category", { adding = true }, Modifier.fillMaxWidth().padding(top = 8.dp), style = BtnStyle.Secondary, icon = Ic.Plus)
            }
            if (list.isEmpty()) {
                item(key = "empty") { EmptyState("No categories yet", "Add one to start sorting.", Ic.Tags) }
            }
            items(list, key = { it.id }) { cat ->
                val n = counts[cat.id] ?: 0
                Row(
                    Modifier.fillMaxWidth().entrance("cat-${cat.id}", 0).pressable(onClick = { editing = cat }).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryTile(cat.name)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cat.name, style = ArthaType.bodyStrong, color = c.ink900)
                        Text(if (n == 1) "1 transaction" else "$n transactions", style = ArthaType.label, color = c.ink400)
                    }
                    Icon(painterResource(Ic.Pencil), "Edit ${cat.name}", Modifier.size(20.dp), tint = c.ink400)
                }
            }
        }
    }

    if (adding) NewCategoryDialog(type, onClose = { adding = false })

    editing?.let { cat ->
        val ctx = LocalContext.current
        var name by remember(cat.id) { mutableStateOf(cat.name) }
        AlertDialog(
            onDismissRequest = { editing = null }, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
            title = { Text("Edit category", style = ArthaType.title) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryTile(name.ifBlank { null })
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { ArthaField(name, { name = it.take(24) }, "Name") }
                }
            },
            confirmButton = {
                ArthaButton("Save", {
                    val n = name.trim()
                    val clash = Store.db.categoryByNameType(n, cat.type)
                    when {
                        n.isEmpty() -> toast(ctx, "Give the category a name")
                        clash != null && clash.id != cat.id -> toast(ctx, "That name is already used")
                        else -> { Store.db.renameCategory(cat.id, n); Store.bump(); editing = null }
                    }
                }, style = BtnStyle.Text)
            },
            dismissButton = {
                Row {
                    ArthaButton("Delete", { deleting = cat; editing = null }, style = BtnStyle.Destructive)
                    ArthaButton("Cancel", { editing = null }, style = BtnStyle.Text)
                }
            }
        )
    }

    deleting?.let { cat ->
        val ctx = LocalContext.current
        val n = counts[cat.id] ?: 0
        val targets = cats.filter { it.type == cat.type && it.id != cat.id }
        var moveTo by remember(cat.id) { mutableLongStateOf(targets.firstOrNull { it.name.equals("Other", true) }?.id ?: 0L) }
        if (n == 0) {
            ConfirmDialog(
                "Delete \"${cat.name}\"?", "No transactions use this category. This cannot be undone.", "Delete",
                onConfirm = { Store.db.deleteCategory(cat.id, 0L); Store.bump(); deleting = null; toast(ctx, "Category deleted") },
                onDismiss = { deleting = null }
            )
        } else {
            AlertDialog(
                onDismissRequest = { deleting = null }, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
                title = { Text("Delete \"${cat.name}\"?", style = ArthaType.title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (n == 1) "1 transaction uses this category. Choose where it should go."
                            else "$n transactions use this category. Choose where they should go.",
                            style = ArthaType.body, color = c.ink600
                        )
                        PickerRow(
                            "Move to", targets.firstOrNull { it.id == moveTo }?.name ?: "No category",
                            targets.map { it.id to it.name } + (0L to "No category"), { moveTo = it }
                        )
                    }
                },
                confirmButton = {
                    ArthaButton("Delete", {
                        Store.db.deleteCategory(cat.id, moveTo); Store.bump(); deleting = null; toast(ctx, "Category deleted")
                    }, style = BtnStyle.Destructive)
                },
                dismissButton = { ArthaButton("Cancel", { deleting = null }, style = BtnStyle.Text) }
            )
        }
    }
}
