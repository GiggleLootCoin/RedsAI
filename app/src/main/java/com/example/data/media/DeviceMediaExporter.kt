package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MediaOutputFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Zero-permission MediaStore gallery exporter (Android 10+) and FileProvider share helper.
 * On Android 7-9 (API 24-28), SAF CreateDocument handles gallery/downloads export with zero permissions.
 */
object DeviceMediaExporter {

    suspend fun saveToDeviceGallery(
        context: Context,
        record: GeneratedMediaRecord,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(record.filePath)
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "Generated file is missing on device."
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val sanitizedTitle = record.title.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim()
                    .ifBlank { "reds_ai_motion" }
                    .replace(' ', '_')
                val displayName = "${sanitizedTitle}_${record.createdAt}.${record.format.extension}"

                val collection: Uri
                val relativePath: String
                if (record.format == MediaOutputFormat.GIF) {
                    collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    relativePath = Environment.DIRECTORY_PICTURES + "/RedsAI"
                } else {
                    collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    relativePath = Environment.DIRECTORY_MOVIES + "/RedsAI"
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, record.format.mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val itemUri = resolver.insert(collection, values)
                    ?: error("Could not create MediaStore entry.")

                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    } ?: error("Unable to open gallery output stream.")

                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(itemUri, null, null)
                    throw e
                }
                "Saved $displayName to $relativePath"
            } else {
                error("USE_SAF_EXPORT")
            }
        }
    }

    fun copyRecordToUri(
        context: Context,
        record: GeneratedMediaRecord,
        destinationUri: Uri,
    ) {
        val sourceFile = File(record.filePath)
        require(sourceFile.exists()) { "Generated file no longer exists." }
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        } ?: error("Failed to write to destination.")
    }

    fun buildShareIntent(
        context: Context,
        record: GeneratedMediaRecord,
    ): Intent {
        val file = File(record.filePath)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = record.format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, record.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
