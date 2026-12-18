package com.example.csv

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets

data class SavedLocalFile(
    val fileName: String,
    val absolutePath: String,
    val byteSize: Long
)

class LocalCsvStorage(private val context: Context) {

    private fun exportsDir(): File {
        val dir = File(context.filesDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun saveToLocalVault(
        fileName: String,
        csvContent: String,
        includeUtf8Bom: Boolean
    ): SavedLocalFile = withContext(Dispatchers.IO) {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(exportsDir(), safeName)
        val bytes = encodeCsvBytes(csvContent, includeUtf8Bom)
        target.writeBytes(bytes)
        SavedLocalFile(
            fileName = safeName,
            absolutePath = target.absolutePath,
            byteSize = bytes.size.toLong()
        )
    }

    suspend fun writeToUri(
        uri: Uri,
        csvContent: String,
        includeUtf8Bom: Boolean
    ): Long = withContext(Dispatchers.IO) {
        val bytes = encodeCsvBytes(csvContent, includeUtf8Bom)
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(bytes)
            output.flush()
        } ?: error("Unable to open destination file stream.")
        bytes.size.toLong()
    }

    suspend fun copyLocalFileToUri(localPath: String, destinationUri: Uri): Long =
        withContext(Dispatchers.IO) {
            val file = File(localPath)
            require(file.exists()) { "Saved CSV file no longer exists on device." }
            val bytes = file.readBytes()
            context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                output.write(bytes)
                output.flush()
            } ?: error("Unable to open destination file stream.")
            bytes.size.toLong()
        }

    suspend fun readLocalFileText(localPath: String): String = withContext(Dispatchers.IO) {
        val file = File(localPath)
        if (!file.exists()) return@withContext ""
        file.readText(StandardCharsets.UTF_8).removePrefix("\uFEFF")
    }

    suspend fun readUriText(uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
            it.readText()
        } ?: error("Unable to read selected file.")
    }

    suspend fun deleteLocalFile(localPath: String?) = withContext(Dispatchers.IO) {
        if (localPath.isNullOrBlank()) return@withContext
        val file = File(localPath)
        if (file.exists()) file.delete()
    }

    fun buildShareIntent(localPath: String, fileName: String): Intent? {
        val file = File(localPath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildOpenIntent(localPath: String): Intent? {
        val file = File(localPath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/csv")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun encodeCsvBytes(csvContent: String, includeUtf8Bom: Boolean): ByteArray {
        val body = csvContent.toByteArray(StandardCharsets.UTF_8)
        return if (includeUtf8Bom) {
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + body
        } else {
            body
        }
    }
}
