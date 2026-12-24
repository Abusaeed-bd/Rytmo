package com.abusaeed.rytmo.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.File

/**
 * The picture the user chose for their profile. A small copy is kept inside the app,
 * so it stays even if the original is deleted, and no storage permission is needed.
 */
object ProfilePhoto {
    private const val LONGEST_SIDE = 720

    private fun file(context: Context) = File(context.filesDir, "profile.jpg")

    fun load(context: Context): Bitmap? =
        file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    fun save(context: Context, source: Uri): Bitmap {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > LONGEST_SIDE) {
                decoder.setTargetSize(
                    (info.size.width * LONGEST_SIDE / longest).coerceAtLeast(1),
                    (info.size.height * LONGEST_SIDE / longest).coerceAtLeast(1),
                )
            }
            // Hardware bitmaps cannot be written to a file.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        // Written aside first, so a failure does not destroy the old picture.
        val next = File(context.filesDir, "profile.new")
        next.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
        check(next.renameTo(file(context)))
        return bitmap
    }

    fun delete(context: Context) {
        file(context).delete()
    }
}
