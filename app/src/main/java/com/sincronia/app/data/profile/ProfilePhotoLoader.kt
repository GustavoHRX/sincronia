package com.sincronia.app.data.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.sincronia.app.core.log.AppLogger
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Google profile photo, downloaded once per URL and kept only in memory (decision of 12/11: no image library).
 * Sprint 3: shared by the top bar and the Perfil screen, so the photo is not downloaded twice.
 */
@Singleton
class ProfilePhotoLoader @Inject constructor(private val logger: AppLogger) {
    private val mutex = Mutex()
    private var cachedUrl: String? = null
    private var cachedPhoto: Bitmap? = null

    /** Null when there is no photo or no internet: the screens show the initial instead. */
    suspend fun load(url: String?): Bitmap? {
        if (url == null) return null
        return mutex.withLock {
            if (url == cachedUrl && cachedPhoto != null) return@withLock cachedPhoto
            val photo = download(url)
            if (photo != null) {
                cachedUrl = url
                cachedPhoto = photo
            }
            photo
        }
    }

    private suspend fun download(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            (URL(url).openConnection().apply { connectTimeout = 5_000; readTimeout = 5_000 }).getInputStream()
                .use(BitmapFactory::decodeStream)
        }.onFailure { logger.w(TAG, "Profile photo not loaded", it) }.getOrNull()
    }

    private companion object {
        const val TAG = "ProfilePhoto"
    }
}
