package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.Quote
import com.example.data.UserProfile
import com.example.data.WorkOrder
import java.net.URLEncoder

object WhatsAppHelper {

    fun sendMessage(context: Context, rawPhone: String, message: String) {
        val digits = BrazilUtils.onlyDigits(rawPhone)
        val normalized = if (digits.startsWith("55")) digits else "55$digits"
        val encoded = URLEncoder.encode(message, "UTF-8")

        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized?text=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(Intent.createChooser(fallback, "Enviar mensagem").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(context, "Não foi possível abrir o WhatsApp.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun buildQuoteMessage(
        profile: UserProfile,
        quote: Quote,
        publicApprovalUrl: String? = null,
        accessCode: String? = quote.accessCode,
        showMaterialPrices: Boolean = true,
        showTravelFee: Boolean = true,
        showLaborValue: Boolean = true,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine("Olá, ${quote.clientName}! Tudo bem?")
        appendLine()
        appendLine("Segue o seu orçamento profissional (${quote.displayCode}) de *$sender*:")
        appendLine()
        appendLine("🔧 *Serviço:* ${quote.serviceType}")
        if (quote.description.isNotBlank()) appendLine("📝 *Descrição:* ${quote.description}")

        val materialsText = formatMaterialsList(quote, showMaterialPrices)
        if (materialsText.isNotBlank()) {
            appendLine("🧰 *Materiais:*\n$materialsText")
        }
        val laborCombined = quote.laborValue + quote.travelFee
        val showBreakdown = showLaborValue && (showMaterialPrices || quote.materialsTotal <= 0.0)
        if (showMaterialPrices && quote.materialsTotal > 0) {
            appendLine("📦 *Subtotal materiais:* ${BrazilUtils.formatCurrency(quote.materialsTotal)}")
        }
        if (showBreakdown && laborCombined > 0) {
            appendLine("👷 *Mão de obra:* ${BrazilUtils.formatCurrency(laborCombined)}")
        }
        appendLine("💰 *Valor total:* *${BrazilUtils.formatCurrency(quote.totalValue)}*")
        if (quote.executionTerm.isNotBlank()) appendLine("⏱️ *Prazo:* ${quote.executionTerm}")
        if (quote.warranty.isNotBlank()) appendLine("🛡️ *Garantia:* ${quote.warranty}")
        if (!publicApprovalUrl.isNullOrBlank()) {
            appendLine()
            appendLine("🔗 *Visualizar, aceitar/rejeitar e agendar data e hora:*")
            appendLine(publicApprovalUrl.trim())
            if (!accessCode.isNullOrBlank()) {
                appendLine("🔑 *Senha de acesso (5 dígitos):* *$accessCode*")
                appendLine("Ao abrir o link, digite esta senha exclusiva para ver o orçamento, aceitar ou rejeitar e escolher o dia e horário.")
            }
        } else {
            appendLine()
            appendLine("Podemos agendar? Responda esta mensagem para aprovar!")
        }
    }

    fun stripMaterialPrices(raw: String): String {
        return raw.lines()
            .map { line ->
                line.replace(Regex("\\s*\\([^)]*R\\$[^)]*\\)"), "")
                    .replace(Regex("\\s*[—–-]\\s*R\\$\\s*[\\d.,]+(?:/[\\wªº]+)?"), "")
                    .trimEnd()
            }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    fun formatMaterialsList(quote: Quote, showPrices: Boolean): String {
        if (quote.materialItems.isNotEmpty()) {
            return quote.materialItems.joinToString("\n") { item ->
                val qtyStr = if (item.quantity % 1.0 == 0.0) {
                    item.quantity.toInt().toString()
                } else {
                    String.format("%.2f", item.quantity).replace('.', ',')
                }
                if (showPrices) {
                    "• $qtyStr ${item.unit} ${item.name} — ${BrazilUtils.formatCurrency(item.subtotal)}"
                } else {
                    "• $qtyStr ${item.unit} ${item.name}"
                }
            }
        }
        if (quote.materials.isBlank()) return ""
        return if (showPrices) quote.materials else stripMaterialPrices(quote.materials)
    }

    fun extractChecklistMaterials(quote: Quote): List<String> {
        if (quote.materialItems.isNotEmpty()) {
            return quote.materialItems.map { item ->
                val qtyStr = if (item.quantity % 1.0 == 0.0) {
                    item.quantity.toInt().toString()
                } else {
                    String.format("%.2f", item.quantity).replace('.', ',')
                }
                "$qtyStr ${item.unit} ${item.name}"
            }
        }
        return stripMaterialPrices(quote.materials)
            .lines()
            .map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { it.isNotBlank() }
    }

    fun buildCompletionMessage(
        profile: UserProfile,
        os: WorkOrder,
        customIntro: String = "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine(customIntro.ifBlank { "Seu serviço foi concluído com sucesso. Obrigado pela confiança." })
        appendLine()
        appendLine("📄 *${os.osNumber}* — ${os.serviceType}")
        appendLine("💰 *Valor:* ${BrazilUtils.formatCurrency(os.closedValue)}")
        appendLine("📅 *Finalizado em:* ${os.completedDate ?: BrazilUtils.currentDateBr()}")
        if (profile.isPro && os.paymentEnum != com.example.data.PaymentStatus.RECEIVED && profile.pixKey.isNotBlank()) {
            val typeLabel = profile.pixKeyType.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            appendLine("💳 *Chave Pix$typeLabel:* ${profile.pixKey.trim()}")
        }
        appendLine("— $sender")
    }

    fun buildPaymentReminderMessage(
        profile: UserProfile,
        os: WorkOrder,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        val pending = os.remainingAmount.coerceAtLeast(0.0)
        appendLine("Olá, ${os.clientName}! Tudo bem?")
        appendLine()
        appendLine("Passando para lembrar do pagamento referente à *${os.osNumber}* (${os.serviceType}).")
        if (os.paymentEnum == com.example.data.PaymentStatus.PARTIAL) {
            appendLine("• Valor pago: ${BrazilUtils.formatCurrency(os.effectivePaidAmount)}")
            appendLine("• *Valor restante: ${BrazilUtils.formatCurrency(pending)}*")
        } else {
            appendLine("• *Valor em aberto: ${BrazilUtils.formatCurrency(pending)}*")
        }
        if (profile.isPro && profile.pixKey.isNotBlank()) {
            val typeLabel = profile.pixKeyType.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            appendLine()
            appendLine("💳 *Chave Pix$typeLabel:*")
            appendLine(profile.pixKey.trim())
        }
        appendLine()
        appendLine("Assim que realizar, pode me enviar o comprovante por aqui. Obrigado!")
        appendLine("— $sender")
    }

    fun buildQuoteFollowUpMessage(
        profile: UserProfile,
        quote: Quote,
        publicApprovalUrl: String? = null,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine("Olá, ${quote.clientName}! Tudo bem?")
        appendLine()
        appendLine("Passando para saber se conseguiu analisar o orçamento *${quote.displayCode}* (${quote.serviceType} — ${BrazilUtils.formatCurrency(quote.totalValue)}).")
        if (!publicApprovalUrl.isNullOrBlank()) {
            appendLine()
            appendLine("🔗 *Link para aprovar e escolher o melhor horário:*")
            appendLine(publicApprovalUrl.trim())
            quote.accessCode?.takeIf { it.isNotBlank() }?.let { pin ->
                appendLine("🔑 *Senha de acesso:* *$pin*")
            }
        }
        appendLine()
        appendLine("Fico à disposição para tirar dúvidas ou ajustar algo!")
        appendLine("— $sender")
    }

    fun buildMaintenanceReminderMessage(
        profile: UserProfile,
        os: WorkOrder,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine("Olá, ${os.clientName}! Tudo bem?")
        appendLine()
        appendLine("O retorno / manutenção preventiva do serviço *${os.serviceType}* (${os.osNumber}) está próximo (${os.nextMaintenanceDate ?: "em breve"}).")
        appendLine("Vamos agendar um horário para garantir que tudo continue funcionando perfeitamente?")
        appendLine("— $sender")
    }

    fun buildMaterialsListMessage(
        profile: UserProfile,
        quote: Quote,
        includePrices: Boolean = false,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine("Olá, ${quote.clientName}! Tudo bem?")
        appendLine()
        appendLine("Conforme solicitado, segue a *lista de materiais* referente ao orçamento *${quote.displayCode}* (${quote.serviceType}) de *$sender*:")
        appendLine()
        val materialsText = formatMaterialsList(quote, showPrices = includePrices)
        if (materialsText.isNotBlank()) {
            appendLine("🧰 *Lista de materiais:*")
            appendLine(materialsText)
        }
        if (includePrices && quote.materialsTotal > 0.0) {
            appendLine()
            appendLine("💰 *Total estimado de materiais:* *${BrazilUtils.formatCurrency(quote.materialsTotal)}*")
        }
        appendLine()
        appendLine("Qualquer dúvida sobre medidas, marcas ou quantidades na hora da compra, estou à disposição!")
        appendLine("— $sender")
    }

    fun buildTechnicianRescheduleMessage(
        profile: UserProfile,
        os: WorkOrder,
        publicApprovalUrl: String?,
        accessCode: String?,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine("Olá, ${os.clientName}! Tudo bem?")
        appendLine()
        appendLine("Peço desculpas, mas surgiu um imprevisto e não foi possível realizar o atendimento da *${os.osNumber}* (${os.serviceType}) no horário combinado.")
        if (!publicApprovalUrl.isNullOrBlank()) {
            appendLine()
            appendLine("Já deixei o agendamento liberado no mesmo link do seu orçamento para você escolher o melhor novo dia e horário:")
            appendLine(publicApprovalUrl.trim())
            if (!accessCode.isNullOrBlank()) {
                appendLine("🔑 *Mesma senha de acesso (5 dígitos):* *$accessCode*")
            }
        } else {
            appendLine()
            appendLine("Por favor, me informe aqui qual novo dia e horário ficam melhores para você.")
        }
        appendLine()
        appendLine("Agradeço a compreensão!")
        appendLine("— $sender")
    }

    fun buildAdvanceReceiptRejectedMessage(
        profile: UserProfile,
        os: WorkOrder,
        publicApprovalUrl: String?,
        accessCode: String?,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        appendLine("Olá, ${os.clientName}! Tudo bem?")
        appendLine()
        appendLine("Sobre o agendamento da *${os.osNumber}* (${os.serviceType}), não conseguimos confirmar o recebimento do sinal de *${BrazilUtils.formatCurrency(os.advancePaymentAmount)}* (${os.advancePaymentPercent}%) com o comprovante enviado.")
        if (!publicApprovalUrl.isNullOrBlank()) {
            appendLine()
            appendLine("Por favor, acesse novamente o link do seu orçamento para reenviar o comprovante válido:")
            appendLine(publicApprovalUrl.trim())
            if (!accessCode.isNullOrBlank()) {
                appendLine("🔑 *Senha de acesso (5 dígitos):* *$accessCode*")
            }
        } else {
            appendLine()
            appendLine("Por favor, envie um comprovante válido por aqui para confirmarmos o seu sinal.")
        }
        appendLine()
        appendLine("Qualquer dúvida estou à disposição!")
        appendLine("— $sender")
    }

    fun buildFinalReceiptRejectedMessage(
        profile: UserProfile,
        os: WorkOrder,
        publicApprovalUrl: String?,
        accessCode: String?,
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }
        val amount = os.finalPaymentAmount.takeIf { it > 0.0 } ?: os.remainingAmount
        appendLine("Olá, ${os.clientName}! Tudo bem?")
        appendLine()
        appendLine("Sobre a *${os.osNumber}* (${os.serviceType}), não conseguimos confirmar o recebimento do saldo restante de *${BrazilUtils.formatCurrency(amount)}* com o comprovante enviado.")
        if (!publicApprovalUrl.isNullOrBlank()) {
            appendLine()
            appendLine("Por favor, acesse novamente o link do seu serviço para reenviar o comprovante válido:")
            appendLine(publicApprovalUrl.trim())
            if (!accessCode.isNullOrBlank()) {
                appendLine("🔑 *Senha de acesso (5 dígitos):* *$accessCode*")
            }
        } else {
            appendLine()
            appendLine("Por favor, envie um comprovante válido por aqui para confirmarmos a quitação.")
        }
        appendLine()
        appendLine("Qualquer dúvida estou à disposição!")
        appendLine("— $sender")
    }
}
