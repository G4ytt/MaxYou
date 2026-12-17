package dev.g4ytt.maxyou

import android.content.Context
import dev.g4ytt.maxyou.data.AppStorage
import dev.g4ytt.maxyou.data.blobFilesSize
import dev.g4ytt.maxyou.data.deleteAllBlobFiles
import dev.g4ytt.maxyou.data.deleteBlobFile
import dev.g4ytt.maxyou.data.readBlobFile
import dev.g4ytt.maxyou.data.writeBlobFile
import java.io.File

/** [AppStorage] backed by Android SharedPreferences, with blobs in the cache dir. */
class AndroidStorage(
    context: Context,
    slot: Int = 0,
) : AppStorage {
    // Slot zero must keep the original file names for in-place upgrades.
    private val suffix = if (slot == 0) "" else "_account_$slot"
    private val prefs = context.getSharedPreferences("avenarius$suffix", Context.MODE_PRIVATE)

    // Cache dir, not files dir: this is all re-fetchable, so the system is welcome
    // to reclaim it under storage pressure.
    private val blobDir = File(context.cacheDir, "blobs$suffix")

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(
        key: String,
        value: String?,
    ) {
        prefs
            .edit()
            .apply {
                if (value == null) remove(key) else putString(key, value)
            }.apply()
    }

    override fun readBlob(name: String): String? = readBlobFile(blobDir, name)

    override fun writeBlob(
        name: String,
        value: String,
    ) = writeBlobFile(blobDir, name, value)

    override fun deleteBlob(name: String) = deleteBlobFile(blobDir, name)

    override fun deleteAllBlobs() = deleteAllBlobFiles(blobDir)

    override fun blobsSizeBytes(): Long = blobFilesSize(blobDir)
}
