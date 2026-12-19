package com.example.data

import com.example.util.BrazilUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class AppRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth
    private val random = SecureRandom()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Você precisa estar conectado com o Google.")
    }

    private fun generatePublicToken(): String {
        val bytes = ByteArray(12)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun clientsCol(uid: String) = userDoc(uid).collection("clients")
    private fun catalogCol(uid: String) = userDoc(uid).collection("catalog")
    private fun techVisitsCol(uid: String) = userDoc(uid).collection("techVisits")
    private fun quotesCol(uid: String) = userDoc(uid).collection("quotes")
    private fun workOrdersCol(uid: String) = userDoc(uid).collection("workOrders")
    private fun appointmentsCol(uid: String) = userDoc(uid).collection("appointments")
    private fun scheduleConfigDoc(uid: String) = userDoc(uid).collection("scheduleConfig").document("default")
    private fun publicQuotesCol() = db.collection("publicQuotes")

    private fun <T> Flow<T>.logFirestoreErrors(operation: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    // ---- PROFILE ----

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.GET, path, userId)
        )
    }

    suspend fun ensureProfileExists(displayName: String?): Result<UserProfile> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val safeName = (displayName ?: "Profissional").take(120)
            val payload = mapOf(
                "userId" to uid,
                "businessName" to safeName,
                "ownerName" to safeName,
                "trade" to "Prestador de Serviços",
                "document" to "",
                "phone" to "",
                "plan" to PlanType.FREE.name,
                "nextOsNumber" to 1L,
                "nextQuoteNumber" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    businessName = safeName,
                    ownerName = safeName,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        businessName: String,
        ownerName: String,
        trade: String,
        document: String,
        phone: String,
        plan: PlanType,
        logoPath: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val payload = buildMap<String, Any> {
                put("businessName", businessName.trim().take(120))
                put("ownerName", ownerName.trim().take(120))
                put("trade", trade.trim().take(80))
                put("document", document.trim().take(20))
                put("phone", phone.trim().take(25))
                put("plan", plan.name)
                if (!logoPath.isNullOrBlank()) put("logoPath", logoPath.take(500))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- SCHEDULE CONFIG & APPOINTMENTS ----

    fun observeScheduleConfig(userId: String): Flow<ScheduleConfig> = flow {
        val path = "users/$userId/scheduleConfig/default"
        emitAll(
            scheduleConfigDoc(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) ScheduleConfig(userId = userId)
                    else snap.toObject(ScheduleConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: ScheduleConfig(userId = userId)
                }
                .logFirestoreErrors(OperationType.GET, path, userId)
        )
    }

    suspend fun saveScheduleConfig(config: ScheduleConfig): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scheduleConfig/default"
        return try {
            val uid = requireUserId()
            val ref = scheduleConfigDoc(uid)
            path = ref.path
            val safeWorkDays = config.workDays.distinct().filter { it in 1..7 }.ifEmpty { listOf(2, 3, 4, 5, 6, 7, 1) }
            val safeStart = config.startHour.coerceIn(0, 22)
            val safeEnd = config.endHour.coerceIn(safeStart + 1, 23)
            val safeInterval = if (config.slotIntervalMinutes in listOf(30, 60, 90, 120)) config.slotIntervalMinutes else 60
            val payload = mapOf(
                "userId" to uid,
                "workDays" to safeWorkDays,
                "startHour" to safeStart,
                "endHour" to safeEnd,
                "slotIntervalMinutes" to safeInterval,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAppointments(userId: String): Flow<List<Appointment>> = flow {
        val path = "users/$userId/appointments"
        emitAll(
            appointmentsCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Appointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.slotKey }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveAppointment(appointment: Appointment): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments"
        return try {
            val uid = requireUserId()
            val slotKey = BrazilUtils.buildSlotKey(appointment.scheduledDate, appointment.scheduledTime)
            val isNew = appointment.id.isBlank()
            val docId = if (isNew) slotKey else appointment.id
            val ref = appointmentsCol(uid).document(docId)
            path = ref.path

            val base = buildMap<String, Any> {
                put("slotKey", slotKey)
                put("clientId", appointment.clientId.take(128))
                put("clientName", appointment.clientName.trim().take(120))
                put("clientPhone", appointment.clientPhone.trim().take(25))
                put("clientAddress", appointment.clientAddress.trim().take(300))
                put("serviceType", appointment.serviceType.trim().take(120))
                put("scheduledDate", appointment.scheduledDate.trim().take(30))
                put("scheduledTime", appointment.scheduledTime.trim().take(15))
                if (!appointment.quoteId.isNullOrBlank()) put("quoteId", appointment.quoteId.take(128))
                if (!appointment.workOrderId.isNullOrBlank()) put("workOrderId", appointment.workOrderId.take(128))
                if (!appointment.osNumber.isNullOrBlank()) put("osNumber", appointment.osNumber.take(32))
                if (!appointment.notes.isNullOrBlank()) put("notes", appointment.notes.trim().take(1000))
                put("status", appointment.statusEnum.name)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (isNew) {
                db.runTransaction { tx ->
                    val existing = tx.get(ref)
                    if (existing.exists() && existing.getString("status") != AppointmentStatus.CANCELLED.name) {
                        throw IllegalStateException("Este horário (${appointment.scheduledDate} às ${appointment.scheduledTime}) já está reservado por outro cliente.")
                    }
                    tx.set(ref, base + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp()))
                }.await()
            } else {
                ref.update(base).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (appointment.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAppointment(appointmentId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments/$appointmentId"
        return try {
            val uid = requireUserId()
            val ref = appointmentsCol(uid).document(appointmentId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- CLIENTS ----

    fun observeClients(userId: String): Flow<List<Client>> = flow {
        val path = "users/$userId/clients"
        emitAll(
            clientsCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Client::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveClient(client: Client): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clients"
        return try {
            val uid = requireUserId()
            val cpfDigits = BrazilUtils.onlyDigits(client.cpf)
            if (cpfDigits.isNotEmpty()) {
                require(BrazilUtils.isValidCpf(cpfDigits)) { "CPF inválido. Confira os dígitos ou deixe em branco." }
            }
            val cepDigits = BrazilUtils.onlyDigits(client.cep)
            val isNew = client.id.isBlank()
            val ref = if (isNew) clientsCol(uid).document() else clientsCol(uid).document(client.id)
            path = ref.path

            val base = buildMap<String, Any> {
                put("fullName", client.fullName.trim().take(120))
                put("cpf", if (cpfDigits.isNotEmpty()) BrazilUtils.formatCpf(cpfDigits).take(14) else "")
                put("phone", BrazilUtils.formatPhone(client.phone).take(20))
                put("cep", if (cepDigits.isNotEmpty()) BrazilUtils.formatCep(cepDigits).take(10) else "")
                put("street", client.street.trim().take(160))
                put("number", client.number.trim().take(20))
                put("neighborhood", client.neighborhood.trim().take(100))
                put("city", client.city.trim().take(100))
                put("state", client.state.trim().uppercase().take(2))
                if (!client.notes.isNullOrBlank()) put("notes", client.notes.trim().take(1000))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (isNew) {
                ref.set(
                    base + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(base).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (client.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(clientId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clients/$clientId"
        return try {
            val uid = requireUserId()
            val ref = clientsCol(uid).document(clientId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- QUOTES & PUBLIC APPROVAL LINKS ----

    fun observeQuotes(userId: String): Flow<List<Quote>> = flow {
        val path = "users/$userId/quotes"
        emitAll(
            quotesCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Quote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.quoteNumber }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observePublicQuotesForOwner(userId: String): Flow<List<PublicQuote>> = flow {
        val path = "publicQuotes"
        emitAll(
            publicQuotesCol()
                .whereEqualTo("ownerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PublicQuote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun syncPublicQuoteSnapshot(
        profile: UserProfile,
        quote: Quote,
        scheduleConfig: ScheduleConfig,
        bookedSlots: List<String>,
    ): Result<Pair<String, String>> {
        var path = "publicQuotes"
        return try {
            val uid = requireUserId()
            val token = quote.publicToken?.takeIf { it.isNotBlank() } ?: generatePublicToken()
            val accessCode = quote.accessCode?.takeIf { it.matches(Regex("^\\d{5}$")) }
                ?: BrazilUtils.generateAccessCode()
            val accessCodeHash = BrazilUtils.sha256Hex("$token:$accessCode")
            val pubRef = publicQuotesCol().document(token)
            path = pubRef.path

            val payload = mapOf(
                "ownerUid" to uid,
                "quoteId" to quote.id,
                "quoteNumber" to quote.quoteNumber.coerceAtLeast(1L),
                "businessName" to profile.businessName.ifBlank { profile.ownerName.ifBlank { "Autônomo Pro" } }.take(120),
                "businessTrade" to profile.trade.take(80),
                "businessPhone" to profile.phone.take(25),
                "clientName" to quote.clientName.take(120),
                "serviceType" to quote.serviceType.take(100),
                "description" to quote.description.take(2000),
                "materials" to quote.materials.take(2000),
                "materialsTotal" to quote.materialsTotal.coerceAtLeast(0.0),
                "laborValue" to quote.laborValue.coerceAtLeast(0.0),
                "travelFee" to quote.travelFee.coerceAtLeast(0.0),
                "totalValue" to quote.totalValue.coerceAtLeast(0.0),
                "executionTerm" to quote.executionTerm.take(100),
                "warranty" to quote.warranty.take(100),
                "status" to quote.statusEnum.name,
                "workDays" to scheduleConfig.workDays.distinct().filter { it in 1..7 }.ifEmpty { listOf(2, 3, 4, 5, 6, 7, 1) },
                "startHour" to scheduleConfig.startHour.coerceIn(0, 22),
                "endHour" to scheduleConfig.endHour.coerceIn(scheduleConfig.startHour + 1, 23),
                "slotIntervalMinutes" to if (scheduleConfig.slotIntervalMinutes in listOf(30, 60, 90, 120)) scheduleConfig.slotIntervalMinutes else 60,
                "bookedSlots" to bookedSlots.take(200),
                "accessCodeHash" to accessCodeHash,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            pubRef.set(payload).await()

            val needsPrivateUpdate = quote.publicToken != token || quote.accessCode != accessCode
            if (needsPrivateUpdate && quote.id.isNotBlank()) {
                quotesCol(uid).document(quote.id).update(
                    mapOf(
                        "publicToken" to token,
                        "accessCode" to accessCode,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(token to accessCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToPublicQuote(
        token: String,
        approved: Boolean,
        accessCodeAttempt: String,
        scheduledDate: String? = null,
        scheduledTime: String? = null,
    ): Result<Unit> {
        val path = "publicQuotes/$token"
        return try {
            val cleanPin = accessCodeAttempt.trim()
            require(cleanPin.matches(Regex("^\\d{5}$"))) { "Digite a senha de 5 dígitos para confirmar." }
            val payload = if (approved) {
                mapOf(
                    "status" to QuoteStatus.APPROVED.name,
                    "scheduledDate" to (scheduledDate ?: "").trim(),
                    "scheduledTime" to (scheduledTime ?: "").trim(),
                    "accessCodeAttempt" to cleanPin,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf(
                    "status" to QuoteStatus.REJECTED.name,
                    "accessCodeAttempt" to cleanPin,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            publicQuotesCol().document(token).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQuote(
        quote: Quote,
        currentNextQuoteNumber: Long,
        profile: UserProfile? = null,
        scheduleConfig: ScheduleConfig = ScheduleConfig(),
        bookedSlots: List<String> = emptyList(),
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotes"
        return try {
            val uid = requireUserId()
            val isNew = quote.id.isBlank()
            val ref = if (isNew) quotesCol(uid).document() else quotesCol(uid).document(quote.id)
            path = ref.path
            val token = quote.publicToken?.takeIf { it.isNotBlank() } ?: generatePublicToken()
            val accessCode = quote.accessCode?.takeIf { it.matches(Regex("^\\d{5}$")) }
                ?: BrazilUtils.generateAccessCode()

            val safeItems = quote.materialItems.take(30)
            val materialsTotal = safeItems.sumOf { it.subtotal }.coerceAtLeast(0.0)
            val summaryText = if (safeItems.isNotEmpty()) {
                safeItems.joinToString("\n") { item ->
                    val qtyStr = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else String.format("%.2f", item.quantity)
                    "$qtyStr ${item.unit} ${item.name} (${BrazilUtils.formatCurrency(item.unitPrice)}/${item.unit} = ${BrazilUtils.formatCurrency(item.subtotal)})"
                }.take(2000)
            } else {
                quote.materials.trim().take(2000)
            }
            val effectiveMaterialsTotal = if (safeItems.isNotEmpty()) materialsTotal else quote.materialsTotal.coerceAtLeast(0.0)
            val total = (effectiveMaterialsTotal + quote.laborValue + quote.travelFee).coerceAtLeast(0.0)
            val serializedItems = safeItems.map { item ->
                mapOf(
                    "name" to item.name.trim().take(120),
                    "unit" to item.unit.trim().take(20),
                    "quantity" to item.quantity.coerceAtLeast(0.01),
                    "unitPrice" to item.unitPrice.coerceAtLeast(0.0),
                )
            }

            val base = mapOf<String, Any>(
                "clientId" to quote.clientId.take(128),
                "clientName" to quote.clientName.trim().take(120),
                "clientCpf" to quote.clientCpf.trim().take(18),
                "clientPhone" to quote.clientPhone.trim().take(25),
                "clientAddress" to quote.clientAddress.trim().take(300),
                "serviceType" to quote.serviceType.trim().take(100),
                "description" to quote.description.trim().take(2000),
                "materials" to summaryText,
                "materialsTotal" to effectiveMaterialsTotal,
                "materialItems" to serializedItems,
                "laborValue" to quote.laborValue.coerceAtLeast(0.0),
                "travelFee" to quote.travelFee.coerceAtLeast(0.0),
                "totalValue" to total,
                "executionTerm" to quote.executionTerm.trim().take(100),
                "warranty" to quote.warranty.trim().take(100),
                "publicToken" to token,
                "accessCode" to accessCode,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val seq = if (isNew) currentNextQuoteNumber.coerceAtLeast(1L) else quote.quoteNumber
            if (isNew) {
                val payload = base + mapOf(
                    "userId" to uid,
                    "quoteNumber" to seq,
                    "status" to QuoteStatus.PENDING.name,
                    "yearMonth" to quote.yearMonth.ifBlank { BrazilUtils.currentYearMonth() },
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                userDoc(uid).update(
                    mapOf(
                        "nextQuoteNumber" to (seq + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(base).await()
            }

            if (profile != null) {
                val savedQuote = quote.copy(
                    id = ref.id,
                    quoteNumber = seq,
                    materials = summaryText,
                    materialsTotal = effectiveMaterialsTotal,
                    totalValue = total,
                    publicToken = token,
                    accessCode = accessCode,
                )
                syncPublicQuoteSnapshot(profile, savedQuote, scheduleConfig, bookedSlots)
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (quote.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectQuote(quoteId: String, publicToken: String? = null): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotes/$quoteId"
        return try {
            val uid = requireUserId()
            val ref = quotesCol(uid).document(quoteId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to QuoteStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    publicQuotesCol().document(publicToken).update(
                        mapOf(
                            "status" to QuoteStatus.REJECTED.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Approves a quote, reserves the schedule slot (preventing double-booking), and generates OS. */
    suspend fun approveQuoteAndCreateOs(
        quote: Quote,
        currentNextOsNumber: Long,
        scheduledDate: String = BrazilUtils.currentDateBr(),
        scheduledTime: String = "",
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotes/${quote.id}"
        return try {
            val uid = requireUserId()
            require(quote.statusEnum == QuoteStatus.PENDING) { "Este orçamento já foi processado." }

            val seq = currentNextOsNumber.coerceAtLeast(1L)
            val osNumber = BrazilUtils.formatOsNumber(seq)
            val osRef = workOrdersCol(uid).document()
            val quoteRef = quotesCol(uid).document(quote.id)
            path = osRef.path

            val cleanDate = scheduledDate.trim()
            val cleanTime = scheduledTime.trim()
            val hasTime = cleanTime.isNotBlank()
            val slotKey = if (hasTime) BrazilUtils.buildSlotKey(cleanDate, cleanTime) else ""
            val apptRef = if (hasTime) appointmentsCol(uid).document(slotKey) else null

            val osPayload = buildMap<String, Any> {
                put("userId", uid)
                put("osNumber", osNumber)
                put("osSequence", seq)
                put("quoteId", quote.id)
                put("clientId", quote.clientId)
                put("clientName", quote.clientName)
                put("clientPhone", quote.clientPhone)
                put("clientAddress", quote.clientAddress)
                put("serviceType", quote.serviceType)
                put("description", quote.description)
                put("closedValue", quote.totalValue.coerceAtLeast(0.0))
                put("scheduledDate", cleanDate)
                if (hasTime) put("scheduledTime", cleanTime)
                put("yearMonth", BrazilUtils.currentYearMonth())
                put("status", WorkOrderStatus.SCHEDULED.name)
                put("paymentStatus", PaymentStatus.PENDING.name)
                put("beforePhotoPaths", emptyList<String>())
                put("afterPhotoPaths", emptyList<String>())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.runTransaction { tx ->
                if (apptRef != null) {
                    val existingAppt = tx.get(apptRef)
                    if (existingAppt.exists() && existingAppt.getString("status") != AppointmentStatus.CANCELLED.name) {
                        throw IllegalStateException("O horário $cleanDate às $cleanTime já está reservado por outro cliente.")
                    }
                    tx.set(
                        apptRef,
                        mapOf(
                            "userId" to uid,
                            "slotKey" to slotKey,
                            "clientId" to quote.clientId,
                            "clientName" to quote.clientName,
                            "clientPhone" to quote.clientPhone,
                            "clientAddress" to quote.clientAddress,
                            "serviceType" to quote.serviceType,
                            "scheduledDate" to cleanDate,
                            "scheduledTime" to cleanTime,
                            "quoteId" to quote.id,
                            "workOrderId" to osRef.id,
                            "osNumber" to osNumber,
                            "status" to AppointmentStatus.SCHEDULED.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                tx.set(osRef, osPayload)
                tx.update(
                    quoteRef,
                    buildMap {
                        put("status", QuoteStatus.APPROVED.name)
                        put("linkedOsId", osRef.id)
                        put("linkedOsNumber", osNumber)
                        if (cleanDate.isNotBlank()) put("scheduledDate", cleanDate)
                        if (hasTime) put("scheduledTime", cleanTime)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                )
                tx.update(
                    userDoc(uid),
                    mapOf(
                        "nextOsNumber" to (seq + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()

            quote.publicToken?.takeIf { it.isNotBlank() }?.let { token ->
                runCatching {
                    publicQuotesCol().document(token).update(
                        buildMap<String, Any> {
                            put("status", QuoteStatus.APPROVED.name)
                            if (cleanDate.isNotBlank()) put("scheduledDate", cleanDate)
                            if (hasTime) put("scheduledTime", cleanTime)
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                    ).await()
                }
            }

            Result.success(osRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuote(quoteId: String, publicToken: String? = null): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quotes/$quoteId"
        return try {
            val uid = requireUserId()
            val ref = quotesCol(uid).document(quoteId)
            path = ref.path
            ref.delete().await()
            if (!publicToken.isNullOrBlank()) {
                runCatching { publicQuotesCol().document(publicToken).delete().await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- WORK ORDERS (OS) ----

    fun observeWorkOrders(userId: String): Flow<List<WorkOrder>> = flow {
        val path = "users/$userId/workOrders"
        emitAll(
            workOrdersCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WorkOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.osSequence }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun updateWorkOrderProgress(
        workOrderId: String,
        status: WorkOrderStatus,
        scheduledDate: String,
        completedDate: String?,
        beforePhotoPaths: List<String>,
        afterPhotoPaths: List<String>,
        signaturePath: String?,
        signatureUnavailableReason: String?,
        finalNotes: String?,
        isAlreadyCompleted: Boolean,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            val cleanSig = signaturePath?.trim().orEmpty()
            val cleanReason = signatureUnavailableReason?.trim().orEmpty()
            if (status == WorkOrderStatus.COMPLETED && !isAlreadyCompleted) {
                require(cleanSig.isNotEmpty() || cleanReason.length >= 5) {
                    "Para concluir a OS, colete a assinatura do cliente ou informe o motivo (mín. 5 caracteres)."
                }
            }
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            val payload = if (isAlreadyCompleted) {
                buildMap<String, Any> {
                    put("afterPhotoPaths", afterPhotoPaths.take(6))
                    if (cleanSig.isNotEmpty()) {
                        put("signaturePath", cleanSig.take(500))
                        put("signatureUnavailableReason", "")
                    } else if (cleanReason.isNotEmpty()) {
                        put("signaturePath", "")
                        put("signatureUnavailableReason", cleanReason.take(500))
                    }
                    if (!finalNotes.isNullOrBlank()) put("finalNotes", finalNotes.trim().take(2000))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            } else {
                buildMap<String, Any> {
                    put("status", status.name)
                    put("scheduledDate", scheduledDate.trim().take(30))
                    if (!completedDate.isNullOrBlank()) put("completedDate", completedDate.trim().take(30))
                    put("beforePhotoPaths", beforePhotoPaths.take(6))
                    put("afterPhotoPaths", afterPhotoPaths.take(6))
                    if (cleanSig.isNotEmpty()) {
                        put("signaturePath", cleanSig.take(500))
                        put("signatureUnavailableReason", "")
                    } else {
                        put("signaturePath", "")
                        put("signatureUnavailableReason", cleanReason.take(500))
                    }
                    if (!finalNotes.isNullOrBlank()) put("finalNotes", finalNotes.trim().take(2000))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkOrderPayment(
        workOrderId: String,
        paymentStatus: PaymentStatus,
        paymentDate: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            require(paymentStatus == PaymentStatus.RECEIVED) {
                "Após marcado como recebido, o pagamento não pode voltar para pendente."
            }
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            val payload = buildMap<String, Any> {
                put("paymentStatus", PaymentStatus.RECEIVED.name)
                if (!paymentDate.isNullOrBlank()) put("paymentDate", paymentDate.trim().take(30))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkOrder(workOrderId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- CATALOG MATERIALS ----

    fun observeCatalog(userId: String): Flow<List<CatalogMaterial>> = flow {
        val path = "users/$userId/catalog"
        emitAll(
            catalogCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CatalogMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveCatalogItem(item: CatalogMaterial): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/catalog"
        return try {
            val uid = requireUserId()
            val isNew = item.id.isBlank()
            val ref = if (isNew) catalogCol(uid).document() else catalogCol(uid).document(item.id)
            path = ref.path
            val base = buildMap<String, Any> {
                put("name", item.name.trim().take(120))
                put("unit", item.unit.trim().ifBlank { "un" }.take(20))
                put("unitPrice", item.unitPrice.coerceAtLeast(0.0))
                if (!item.category.isNullOrBlank()) put("category", item.category.trim().take(60))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (isNew) {
                ref.set(base + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(base).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (item.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogItem(itemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/catalog/$itemId"
        return try {
            val uid = requireUserId()
            val ref = catalogCol(uid).document(itemId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- TECH VISITS ----

    fun observeTechVisits(userId: String): Flow<List<TechVisit>> = flow {
        val path = "users/$userId/techVisits"
        emitAll(
            techVisitsCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TechVisit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveTechVisit(visit: TechVisit): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/techVisits"
        return try {
            val uid = requireUserId()
            val isNew = visit.id.isBlank()
            val ref = if (isNew) techVisitsCol(uid).document() else techVisitsCol(uid).document(visit.id)
            path = ref.path
            val base = buildMap<String, Any> {
                put("clientId", visit.clientId.take(128))
                put("clientName", visit.clientName.trim().take(120))
                put("clientPhone", visit.clientPhone.trim().take(25))
                put("clientAddress", visit.clientAddress.trim().take(300))
                put("scheduledDate", visit.scheduledDate.trim().take(30))
                put("scheduledTime", visit.scheduledTime.trim().take(15))
                put("visitFee", visit.visitFee.coerceAtLeast(0.0))
                if (!visit.notes.isNullOrBlank()) put("notes", visit.notes.trim().take(2000))
                put("status", if (isNew) TechVisitStatus.SCHEDULED.name else visit.statusEnum.name)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (isNew) {
                ref.set(base + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(base).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (visit.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTechVisit(visitId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/techVisits/$visitId"
        return try {
            val uid = requireUserId()
            val ref = techVisitsCol(uid).document(visitId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
