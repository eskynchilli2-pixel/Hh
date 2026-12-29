package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

enum class AttachmentKind {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
}

data class PendingAttachment(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val kind: AttachmentKind,
    val previewBitmap: Bitmap? = null,
    val textSnippet: String? = null,
    val binaryBytes: ByteArray? = null,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
)

object AttachmentHelper {
    private const val MAX_IMAGE_DIM = 1280
    private const val MAX_INLINE_BYTES = 15 * 1024 * 1024L // safely under 20MB Gemini inline limit
    private const val MAX_TEXT_CHARS = 18_000

    suspend fun loadAttachment(
        context: Context,
        uri: Uri,
        forcedKind: AttachmentKind? = null,
    ): Result<PendingAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: when (forcedKind) {
                AttachmentKind.IMAGE -> "image/jpeg"
                AttachmentKind.VIDEO -> "video/mp4"
                AttachmentKind.AUDIO -> "audio/mpeg"
                else -> "application/octet-stream"
            }
            var displayName = "attachment"
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val kind = forcedKind ?: when {
                mimeType.startsWith("image/") -> AttachmentKind.IMAGE
                mimeType.startsWith("video/") -> AttachmentKind.VIDEO
                mimeType.startsWith("audio/") -> AttachmentKind.AUDIO
                else -> AttachmentKind.DOCUMENT
            }

            when (kind) {
                AttachmentKind.IMAGE -> {
                    val bitmap = decodeScaledBitmap(context, uri, MAX_IMAGE_DIM)
                        ?: error("Could not read the selected image.")
                    PendingAttachment(
                        uri = uri,
                        displayName = displayName,
                        mimeType = mimeType,
                        kind = kind,
                        previewBitmap = bitmap,
                        sizeBytes = sizeBytes,
                    )
                }

                AttachmentKind.VIDEO -> {
                    var frame: Bitmap? = null
                    var durationMs = 0L
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        durationMs = retriever.extractMetadata(
                            MediaMetadataRetriever.METADATA_KEY_DURATION
                        )?.toLongOrNull() ?: 0L
                        val rawFrame = retriever.getFrameAtTime(
                            if (durationMs > 1000) 500_000L else 0L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        )
                        if (rawFrame != null) {
                            frame = scaleBitmap(rawFrame, MAX_IMAGE_DIM)
                        }
                    } finally {
                        runCatching { retriever.release() }
                    }
                    val binary = if (sizeBytes in 1..MAX_INLINE_BYTES) {
                        readBytesLimited(context, uri, MAX_INLINE_BYTES)
                    } else null
                    PendingAttachment(
                        uri = uri,
                        displayName = displayName,
                        mimeType = mimeType,
                        kind = kind,
                        previewBitmap = frame,
                        binaryBytes = binary,
                        sizeBytes = sizeBytes,
                        durationMs = durationMs,
                    )
                }

                AttachmentKind.AUDIO -> {
                    val bytes = readBytesLimited(context, uri, MAX_INLINE_BYTES)
                    if (bytes == null) {
                        error("Audio file is larger than 15 MB. Please pick a shorter clip.")
                    }
                    PendingAttachment(
                        uri = uri,
                        displayName = displayName,
                        mimeType = mimeType,
                        kind = kind,
                        binaryBytes = bytes,
                        sizeBytes = bytes.size.toLong(),
                    )
                }

                AttachmentKind.DOCUMENT -> {
                    val isTextLike = mimeType.startsWith("text/") ||
                        mimeType.contains("json") ||
                        mimeType.contains("xml") ||
                        mimeType.contains("csv") ||
                        mimeType.contains("markdown") ||
                        displayName.endsWith(".txt", ignoreCase = true) ||
                        displayName.endsWith(".md", ignoreCase = true) ||
                        displayName.endsWith(".kt", ignoreCase = true) ||
                        displayName.endsWith(".java", ignoreCase = true) ||
                        displayName.endsWith(".py", ignoreCase = true) ||
                        displayName.endsWith(".js", ignoreCase = true) ||
                        displayName.endsWith(".ts", ignoreCase = true) ||
                        displayName.endsWith(".json", ignoreCase = true) ||
                        displayName.endsWith(".csv", ignoreCase = true) ||
                        displayName.endsWith(".html", ignoreCase = true) ||
                        displayName.endsWith(".xml", ignoreCase = true)

                    if (isTextLike) {
                        val text = resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            val buf = CharArray(MAX_TEXT_CHARS)
                            val read = reader.read(buf)
                            if (read > 0) String(buf, 0, read) else ""
                        } ?: ""
                        PendingAttachment(
                            uri = uri,
                            displayName = displayName,
                            mimeType = mimeType,
                            kind = kind,
                            textSnippet = text,
                            sizeBytes = sizeBytes,
                        )
                    } else if (mimeType == "application/pdf" || displayName.endsWith(".pdf", true)) {
                        val bytes = readBytesLimited(context, uri, MAX_INLINE_BYTES)
                            ?: error("PDF is larger than 15 MB. Please choose a smaller document.")
                        PendingAttachment(
                            uri = uri,
                            displayName = displayName,
                            mimeType = "application/pdf",
                            kind = kind,
                            binaryBytes = bytes,
                            sizeBytes = bytes.size.toLong(),
                        )
                    } else {
                        val bytes = readBytesLimited(context, uri, MAX_INLINE_BYTES)
                            ?: error("File is larger than 15 MB.")
                        PendingAttachment(
                            uri = uri,
                            displayName = displayName,
                            mimeType = mimeType,
                            kind = kind,
                            binaryBytes = bytes,
                            sizeBytes = bytes.size.toLong(),
                        )
                    }
                }
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val largest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (largest / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null
        return scaleBitmap(decoded, maxDim)
    }

    private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun readBytesLimited(context: Context, uri: Uri, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
        } ?: return null
        return out.toByteArray()
    }
}
