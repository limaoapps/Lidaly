package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import androidx.core.content.FileProvider
import com.example.data.PaymentStatus
import com.example.data.Quote
import com.example.data.UserProfile
import com.example.data.WorkOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object PdfGenerator {
    private const val PAGE_WIDTH = 595 // A4 @ 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2f // 523pt
    private const val COLUMN_GAP = 14f
    private const val HALF_WIDTH = (CONTENT_WIDTH - COLUMN_GAP) / 2f
    private const val FOOTER_SAFE_Y = PAGE_HEIGHT - 56f

    private val navyColor = Color.parseColor("#0F3D75")
    private val navySoft = Color.parseColor("#EAF0F8")
    private val emeraldColor = Color.parseColor("#0E9F6E")
    private val emeraldSoft = Color.parseColor("#E6F7F0")
    private val emeraldDark = Color.parseColor("#065F46")
    private val slateDark = Color.parseColor("#0F172A")
    private val slateMuted = Color.parseColor("#475569")
    private val slateLight = Color.parseColor("#64748B")
    private val borderLight = Color.parseColor("#DCE3EC")
    private val surfaceTint = Color.parseColor("#F8FAFC")
    private val amberDark = Color.parseColor("#92400E")

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    suspend fun generateQuotePdf(
        context: Context,
        profile: UserProfile,
        quote: Quote,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas

            val issuedDate = BrazilUtils.currentDateBr()
            var y = drawBrandHeader(
                canvas = canvas,
                profile = profile,
                title = "ORÇAMENTO PROFISSIONAL",
                code = quote.displayCode,
                issuedDate = issuedDate,
            )

            // 2-column Provider & Client cards
            y = drawTwoColumnParties(
                canvas = canvas,
                top = y,
                leftTitle = "PRESTADOR / EMPRESA",
                leftRows = providerRows(profile),
                rightTitle = "CLIENTE",
                rightRows = listOfNotNull(
                    "Nome" to quote.clientName.ifBlank { "-" },
                    quote.clientCpf.takeIf { it.isNotBlank() }?.let { BrazilUtils.documentLabel(it) to BrazilUtils.formatDocument(it) },
                    quote.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp" to BrazilUtils.formatPhone(it) },
                    quote.clientAddress.takeIf { it.isNotBlank() }?.let { "Endereço" to it },
                ),
            )

            // Service details card (2-column metadata grid + description)
            y += 14f
            y = drawKeyValueGridCard(
                canvas = canvas,
                top = y,
                title = "RESUMO DO SERVIÇO",
                cells = listOf(
                    "Tipo de serviço" to quote.serviceType.ifBlank { "-" },
                    "Status" to quote.statusEnum.label,
                    "Prazo de execução" to quote.executionTerm.ifBlank { "A combinar" },
                    "Garantia" to quote.warranty.ifBlank { "90 dias" },
                ),
                textBlocks = listOf(
                    "Descrição" to quote.description.ifBlank { "Serviço conforme especificado e alinhado com o cliente." },
                ),
            )

            // Materials table or plain list
            y += 14f
            if (quote.materialItems.isNotEmpty()) {
                val estTableH = 44f + quote.materialItems.size * 24f
                if (y + estTableH > FOOTER_SAFE_Y) {
                    drawFooter(canvas, profile, issuedDate, pageNum)
                    document.finishPage(page)
                    pageNum++
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                    canvas = page.canvas
                    y = drawContinuationHeader(canvas, "ORÇAMENTO PROFISSIONAL", quote.displayCode)
                }
                y = drawMaterialsTable(canvas, y, quote)
                y += 14f
            } else if (quote.materials.isNotBlank()) {
                y = drawKeyValueGridCard(
                    canvas = canvas,
                    top = y,
                    title = "MATERIAIS INCLUSOS",
                    cells = emptyList(),
                    textBlocks = listOf("Lista de materiais" to quote.materials),
                )
                y += 14f
            }

            // Financial summary + total bar (travel fee folded into labor, never shown separately)
            val laborCombined = quote.laborValue + quote.travelFee
            val summaryRows = buildList {
                if (quote.materialsTotal > 0.0) add("Subtotal materiais" to BrazilUtils.formatCurrency(quote.materialsTotal))
                if (laborCombined > 0.0) add("Mão de obra" to BrazilUtils.formatCurrency(laborCombined))
            }
            val summaryEstH = summaryRows.size * 24f + 68f
            if (y + summaryEstH > FOOTER_SAFE_Y) {
                drawFooter(canvas, profile, issuedDate, pageNum)
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = drawContinuationHeader(canvas, "ORÇAMENTO PROFISSIONAL", quote.displayCode)
            }
            y = drawFinancialSummary(
                canvas = canvas,
                top = y,
                title = "VALORES DO ORÇAMENTO",
                rows = summaryRows,
                totalLabel = "VALOR TOTAL DO ORÇAMENTO",
                totalValue = BrazilUtils.formatCurrency(quote.totalValue),
            )

            // Acceptance note
            y += 16f
            if (y + 52f <= FOOTER_SAFE_Y) {
                drawNoteBanner(
                    canvas = canvas,
                    top = y,
                    text = "Validade e execução conforme condições acima. Dúvidas ou aprovação? Entre em contato pelo WhatsApp informado no cabeçalho.",
                )
            }

            drawFooter(canvas, profile, issuedDate, pageNum)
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

    suspend fun generateMaterialsListPdf(
        context: Context,
        profile: UserProfile,
        quote: Quote,
        includePrices: Boolean = false,
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas

            val issuedDate = BrazilUtils.currentDateBr()
            var y = drawBrandHeader(
                canvas = canvas,
                profile = profile,
                title = "LISTA DE MATERIAIS",
                code = quote.displayCode,
                issuedDate = issuedDate,
            )

            // 2-column Provider & Client cards
            y = drawTwoColumnParties(
                canvas = canvas,
                top = y,
                leftTitle = "PRESTADOR / EMPRESA",
                leftRows = providerRows(profile),
                rightTitle = "CLIENTE",
                rightRows = listOfNotNull(
                    "Nome" to quote.clientName.ifBlank { "-" },
                    quote.clientCpf.takeIf { it.isNotBlank() }?.let { BrazilUtils.documentLabel(it) to BrazilUtils.formatDocument(it) },
                    quote.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp" to BrazilUtils.formatPhone(it) },
                    quote.clientAddress.takeIf { it.isNotBlank() }?.let { "Endereço" to it },
                ),
            )

            // Reference service summary
            y += 14f
            val totalItemCount = if (quote.materialItems.isNotEmpty()) {
                quote.materialItems.size
            } else {
                WhatsAppHelper.formatMaterialsList(quote, showPrices = false)
                    .lines()
                    .count { it.isNotBlank() }
            }
            y = drawKeyValueGridCard(
                canvas = canvas,
                top = y,
                title = "REFERÊNCIA DO SERVIÇO",
                cells = listOf(
                    "Tipo de serviço" to quote.serviceType.ifBlank { "-" },
                    "Orçamento" to quote.displayCode,
                    "Total de itens" to "$totalItemCount item(ns)",
                    "Data de emissão" to issuedDate,
                ),
                textBlocks = if (quote.description.isNotBlank()) {
                    listOf("Observação do serviço" to quote.description)
                } else {
                    emptyList()
                },
            )

            y += 14f
            val startNewPage: () -> Unit = {
                drawFooter(canvas, profile, issuedDate, pageNum)
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = drawContinuationHeader(canvas, "LISTA DE MATERIAIS", quote.displayCode)
            }

            if (quote.materialItems.isNotEmpty()) {
                val drawListTableHeader: () -> Unit = {
                    val tableLeft = MARGIN
                    val tableRight = PAGE_WIDTH - MARGIN
                    val headerH = 24f
                    canvas.drawRoundRect(
                        RectF(tableLeft, y, tableRight, y + headerH),
                        6f,
                        6f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navySoft },
                    )
                    val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = navyColor
                        textSize = 7.8f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
                    canvas.drawText("OK", tableLeft + 10f, y + 15f, thPaint)
                    canvas.drawText("ITEM / MATERIAL", tableLeft + 34f, y + 15f, thPaint)
                    if (includePrices) {
                        canvas.drawText("QTD.", tableRight - 172f, y + 15f, thRight)
                        canvas.drawText("UNIT.", tableRight - 92f, y + 15f, thRight)
                        canvas.drawText("SUBTOTAL", tableRight - 10f, y + 15f, thRight)
                    } else {
                        canvas.drawText("QUANTIDADE", tableRight - 14f, y + 15f, thRight)
                    }
                    y += headerH
                }

                if (y + 52f > FOOTER_SAFE_Y) startNewPage()
                y = drawSectionHeading(canvas, y, "ITENS PARA AQUISIÇÃO / CONFERÊNCIA")
                drawListTableHeader()

                val tableLeft = MARGIN
                val tableRight = PAGE_WIDTH - MARGIN
                val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateDark; textSize = 9.4f }
                val rowRight = Paint(rowPaint).apply { textAlign = Paint.Align.RIGHT }
                val rowBoldRight = Paint(rowRight).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = slateMuted
                    style = Paint.Style.STROKE
                    strokeWidth = 1.1f
                }
                val nameMaxW = if (includePrices) {
                    (tableRight - 220f) - (tableLeft + 34f)
                } else {
                    (tableRight - 108f) - (tableLeft + 34f)
                }.coerceAtLeast(150f)

                quote.materialItems.forEachIndexed { idx, item ->
                    val lines = wrapText(item.name, rowPaint, nameMaxW)
                    val rowH = max(26f, lines.size * 12.5f + 12f)
                    if (y + rowH > FOOTER_SAFE_Y) {
                        startNewPage()
                        y = drawSectionHeading(canvas, y, "ITENS PARA AQUISIÇÃO (CONT.)")
                        drawListTableHeader()
                    }
                    if (idx % 2 == 1) {
                        canvas.drawRect(tableLeft, y, tableRight, y + rowH, Paint().apply { color = surfaceTint })
                    }
                    // Empty square checkbox for printing/ticking items
                    val boxTop = y + 8f
                    canvas.drawRoundRect(
                        RectF(tableLeft + 10f, boxTop, tableLeft + 21f, boxTop + 11f),
                        2.5f,
                        2.5f,
                        checkPaint,
                    )
                    var ty = y + 17f
                    lines.forEach { line ->
                        canvas.drawText(line, tableLeft + 34f, ty, rowPaint)
                        ty += 12.5f
                    }
                    val qtyStr = if (item.quantity % 1.0 == 0.0) {
                        "${item.quantity.toInt()} ${item.unit}"
                    } else {
                        "${String.format("%.2f", item.quantity).replace('.', ',')} ${item.unit}"
                    }
                    if (includePrices) {
                        canvas.drawText(qtyStr, tableRight - 172f, y + 17f, rowRight)
                        canvas.drawText(BrazilUtils.formatCurrency(item.unitPrice), tableRight - 92f, y + 17f, rowRight)
                        canvas.drawText(BrazilUtils.formatCurrency(item.subtotal), tableRight - 10f, y + 17f, rowBoldRight)
                    } else {
                        canvas.drawText(qtyStr, tableRight - 14f, y + 17f, rowBoldRight)
                    }
                    y += rowH
                    canvas.drawLine(tableLeft, y, tableRight, y, Paint().apply { color = borderLight; strokeWidth = 0.7f })
                }
                y += 14f
            } else {
                val rawLines = WhatsAppHelper.formatMaterialsList(quote, showPrices = includePrices)
                    .lines()
                    .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                    .filter { it.isNotBlank() }

                val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateDark; textSize = 9.4f }
                val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = slateMuted
                    style = Paint.Style.STROKE
                    strokeWidth = 1.1f
                }
                val tableLeft = MARGIN
                val tableRight = PAGE_WIDTH - MARGIN

                if (y + 44f > FOOTER_SAFE_Y) startNewPage()
                y = drawSectionHeading(canvas, y, "ITENS PARA AQUISIÇÃO / CONFERÊNCIA")
                rawLines.forEachIndexed { idx, rawLine ->
                    val lines = wrapText(rawLine, rowPaint, CONTENT_WIDTH - 46f)
                    val rowH = max(25f, lines.size * 12.5f + 11f)
                    if (y + rowH > FOOTER_SAFE_Y) {
                        startNewPage()
                        y = drawSectionHeading(canvas, y, "ITENS PARA AQUISIÇÃO (CONT.)")
                    }
                    if (idx % 2 == 1) {
                        canvas.drawRect(tableLeft, y, tableRight, y + rowH, Paint().apply { color = surfaceTint })
                    }
                    val boxTop = y + 8f
                    canvas.drawRoundRect(
                        RectF(tableLeft + 10f, boxTop, tableLeft + 21f, boxTop + 11f),
                        2.5f,
                        2.5f,
                        checkPaint,
                    )
                    var ty = y + 17f
                    lines.forEach { line ->
                        canvas.drawText(line, tableLeft + 34f, ty, rowPaint)
                        ty += 12.5f
                    }
                    y += rowH
                    canvas.drawLine(tableLeft, y, tableRight, y, Paint().apply { color = borderLight; strokeWidth = 0.7f })
                }
                y += 14f
            }

            if (includePrices && quote.materialsTotal > 0.0) {
                if (y + 58f > FOOTER_SAFE_Y) startNewPage()
                y = drawTotalBar(
                    canvas = canvas,
                    top = y,
                    label = "TOTAL ESTIMADO DE MATERIAIS",
                    amount = BrazilUtils.formatCurrency(quote.materialsTotal),
                    barColor = emeraldColor,
                )
                y += 14f
            }

            val noteText = "Lista de materiais referente ao orçamento ${quote.displayCode}. Em caso de dúvida sobre marcas, medidas ou quantidades antes da compra, entre em contato pelo WhatsApp informado no cabeçalho."
            if (y + 54f > FOOTER_SAFE_Y) startNewPage()
            drawNoteBanner(canvas = canvas, top = y, text = noteText)

            drawFooter(canvas, profile, issuedDate, pageNum)
            document.finishPage(page)

            val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val file = File(dir, "lista_materiais_${quote.quoteNumber.toString().padStart(4, '0')}.pdf")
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
            var pageNum = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            var canvas = page.canvas

            val issuedDate = BrazilUtils.currentDateBr()
            val headerTitle = if (os.statusEnum.name == "COMPLETED") {
                "RECIBO E ORDEM DE SERVIÇO"
            } else {
                "ORDEM DE SERVIÇO"
            }
            var y = drawBrandHeader(
                canvas = canvas,
                profile = profile,
                title = headerTitle,
                code = os.osNumber,
                issuedDate = issuedDate,
            )

            // 2-column Provider & Client cards
            y = drawTwoColumnParties(
                canvas = canvas,
                top = y,
                leftTitle = "PRESTADOR / EMPRESA",
                leftRows = providerRows(profile),
                rightTitle = "CLIENTE",
                rightRows = listOfNotNull(
                    "Nome" to os.clientName.ifBlank { "-" },
                    os.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp" to BrazilUtils.formatPhone(it) },
                    os.clientAddress.takeIf { it.isNotBlank() }?.let { "Local do serviço" to it },
                ),
            )

            // Scope & schedule card (2-column metadata grid + description & final notes)
            y += 14f
            val schedLabel = buildString {
                append(os.scheduledDate.ifBlank { "-" })
                os.scheduledTime?.takeIf { it.isNotBlank() }?.let { append(" às $it") }
            }
            val metaCells = buildList {
                add("Serviço" to os.serviceType.ifBlank { "-" })
                add("Status da OS" to os.statusEnum.label)
                add("Data agendada" to schedLabel)
                add("Conclusão" to (os.completedDate?.takeIf { it.isNotBlank() } ?: "Em aberto"))
                add("Pagamento" to os.paymentEnum.label)
                os.paymentDate?.takeIf { it.isNotBlank() }?.let { add("Data do pagamento" to it) }
            }
            val textBlocks = buildList {
                add("Descrição" to os.description.ifBlank { "Serviço conforme orçamento aprovado." })
                os.finalNotes?.takeIf { it.isNotBlank() }?.let { add("Observações finais" to it) }
            }
            y = drawKeyValueGridCard(
                canvas = canvas,
                top = y,
                title = "EXECUÇÃO E DETALHES DA ORDEM",
                cells = metaCells,
                textBlocks = textBlocks,
            )

            // Financial Summary (includes partial payment breakdown!)
            y += 14f
            val finRows = when (os.paymentEnum) {
                PaymentStatus.PARTIAL -> listOf(
                    "Valor total do serviço" to BrazilUtils.formatCurrency(os.closedValue),
                    "Valor já pago" to BrazilUtils.formatCurrency(os.effectivePaidAmount),
                    "Restante a receber" to BrazilUtils.formatCurrency(os.remainingAmount),
                )
                PaymentStatus.RECEIVED -> listOf(
                    "Situação" to "Quitado integralmente",
                    "Valor recebido" to BrazilUtils.formatCurrency(os.effectivePaidAmount),
                )
                PaymentStatus.PENDING -> emptyList()
            }
            y = drawFinancialSummary(
                canvas = canvas,
                top = y,
                title = "RESUMO FINANCEIRO",
                rows = finRows,
                totalLabel = if (os.paymentEnum == PaymentStatus.PARTIAL) "SALDO PENDENTE" else "VALOR FECHADO",
                totalValue = if (os.paymentEnum == PaymentStatus.PARTIAL) {
                    BrazilUtils.formatCurrency(os.remainingAmount)
                } else {
                    BrazilUtils.formatCurrency(os.closedValue)
                },
                highlightColor = if (os.paymentEnum == PaymentStatus.PARTIAL) amberDark else emeraldColor,
            )

            // Photos section (preserving aspect ratio, zero stretching!)
            val isInstallOnly = os.serviceModeEnum == com.example.data.WorkOrderServiceMode.INSTALLATION ||
                (os.beforePhotoPaths.none { it.isNotBlank() } && os.afterPhotoPaths.any { it.isNotBlank() })
            if (isInstallOnly) {
                val installPhotos = os.afterPhotoPaths.filter { it.isNotBlank() }
                if (installPhotos.isNotEmpty()) {
                    val photoSectionHeaderH = 26f
                    val photoRowH = 154f
                    val rowGap = 10f
                    if (y + 16f + photoSectionHeaderH + photoRowH > FOOTER_SAFE_Y) {
                        drawFooter(canvas, profile, issuedDate, pageNum)
                        document.finishPage(page)
                        pageNum++
                        page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                        canvas = page.canvas
                        y = drawContinuationHeader(canvas, headerTitle, os.osNumber)
                    } else {
                        y += 16f
                    }
                    y = drawSectionHeading(canvas, y, "REGISTRO FOTOGRÁFICO DA INSTALAÇÃO")
                    installPhotos.chunked(2).forEachIndexed { rowIdx, row ->
                        if (y + photoRowH > FOOTER_SAFE_Y) {
                            drawFooter(canvas, profile, issuedDate, pageNum)
                            document.finishPage(page)
                            pageNum++
                            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                            canvas = page.canvas
                            y = drawContinuationHeader(canvas, headerTitle, os.osNumber)
                            y = drawSectionHeading(canvas, y, "REGISTRO FOTOGRÁFICO (CONTINUAÇÃO)")
                        }
                        val leftRect = RectF(MARGIN, y, MARGIN + HALF_WIDTH, y + photoRowH)
                        val rightRect = RectF(MARGIN + HALF_WIDTH + COLUMN_GAP, y, PAGE_WIDTH - MARGIN, y + photoRowH)
                        drawPhotoCard(canvas, row[0], "EXECUTADO", emeraldColor, leftRect, rowIdx * 2 + 1)
                        row.getOrNull(1)?.let { path2 ->
                            drawPhotoCard(canvas, path2, "EXECUTADO", emeraldColor, rightRect, rowIdx * 2 + 2)
                        }
                        y += photoRowH + rowGap
                    }
                }
            } else {
                val allPairs = buildPhotoPairs(os.beforePhotoPaths, os.afterPhotoPaths)
                if (allPairs.isNotEmpty()) {
                    val photoSectionHeaderH = 26f
                    val photoRowH = 154f
                    val rowGap = 10f

                    // Start on next page if header + first row won't fit comfortably
                    if (y + 16f + photoSectionHeaderH + photoRowH > FOOTER_SAFE_Y) {
                        drawFooter(canvas, profile, issuedDate, pageNum)
                        document.finishPage(page)
                        pageNum++
                        page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                        canvas = page.canvas
                        y = drawContinuationHeader(canvas, headerTitle, os.osNumber)
                    } else {
                        y += 16f
                    }

                    y = drawSectionHeading(canvas, y, "REGISTRO FOTOGRÁFICO (ANTES E DEPOIS)")

                    allPairs.forEachIndexed { idx, pair ->
                        if (y + photoRowH > FOOTER_SAFE_Y) {
                            drawFooter(canvas, profile, issuedDate, pageNum)
                            document.finishPage(page)
                            pageNum++
                            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                            canvas = page.canvas
                            y = drawContinuationHeader(canvas, headerTitle, os.osNumber)
                            y = drawSectionHeading(canvas, y, "REGISTRO FOTOGRÁFICO (CONTINUAÇÃO)")
                        }
                        val leftRect = RectF(MARGIN, y, MARGIN + HALF_WIDTH, y + photoRowH)
                        val rightRect = RectF(MARGIN + HALF_WIDTH + COLUMN_GAP, y, PAGE_WIDTH - MARGIN, y + photoRowH)
                        pair.first?.takeIf { it.isNotBlank() }?.let { path ->
                            drawPhotoCard(canvas, path, "ANTES", navyColor, leftRect, idx + 1)
                        }
                        pair.second?.takeIf { it.isNotBlank() }?.let { path ->
                            drawPhotoCard(canvas, path, "DEPOIS", emeraldColor, rightRect, idx + 1)
                        }
                        y += photoRowH + rowGap
                    }
                }
            }

            // 2-column Signature section (Provider | Client)
            val sigSectionH = 122f
            if (y + 16f + sigSectionH > FOOTER_SAFE_Y) {
                drawFooter(canvas, profile, issuedDate, pageNum)
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = drawContinuationHeader(canvas, headerTitle, os.osNumber)
            } else {
                y += 16f
            }

            drawTwoColumnSignatures(canvas, y, profile, os)

            drawFooter(canvas, profile, issuedDate, pageNum)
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
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
            val canvas = page.canvas
            val issuedDate = BrazilUtils.currentDateBr()
            val completedDate = os.completedDate?.takeIf { it.isNotBlank() } ?: issuedDate
            val countdown = BrazilUtils.computeWarrantyCountdown(completedDate, warrantyTerm)

            var y = drawBrandHeader(
                canvas = canvas,
                profile = profile,
                title = "CERTIFICADO DE GARANTIA",
                code = os.osNumber,
                issuedDate = issuedDate,
            )

            // 2-column Provider & Beneficiary cards
            y = drawTwoColumnParties(
                canvas = canvas,
                top = y,
                leftTitle = "EMITIDO POR",
                leftRows = providerRows(profile),
                rightTitle = "BENEFICIÁRIO / CLIENTE",
                rightRows = listOfNotNull(
                    "Nome" to os.clientName.ifBlank { "-" },
                    os.clientPhone.takeIf { it.isNotBlank() }?.let { "Telefone / WhatsApp" to BrazilUtils.formatPhone(it) },
                    os.clientAddress.takeIf { it.isNotBlank() }?.let { "Endereço do serviço" to it },
                ),
            )

            y += 14f
            y = drawKeyValueGridCard(
                canvas = canvas,
                top = y,
                title = "SERVIÇO COBERTO PELA GARANTIA",
                cells = listOf(
                    "Ordem de Serviço" to os.osNumber,
                    "Serviço executado" to os.serviceType.ifBlank { "-" },
                    "Data de conclusão" to completedDate,
                    "Validade até" to countdown.expiresDateBr,
                    "Valor do serviço" to BrazilUtils.formatCurrency(os.closedValue),
                    "Dias restantes" to "${countdown.remainingDays} dia(s)",
                ),
                textBlocks = os.description.takeIf { it.isNotBlank() }?.let {
                    listOf("Descrição" to it)
                } ?: emptyList(),
            )

            y += 16f
            y = drawTotalBar(canvas, y, "PRAZO DE GARANTIA CONCEDIDO", warrantyTerm.uppercase(), emeraldColor)

            y += 16f
            y = drawKeyValueGridCard(
                canvas = canvas,
                top = y,
                title = "TERMOS E CONDIÇÕES DA GARANTIA",
                cells = emptyList(),
                textBlocks = listOf(
                    "Cobertura" to "Esta garantia cobre defeitos de execução relacionados ao serviço descrito acima durante o prazo estipulado, contado a partir da data de conclusão.",
                    "Exclusões" to "Não cobre mau uso, danos causados por terceiros, alterações elétricas ou hidráulicas não autorizadas, quedas de energia ou desgaste natural.",
                    "Como acionar" to "Para acionar a garantia, apresente este certificado ao prestador pelos canais de contato informados acima.",
                ),
            )

            if (y + 24f + 116f <= FOOTER_SAFE_Y) {
                y += 24f
                drawTwoColumnSignatures(canvas, y, profile, os)
            }

            drawFooter(canvas, profile, issuedDate, 1)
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

    private fun providerRows(profile: UserProfile): List<Pair<String, String>> = buildList {
        val companyOrOwner = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        add("Nome / Empresa" to companyOrOwner)
        val owner = profile.ownerName.trim()
        if (owner.isNotBlank() && !owner.equals(companyOrOwner.trim(), ignoreCase = true)) {
            add("Responsável / Instalador" to owner)
        }
        if (profile.trade.isNotBlank()) add("Especialidade" to profile.trade)
        if (profile.document.isNotBlank()) {
            add(BrazilUtils.documentLabel(profile.document) to BrazilUtils.formatDocument(profile.document))
        }
        if (profile.phone.isNotBlank()) {
            add("WhatsApp / Telefone" to BrazilUtils.formatPhone(profile.phone))
        }
        if (profile.address.isNotBlank()) {
            add("Endereço" to profile.address.trim())
        }
        if (profile.isPro && profile.pixKey.isNotBlank()) {
            val typeLabel = profile.pixKeyType.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            add("Chave Pix$typeLabel" to profile.pixKey.trim())
        }
    }

    private fun buildPhotoPairs(
        beforePhotos: List<String>,
        afterPhotos: List<String>,
    ): List<Pair<String?, String?>> {
        val count = max(beforePhotos.size, afterPhotos.size)
        return (0 until count).map { i ->
            beforePhotos.getOrNull(i) to afterPhotos.getOrNull(i)
        }
    }

    private fun drawBrandHeader(
        canvas: Canvas,
        profile: UserProfile,
        title: String,
        code: String,
        issuedDate: String,
    ): Float {
        val headerH = 104f
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerH, Paint().apply { color = navyColor })
        canvas.drawRect(0f, headerH - 4f, PAGE_WIDTH.toFloat(), headerH, Paint().apply { color = emeraldColor })

        var textStartX = MARGIN
        val logoPath = profile.logoPath
        if (profile.isPro && !logoPath.isNullOrBlank()) {
            decodeOrientedBitmap(logoPath, maxSide = 400)?.let { bmp ->
                val logoCard = RectF(MARGIN, 19f, MARGIN + 62f, 81f)
                val clipPath = Path().apply { addRoundRect(logoCard, 10f, 10f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(clipPath)
                canvas.drawColor(Color.WHITE)
                drawBitmapCenterCrop(canvas, bmp, logoCard)
                canvas.restore()
                canvas.drawRoundRect(
                    logoCard,
                    10f,
                    10f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(90, 255, 255, 255)
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    },
                )
                bmp.recycle()
                textStartX = MARGIN + 74f
            }
        }

        val rightBlockReserve = 190f
        val leftMaxW = (PAGE_WIDTH - MARGIN - rightBlockReserve) - textStartX
        val brandName = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tradePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 9.3f
        }
        val wrappedName = wrapText(brandName, namePaint, leftMaxW.coerceAtLeast(140f)).take(2)
        var leftY = if (wrappedName.size == 1) 42f else 34f
        wrappedName.forEach { line ->
            canvas.drawText(line, textStartX, leftY, namePaint)
            leftY += 19f
        }
        val owner = profile.ownerName.trim()
        val tradeText = profile.trade.ifBlank { "Prestador de Serviços" }
        val subtitle = if (owner.isNotBlank() && !owner.equals(brandName.trim(), ignoreCase = true)) {
            "$tradeText • $owner"
        } else tradeText
        canvas.drawText(ellipsizeText(subtitle, tradePaint, leftMaxW.coerceAtLeast(140f)), textStartX, leftY + 2f, tradePaint)
        if (profile.phone.isNotBlank()) {
            val formattedPhone = BrazilUtils.formatPhone(profile.phone)
            canvas.drawText(ellipsizeText("WhatsApp: $formattedPhone", tradePaint, leftMaxW.coerceAtLeast(140f)), textStartX, leftY + 15f, tradePaint)
        }

        // Right-aligned document title + pill code + date
        val docTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7F3D0")
            textSize = 8.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(title, PAGE_WIDTH - MARGIN, 34f, docTitlePaint)

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pillW = (codePaint.measureText(code) + 28f).coerceAtLeast(92f)
        val pillRect = RectF(PAGE_WIDTH - MARGIN - pillW, 43f, PAGE_WIDTH - MARGIN, 69f)
        canvas.drawRoundRect(pillRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldColor })
        canvas.drawText(code, pillRect.centerX(), pillRect.centerY() + 5f, codePaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 8.2f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Emitido em $issuedDate", PAGE_WIDTH - MARGIN, 84f, datePaint)

        return headerH + 18f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        title: String,
        code: String,
    ): Float {
        val h = 44f
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), h, Paint().apply { color = navyColor })
        canvas.drawRect(0f, h - 3f, PAGE_WIDTH.toFloat(), h, Paint().apply { color = emeraldColor })

        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(leftPaint).apply {
            color = Color.parseColor("#A7F3D0")
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(title, MARGIN, 26f, leftPaint)
        canvas.drawText(code, PAGE_WIDTH - MARGIN, 26f, rightPaint)
        return h + 18f
    }

    private fun drawTwoColumnParties(
        canvas: Canvas,
        top: Float,
        leftTitle: String,
        leftRows: List<Pair<String, String>>,
        rightTitle: String,
        rightRows: List<Pair<String, String>>,
    ): Float {
        val innerW = HALF_WIDTH - 24f
        val leftMeasured = measurePartyRowsHeight(leftRows, innerW)
        val rightMeasured = measurePartyRowsHeight(rightRows, innerW)
        val cardH = max(leftMeasured, rightMeasured).coerceAtLeast(88f)

        val leftRect = RectF(MARGIN, top, MARGIN + HALF_WIDTH, top + cardH)
        val rightRect = RectF(MARGIN + HALF_WIDTH + COLUMN_GAP, top, PAGE_WIDTH - MARGIN, top + cardH)

        drawPartyCard(canvas, leftRect, leftTitle, leftRows, navyColor)
        drawPartyCard(canvas, rightRect, rightTitle, rightRows, emeraldColor)

        return top + cardH
    }

    private fun measurePartyRowsHeight(rows: List<Pair<String, String>>, maxW: Float): Float {
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        var h = 34f // accent + title
        rows.forEach { (_, value) ->
            val lines = wrapText(value, valPaint, maxW)
            h += 10f + lines.size * 12.2f + 6f
        }
        return h + 6f
    }

    private fun drawPartyCard(
        canvas: Canvas,
        rect: RectF,
        title: String,
        rows: List<Pair<String, String>>,
        accentColor: Int,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 10f, 10f, bg)
        canvas.drawRoundRect(rect, 10f, 10f, stroke)

        // Subtle colored top accent bar clipped to card width
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(rect, 10f, 10f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(rect.left, rect.top, rect.right, rect.top + 4f, Paint().apply { color = accentColor })
        canvas.restore()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateLight
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9.4f
        }

        val x = rect.left + 12f
        val maxW = rect.width() - 24f
        canvas.drawText(title, x, rect.top + 20f, titlePaint)
        canvas.drawLine(x, rect.top + 25f, rect.right - 12f, rect.top + 25f, Paint().apply { color = borderLight; strokeWidth = 0.7f })

        var ly = rect.top + 38f
        rows.forEach { (label, value) ->
            canvas.drawText(label.uppercase(), x, ly, lblPaint)
            ly += 11f
            val lines = wrapText(value, valPaint, maxW)
            lines.forEach { line ->
                canvas.drawText(line, x, ly, valPaint)
                ly += 12.2f
            }
            ly += 5f
        }
    }

    private fun drawKeyValueGridCard(
        canvas: Canvas,
        top: Float,
        title: String,
        cells: List<Pair<String, String>>,
        textBlocks: List<Pair<String, String>>,
    ): Float {
        val innerPad = 14f
        val colW = (CONTENT_WIDTH - innerPad * 2f - COLUMN_GAP) / 2f
        val fullW = CONTENT_WIDTH - innerPad * 2f
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateLight
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val cellValPaint = Paint(valPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val cellRows = cells.chunked(2)
        var cardH = 34f // heading
        val rowHeights = cellRows.map { row ->
            val maxLines = row.maxOf { (_, v) -> wrapText(v, cellValPaint, colW).size }
            11f + maxLines * 12.5f + 8f
        }
        cardH += rowHeights.sum()

        if (cellRows.isNotEmpty() && textBlocks.isNotEmpty()) {
            cardH += 6f
        }

        val wrappedBlocks = textBlocks.map { (label, value) ->
            label to wrapText(value, valPaint, fullW)
        }
        wrappedBlocks.forEach { (_, lines) ->
            cardH += 11f + lines.size * 13f + 8f
        }
        cardH += 6f

        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + cardH)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceTint })
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        canvas.drawText(title, MARGIN + innerPad, top + 20f, titlePaint)
        canvas.drawLine(MARGIN + innerPad, top + 26f, PAGE_WIDTH - MARGIN - innerPad, top + 26f, Paint().apply {
            color = borderLight
            strokeWidth = 0.8f
        })

        var ly = top + 38f
        cellRows.forEachIndexed { idx, row ->
            row.forEachIndexed { colIdx, (label, value) ->
                val cx = MARGIN + innerPad + colIdx * (colW + COLUMN_GAP)
                canvas.drawText(label.uppercase(), cx, ly, lblPaint)
                val lines = wrapText(value, cellValPaint, colW)
                var cy = ly + 12f
                lines.forEach { line ->
                    canvas.drawText(line, cx, cy, cellValPaint)
                    cy += 12.5f
                }
            }
            ly += rowHeights[idx]
        }

        if (cellRows.isNotEmpty() && wrappedBlocks.isNotEmpty()) {
            canvas.drawLine(MARGIN + innerPad, ly - 4f, PAGE_WIDTH - MARGIN - innerPad, ly - 4f, Paint().apply {
                color = borderLight
                strokeWidth = 0.7f
            })
            ly += 6f
        }

        wrappedBlocks.forEach { (label, lines) ->
            canvas.drawText(label.uppercase(), MARGIN + innerPad, ly, lblPaint)
            ly += 12f
            lines.forEach { line ->
                canvas.drawText(line, MARGIN + innerPad, ly, valPaint)
                ly += 13f
            }
            ly += 6f
        }

        return top + cardH
    }

    private fun drawMaterialsTable(canvas: Canvas, top: Float, quote: Quote): Float {
        var y = drawSectionHeading(canvas, top, "MATERIAIS INCLUSOS")

        val tableLeft = MARGIN
        val tableRight = PAGE_WIDTH - MARGIN
        val colNameX = tableLeft + 10f
        val colQtyX = tableRight - 178f
        val colUnitX = tableRight - 96f
        val colSubX = tableRight - 10f
        val nameMaxW = (colQtyX - 42f) - colNameX

        val headerH = 24f
        val headerRect = RectF(tableLeft, y, tableRight, y + headerH)
        canvas.drawRoundRect(headerRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navySoft })

        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("ITEM / MATERIAL", colNameX, y + 15f, thPaint)
        canvas.drawText("QTD.", colQtyX, y + 15f, thRight)
        canvas.drawText("UNIT.", colUnitX, y + 15f, thRight)
        canvas.drawText("SUBTOTAL", colSubX, y + 15f, thRight)
        y += headerH

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateDark; textSize = 9.2f }
        val rowRight = Paint(rowPaint).apply { textAlign = Paint.Align.RIGHT }
        val rowBoldRight = Paint(rowRight).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

        quote.materialItems.forEachIndexed { idx, item ->
            val lines = wrapText(item.name, rowPaint, nameMaxW.coerceAtLeast(160f))
            val rowH = max(24f, lines.size * 12f + 10f)
            if (idx % 2 == 1) {
                canvas.drawRect(tableLeft, y, tableRight, y + rowH, Paint().apply { color = surfaceTint })
            }
            var ty = y + 15f
            lines.forEach { line ->
                canvas.drawText(line, colNameX, ty, rowPaint)
                ty += 12f
            }
            val qtyStr = if (item.quantity % 1.0 == 0.0) {
                "${item.quantity.toInt()} ${item.unit}"
            } else {
                "${String.format("%.2f", item.quantity).replace('.', ',')} ${item.unit}"
            }
            canvas.drawText(qtyStr, colQtyX, y + 15f, rowRight)
            canvas.drawText(BrazilUtils.formatCurrency(item.unitPrice), colUnitX, y + 15f, rowRight)
            canvas.drawText(BrazilUtils.formatCurrency(item.subtotal), colSubX, y + 15f, rowBoldRight)

            y += rowH
            canvas.drawLine(tableLeft, y, tableRight, y, Paint().apply { color = borderLight; strokeWidth = 0.7f })
        }

        return y
    }

    private fun drawFinancialSummary(
        canvas: Canvas,
        top: Float,
        title: String,
        rows: List<Pair<String, String>>,
        totalLabel: String,
        totalValue: String,
        highlightColor: Int = emeraldColor,
    ): Float {
        var y = top
        if (rows.isNotEmpty()) {
            y = drawSectionHeading(canvas, y, title)
            val cardH = rows.size * 24f + 8f
            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + cardH)
            canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderLight
                style = Paint.Style.STROKE
                strokeWidth = 1f
            })
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateMuted; textSize = 9.8f }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateDark
                textSize = 10f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            var ry = y + 4f
            rows.forEachIndexed { idx, (label, amount) ->
                canvas.drawText(label, MARGIN + 14f, ry + 15f, lblPaint)
                canvas.drawText(amount, PAGE_WIDTH - MARGIN - 14f, ry + 15f, valPaint)
                ry += 24f
                if (idx < rows.lastIndex) {
                    canvas.drawLine(MARGIN + 12f, ry, PAGE_WIDTH - MARGIN - 12f, ry, Paint().apply {
                        color = borderLight
                        strokeWidth = 0.6f
                    })
                }
            }
            y += cardH + 8f
        }
        return drawTotalBar(canvas, y, totalLabel, totalValue, highlightColor)
    }

    private fun drawTotalBar(
        canvas: Canvas,
        top: Float,
        label: String,
        amount: String,
        barColor: Int,
    ): Float {
        val h = 44f
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + h)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(label, MARGIN + 16f, top + 26f, labelPaint)
        canvas.drawText(amount, PAGE_WIDTH - MARGIN - 16f, top + 28f, valPaint)
        return top + h
    }

    private fun drawNoteBanner(canvas: Canvas, top: Float, text: String): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldDark; textSize = 8.8f }
        val lines = wrapText(text, paint, CONTENT_WIDTH - 28f)
        val h = lines.size * 12.5f + 18f
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + h)
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldSoft })
        var ly = top + 16f
        lines.forEach { line ->
            canvas.drawText(line, MARGIN + 14f, ly, paint)
            ly += 12.5f
        }
        return top + h
    }

    private fun drawSectionHeading(canvas: Canvas, top: Float, title: String): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        canvas.drawText(title, MARGIN, top + 11f, paint)
        canvas.drawLine(MARGIN, top + 16f, MARGIN + 42f, top + 16f, Paint().apply {
            color = emeraldColor
            strokeWidth = 2f
        })
        return top + 24f
    }

    private fun drawPhotoCard(
        canvas: Canvas,
        path: String,
        badgeLabel: String,
        badgeColor: Int,
        rect: RectF,
        index: Int,
    ) {
        val meta = FileStorageHelper.loadPhotoMetadata(path)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })

        // Image area preserving exact aspect ratio (fitCenter inside neutral frame)
        val captionAreaH = 28f
        val imgBgRect = RectF(rect.left + 6f, rect.top + 6f, rect.right - 6f, rect.bottom - captionAreaH)
        canvas.drawRoundRect(imgBgRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceTint })

        val bmp = decodeOrientedBitmap(path, maxSide = 900)
        if (bmp != null) {
            val innerImg = RectF(imgBgRect.left + 2f, imgBgRect.top + 2f, imgBgRect.right - 2f, imgBgRect.bottom - 2f)
            drawBitmapFitCenter(canvas, bmp, innerImg)
            bmp.recycle()
        }

        // Small corner tag (ANTES / DEPOIS)
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val tagW = tagPaint.measureText(badgeLabel) + 12f
        val tagRect = RectF(imgBgRect.left + 6f, imgBgRect.top + 6f, imgBgRect.left + 6f + tagW, imgBgRect.top + 20f)
        canvas.drawRoundRect(tagRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeColor })
        canvas.drawText(badgeLabel, tagRect.centerX(), tagRect.centerY() + 2.5f, tagPaint)

        // Caption line (saved photo name or fallback)
        val capTitle = meta?.name?.takeIf { it.isNotBlank() } ?: "$badgeLabel #$index"
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val capX = rect.left + 10f
        val capMaxW = rect.width() - 20f
        canvas.drawText(ellipsizeText(capTitle, capPaint, capMaxW), capX, rect.bottom - 14f, capPaint)
        meta?.timestamp?.takeIf { it.isNotBlank() }?.let { ts ->
            val tsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateLight
                textSize = 7f
            }
            canvas.drawText(ellipsizeText(ts, tsPaint, capMaxW), capX, rect.bottom - 5f, tsPaint)
        }
    }

    private fun drawTwoColumnSignatures(
        canvas: Canvas,
        top: Float,
        profile: UserProfile,
        os: WorkOrder,
    ): Float {
        var y = drawSectionHeading(canvas, top, "ASSINATURAS E ACEITE")
        val boxH = 92f
        val leftRect = RectF(MARGIN, y, MARGIN + HALF_WIDTH, y + boxH)
        val rightRect = RectF(MARGIN + HALF_WIDTH + COLUMN_GAP, y, PAGE_WIDTH - MARGIN, y + boxH)

        // Left: Provider signature box
        drawSignatureBoxFrame(canvas, leftRect)
        val lineY = leftRect.bottom - 24f
        canvas.drawLine(leftRect.left + 18f, lineY, leftRect.right - 18f, lineY, Paint().apply {
            color = slateMuted
            strokeWidth = 0.9f
        })
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateLight
            textSize = 7.4f
            textAlign = Paint.Align.CENTER
        }
        val provName = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        val provRole = if (profile.ownerName.isNotBlank() && !profile.ownerName.trim().equals(provName.trim(), ignoreCase = true)) {
            "${profile.ownerName.trim()} • Responsável Técnico"
        } else {
            "Responsável Técnico • Instalador"
        }
        canvas.drawText(ellipsizeText(provName, namePaint, leftRect.width() - 24f), leftRect.centerX(), leftRect.bottom - 12f, namePaint)
        canvas.drawText(ellipsizeText(provRole, rolePaint, leftRect.width() - 24f), leftRect.centerX(), leftRect.bottom - 3f, rolePaint)

        // Right: Client signature box (preserves signature aspect ratio!)
        drawSignatureBoxFrame(canvas, rightRect)
        val sigFile = os.signaturePath?.takeIf { it.isNotBlank() }?.let { File(it) }
        if (sigFile != null && sigFile.exists()) {
            decodeOrientedBitmap(sigFile.absolutePath, maxSide = 900)?.let { bmp ->
                val sigDest = RectF(rightRect.left + 14f, rightRect.top + 8f, rightRect.right - 14f, lineY - 4f)
                drawBitmapFitCenter(canvas, bmp, sigDest)
                bmp.recycle()
            }
        } else if (!os.signatureUnavailableReason.isNullOrBlank()) {
            val reasonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = slateMuted
                textSize = 7.8f
                textAlign = Paint.Align.CENTER
            }
            val lines = wrapText("Sem assinatura: ${os.signatureUnavailableReason}", reasonPaint, rightRect.width() - 24f).take(3)
            var ry = rightRect.top + 26f
            lines.forEach { line ->
                canvas.drawText(line, rightRect.centerX(), ry, reasonPaint)
                ry += 10.5f
            }
        }
        canvas.drawLine(rightRect.left + 18f, lineY, rightRect.right - 18f, lineY, Paint().apply {
            color = slateMuted
            strokeWidth = 0.9f
        })
        canvas.drawText(ellipsizeText(os.clientName.ifBlank { "Cliente" }, namePaint, rightRect.width() - 24f), rightRect.centerX(), rightRect.bottom - 12f, namePaint)
        canvas.drawText("Assinatura do Cliente", rightRect.centerX(), rightRect.bottom - 3f, rolePaint)

        return y + boxH
    }

    private fun drawSignatureBoxFrame(canvas: Canvas, rect: RectF) {
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderLight
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })
    }

    private fun drawFooter(canvas: Canvas, profile: UserProfile, issuedDate: String, pageNum: Int) {
        canvas.drawLine(MARGIN, PAGE_HEIGHT - 42f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 42f, Paint().apply {
            color = borderLight
            strokeWidth = 0.9f
        })
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateLight
            textSize = 8f
        }
        val rightPaint = Paint(leftPaint).apply { textAlign = Paint.Align.RIGHT }
        val issuerText = if (profile.isPro) {
            "Documento emitido por ${profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }}"
        } else {
            "Gerado com Lidaly • Plano Grátis"
        }
        canvas.drawText(issuerText, MARGIN, PAGE_HEIGHT - 25f, leftPaint)
        canvas.drawText("Emitido em $issuedDate  •  Pág. $pageNum", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 25f, rightPaint)
    }

    /** Draws [bmp] centered inside [bounds] keeping its exact natural aspect ratio (zero stretching). */
    private fun drawBitmapFitCenter(canvas: Canvas, bmp: Bitmap, bounds: RectF) {
        if (bmp.width <= 0 || bmp.height <= 0 || bounds.width() <= 0f || bounds.height() <= 0f) return
        val scale = min(bounds.width() / bmp.width.toFloat(), bounds.height() / bmp.height.toFloat())
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = bounds.left + (bounds.width() - drawW) / 2f
        val top = bounds.top + (bounds.height() - drawH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), bitmapPaint)
    }

    /** Draws [bmp] filling [bounds] edge-to-edge using center-crop without distorting aspect ratio. */
    private fun drawBitmapCenterCrop(canvas: Canvas, bmp: Bitmap, bounds: RectF) {
        if (bmp.width <= 0 || bmp.height <= 0 || bounds.width() <= 0f || bounds.height() <= 0f) return
        val bmpRatio = bmp.width.toFloat() / bmp.height.toFloat()
        val dstRatio = bounds.width() / bounds.height()
        val srcRect = if (bmpRatio > dstRatio) {
            val cropW = (bmp.height * dstRatio).toInt().coerceIn(1, bmp.width)
            val left = (bmp.width - cropW) / 2
            Rect(left, 0, left + cropW, bmp.height)
        } else {
            val cropH = (bmp.width / dstRatio).toInt().coerceIn(1, bmp.height)
            val top = (bmp.height - cropH) / 2
            Rect(0, top, bmp.width, top + cropH)
        }
        canvas.drawBitmap(bmp, srcRect, bounds, bitmapPaint)
    }

    /** Decodes image safely with downsampling and applies EXIF orientation so photos stay upright. */
    private fun decodeOrientedBitmap(path: String, maxSide: Int): Bitmap? {
        return try {
            val file = File(path)
            if (!file.exists()) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (max(opts.outWidth / sample, opts.outHeight / sample) > maxSide * 2) {
                sample *= 2
            }
            val raw = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return null
            val rotation = try {
                when (ExifInterface(file.absolutePath).getAttributeInt(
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
            if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val safeW = maxWidth.coerceAtLeast(40f)
        val result = mutableListOf<String>()
        text.split("\n").forEach { paragraph ->
            val words = paragraph.split(" ")
            var current = StringBuilder()
            words.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= safeW) {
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

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + "…"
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
