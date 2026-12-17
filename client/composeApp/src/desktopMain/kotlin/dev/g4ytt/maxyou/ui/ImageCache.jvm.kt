package dev.g4ytt.maxyou.ui

import dev.g4ytt.maxyou.data.blobFilesSize
import dev.g4ytt.maxyou.data.deleteAllBlobFiles
import java.io.File

actual fun imageCacheDirectory(): String? =
    runCatching {
        File(System.getProperty("user.home"), ".maxyou/image_cache").absolutePath
    }.getOrNull()

actual fun imageCacheSizeOnDisk(): Long =
    runCatching {
        blobFilesSize(File(System.getProperty("user.home"), ".maxyou/image_cache"))
    }.getOrDefault(0L)

actual fun clearImageCacheOnDisk() {
    runCatching { deleteAllBlobFiles(File(System.getProperty("user.home"), ".maxyou/image_cache")) }
}
