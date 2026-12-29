package com.example.zkylight

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.imageLoader
import coil.memory.MemoryCache
import java.io.File

/**
 * Custom Application providing a memory-bounded Coil ImageLoader tuned for
 * 2 GB RAM Android 12 wall-mounted tablets (e.g. Skylight 15 / Rockchip).
 *
 * Prevents unbounded native/GPU bitmap accumulation during long-running
 * slideshows that would otherwise trigger Android's lowmemorykiller (lmkd).
 */
class ZkylightApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    // Strict 16 MB strong cache cap — plenty for active + prefetched slides
                    .maxSizeBytes(16 * 1024 * 1024)
                    // Disable weak cache so evicted bitmaps release native memory immediately
                    .weakReferencesEnabled(false)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(40L * 1024 * 1024)
                    .build()
            }
            // Cut decoded JPEG RAM in half (2 bytes/px vs 4 bytes/px)
            .allowRgb565(true)
            .bitmapConfig(Bitmap.Config.RGB_565)
            // Avoid Rockchip/Mali HardwareBitmap Gralloc/DMA-BUF retention during blur/pager recycling
            .allowHardware(false)
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= 5) { // TRIM_MEMORY_RUNNING_MODERATE (5) and above (including UI_HIDDEN / BACKGROUND)
            runCatching { imageLoader.memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { imageLoader.memoryCache?.clear() }
    }
}
