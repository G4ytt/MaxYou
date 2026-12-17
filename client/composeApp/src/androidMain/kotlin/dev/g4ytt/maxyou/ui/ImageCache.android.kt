package dev.g4ytt.maxyou.ui

import dev.g4ytt.maxyou.Session
import dev.g4ytt.maxyou.data.blobFilesSize
import dev.g4ytt.maxyou.data.deleteAllBlobFiles
import java.io.File

actual fun imageCacheDirectory(): String? = runCatching { File(Session.appContext.cacheDir, "image_cache").absolutePath }.getOrNull()

actual fun imageCacheSizeOnDisk(): Long = runCatching { blobFilesSize(File(Session.appContext.cacheDir, "image_cache")) }.getOrDefault(0L)

actual fun clearImageCacheOnDisk() {
    runCatching { deleteAllBlobFiles(File(Session.appContext.cacheDir, "image_cache")) }
}
