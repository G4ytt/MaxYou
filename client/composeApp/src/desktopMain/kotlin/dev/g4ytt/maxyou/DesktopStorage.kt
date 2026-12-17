package dev.g4ytt.maxyou

import dev.g4ytt.maxyou.data.AppStorage
import dev.g4ytt.maxyou.data.blobFilesSize
import dev.g4ytt.maxyou.data.deleteAllBlobFiles
import dev.g4ytt.maxyou.data.deleteBlobFile
import dev.g4ytt.maxyou.data.readBlobFile
import dev.g4ytt.maxyou.data.writeBlobFile
import java.io.File
import java.util.Properties

/**
 * [AppStorage] backed by a plain properties file under the user's home dir.
 * This is the desktop counterpart of AndroidStorage.
 */
class DesktopStorage : AppStorage {
    private val file = File(System.getProperty("user.home"), ".maxyou/prefs.properties")
    private val blobDir = File(System.getProperty("user.home"), ".maxyou/blobs")
    private val props = Properties()

    init {
        if (file.exists()) file.inputStream().use { props.load(it) }
    }

    override fun getString(key: String): String? = props.getProperty(key)

    override fun putString(
        key: String,
        value: String?,
    ) {
        if (value == null) props.remove(key) else props.setProperty(key, value)
        file.parentFile?.mkdirs()
        file.outputStream().use { props.store(it, "MaxYou") }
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
