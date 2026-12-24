package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.ClipItem
import com.example.model.ClipKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ClipStorage {

    private const val CLIPS_DIR = "clips"
    private const val TEMP_DIR = "temp"

    fun getClipsDir(context: Context): File {
        val dir = File(context.filesDir, CLIPS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getTempDir(context: Context): File {
        val dir = File(context.cacheDir, TEMP_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun createUniqueOutputFile(context: Context, desiredName: String): File {
        val dir = getClipsDir(context)
        val sanitized = VideoMath.sanitizeUnicodeFileName(desiredName, ensureMp4 = true)
        val base = sanitized.removeSuffix(".mp4")
        var candidate = File(dir, "$base.mp4")
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_${index}.mp4")
            index++
        }
        return candidate
    }

    fun createTempMp4(context: Context, prefix: String): File {
        val dir = getTempDir(context)
        return File(dir, "${prefix}_${System.currentTimeMillis()}.mp4")
    }

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    fun shareClip(context: Context, clip: ClipItem) {
        val file = File(clip.absolutePath)
        if (!file.exists()) return
        val shareUri = getShareUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share ${clip.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    suspend fun inspectClipFile(context: Context, file: File, kindOverride: ClipKind? = null): ClipItem? {
        if (!file.exists() || file.length() <= 0L) return null
        val uri = Uri.fromFile(file)
        val meta = VideoMetadataHelper.extractMetadata(context, uri).getOrNull()
        val codec = VideoMetadataHelper.detectCodecLabel(file.absolutePath)
        val inferredKind = kindOverride ?: when {
            file.name.contains("_retro", ignoreCase = true) ||
                file.name.contains("_vhs", ignoreCase = true) ||
                file.name.contains("_fx", ignoreCase = true) -> ClipKind.EDITED
            file.name.contains("_compressed", ignoreCase = true) ||
                file.name.contains("_hevc", ignoreCase = true) -> ClipKind.COMPRESSED
            else -> ClipKind.RECORDED
        }
        return ClipItem(
            id = file.absolutePath,
            name = file.name,
            absolutePath = file.absolutePath,
            uriString = uri.toString(),
            sizeBytes = file.length(),
            durationMs = meta?.durationMs ?: 0L,
            width = meta?.effectiveWidth ?: 0,
            height = meta?.effectiveHeight ?: 0,
            fps = meta?.fps ?: 0,
            hasAudio = meta?.hasAudio ?: false,
            codec = codec,
            createdAtMs = file.lastModified(),
            kind = inferredKind,
        )
    }

    suspend fun listClips(context: Context): List<ClipItem> = withContext(Dispatchers.IO) {
        val dir = getClipsDir(context)
        val files = dir.listFiles { file ->
            file.isFile && file.name.lowercase().endsWith(".mp4") && file.length() > 0L
        }?.sortedByDescending { it.lastModified() }.orEmpty()

        files.mapNotNull { file -> inspectClipFile(context, file) }
    }

    suspend fun deleteClip(clip: ClipItem): Boolean = withContext(Dispatchers.IO) {
        runCatching { File(clip.absolutePath).delete() }.getOrDefault(false)
    }

    suspend fun exportToMovies(context: Context, clip: ClipItem): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(clip.absolutePath)
                require(src.exists()) { "Source file no longer exists." }

                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, clip.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Video.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_MOVIES}/ClipShrink",
                        )
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }

                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }

                val destUri = resolver.insert(collection, values)
                    ?: error("Could not create MediaStore entry for export.")

                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(src).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Could not open export output stream.")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Video.Media.IS_PENDING, 0)
                        resolver.update(destUri, values, null, null)
                    }
                    destUri
                } catch (e: Throwable) {
                    resolver.delete(destUri, null, null)
                    throw e
                }
            }
        }
}
