/*
 * Artha - Calculator.kt
 *
 * A small calculator for working out a cost (for example a bill split or a few items added up).
 * "Use" puts the result into the amount field.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.util.Locale

object Calc {
    private const val OPS = "+−×÷"

    fun isOp(ch: Char) = OPS.indexOf(ch) >= 0

    /** Evaluates "12+3×4÷2" with the usual precedence. A trailing operator is ignored. Null when it cannot be worked out. */
    fun eval(expr: String): Double? {
        val e = expr.trimEnd('+', '−', '×', '÷')
        if (e.isBlank()) return null
        val nums = ArrayList<Double>()
        val ops = ArrayList<Char>()
        val cur = StringBuilder()
        for (ch in e) {
            if (isOp(ch)) {
                nums.add(cur.toString().toDoubleOrNull() ?: return null)
                cur.clear()
                ops.add(ch)
            } else {
                cur.append(ch)
            }
        }
        nums.add(cur.toString().toDoubleOrNull() ?: return null)
        // multiply and divide first
        var i = 0
        while (i < ops.size) {
            if (ops[i] == '×' || ops[i] == '÷') {
                val r = if (ops[i] == '×') nums[i] * nums[i + 1] else if (nums[i + 1] == 0.0) return null else nums[i] / nums[i + 1]
                nums[i] = r
                nums.removeAt(i + 1)
                ops.removeAt(i)
            } else {
                i++
            }
        }
        var total = nums[0]
        for (k in ops.indices) total = if (ops[k] == '+') total + nums[k + 1] else total - nums[k + 1]
        return total
    }

    /** A number as the person would type it: at most two decimals, no trailing zeros. */
    fun show(v: Double): String = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}

@Composable
fun CalculatorDialog(initial: String, onUse: (String) -> Unit, onClose: () -> Unit) {
    val c = Artha.c
    val ctx = LocalContext.current
    var expr by remember { mutableStateOf(initial) }
    val result = Calc.eval(expr)
    val hasOp = expr.any { Calc.isOp(it) }

    fun press(key: String) {
        when (key) {
            "C" -> expr = ""
            "⌫" -> expr = expr.dropLast(1)
            "=" -> result?.let { expr = Calc.show(it) }
            "+", "−", "×", "÷" -> when {
                expr.isEmpty() -> {}
                Calc.isOp(expr.last()) -> expr = expr.dropLast(1) + key
                else -> expr += key
            }
            "." -> {
                val lastNum = expr.takeLastWhile { !Calc.isOp(it) }
                if (!lastNum.contains('.') && expr.length < 40) expr += if (lastNum.isEmpty()) "0." else "."
            }
            else -> if (expr.length < 40) expr += key
        }
    }

    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(c.surfaceRaised).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                expr.ifEmpty { "0" }, style = ArthaType.amountL, color = if (expr.isEmpty()) c.ink400 else c.ink900,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
            Text(
                if (hasOp && result != null) "= ${Calc.show(result)}" else " ", style = ArthaType.body, color = c.ink600,
                maxLines = 1, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
            Spacer(Modifier.height(4.dp))
            val rows = listOf(
                listOf("C", "⌫", "÷", "×"), listOf("7", "8", "9", "−"), listOf("4", "5", "6", "+"), listOf("1", "2", "3", "=")
            )
            rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.forEach { k ->
                        val op = k in listOf("÷", "×", "−", "+", "=")
                        CalcKey(k, if (op) c.forest100 else c.sage50, if (op) c.accent else c.ink900) { press(k) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalcKey("0", c.sage50, c.ink900, weight = 2f) { press("0") }
                CalcKey(".", c.sage50, c.ink900) { press(".") }
                CalcKey("Use", c.forest700, Color.White) {
                    val v = if (hasOp) result else expr.toDoubleOrNull()
                    if (v == null || v <= 0.0) toast(ctx, "Work out an amount above zero first") else onUse(Calc.show(v))
                }
            }
            ArthaButton("Cancel", onClose, Modifier.fillMaxWidth(), style = BtnStyle.Text)
        }
    }
}

@Composable
private fun RowScope.CalcKey(label: String, bg: Color, fg: Color, weight: Float = 1f, onClick: () -> Unit) {
    Box(
        Modifier.weight(weight).height(56.dp).clip(RoundedCornerShape(Radius.m)).background(bg).pressable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, style = ArthaType.title, color = fg) }
}
