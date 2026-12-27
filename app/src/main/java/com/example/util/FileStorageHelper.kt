package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

data class PhotoMetadata(
    val name: String = "",
    val description: String = "",
    val timestamp: String = "",
)

object FileStorageHelper {

    fun createTempCameraFile(context: Context): File {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        return File(dir, "cam_${UUID.randomUUID()}.jpg")
    }

    suspend fun copyImageToPrivateStorage(
        context: Context,
        sourceUri: Uri,
        subDir: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(file).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Não foi possível abrir a imagem selecionada."))
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    data class StoredReceipt(
        val path: String,
        val displayName: String,
        val mimeType: String,
    )

    suspend fun copyReceiptToPrivateStorage(
        context: Context,
        sourceUri: Uri,
    ): Result<StoredReceipt> = withContext(Dispatchers.IO) {
        try {
            val cr = context.contentResolver
            val mime = cr.getType(sourceUri).orEmpty().ifBlank { "application/octet-stream" }
            var displayName = "comprovante"
            runCatching {
                cr.query(sourceUri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = c.getString(idx)
                            if (!name.isNullOrBlank()) displayName = name
                        }
                    }
                }
            }
            val ext = when {
                mime.contains("pdf", ignoreCase = true) || displayName.endsWith(".pdf", ignoreCase = true) -> "pdf"
                mime.contains("png", ignoreCase = true) || displayName.endsWith(".png", ignoreCase = true) -> "png"
                else -> "jpg"
            }
            val resolvedMime = when (ext) {
                "pdf" -> "application/pdf"
                "png" -> "image/png"
                else -> "image/jpeg"
            }
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val outFile = File(dir, "rec_${UUID.randomUUID()}.$ext")
            cr.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Não foi possível ler o arquivo selecionado."))
            Result.success(
                StoredReceipt(
                    path = outFile.absolutePath,
                    displayName = displayName.take(160),
                    mimeType = resolvedMime,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveDataUrlReceiptToPrivateStorage(
        context: Context,
        dataUrl: String,
        displayName: String,
        mimeType: String,
        uniqueKey: String,
    ): Result<StoredReceipt> = withContext(Dispatchers.IO) {
        try {
            val commaIdx = dataUrl.indexOf(',')
            require(dataUrl.startsWith("data:") && commaIdx > 5) { "Comprovante inválido." }
            val header = dataUrl.substring(5, commaIdx)
            val base64Body = dataUrl.substring(commaIdx + 1)
            val headerMime = header.substringBefore(';').lowercase()
            val effectiveMime = mimeType.lowercase().ifBlank { headerMime }
            val ext = when {
                effectiveMime.contains("pdf") || displayName.endsWith(".pdf", ignoreCase = true) -> "pdf"
                effectiveMime.contains("png") || displayName.endsWith(".png", ignoreCase = true) -> "png"
                else -> "jpg"
            }
            val resolvedMime = when (ext) {
                "pdf" -> "application/pdf"
                "png" -> "image/png"
                else -> "image/jpeg"
            }
            val decoded = android.util.Base64.decode(base64Body, android.util.Base64.DEFAULT)
            require(decoded.isNotEmpty()) { "Arquivo do comprovante vazio." }
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val safeKey = uniqueKey.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { UUID.randomUUID().toString() }
            val outFile = File(dir, "adv_${safeKey}_${System.currentTimeMillis()}.$ext")
            FileOutputStream(outFile).use { it.write(decoded) }
            val safeName = displayName.trim().ifBlank { "comprovante.$ext" }.take(160)
            Result.success(
                StoredReceipt(
                    path = outFile.absolutePath,
                    displayName = safeName,
                    mimeType = resolvedMime,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveDataUrlImageToPrivateStorage(
        context: Context,
        dataUrl: String,
        subDir: String,
        uniqueKey: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val commaIdx = dataUrl.indexOf(',')
            require(dataUrl.startsWith("data:image/") && commaIdx > 10) { "Imagem inválida." }
            val base64Body = dataUrl.substring(commaIdx + 1)
            val decoded = android.util.Base64.decode(base64Body, android.util.Base64.DEFAULT)
            require(decoded.isNotEmpty()) { "Arquivo de imagem vazio." }
            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val safeKey = uniqueKey.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { UUID.randomUUID().toString() }
            val outFile = File(dir, "req_${safeKey}_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { it.write(decoded) }
            Result.success(outFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Decodes a captured camera photo (respecting EXIF orientation), scales it down cleanly
     * if oversized, stamps the bottom corner with [timestampText] (e.g. "20-12-2026 - Dom • 14:35"),
     * saves the JPEG to private storage, and persists optional [name]/[description] metadata.
     */
    suspend fun saveWatermarkedPhoto(
        context: Context,
        sourceFile: File,
        subDir: String,
        timestampText: String,
        name: String,
        description: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("A foto capturada não foi encontrada."))
            }

            // Determine safe sample size to avoid OOM on high-MP cameras
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
            val maxDim = 1600
            var sampleSize = 1
            while (max(boundsOpts.outWidth / sampleSize, boundsOpts.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }

            val raw = BitmapFactory.decodeFile(
                sourceFile.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sampleSize },
            ) ?: return@withContext Result.failure(IllegalStateException("Falha ao processar a foto capturada."))

            // Apply EXIF rotation
            val rotationDegrees = try {
                when (ExifInterface(sourceFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } catch (_: Exception) {
                0f
            }

            val oriented = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }

            val scale = min(1f, maxDim.toFloat() / max(oriented.width, oriented.height).coerceAtLeast(1))
            val scaled = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * scale).toInt().coerceAtLeast(1),
                    (oriented.height * scale).toInt().coerceAtLeast(1),
                    true,
                ).also {
                    if (it != oriented) oriented.recycle()
                }
            } else {
                oriented
            }

            val mutable = scaled.copy(Bitmap.Config.ARGB_8888, true)
            if (mutable != scaled) scaled.recycle()

            // Stamp timestamp in bottom-left corner with high-contrast dark pill
            val canvas = Canvas(mutable)
            val textSizePx = (min(mutable.width, mutable.height) * 0.036f).coerceIn(22f, 48f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = textSizePx
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val padX = textSizePx * 0.65f
            val padY = textSizePx * 0.42f
            val margin = textSizePx * 0.7f
            val textW = textPaint.measureText(timestampText)
            val fm = textPaint.fontMetrics
            val textH = fm.descent - fm.ascent

            val badgeRect = RectF(
                margin,
                mutable.height - margin - textH - padY * 2f,
                (margin + textW + padX * 2f).coerceAtMost(mutable.width - margin),
                mutable.height - margin,
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 15, 23, 42)
            }
            val radius = textSizePx * 0.42f
            canvas.drawRoundRect(badgeRect, radius, radius, bgPaint)
            canvas.drawText(
                timestampText,
                badgeRect.left + padX,
                badgeRect.top + padY - fm.ascent,
                textPaint,
            )

            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            val outFile = File(dir, "${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                mutable.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            mutable.recycle()

            savePhotoMetadata(
                photoPath = outFile.absolutePath,
                meta = PhotoMetadata(
                    name = name.trim(),
                    description = description.trim(),
                    timestamp = timestampText,
                ),
            )
            runCatching { sourceFile.delete() }
            Result.success(outFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun savePhotoMetadata(photoPath: String, meta: PhotoMetadata) {
        runCatching {
            val json = JSONObject().apply {
                put("name", meta.name)
                put("description", meta.description)
                put("timestamp", meta.timestamp)
            }
            File("${photoPath}.meta.json").writeText(json.toString(), Charsets.UTF_8)
        }
    }

    fun loadPhotoMetadata(photoPath: String): PhotoMetadata? {
        return runCatching {
            val file = File("${photoPath}.meta.json")
            if (!file.exists()) return null
            val json = JSONObject(file.readText(Charsets.UTF_8))
            PhotoMetadata(
                name = json.optString("name", ""),
                description = json.optString("description", ""),
                timestamp = json.optString("timestamp", ""),
            )
        }.getOrNull()
    }

    suspend fun saveSignaturePng(
        context: Context,
        strokes: List<List<Offset>>,
        canvasWidth: Float,
        canvasHeight: Float,
        osId: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (strokes.isEmpty() || strokes.all { it.size < 2 }) {
                return@withContext Result.failure(IllegalArgumentException("Desenhe a assinatura antes de salvar."))
            }
            val dir = File(context.filesDir, "signatures").apply { mkdirs() }
            val file = File(dir, "sig_${osId}_${System.currentTimeMillis()}.png")

            val outW = 900
            val outH = 360
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            val scaleX = outW / canvasWidth.coerceAtLeast(1f)
            val scaleY = outH / canvasHeight.coerceAtLeast(1f)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                style = Paint.Style.STROKE
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            strokes.forEach { stroke ->
                if (stroke.size >= 2) {
                    val path = Path()
                    path.moveTo(stroke.first().x * scaleX, stroke.first().y * scaleY)
                    for (i in 1 until stroke.size) {
                        path.lineTo(stroke[i].x * scaleX, stroke[i].y * scaleY)
                    }
                    canvas.drawPath(path, paint)
                }
            }

            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAllLocalMediaAndPdfs(context: Context) = withContext(Dispatchers.IO) {
        val dirsToClear = listOf(
            "os_photos",
            "quote_requests",
            "receipts",
            "signatures",
            "logos",
            "client_photos",
            "pdfs",
        )
        dirsToClear.forEach { dirName ->
            runCatching { File(context.filesDir, dirName).deleteRecursively() }
        }
        runCatching { File(context.cacheDir, "camera_captures").deleteRecursively() }
        runCatching { File(context.cacheDir, "pdfs").deleteRecursively() }
    }
}
