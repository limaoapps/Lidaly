package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object FileStorageHelper {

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
}
