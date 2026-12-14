/*
 * Artha - Components.kt
 *
 * Reusable UI building blocks: press feedback, buttons, chips, segmented control, cards, money text, transaction rows and fields.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs

val LocalSnack = staticCompositionLocalOf<SnackbarHostState> { error("SnackbarHostState not provided") }
val LocalBottomPad = staticCompositionLocalOf { 120.dp }
/** Opens the left menu. */
val LocalOpenDrawer = staticCompositionLocalOf<() -> Unit> { {} }

/** The accent used for active states: deeper in light mode, lighter in dark mode. */
val ArthaColors.accent: Color get() = if (dark) forest500 else forest700

// ------------------------------------------------------------------ depth and press

/** Soft brand-tinted shadow, DESIGN.md 5.3. Dark mode relies on lighter surfaces instead. */
@Composable
fun Modifier.elev(level: Int, shape: Shape): Modifier {
    val c = Artha.c
    if (c.dark) return this
    val e = when (level) { 1 -> 4.dp; 2 -> 10.dp; else -> 18.dp }
    val a = when (level) { 1 -> 0.10f; 2 -> 0.16f; else -> 0.22f }
    return this.shadow(e, shape, ambientColor = c.forest900.copy(alpha = a), spotColor = c.forest900.copy(alpha = a))
}

/** Scales to 0.97 on press with a light haptic tick, DESIGN.md 7.2. */
fun Modifier.pressable(enabled: Boolean = true, haptic: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(if (pressed && !reduce) 0.97f else 1f, spring(0.7f, 500f), label = "press")
    val view = LocalView.current
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = src, indication = null, enabled = enabled) {
            if (haptic) Haptics.tick(view)
            onClick()
        }
}

/** Fade and rise on first appearance, staggered by [index]. Plays once per key. */
fun Modifier.entrance(key: String, index: Int): Modifier = composed {
    val reduce = LocalReduceMotion.current
    val first = remember { Store.entered.add(key) }
    val a = remember { Animatable(if (first && !reduce) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (first && !reduce) {
            delay((index.coerceAtMost(8) * Motion.STAGGER).toLong())
            a.animateTo(1f, tween(Motion.M, easing = FastOutSlowInEasing))
        }
    }
    this.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 24f }
}

// ------------------------------------------------------------------ text and numbers

/** Indian-grouped amount with a smaller rupee sign. Counts up when [countUp] is true. */
@Composable
fun MoneyText(
    paise: Long, style: TextStyle, color: Color, modifier: Modifier = Modifier,
    sign: String = "", countUp: Boolean = false, symbolColor: Color = Color.Unspecified,
    textAlign: TextAlign? = null, symbol: Boolean = true
) {
    val reduce = LocalReduceMotion.current
    var shown by remember { mutableLongStateOf(if (countUp && !reduce) 0L else paise) }
    LaunchedEffect(paise, countUp, reduce) {
        if (!countUp || reduce) {
            shown = paise
        } else {
            val from = shown
            animate(0f, 1f, animationSpec = tween(Motion.L, easing = FastOutSlowInEasing)) { v, _ ->
                shown = from + ((paise - from) * v).toLong()
            }
            shown = paise
        }
    }
    val sym = if (symbolColor == Color.Unspecified) color.copy(alpha = 0.7f) else symbolColor
    val prefix = if (sign.isNotEmpty()) sign else if (shown < 0) "−" else ""
    val text = buildAnnotatedString {
        append(prefix)
        if (symbol) withStyle(SpanStyle(fontSize = style.fontSize * 0.7f, color = sym)) { append("₹") }
        append(Money.grouped(abs(shown)))
    }
    Text(text, modifier, style = style, color = color, maxLines = 1, textAlign = textAlign)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = ArthaType.overline, color = Artha.c.ink400)
}

@Composable
fun ProgressLine(
    fraction: Float, modifier: Modifier = Modifier, track: Color = Artha.c.line,
    fill: Color = Artha.c.forest500, height: Dp = 10.dp
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val f by animateFloatAsState(if (started) fraction.coerceIn(0f, 1f) else 0f, Motion.soft(), label = "progress")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(fill))
    }
}

// ------------------------------------------------------------------ surfaces

@Composable
fun ArthaCard(
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, level: Int = 1,
    shape: Shape = RoundedCornerShape(Radius.l), color: Color = Artha.c.surface,
    padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit
) {
    val c = Artha.c
    var m = modifier
    if (onClick != null) m = m.pressable(onClick = onClick)
    Column(
        m.elev(level, shape).clip(shape).background(if (c.dark && color == c.surface && level >= 3) c.surfaceRaised else color)
            .border(BorderStroke(1.dp, c.line), shape).padding(padding),
        content = content
    )
}

// ------------------------------------------------------------------ buttons, chips, segmented

enum class BtnStyle { Primary, Secondary, Text, Destructive }

@Composable
fun ArthaButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: BtnStyle = BtnStyle.Primary,
    icon: Int? = null, enabled: Boolean = true
) {
    val c = Artha.c
    val shape = RoundedCornerShape(Radius.m)
    val (bg, fg) = when (style) {
        BtnStyle.Primary -> c.forest700 to Color.White
        BtnStyle.Secondary -> c.forest100 to c.accent
        BtnStyle.Text -> Color.Transparent to c.accent
        BtnStyle.Destructive -> Color.Transparent to c.over
    }
    val h = if (style == BtnStyle.Primary || style == BtnStyle.Secondary) 56.dp else 44.dp
    Row(
        modifier.alpha(if (enabled) 1f else 0.45f).pressable(enabled = enabled, onClick = onClick)
            .height(h).clip(shape).background(bg).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = fg)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = ArthaType.bodyStrong, color = fg, maxLines = 1)
    }
}

@Composable
fun ArthaChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Int? = null) {
    val c = Artha.c
    val shape = RoundedCornerShape(Radius.s)
    Row(
        modifier.pressable(onClick = onClick).height(36.dp).clip(shape)
            .background(if (selected) c.forest100 else c.surface)
            .border(1.dp, if (selected) c.forest500.copy(alpha = 0.45f) else c.line, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(selected, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            Icon(painterResource(Ic.Check), null, Modifier.padding(end = 6.dp).size(16.dp), tint = c.accent)
        }
        if (icon != null && !selected) {
            Icon(painterResource(icon), null, Modifier.padding(end = 6.dp).size(16.dp), tint = c.ink600)
        }
        Text(text, style = ArthaType.label, color = if (selected) c.accent else c.ink600, maxLines = 1)
    }
}

/** Pill-shaped segmented control with a thumb that slides between options. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Artha.c
    BoxWithConstraints(
        modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(c.sage50)
            .border(1.dp, c.line, CircleShape).padding(4.dp)
    ) {
        val slot = maxWidth / options.size
        val x by animateDpAsState(slot * selected, Motion.soft(), label = "segment")
        Box(Modifier.offset(x = x).width(slot).fillMaxHeight().elev(1, CircleShape).clip(CircleShape).background(c.surface))
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val view = LocalView.current
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null
                    ) { Haptics.tick(view); onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = ArthaType.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = if (i == selected) c.ink900 else c.ink400, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun CircleIconButton(icon: Int, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier, onDark: Boolean = true) {
    val c = Artha.c
    Box(
        modifier.size(44.dp).pressable(onClick = onClick).clip(CircleShape)
            .background(if (onDark) Color.White.copy(alpha = 0.14f) else c.forest100),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), desc, Modifier.size(22.dp), tint = if (onDark) Color.White else c.accent)
    }
}

// ------------------------------------------------------------------ tiles and rows

@Composable
fun CategoryTile(name: String?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val st = CategoryStyle.of(name)
    val dark = Artha.c.dark
    Box(
        modifier.size(size).clip(RoundedCornerShape(Radius.m)).background(if (dark) st.tone.copy(alpha = 0.18f) else st.tint),
        contentAlignment = Alignment.Center
    ) {
        val art = CategoryArt.forSymbol(st.icon)
        if (art != null) androidx.compose.foundation.Image(painterResource(art), null, Modifier.size(size * 0.62f))
        else Icon(painterResource(st.icon), null, Modifier.size(size * 0.5f), tint = if (dark) st.tint else st.tone)
    }
}

@Composable
fun TransferTile(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val c = Artha.c
    Box(modifier.size(size).clip(RoundedCornerShape(Radius.m)).background(c.forest100), contentAlignment = Alignment.Center) {
        Icon(painterResource(Ic.Repeat), null, Modifier.size(size * 0.5f), tint = c.accent)
    }
}

@Composable
fun TxnRow(
    r: Rec, accounts: Map<Long, Account>, cats: Map<Long, Category>, onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = Artha.c
    val cat = cats[r.categoryId]
    val isT = r.type == TRANSFER
    // The category is the headline; the note (or, without one, the account) is the second line.
    val title = if (isT) "Transfer" else cat?.name ?: "Uncategorised"
    val meta = if (isT) "${accounts[r.accountId]?.name ?: "-"} → ${accounts[r.toAccountId]?.name ?: "-"}"
    else listOf(r.note.trim(), accounts[r.accountId]?.name ?: "").filter { it.isNotEmpty() }.joinToString(" · ")
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().pressable(onClick = onClick).heightIn(min = 56.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isT) TransferTile(size = 40.dp) else CategoryTile(cat?.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, style = ArthaType.label, color = c.ink400, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            val (sign, col) = when (r.type) {
                INCOME -> "+" to c.income
                EXPENSE -> "−" to c.spend
                else -> "" to c.ink600
            }
            MoneyText(r.amount, ArthaType.amountM, col, sign = sign, symbol = false)
        }
        Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(c.line.copy(alpha = 0.7f)))
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, icon: Int, modifier: Modifier = Modifier) {
    val c = Artha.c
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.forest100), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(28.dp), tint = c.accent)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = ArthaType.bodyStrong, color = c.ink900, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = ArthaType.body, color = c.ink400, textAlign = TextAlign.Center)
    }
}

@Composable
fun InfoRow(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: Int? = Ic.ChevronRight) {
    val c = Artha.c
    Row(
        modifier.fillMaxWidth().pressable(haptic = false, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = ArthaType.body, color = c.ink600, modifier = Modifier.weight(1f))
        Text(value, style = ArthaType.bodyStrong, color = c.ink900, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.4f, fill = false), textAlign = TextAlign.End)
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(trailing), null, Modifier.size(18.dp), tint = c.ink400)
        }
    }
}

@Composable
fun PickerRow(label: String, value: String, options: List<Pair<Long, String>>, onPick: (Long) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        InfoRow(label, value, onClick = { open = true }, trailing = Ic.ChevronDown)
        ArthaSelect(
            open, label, options.map { SelItem(it.first, it.second) }, options.firstOrNull { it.second == value }?.first,
            onPick = { open = false; onPick(it) }, onClose = { open = false }
        )
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Artha.c.line))
}

@Composable
fun ArthaField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, supporting: String? = null
) {
    val c = Artha.c
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label, style = ArthaType.label) },
        singleLine = singleLine, modifier = modifier.fillMaxWidth(), textStyle = ArthaType.body,
        shape = RoundedCornerShape(Radius.s), keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        supportingText = supporting?.let { { Text(it, style = ArthaType.label) } },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.forest500, unfocusedBorderColor = c.line, focusedLabelColor = c.accent,
            unfocusedLabelColor = c.ink400, cursorColor = c.accent, focusedTextColor = c.ink900, unfocusedTextColor = c.ink900,
            focusedContainerColor = c.surface, unfocusedContainerColor = c.surface
        )
    )
}

/** A rounded, gently lifted list group, used in Settings. */
@Composable
fun GroupCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        SectionLabel(title, Modifier.padding(start = 4.dp, bottom = 8.dp))
        ArthaCard(padding = 16.dp) { content() }
    }
}

fun PaddingValues.plusBottom(extra: Dp): PaddingValues = PaddingValues(
    start = calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
    top = calculateTopPadding(), end = calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
    bottom = calculateBottomPadding() + extra
)

/** "Are you sure?" pop-up. */
@Composable
fun ConfirmDialog(
    title: String, text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = true
) {
    val c = Artha.c
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surfaceRaised, shape = RoundedCornerShape(Radius.xl),
        title = { Text(title, style = ArthaType.title) },
        text = { Text(text, style = ArthaType.body, color = c.ink600) },
        confirmButton = { ArthaButton(confirmLabel, onConfirm, style = if (destructive) BtnStyle.Destructive else BtnStyle.Text) },
        dismissButton = { ArthaButton("Cancel", onDismiss, style = BtnStyle.Text) }
    )
}

/** An amount that can be masked as dots, with a soft cross-fade between the two states. */
@Composable
fun HideableMoney(
    paise: Long, hidden: Boolean, style: TextStyle, color: Color, modifier: Modifier = Modifier, countUp: Boolean = false
) {
    AnimatedContent(
        targetState = hidden, modifier = modifier, label = "mask",
        transitionSpec = { fadeIn(tween(Motion.M)) togetherWith fadeOut(tween(Motion.S)) }
    ) { h ->
        if (h) Text("₹ ••••", style = style, color = color, maxLines = 1)
        else MoneyText(paise, style, color, countUp = countUp)
    }
}
