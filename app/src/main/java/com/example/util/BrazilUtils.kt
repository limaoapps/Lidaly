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

    /** Real Brazilian mod-11 CNPJ validator rejecting repeated digits and wrong check digits. */
    fun isValidCnpj(rawCnpj: String): Boolean {
        val digits = onlyDigits(rawCnpj)
        if (digits.length != 14) return false
        if (digits.all { it == digits[0] }) return false

        val weights1 = intArrayOf(5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)
        val weights2 = intArrayOf(6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2)

        val sum1 = (0..11).sumOf { idx -> digits[idx].digitToInt() * weights1[idx] }
        val rem1 = sum1 % 11
        val check1 = if (rem1 < 2) 0 else 11 - rem1
        if (check1 != digits[12].digitToInt()) return false

        val sum2 = (0..12).sumOf { idx -> digits[idx].digitToInt() * weights2[idx] }
        val rem2 = sum2 % 11
        val check2 = if (rem2 < 2) 0 else 11 - rem2
        return check2 == digits[13].digitToInt()
    }

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(rawEmail: String): Boolean {
        val trimmed = rawEmail.trim()
        return trimmed.isNotEmpty() && emailRegex.matches(trimmed)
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

    fun formatCnpj(raw: String): String {
        val d = onlyDigits(raw).take(14)
        return buildString {
            d.forEachIndexed { index, c ->
                append(c)
                if (index == 1 && d.length > 2) append('.')
                if (index == 4 && d.length > 5) append('.')
                if (index == 7 && d.length > 8) append('/')
                if (index == 11 && d.length > 12) append('-')
            }
        }
    }

    /** Formats raw CPF (<=11 digits) or CNPJ (12-14 digits) using Brazilian punctuation. */
    fun formatDocument(raw: String): String {
        val d = onlyDigits(raw)
        if (d.isEmpty()) return raw.trim()
        return if (d.length > 11) formatCnpj(d) else formatCpf(d)
    }

    fun documentLabel(raw: String): String {
        val d = onlyDigits(raw)
        return when {
            d.length > 11 -> "CNPJ"
            d.length == 11 -> "CPF"
            else -> "CPF / CNPJ"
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

    fun startOfTodayCal(): java.util.Calendar =
        java.util.Calendar.getInstance(localeBr).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

    fun isDateBeforeToday(dateBr: String): Boolean {
        val parsed = parseDateBr(dateBr) ?: return true
        parsed.set(java.util.Calendar.HOUR_OF_DAY, 0)
        parsed.set(java.util.Calendar.MINUTE, 0)
        parsed.set(java.util.Calendar.SECOND, 0)
        parsed.set(java.util.Calendar.MILLISECOND, 0)
        return parsed.before(startOfTodayCal())
    }

    fun parseTimeToMinutes(timeHm: String): Int? {
        val parts = timeHm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val m = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return h * 60 + m
    }

    fun isTimePastToday(dateBr: String, timeHm: String): Boolean {
        val now = java.util.Calendar.getInstance(localeBr)
        val todayBr = formatCalendarBr(now)
        if (dateBr.trim() != todayBr) return false
        val slotMinutes = parseTimeToMinutes(timeHm) ?: return false
        val nowMinutes = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
        return slotMinutes <= nowMinutes
    }

    fun isDateTimeInPast(dateBr: String, timeHm: String): Boolean =
        isDateBeforeToday(dateBr) || isTimePastToday(dateBr, timeHm)

    fun isTodayWithoutFutureSlots(slots: List<String>): Boolean {
        val todayBr = currentDateBr()
        return slots.none { !isTimePastToday(todayBr, it) }
    }

    fun isWorkOrderScheduledOverdue(
        scheduledDate: String,
        scheduledTime: String?,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        val schedCal = parseDateBr(scheduledDate) ?: return false
        schedCal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        schedCal.set(java.util.Calendar.MINUTE, 0)
        schedCal.set(java.util.Calendar.SECOND, 0)
        schedCal.set(java.util.Calendar.MILLISECOND, 0)

        val nowCal = java.util.Calendar.getInstance(localeBr).apply { timeInMillis = nowMillis }
        val todayCal = (nowCal.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        if (schedCal.before(todayCal)) return true
        if (schedCal.get(java.util.Calendar.YEAR) == todayCal.get(java.util.Calendar.YEAR) &&
            schedCal.get(java.util.Calendar.DAY_OF_YEAR) == todayCal.get(java.util.Calendar.DAY_OF_YEAR)
        ) {
            val schedMinutes = scheduledTime?.let { parseTimeToMinutes(it) } ?: return false
            val nowMinutes = nowCal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowCal.get(java.util.Calendar.MINUTE)
            return nowMinutes > schedMinutes
        }
        return false
    }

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

    /** Formats photo corner stamp as "dd-MM-yyyy - Seg • HH:mm" using device local clock. */
    fun formatPhotoStamp(date: Date = Date()): String {
        val cal = java.util.Calendar.getInstance(localeBr).apply { time = date }
        val ddmmyyyy = SimpleDateFormat("dd-MM-yyyy", localeBr).format(date)
        val dow = dayOfWeekShortLabel(cal.get(java.util.Calendar.DAY_OF_WEEK))
        val hm = SimpleDateFormat("HH:mm", localeBr).format(date)
        return "$ddmmyyyy - $dow • $hm"
    }

    /** Converts Material 3 DatePicker UTC epoch millis to dd/MM/yyyy without timezone shift. */
    fun formatDatePickerMillisToBr(utcMillis: Long): String {
        val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val day = utc.get(java.util.Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val month = (utc.get(java.util.Calendar.MONTH) + 1).toString().padStart(2, '0')
        val year = utc.get(java.util.Calendar.YEAR).toString().padStart(4, '0')
        return "$day/$month/$year"
    }

    /** Converts dd/MM/yyyy into UTC midnight epoch millis for Material 3 DatePickerState. */
    fun parseDateBrToUtcMillis(dateBr: String): Long? {
        val local = parseDateBr(dateBr) ?: return null
        return java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                local.get(java.util.Calendar.YEAR),
                local.get(java.util.Calendar.MONTH),
                local.get(java.util.Calendar.DAY_OF_MONTH),
                0,
                0,
                0,
            )
        }.timeInMillis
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

    data class WarrantyCountdown(
        val totalDays: Int,
        val remainingDays: Int,
        val expiresDateBr: String,
    )

    fun parseWarrantyDays(warrantyTerm: String): Int {
        val lower = warrantyTerm.trim().lowercase(localeBr)
        val number = Regex("\\d+").find(lower)?.value?.toIntOrNull()
        return when {
            lower.contains("ano") -> (number ?: 1) * 365
            lower.contains("mês") || lower.contains("mes") -> (number ?: 1) * 30
            number != null && number > 0 -> number
            else -> 90
        }
    }

    fun computeWarrantyCountdown(issuedDateBr: String, warrantyTerm: String): WarrantyCountdown {
        val totalDays = parseWarrantyDays(warrantyTerm).coerceAtLeast(1)
        val issuedCal = (parseDateBr(issuedDateBr) ?: java.util.Calendar.getInstance(localeBr)).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayCal = java.util.Calendar.getInstance(localeBr).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val endCal = (issuedCal.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_YEAR, totalDays)
        }
        val dayMs = 86_400_000.0
        val elapsedDays = kotlin.math.round((todayCal.timeInMillis - issuedCal.timeInMillis) / dayMs)
            .toInt()
            .coerceAtLeast(0)
        val remainingDays = (totalDays - elapsedDays).coerceAtLeast(0)
        return WarrantyCountdown(
            totalDays = totalDays,
            remainingDays = remainingDays,
            expiresDateBr = formatCalendarBr(endCal),
        )
    }

    /** Returns days remaining until [expiresDateBr] (0 when expired or today). */
    fun computeRemainingDaysUntil(expiresDateBr: String): Int {
        val expCal = (parseDateBr(expiresDateBr) ?: return 0).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayCal = startOfTodayCal()
        val diffMs = expCal.timeInMillis - todayCal.timeInMillis
        if (diffMs <= 0L) return 0
        return kotlin.math.round(diffMs / 86_400_000.0).toInt().coerceAtLeast(0)
    }

    fun isDateAfterTodayOrToday(dateBr: String): Boolean {
        val cal = parseDateBr(dateBr) ?: return false
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return !cal.before(startOfTodayCal())
    }

    val commonServiceTypes = listOf(
        "Elétrica",
        "Hidráulica",
        "Pintura",
        "Mecânica",
        "Alvenaria",
        "Refrigeração",
        "Instalação",
        "Manutenção",
        "Montagem de Móveis",
        "Serralheria",
        "Vidraçaria",
        "Marcenaria",
        "Outros Serviços",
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

/** Dynamic VisualTransformation that switches between CPF and CNPJ masks automatically. */
class DynamicDocumentVisualTransformation : VisualTransformation {
    private val cpf = MaskVisualTransformation("###.###.###-##")
    private val cnpj = MaskVisualTransformation("##.###.###/####-##")
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text.filter(Char::isDigit).take(14)
        return if (digits.length > 11) cnpj.filter(AnnotatedString(digits))
        else cpf.filter(AnnotatedString(digits))
    }
}

/** Dynamic VisualTransformation supporting both 10-digit landline and 11-digit mobile BR phones. */
class DynamicPhoneVisualTransformation : VisualTransformation {
    private val landline = MaskVisualTransformation("(##) ####-####")
    private val mobile = MaskVisualTransformation("(##) #####-####")
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text.filter(Char::isDigit).take(11)
        return if (digits.length > 10) mobile.filter(AnnotatedString(digits))
        else landline.filter(AnnotatedString(digits))
    }
}

val CpfVisualTransformation = MaskVisualTransformation("###.###.###-##")
val CnpjVisualTransformation = MaskVisualTransformation("##.###.###/####-##")
val DocumentVisualTransformation = DynamicDocumentVisualTransformation()
val CepVisualTransformation = MaskVisualTransformation("#####-###")
val PhoneVisualTransformation = DynamicPhoneVisualTransformation()
