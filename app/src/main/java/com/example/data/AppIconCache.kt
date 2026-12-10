package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache

class AppIconCache {

    private val cache: LruCache<String, Bitmap>

    init {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxMemoryKb / 16).coerceIn(4 * 1024, 16 * 1024)
        cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int {
                return (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
    }

    fun get(componentKey: String): Bitmap? = cache.get(componentKey)

    fun put(componentKey: String, bitmap: Bitmap) {
        cache.put(componentKey, bitmap)
    }

    fun evictPackage(packageName: String) {
        val prefix = "$packageName/"
        val keys = cache.snapshot().keys
        for (key in keys) {
            if (key.startsWith(prefix)) {
                cache.remove(key)
            }
        }
    }

    fun clear() {
        cache.evictAll()
    }

    fun rasterizeDrawable(drawable: Drawable, targetSizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val source = drawable.bitmap
            if (source.width == targetSizePx && source.height == targetSizePx) {
                return source
            }
            if (source.width > 0 && source.height > 0 &&
                source.width <= targetSizePx * 2 && source.height <= targetSizePx * 2
            ) {
                return Bitmap.createScaledBitmap(source, targetSizePx, targetSizePx, true)
            }
        }

        val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.prepareToDraw()
        return bitmap
    }
}
