package com.moontv.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.moontv.app.data.Network
import com.moontv.app.data.SettingsRepository
import com.moontv.app.data.WatchHistory

class MoonVideoApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        WatchHistory.init(this)
        SettingsRepository.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { Network.image }
            .crossfade(true)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}

