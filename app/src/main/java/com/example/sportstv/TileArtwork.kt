package com.example.sportstv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.util.TypedValue
import android.widget.ImageView
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

/** Loads small catalogue thumbnails without blocking TV remote input. */
internal object TileArtwork {
    private val cache = object : LruCache<Int, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
    }
    private val workers = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())

    fun load(view: ImageView, resource: Int) {
        cache.get(resource)?.let { view.setImageBitmap(it); return }
        val resources = view.resources
        val value = TypedValue()
        resources.getValue(resource, value, true)
        if (value.string?.endsWith(".xml") == true) {
            view.setImageResource(resource)
            return
        }
        val target = WeakReference(view)
        workers.execute {
            val bitmap = cache.get(resource) ?: run {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(resources, resource, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 256) sample *= 2
                BitmapFactory.decodeResource(resources, resource, BitmapFactory.Options().apply {
                    inSampleSize = sample
                })?.also { cache.put(resource, it) }
            }
            if (bitmap != null) main.post { target.get()?.setImageBitmap(bitmap) }
        }
    }
}
