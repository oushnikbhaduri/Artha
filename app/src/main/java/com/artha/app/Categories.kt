/*
 * Artha - Categories.kt
 *
 * Category management: a dialog to create a category (used from the editor, the review card and here) and the
 * full Categories screen to add, rename and delete them. Deleting a category in use asks where to move its transactions.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(onClose: () -> Unit) {
    val c = Artha.c
    val ctx = LocalContext.current
    val v = Store.version
    var type by remember { mutableIntStateOf(EXPENSE) }
    val cats = remember(v) { Store.db.categories() }
    val counts = remember(v) { Store.db.categoryCounts() }
    val list = cats.filter { it.type == type }
    // editing: null = closed, Category(id = 0) = a new one
    var editing by remember { mutableStateOf<Category?>(null) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    Box(Modifier.fillMaxSize()) {
        SubScreen("Categories", onBack = onClose) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "seg") { Segmented(listOf("Expense", "Income"), if (type == EXPENSE) 0 else 1, { type = if (it == 0) EXPENSE else INCOME }) }
                item(key = "add") {
                    ArthaButton(
                        "Add category", { editing = Category(0L, "", type, 0) },
                        Modifier.fillMaxWidth().padding(vertical = 12.dp), style = BtnStyle.Secondary, icon = Ic.Plus
                    )
                }
                if (list.isEmpty()) item(key = "empty") { EmptyState("No categories yet", "Add one to start sorting.", Ic.Tags) }
                items(list, key = { it.id }) { cat ->
                    val n = counts[cat.id] ?: 0
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().pressable(haptic = false, onClick = { editing = cat }).padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryTile(cat.name, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cat.name, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = (if (n == 1) "1 transaction" else "$n transactions") + if (cat.note.isNotBlank()) " · ${cat.note}" else ""
                                Text(sub, style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(painterResource(Ic.Pencil), "Edit ${cat.name}", Modifier.size(20.dp), tint = c.ink400)
                        }
                        Box(Modifier.padding(start = 56.dp).fillMaxWidth().height(1.dp).background(c.line.copy(alpha = 0.7f)))
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = editing != null,
            enter = slideInVertically(Motion.soft()) { it / 4 } + fadeIn(), exit = slideOutVertically(Motion.soft()) { it / 4 } + fadeOut()
        ) {
            // Keep showing the last category while the screen slides away.
            val shown = remember { mutableStateOf(editing) }
            if (editing != null) shown.value = editing
            shown.value?.let { cat ->
                Box(Modifier.fillMaxSize().background(c.bg)) {
                    CategoryEditor(
                        cat, onClose = { editing = null },
                        onDelete = { deleting = it; editing = null }
                    )
                }
            }
        }
    }

    deleting?.let { cat ->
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

/** Name, note, colour and symbol for one category. A [cat] with id 0 is a new one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditor(cat: Category, onClose: () -> Unit, onDelete: (Category) -> Unit) {
    val c = Artha.c
    val ctx = LocalContext.current
    val isNew = cat.id == 0L
    var name by remember(cat.id) { mutableStateOf(cat.name) }
    var note by remember(cat.id) { mutableStateOf(cat.note) }
    var sym by remember(cat.id) { mutableIntStateOf(cat.sym) }
    var color by remember(cat.id) { mutableIntStateOf(cat.color) }
    BackHandler(true) { onClose() }

    val auto = CategoryStyle.auto(name.ifBlank { null })
    val pair = CategoryLook.colors.getOrNull(color - 1)
    val tint = pair?.first ?: auto.tint
    val tone = pair?.second ?: auto.tone
    val icon = CategoryLook.symbols.getOrNull(sym - 1) ?: auto.icon

    fun save() {
        val n = name.trim()
        val clash = Store.db.categoryByNameType(n, cat.type)
        when {
            n.isEmpty() -> toast(ctx, "Give the category a name")
            clash != null && clash.id != cat.id -> toast(ctx, "That name is already used")
            else -> {
                if (isNew) Store.db.addCategoryFull(n, cat.type, sym, color, note.trim())
                else Store.db.updateCategory(cat.id, n, sym, color, note.trim())
                Store.bump(); onClose()
            }
        }
    }

    SubScreen(if (isNew) (if (cat.type == EXPENSE) "New expense category" else "New income category") else "Edit category", onBack = onClose) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(Radius.l)).background(if (c.dark) tone.copy(alpha = 0.18f) else tint),
                        contentAlignment = Alignment.Center
                    ) {
                        val art = CategoryArt.forSymbol(icon)
                        if (art != null) androidx.compose.foundation.Image(painterResource(art), null, Modifier.size(44.dp))
                        else Icon(painterResource(icon), null, Modifier.size(32.dp), tint = if (c.dark) tint else tone)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name.ifBlank { "Category name" }, style = ArthaType.title, color = if (name.isBlank()) c.ink400 else c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (cat.type == EXPENSE) "Expense" else "Income", style = ArthaType.label, color = c.ink400)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArthaField(name, { name = it.take(24) }, "Name")
                    ArthaField(note, { note = it.take(80) }, "Note (optional)", supporting = "A reminder of what belongs here, e.g. \"Groceries and eating out\".")
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Colour")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(c.sage50).border(1.dp, if (color == 0) c.accent else c.line, CircleShape)
                                .pressable(onClick = { color = 0 }),
                            contentAlignment = Alignment.Center
                        ) { Text("Auto", style = ArthaType.label.copy(fontSize = 10.sp), color = c.ink600) }
                        CategoryLook.colors.forEachIndexed { i, (_, t) ->
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(t).pressable(onClick = { color = i + 1 }),
                                contentAlignment = Alignment.Center
                            ) { if (color == i + 1) Icon(painterResource(Ic.Check), "Selected", Modifier.size(20.dp), tint = Color.White) }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Symbol")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CategoryLook.symbols.forEachIndexed { i, ic ->
                            val sel = sym == i + 1
                            Box(
                                Modifier.size(48.dp).clip(RoundedCornerShape(Radius.m))
                                    .background(if (sel) tint else c.surface)
                                    .border(1.dp, if (sel) tone else c.line, RoundedCornerShape(Radius.m))
                                    .pressable(onClick = { sym = if (sel) 0 else i + 1 }),
                                contentAlignment = Alignment.Center
                            ) {
                                val art = CategoryArt.forSymbol(ic)
                                if (art != null) androidx.compose.foundation.Image(painterResource(art), null, Modifier.size(32.dp))
                                else Icon(painterResource(ic), null, Modifier.size(24.dp), tint = if (sel) tone else c.ink600)
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArthaButton(if (isNew) "Add category" else "Save changes", { save() }, Modifier.fillMaxWidth())
                    if (!isNew) ArthaButton("Delete category", { onDelete(cat) }, Modifier.fillMaxWidth(), style = BtnStyle.Destructive, icon = Ic.Trash2)
                }
            }
        }
    }
}
