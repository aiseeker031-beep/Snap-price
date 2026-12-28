package com.example.database

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "LocalCropStorage"

class LocalCropStorage(private val context: Context) {
    private val cropsDir: File by lazy {
        File(context.filesDir, "object_crops").apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun saveCrop(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        try {
            val file = File(cropsDir, "crop_${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist object crop bitmap", e)
            null
        }
    }

    suspend fun deleteCrop(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        try {
            val file = File(path)
            if (file.exists() && file.parentFile?.canonicalPath == cropsDir.canonicalPath) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete crop file $path", e)
        }
    }
}
