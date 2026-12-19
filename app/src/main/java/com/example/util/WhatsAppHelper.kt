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
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } }
        appendLine("Olá, ${quote.clientName}! Tudo bem?")
        appendLine()
        appendLine("Segue o seu orçamento profissional (${quote.displayCode}) de *$sender*:")
        appendLine()
        appendLine("🔧 *Serviço:* ${quote.serviceType}")
        if (quote.description.isNotBlank()) appendLine("📝 *Descrição:* ${quote.description}")
        if (quote.materials.isNotBlank()) appendLine("🧰 *Materiais:*\n${quote.materials}")
        if (quote.materialsTotal > 0) appendLine("📦 *Subtotal materiais:* ${BrazilUtils.formatCurrency(quote.materialsTotal)}")
        appendLine("👷 *Mão de obra:* ${BrazilUtils.formatCurrency(quote.laborValue)}")
        if (quote.travelFee > 0) appendLine("🚗 *Deslocamento:* ${BrazilUtils.formatCurrency(quote.travelFee)}")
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

    fun buildCompletionMessage(
        profile: UserProfile,
        os: WorkOrder,
        customIntro: String = "Seu serviço foi concluído com sucesso. Obrigado pela confiança.",
    ): String = buildString {
        val sender = profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } }
        appendLine(customIntro.ifBlank { "Seu serviço foi concluído com sucesso. Obrigado pela confiança." })
        appendLine()
        appendLine("📄 *${os.osNumber}* — ${os.serviceType}")
        appendLine("💰 *Valor:* ${BrazilUtils.formatCurrency(os.closedValue)}")
        appendLine("📅 *Finalizado em:* ${os.completedDate ?: BrazilUtils.currentDateBr()}")
        appendLine("— $sender")
    }
}
