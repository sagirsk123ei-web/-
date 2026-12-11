package com.example.tracking

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Permanently caches app icons as compact 96x96 PNG files inside app-private storage so
 * uninstalled apps keep their original icon alongside their historical usage records.
 */
class AppIconCache(context: Context) {

    private val appContext = context.applicationContext
    private val iconDir = File(appContext.filesDir, "app_icons").apply {
        if (!exists()) mkdirs()
    }

    private val memoryCache = object : LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES) {}

    fun cacheIconFromDrawable(
        packageName: String,
        drawable: Drawable,
        forceRefresh: Boolean = false
    ): String? {
        val targetFile = fileForPackage(packageName)
        if (!forceRefresh && targetFile.exists() && targetFile.length() > 0L) {
            return targetFile.absolutePath
        }
        return runCatching {
            val bitmap = drawableToScaledBitmap(drawable, ICON_SIZE_PX)
            FileOutputStream(targetFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, stream)
            }
            memoryCache.put(packageName, bitmap)
            targetFile.absolutePath
        }.getOrNull()
    }

    fun getMemoryCached(packageName: String): Bitmap? = memoryCache.get(packageName)

    suspend fun loadIconBitmap(packageName: String, cachedPath: String?): Bitmap? {
        memoryCache.get(packageName)?.let { return it }

        return withContext(Dispatchers.IO) {
            // 1. Prefer cached PNG on disk (fast and works for uninstalled apps too).
            val file = cachedPath?.let { File(it) } ?: fileForPackage(packageName)
            if (file.exists() && file.length() > 0L) {
                val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (decoded != null) {
                    memoryCache.put(packageName, decoded)
                    return@withContext decoded
                }
            }

            // 2. Fallback to live PackageManager icon if currently installed, caching to disk.
            val drawable = runCatching {
                appContext.packageManager.getApplicationIcon(packageName)
            }.getOrNull() ?: return@withContext null

            val path = cacheIconFromDrawable(packageName, drawable, forceRefresh = true)
            memoryCache.get(packageName) ?: path?.let {
                runCatching { BitmapFactory.decodeFile(it) }.getOrNull()
            }
        }
    }

    private fun fileForPackage(packageName: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(packageName.toByteArray(Charsets.UTF_8))
        val hex = digest.take(16).joinToString("") { "%02x".format(it) }
        return File(iconDir, "$hex.png")
    }

    private fun drawableToScaledBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            return if (src.width == sizePx && src.height == sizePx) {
                src
            } else {
                Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ICON_SIZE_PX = 96
        private const val MAX_MEMORY_ENTRIES = 160
    }
}
