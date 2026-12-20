/*
 * Artha - Bills.kt
 *
 * Bill photos attached to transactions. They are copied into the app's private folder and never leave the phone.
 * SPDX-License-Identifier: MIT
 */
package com.artha.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.media.ExifInterface
import java.io.File

object Bills {
    private const val MAX = 1600

    private fun file(ctx: Context, id: Long) = File(File(ctx.filesDir, "bills").also { it.mkdirs() }, "$id.jpg")

    fun load(ctx: Context, id: Long): Bitmap? = runCatching {
        val f = file(ctx, id)
        if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }.getOrNull()

    fun write(ctx: Context, id: Long, bmp: Bitmap) {
        runCatching { file(ctx, id).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) } }
    }

    fun delete(ctx: Context, id: Long) {
        runCatching { file(ctx, id).delete() }
    }

    /** Reads a picked image, shrinks it to a sensible size and turns it upright. */
    fun read(ctx: Context, uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val big = maxOf(bmp.width, bmp.height)
        if (big > MAX) {
            val k = MAX.toFloat() / big
            bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true)
        }
        val turn = ctx.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (turn != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(turn) }, true)
        bmp
    }.getOrNull()
}
