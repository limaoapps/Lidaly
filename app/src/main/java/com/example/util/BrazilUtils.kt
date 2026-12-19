package com.example.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BrazilUtils {
    private val localeBr = Locale.Builder().setLanguage("pt").setRegion("BR").build()
    private val secureRandom = SecureRandom()

    fun onlyDigits(value: String): String = value.filter { it.isDigit() }

    /** Generates a unique 5-digit numeric PIN (10000..99999) for a quote approval session. */
    fun generateAccessCode(): String = (10000 + secureRandom.nextInt(90000)).toString()

    /** Computes lowercase SHA-256 hex digest for salted PIN binding ("token:pin"). */
    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Real Brazilian mod-11 CPF validator rejecting repeated digits and wrong check digits. */
    fun isValidCpf(rawCpf: String): Boolean {
        val digits = onlyDigits(rawCpf)
        if (digits.length != 11) return false
        if (digits.all { it == digits[0] }) return false

        val firstSum = (0..8).sumOf { idx -> digits[idx].digitToInt() * (10 - idx) }
        val firstCheck = ((firstSum * 10) % 11).let { if (it == 10) 0 else it }
        if (firstCheck != digits[9].digitToInt()) return false

        val secondSum = (0..9).sumOf { idx -> digits[idx].digitToInt() * (11 - idx) }
        val secondCheck = ((secondSum * 10) % 11).let { if (it == 10) 0 else it }
        return secondCheck == digits[10].digitToInt()
    }

    fun formatCpf(raw: String): String {
        val d = onlyDigits(raw).take(11)
        return buildString {
            d.forEachIndexed { index, c ->
                append(c)
                if (index == 2 && d.length > 3) append('.')
                if (index == 5 && d.length > 6) append('.')
                if (index == 8 && d.length > 9) append('-')
            }
        }
    }

    fun formatPhone(raw: String): String {
        val d = onlyDigits(raw).take(11)
        if (d.isEmpty()) return ""
        return buildString {
            append('(')
            d.forEachIndexed { index, c ->
                append(c)
                if (index == 1 && d.length > 2) append(") ")
                val dashAt = if (d.length > 10) 6 else 5
                if (index == dashAt && d.length > dashAt + 1) append('-')
            }
        }
    }

    fun formatCep(raw: String): String {
        val d = onlyDigits(raw).take(8)
        return buildString {
            d.forEachIndexed { index, c ->
                append(c)
                if (index == 4 && d.length > 5) append('-')
            }
        }
    }

    fun formatCurrency(value: Double): String =
        NumberFormat.getCurrencyInstance(localeBr).format(value)

    fun parseCurrency(raw: String): Double {
        val cleaned = raw
            .replace("R$", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isBlank()) return 0.0
        val normalized = if (cleaned.contains(',')) {
            cleaned.replace(".", "").replace(",", ".")
        } else {
            cleaned
        }
        return normalized.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    }

    fun currentYearMonth(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun currentDateBr(): String =
        SimpleDateFormat("dd/MM/yyyy", localeBr).format(Date())

    fun formatMonthLabel(yearMonth: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = parser.parse(yearMonth) ?: return yearMonth
            val formatted = SimpleDateFormat("MMMM 'de' yyyy", localeBr).format(date)
            formatted.replaceFirstChar { it.titlecase(localeBr) }
        } catch (_: Exception) {
            yearMonth
        }
    }

    fun formatOsNumber(sequence: Long): String =
        "OS #${sequence.toString().padStart(4, '0')}"

    /** Converts dd/MM/yyyy + HH:mm into a unique slotKey like 2026-12-19_0900. */
    fun buildSlotKey(dateBr: String, timeHm: String): String {
        val parts = dateBr.trim().split("/")
        val isoDate = if (parts.size == 3) {
            "${parts[2].padStart(4, '0')}-${parts[1].padStart(2, '0')}-${parts[0].padStart(2, '0')}"
        } else dateBr.replace("/", "-")
        val cleanTime = timeHm.trim().replace(":", "").padStart(4, '0')
        return "${isoDate}_${cleanTime}"
    }

    fun parseDateBr(dateBr: String): java.util.Calendar? {
        return try {
            val fmt = SimpleDateFormat("dd/MM/yyyy", localeBr).apply { isLenient = false }
            val date = fmt.parse(dateBr.trim()) ?: return null
            java.util.Calendar.getInstance(localeBr).apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    fun formatCalendarBr(cal: java.util.Calendar): String =
        SimpleDateFormat("dd/MM/yyyy", localeBr).format(cal.time)

    fun dayOfWeekShortLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        java.util.Calendar.MONDAY -> "Seg"
        java.util.Calendar.TUESDAY -> "Ter"
        java.util.Calendar.WEDNESDAY -> "Qua"
        java.util.Calendar.THURSDAY -> "Qui"
        java.util.Calendar.FRIDAY -> "Sex"
        java.util.Calendar.SATURDAY -> "Sáb"
        java.util.Calendar.SUNDAY -> "Dom"
        else -> ""
    }

    val warrantyOptions = listOf(
        "15 dias",
        "30 dias",
        "45 dias",
        "60 dias",
        "90 dias",
        "180 dias",
        "270 dias",
        "1 ano",
    )

    val commonServiceTypes = listOf(
        "Elétrica Residencial",
        "Hidráulica / Encanamento",
        "Pintura Interna / Externa",
        "Alvenaria / Pedreiro",
        "Ar-Condicionado",
        "Instalação / Manutenção",
        "Montagem de Móveis",
        "Serralheria / Solda",
        "Gesso / Drywall",
        "Outro Serviço",
    )

    val commonTrades = listOf(
        "Eletricista",
        "Encanador",
        "Pedreiro",
        "Pintor",
        "Técnico de Refrigeração",
        "Instalador",
        "Marido de Aluguel",
        "Montador",
        "Serralheiro",
        "Prestador de Serviços",
    )
}

/** VisualTransformation helper for masked Brazilian inputs (CPF, CEP, Phone). */
class MaskVisualTransformation(private val mask: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val out = StringBuilder()
        var digitIdx = 0
        for (ch in mask) {
            if (ch == '#') {
                if (digitIdx < digits.length) {
                    out.append(digits[digitIdx])
                    digitIdx++
                } else break
            } else {
                if (digitIdx < digits.length) out.append(ch)
            }
        }
        val transformed = out.toString()
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                var digitsSeen = 0
                var transformedIdx = 0
                while (transformedIdx < transformed.length && digitsSeen < offset) {
                    if (mask[transformedIdx] == '#') digitsSeen++
                    transformedIdx++
                }
                while (transformedIdx < mask.length && mask[transformedIdx] != '#' && transformedIdx < transformed.length) {
                    transformedIdx++
                }
                return transformedIdx.coerceIn(0, transformed.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                var digitsSeen = 0
                val bounded = offset.coerceIn(0, transformed.length)
                for (i in 0 until bounded) {
                    if (i < mask.length && mask[i] == '#') digitsSeen++
                }
                return digitsSeen.coerceIn(0, digits.length)
            }
        }
        return TransformedText(AnnotatedString(transformed), offsetMapping)
    }
}

val CpfVisualTransformation = MaskVisualTransformation("###.###.###-##")
val CepVisualTransformation = MaskVisualTransformation("#####-###")
val PhoneVisualTransformation = MaskVisualTransformation("(##) #####-####")
