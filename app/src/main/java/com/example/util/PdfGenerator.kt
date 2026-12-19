package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.Quote
import com.example.data.UserProfile
import com.example.data.WorkOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 @ 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    private val navyColor = Color.parseColor("#0F3D75")
    private val emeraldColor = Color.parseColor("#0E9F6E")
    private val slateDark = Color.parseColor("#0F172A")
    private val slateMuted = Color.parseColor("#475569")
    private val borderLight = Color.parseColor("#E2E8F0")
    private val surfaceTint = Color.parseColor("#F4F7FB")

    suspend fun generateQuotePdf(
        context: Context,
        profile: UserProfile,
        quote: Quote,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawBrandHeader(canvas, profile, "ORÇAMENTO PROFISSIONAL", quote.displayCode)

            // Client section
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "DADOS DO CLIENTE",
                lines = listOfNotNull(
                    "Cliente: ${quote.clientName}",
                    quote.clientCpf.takeIf { it.isNotBlank() }?.let { "CPF: $it" },
                    quote.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp: $it" },
                    quote.clientAddress.takeIf { it.isNotBlank() }?.let { "Endereço: $it" },
                ),
            )

            // Service details
            y += 14f
            val materialsLines = if (quote.materialItems.isNotEmpty()) {
                quote.materialItems.map { item ->
                    val qtyText = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else String.format("%.2f", item.quantity)
                    "• $qtyText ${item.unit} ${item.name} — ${BrazilUtils.formatCurrency(item.subtotal)}"
                }
            } else {
                listOf("Materiais: ${quote.materials.ifBlank { "Sem materiais adicionais listados." }}")
            }
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "DETALHES DO SERVIÇO E MATERIAIS",
                lines = listOf(
                    "Tipo de serviço: ${quote.serviceType}",
                    "Descrição: ${quote.description.ifBlank { "Conforme combinado com o cliente." }}",
                ) + materialsLines,
            )

            // Financial table
            y += 16f
            if (quote.materialsTotal > 0.0) {
                y = drawMoneyRow(canvas, y, "Materiais", BrazilUtils.formatCurrency(quote.materialsTotal), false)
            }
            y = drawMoneyRow(canvas, y, "Mão de obra", BrazilUtils.formatCurrency(quote.laborValue), false)
            y = drawMoneyRow(canvas, y, "Taxa de deslocamento", BrazilUtils.formatCurrency(quote.travelFee), false)
            y += 4f
            y = drawTotalBar(canvas, y, "VALOR TOTAL DO ORÇAMENTO", BrazilUtils.formatCurrency(quote.totalValue))

            // Terms & warranty
            y += 18f
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "CONDIÇÕES E GARANTIA",
                lines = listOf(
                    "Prazo de execução: ${quote.executionTerm.ifBlank { "A combinar" }}",
                    "Garantia: ${quote.warranty.ifBlank { "90 dias" }}",
                    "Emitido em: ${BrazilUtils.currentDateBr()}",
                    "Status: ${quote.statusEnum.label}",
                ),
            )

            drawFooter(canvas, profile)
            document.finishPage(page)

            val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val file = File(dir, "orcamento_${quote.quoteNumber.toString().padStart(4, '0')}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateWorkOrderReceiptPdf(
        context: Context,
        profile: UserProfile,
        os: WorkOrder,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val headerTitle = if (os.statusEnum.name == "COMPLETED") {
                "RECIBO E ORDEM DE SERVIÇO"
            } else {
                "ORDEM DE SERVIÇO"
            }
            var y = drawBrandHeader(canvas, profile, headerTitle, os.osNumber)

            // Client info
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "DADOS DO CLIENTE",
                lines = listOfNotNull(
                    "Cliente: ${os.clientName}",
                    os.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp: $it" },
                    os.clientAddress.takeIf { it.isNotBlank() }?.let { "Local do serviço: $it" },
                ),
            )

            // Scope & schedule
            y += 14f
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "SERVIÇO APROVADO E EXECUÇÃO",
                lines = listOfNotNull(
                    "Serviço: ${os.serviceType}",
                    "Descrição: ${os.description.ifBlank { "Serviço conforme orçamento aprovado." }}",
                    "Data agendada: ${os.scheduledDate.ifBlank { "-" }}",
                    os.completedDate?.takeIf { it.isNotBlank() }?.let { "Data de conclusão: $it" },
                    "Status: ${os.statusEnum.label}   |   Pagamento: ${os.paymentEnum.label}",
                    os.finalNotes?.takeIf { it.isNotBlank() }?.let { "Observações finais: $it" },
                ),
            )

            // Closed value bar
            y += 16f
            y = drawTotalBar(canvas, y, "VALOR FECHADO", BrazilUtils.formatCurrency(os.closedValue))

            // Photos summary (first before + first after thumbnail if available)
            val beforeThumb = os.beforePhotoPaths.firstOrNull()
            val afterThumb = os.afterPhotoPaths.firstOrNull()
            if (!beforeThumb.isNullOrBlank() || !afterThumb.isNullOrBlank()) {
                y += 18f
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = navyColor
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("REGISTRO FOTOGRÁFICO", MARGIN, y + 10f, labelPaint)
                y += 18f
                val boxW = (PAGE_WIDTH - MARGIN * 2 - 16f) / 2f
                val boxH = 110f
                if (!beforeThumb.isNullOrBlank()) {
                    drawImageBox(canvas, beforeThumb, "Antes", RectF(MARGIN, y, MARGIN + boxW, y + boxH))
                }
                if (!afterThumb.isNullOrBlank()) {
                    drawImageBox(canvas, afterThumb, "Depois", RectF(MARGIN + boxW + 16f, y, MARGIN + boxW * 2 + 16f, y + boxH))
                }
                y += boxH + 14f
            }

            // Signature section
            y += 14f
            val sigTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyColor
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("ASSINATURA DO CLIENTE", MARGIN, y + 10f, sigTitlePaint)
            y += 16f
            val sigRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, (y + 92f).coerceAtMost(PAGE_HEIGHT - 80f))
            val sigBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val sigStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderLight
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            canvas.drawRoundRect(sigRect, 8f, 8f, sigBg)
            canvas.drawRoundRect(sigRect, 8f, 8f, sigStroke)

            val sigFile = os.signaturePath?.let { File(it) }
            if (sigFile != null && sigFile.exists()) {
                BitmapFactory.decodeFile(sigFile.absolutePath)?.let { bmp ->
                    val pad = 10f
                    val dest = RectF(sigRect.left + pad, sigRect.top + pad, sigRect.right - pad, sigRect.bottom - 18f)
                    canvas.drawBitmap(bmp, null, dest, null)
                    bmp.recycle()
                }
            }
            val sigLinePaint = Paint().apply {
                color = slateMuted
                strokeWidth = 1f
            }
            canvas.drawLine(sigRect.left + 40f, sigRect.bottom - 18f, sigRect.right - 40f, sigRect.bottom - 18f, sigLinePaint)
            val sigCaptionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateMuted
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(os.clientName, sigRect.centerX(), sigRect.bottom - 6f, sigCaptionPaint)

            drawFooter(canvas, profile)
            document.finishPage(page)

            val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val safeName = os.osNumber.replace("#", "").replace(" ", "_").lowercase()
            val file = File(dir, "recibo_${safeName}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateWarrantyPdf(
        context: Context,
        profile: UserProfile,
        os: WorkOrder,
        warrantyTerm: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawBrandHeader(canvas, profile, "CERTIFICADO DE GARANTIA", os.osNumber)

            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "BENEFICIÁRIO DA GARANTIA",
                lines = listOfNotNull(
                    "Cliente: ${os.clientName}",
                    os.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp: $it" },
                    os.clientAddress.takeIf { it.isNotBlank() }?.let { "Endereço do serviço: $it" },
                ),
            )

            y += 14f
            val issuedDate = os.completedDate?.takeIf { it.isNotBlank() } ?: BrazilUtils.currentDateBr()
            y = drawSectionBox(
                canvas = canvas,
                top = y,
                title = "SERVIÇO COBERTO",
                lines = listOfNotNull(
                    "Ordem de Serviço: ${os.osNumber}",
                    "Serviço executado: ${os.serviceType}",
                    os.description.takeIf { it.isNotBlank() }?.let { "Descrição: $it" },
                    "Data de conclusão: $issuedDate",
                    "Valor do serviço: ${BrazilUtils.formatCurrency(os.closedValue)}",
                ),
            )

            y += 18f
            y = drawTotalBar(canvas, y, "PRAZO DE GARANTIA CONCEDIDO", warrantyTerm.uppercase())

            y += 18f
            drawSectionBox(
                canvas = canvas,
                top = y,
                title = "TERMOS E CONDIÇÕES",
                lines = listOf(
                    "Esta garantia cobre defeitos de execução relacionados ao serviço descrito acima durante o prazo estipulado, contado a partir da data de conclusão.",
                    "A garantia não cobre mau uso, danos causados por terceiros, alterações elétricas/hidráulicas não autorizadas ou desgaste natural.",
                    "Para acionar a garantia, apresente este certificado junto ao prestador pelos canais de contato informados no cabeçalho.",
                ),
            )

            drawFooter(canvas, profile)
            document.finishPage(page)

            val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val safeName = os.osNumber.replace("#", "").replace(" ", "_").lowercase()
            val file = File(dir, "garantia_${safeName}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            document.close()
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawBrandHeader(
        canvas: Canvas,
        profile: UserProfile,
        title: String,
        code: String,
    ): Float {
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navyColor }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 112f, headerBg)

        val accentPaint = Paint().apply { color = emeraldColor }
        canvas.drawRect(0f, 108f, PAGE_WIDTH.toFloat(), 112f, accentPaint)

        var textStartX = MARGIN
        val logoPath = profile.logoPath
        if (profile.isPro && !logoPath.isNullOrBlank()) {
            val logoFile = File(logoPath)
            if (logoFile.exists()) {
                BitmapFactory.decodeFile(logoFile.absolutePath)?.let { bmp ->
                    val rect = RectF(MARGIN, 24f, MARGIN + 60f, 84f)
                    val whiteBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                    canvas.drawRoundRect(rect, 10f, 10f, whiteBg)
                    canvas.drawBitmap(bmp, null, RectF(MARGIN + 4f, 28f, MARGIN + 56f, 80f), null)
                    bmp.recycle()
                    textStartX = MARGIN + 74f
                }
            }
        }

        val brandName = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10f
        }
        canvas.drawText(brandName, textStartX, 46f, namePaint)
        canvas.drawText(profile.trade.ifBlank { "Prestador de Serviços" }, textStartX, 64f, infoPaint)
        val docLine = buildString {
            if (profile.phone.isNotBlank()) append("WhatsApp: ${profile.phone}")
            if (profile.document.isNotBlank()) {
                if (isNotEmpty()) append("  •  ")
                append("Doc: ${profile.document}")
            }
        }
        if (docLine.isNotBlank()) canvas.drawText(docLine, textStartX, 80f, infoPaint)

        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7F3D0")
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, PAGE_WIDTH - MARGIN, 48f, rightPaint)
        canvas.drawText(code, PAGE_WIDTH - MARGIN, 72f, codePaint)

        return 134f
    }

    private fun drawSectionBox(
        canvas: Canvas,
        top: Float,
        title: String,
        lines: List<String>,
    ): Float {
        val wrappedLines = mutableListOf<String>()
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 10.5f
        }
        val maxTextWidth = PAGE_WIDTH - MARGIN * 2 - 28f
        lines.forEach { raw ->
            wrappedLines.addAll(wrapText(raw, bodyPaint, maxTextWidth))
        }

        val boxHeight = 30f + wrappedLines.size * 15f + 10f
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + boxHeight)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceTint }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN + 14f, top + 20f, titlePaint)

        var ly = top + 36f
        wrappedLines.forEach { line ->
            canvas.drawText(line, MARGIN + 14f, ly, bodyPaint)
            ly += 15f
        }
        return top + boxHeight
    }

    private fun drawMoneyRow(
        canvas: Canvas,
        top: Float,
        label: String,
        amount: String,
        bold: Boolean,
    ): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val valPaint = Paint(paint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(label, MARGIN + 8f, top + 16f, paint)
        canvas.drawText(amount, PAGE_WIDTH - MARGIN - 8f, top + 16f, valPaint)
        val linePaint = Paint().apply { color = borderLight; strokeWidth = 0.8f }
        canvas.drawLine(MARGIN, top + 24f, PAGE_WIDTH - MARGIN, top + 24f, linePaint)
        return top + 28f
    }

    private fun drawTotalBar(canvas: Canvas, top: Float, label: String, amount: String): Float {
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + 44f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldColor }
        canvas.drawRoundRect(rect, 10f, 10f, bg)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(labelPaint).apply {
            textSize = 17f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(label, MARGIN + 16f, top + 26f, labelPaint)
        canvas.drawText(amount, PAGE_WIDTH - MARGIN - 16f, top + 28f, valPaint)
        return top + 44f
    }

    private fun drawImageBox(canvas: Canvas, path: String, caption: String, rect: RectF) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceTint }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 8f, 8f, bg)
        val file = File(path)
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { bmp ->
                val src = Rect(0, 0, bmp.width, bmp.height)
                val dest = RectF(rect.left + 4f, rect.top + 4f, rect.right - 4f, rect.bottom - 18f)
                canvas.drawBitmap(bmp, src, dest, null)
                bmp.recycle()
            }
        }
        canvas.drawRoundRect(rect, 8f, 8f, stroke)
        val cap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 9f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(caption, rect.centerX(), rect.bottom - 5f, cap)
    }

    private fun drawFooter(canvas: Canvas, profile: UserProfile) {
        val linePaint = Paint().apply { color = borderLight; strokeWidth = 1f }
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 46f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 46f, linePaint)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val text = if (profile.isPro) {
            "Documento emitido por ${profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } }}"
        } else {
            "Gerado com Autônomo Pro • Plano Grátis"
        }
        canvas.drawText(text, PAGE_WIDTH / 2f, PAGE_HEIGHT - 28f, footerPaint)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { paragraph ->
            val words = paragraph.split(" ")
            var current = StringBuilder()
            words.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) result.add(current.toString())
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }
        return result.ifEmpty { listOf("") }
    }

    fun sharePdf(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Compartilhar PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
