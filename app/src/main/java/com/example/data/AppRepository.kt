package com.example.data

import android.util.Log
import com.example.util.BrazilUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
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
    private fun expensesCol(uid: String) = userDoc(uid).collection("expenses")
    private fun scheduleConfigDoc(uid: String) = userDoc(uid).collection("scheduleConfig").document("default")
    private fun publicQuotesCol() = db.collection("publicQuotes")
    private fun publicProfilesCol() = db.collection("publicProfiles")
    private fun publicQuoteRequestsCol() = db.collection("publicQuoteRequests")

    private fun generatePublicSlug(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val sb = StringBuilder("emp_")
        repeat(10) {
            sb.append(alphabet[random.nextInt(alphabet.length)])
        }
        return sb.toString()
    }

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
                "address" to "",
                "sectors" to emptyList<String>(),
                "onboardingCompleted" to false,
                "publicSlug" to generatePublicSlug(),
                "pixKey" to "",
                "pixKeyType" to "",
                "plan" to PlanType.FREE.name,
                "subscriptionEmail" to "",
                "subscriptionExpiresAt" to "",
                "trialUsed" to false,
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
        address: String,
        pixKey: String,
        pixKeyType: String,
        plan: PlanType,
        logoPath: String?,
        sectors: List<String>? = null,
        onboardingCompleted: Boolean? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeSectors = sectors?.map { it.trim().take(60) }?.filter { it.isNotBlank() }?.distinct()?.take(3)
            val payload = buildMap<String, Any> {
                put("businessName", businessName.trim().take(120))
                put("ownerName", ownerName.trim().take(120))
                put("trade", trade.trim().take(80))
                put("document", document.trim().take(20))
                put("phone", phone.trim().take(25))
                put("address", address.trim().take(300))
                if (safeSectors != null) put("sectors", safeSectors)
                if (onboardingCompleted != null) put("onboardingCompleted", onboardingCompleted)
                put("pixKey", pixKey.trim().take(140))
                put("pixKeyType", pixKeyType.trim().take(30))
                put("plan", plan.name)
                if (!logoPath.isNullOrBlank()) put("logoPath", logoPath.take(500))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            if (safeSectors != null) {
                syncBusinessSectorsOnPublicQuotes(uid, safeSectors)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        businessName: String,
        ownerName: String,
        phone: String,
        address: String,
        sectors: List<String>,
        logoPath: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeSectors = sectors.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(3)
            require(safeSectors.isNotEmpty()) { "Escolha pelo menos 1 setor de atuação." }
            val derivedTrade = safeSectors.joinToString(" • ").take(80)
            val payload = buildMap<String, Any> {
                put("businessName", businessName.trim().take(120))
                put("ownerName", ownerName.trim().take(120))
                put("trade", derivedTrade)
                put("phone", phone.trim().take(25))
                put("address", address.trim().take(300))
                put("sectors", safeSectors)
                put("onboardingCompleted", true)
                if (!logoPath.isNullOrBlank()) put("logoPath", logoPath.take(500))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            syncBusinessSectorsOnPublicQuotes(uid, safeSectors)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncBusinessSectorsOnPublicQuotes(uid: String, sectors: List<String>) {
        val pubSnap = runCatching {
            publicQuotesCol().whereEqualTo("ownerUid", uid).get().await()
        }.getOrNull() ?: return
        val safe = sectors.take(3)
        pubSnap.documents.forEach { doc ->
            runCatching {
                doc.reference.update(
                    mapOf(
                        "businessSectors" to safe,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }.onFailure {
                Log.w(TAG, "Falha ao sincronizar setores em publicQuotes/${doc.id}: ${it.message}")
            }
        }
    }

    suspend fun ensurePublicProfileSynced(profile: UserProfile): Result<String> {
        var path = "publicProfiles"
        return try {
            val uid = requireUserId()
            val slug = profile.publicSlug.trim().ifBlank {
                val created = generatePublicSlug()
                userDoc(uid).update(
                    mapOf(
                        "publicSlug" to created,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                created
            }
            val ref = publicProfilesCol().document(slug)
            path = ref.path
            val safeSectors = profile.sectors.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(3)
            val bizName = profile.businessName.trim().ifBlank { profile.ownerName.trim().ifBlank { "Lidaly" } }.take(120)
            val bizTrade = profile.trade.trim().ifBlank { safeSectors.joinToString(" • ") }.take(80)
            val payload = mapOf(
                "ownerUid" to uid,
                "businessName" to bizName,
                "businessTrade" to bizTrade,
                "businessPhone" to profile.phone.trim().take(25),
                "businessAddress" to profile.address.trim().take(300),
                "businessSectors" to safeSectors,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(slug)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePublicQuoteRequests(ownerUid: String): Flow<List<PublicQuoteRequest>> = flow {
        val path = "publicQuoteRequests"
        emitAll(
            publicQuoteRequestsCol()
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PublicQuoteRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, ownerUid)
        )
    }

    suspend fun fetchStandaloneQuoteRequestPhotos(requestId: String): Result<List<String>> {
        var path = "publicQuoteRequests/$requestId/photos"
        return try {
            requireUserId()
            val snap = publicQuoteRequestsCol()
                .document(requestId)
                .collection("photos")
                .get()
                .await()
            val urls = snap.documents
                .sortedBy { it.id.toIntOrNull() ?: 99 }
                .mapNotNull { it.getString("dataUrl") }
                .filter { it.startsWith("data:image/") }
            Result.success(urls)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun updateStandaloneQuoteRequestStatus(requestId: String, status: String): Result<Unit> {
        var path = "publicQuoteRequests/$requestId"
        return try {
            requireUserId()
            val safeStatus = when (status) {
                "APPROVED" -> "APPROVED"
                "REJECTED" -> "REJECTED"
                else -> "OPEN"
            }
            publicQuoteRequestsCol().document(requestId).update(
                mapOf(
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Deletes temporary photos in publicQuoteRequests/{requestId}/photos after local download or rejection. */
    suspend fun deleteStandaloneQuoteRequestPhotos(requestId: String): Result<Int> {
        val path = "publicQuoteRequests/$requestId/photos"
        return try {
            requireUserId()
            val snap = publicQuoteRequestsCol()
                .document(requestId)
                .collection("photos")
                .get()
                .await()
            if (snap.isEmpty) return Result.success(0)
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao limpar fotos em $path: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun updateSubscription(
        plan: PlanType,
        subscriptionEmail: String,
        subscriptionExpiresAt: String,
        trialUsed: Boolean,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val payload = mapOf(
                "plan" to plan.name,
                "subscriptionEmail" to subscriptionEmail.trim().take(160),
                "subscriptionExpiresAt" to subscriptionExpiresAt.trim().take(20),
                "trialUsed" to trialUsed,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all user-owned Firestore documents (private subcollections, public quotes
     * + their subcollections, public intake requests + photos, public profile, and user profile doc).
     * Subcollections of public documents are deleted before parent docs so security rules pass.
     */
    suspend fun deleteAllUserCloudData(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()

            suspend fun deleteDocsInBatches(refs: List<com.google.firebase.firestore.DocumentReference>) {
                refs.chunked(350).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }
            }

            // 1. Private subcollections under /users/{uid}
            val subCollections = listOf(
                clientsCol(uid),
                catalogCol(uid),
                techVisitsCol(uid),
                quotesCol(uid),
                workOrdersCol(uid),
                appointmentsCol(uid),
                expensesCol(uid),
                userDoc(uid).collection("scheduleConfig"),
            )
            subCollections.forEach { col ->
                path = col.path
                val snap = col.get().await()
                if (!snap.isEmpty) {
                    deleteDocsInBatches(snap.documents.map { it.reference })
                }
            }

            // 2. Public quote requests + their /photos subcollections
            path = publicQuoteRequestsCol().path
            val reqSnap = publicQuoteRequestsCol().whereEqualTo("ownerUid", uid).get().await()
            reqSnap.documents.forEach { reqDoc ->
                val photosSnap = reqDoc.reference.collection("photos").get().await()
                if (!photosSnap.isEmpty) {
                    deleteDocsInBatches(photosSnap.documents.map { it.reference })
                }
                reqDoc.reference.delete().await()
            }

            // 3. Public quotes + their subcollections (advanceReceipts, warrantyPhotos, quoteRequestPhotos)
            path = publicQuotesCol().path
            val pubQuotesSnap = publicQuotesCol().whereEqualTo("ownerUid", uid).get().await()
            pubQuotesSnap.documents.forEach { pubDoc ->
                listOf("advanceReceipts", "warrantyPhotos", "quoteRequestPhotos").forEach { subName ->
                    val subSnap = pubDoc.reference.collection(subName).get().await()
                    if (!subSnap.isEmpty) {
                        deleteDocsInBatches(subSnap.documents.map { it.reference })
                    }
                }
                pubDoc.reference.delete().await()
            }

            // 4. Public profile document(s)
            path = publicProfilesCol().path
            val pubProfileSnap = publicProfilesCol().whereEqualTo("ownerUid", uid).get().await()
            if (!pubProfileSnap.isEmpty) {
                deleteDocsInBatches(pubProfileSnap.documents.map { it.reference })
            }

            // 5. User root profile document
            val rootRef = userDoc(uid)
            path = rootRef.path
            rootRef.delete().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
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

            val cleanDate = appointment.scheduledDate.trim().take(30)
            val cleanTime = appointment.scheduledTime.trim().take(15)
            if (isNew && cleanDate.isNotBlank() && cleanTime.isNotBlank() && BrazilUtils.isDateTimeInPast(cleanDate, cleanTime)) {
                throw IllegalArgumentException("Não é possível agendar em data ou horário anterior ao atual.")
            }
            val newSlotLabel = if (cleanDate.isNotBlank() && cleanTime.isNotBlank()) "${cleanDate}_${cleanTime}" else ""
            val oldSnap = if (!isNew) ref.get().await() else null
            val oldDate = oldSnap?.getString("scheduledDate").orEmpty().trim()
            val oldTime = oldSnap?.getString("scheduledTime").orEmpty().trim()
            val oldSlotKey = oldSnap?.getString("slotKey").orEmpty()
            val oldSlotLabel = if (oldDate.isNotBlank() && oldTime.isNotBlank()) "${oldDate}_${oldTime}" else ""

            val base = buildMap<String, Any> {
                put("slotKey", slotKey)
                put("clientId", appointment.clientId.take(128))
                put("clientName", appointment.clientName.trim().take(120))
                put("clientPhone", appointment.clientPhone.trim().take(25))
                put("clientAddress", appointment.clientAddress.trim().take(300))
                put("serviceType", appointment.serviceType.trim().take(120))
                put("scheduledDate", cleanDate)
                put("scheduledTime", cleanTime)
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

            // Keep public quote links' bookedSlots in sync with schedule changes
            if (oldSlotLabel != newSlotLabel || appointment.statusEnum == AppointmentStatus.CANCELLED) {
                val keysToRemove = setOf(oldSlotKey, oldSlotLabel, if (appointment.statusEnum == AppointmentStatus.CANCELLED) slotKey else "", if (appointment.statusEnum == AppointmentStatus.CANCELLED) newSlotLabel else "")
                    .filter { it.isNotBlank() }
                    .toSet()
                val addLabel = if (appointment.statusEnum != AppointmentStatus.CANCELLED) newSlotLabel else ""
                updateBookedSlotsOnPublicQuotes(uid, removeEntries = keysToRemove, addEntry = addLabel)
            } else if (newSlotLabel.isNotBlank()) {
                updateBookedSlotsOnPublicQuotes(uid, removeEntries = emptySet(), addEntry = newSlotLabel)
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (appointment.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateBookedSlotsOnPublicQuotes(
        uid: String,
        removeEntries: Set<String>,
        addEntry: String = "",
        excludeToken: String? = null,
    ) {
        if (removeEntries.isEmpty() && addEntry.isBlank()) return
        val pubSnap = runCatching {
            publicQuotesCol().whereEqualTo("ownerUid", uid).get().await()
        }.onFailure {
            Log.w(TAG, "Falha ao listar publicQuotes para sincronizar horários: ${it.message}")
        }.getOrNull() ?: return

        pubSnap.documents.forEach { doc ->
            if (excludeToken != null && doc.id == excludeToken) return@forEach
            val existingBooked = (doc.get("bookedSlots") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val updated = existingBooked
                .filterNot { it in removeEntries }
                .toMutableList()
            if (addEntry.isNotBlank() && addEntry !in updated) {
                updated.add(addEntry)
            }
            if (updated != existingBooked) {
                runCatching {
                    doc.reference.update(
                        mapOf(
                            "bookedSlots" to updated.take(200),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao atualizar bookedSlots em publicQuotes/${doc.id}: ${it.message}")
                }
            }
        }
    }

    private suspend fun releaseSlotAndResetLinks(
        uid: String,
        slotKey: String,
        scheduledDate: String,
        scheduledTime: String,
        initialQuoteId: String?,
        initialWorkOrderId: String?,
        deleteUnworkedOs: Boolean,
    ): String? {
        var resolvedQuoteId = initialQuoteId?.takeIf { it.isNotBlank() }
        var resolvedWorkOrderId = initialWorkOrderId?.takeIf { it.isNotBlank() }
        var resolvedDate = scheduledDate.trim()
        var resolvedTime = scheduledTime.trim()

        // 1. Cross-resolve missing quoteId or workOrderId links
        if (resolvedQuoteId == null && resolvedWorkOrderId != null) {
            val osSnap = runCatching { workOrdersCol(uid).document(resolvedWorkOrderId).get().await() }.getOrNull()
            resolvedQuoteId = osSnap?.getString("quoteId")?.takeIf { it.isNotBlank() }
            if (resolvedDate.isBlank()) resolvedDate = osSnap?.getString("scheduledDate").orEmpty().trim()
            if (resolvedTime.isBlank()) resolvedTime = osSnap?.getString("scheduledTime").orEmpty().trim()
        }
        if (resolvedQuoteId == null && resolvedWorkOrderId != null) {
            val qMatch = runCatching {
                quotesCol(uid).whereEqualTo("linkedOsId", resolvedWorkOrderId).limit(1).get().await()
            }.getOrNull()
            resolvedQuoteId = qMatch?.documents?.firstOrNull()?.id
        }
        if (resolvedWorkOrderId == null && resolvedQuoteId != null) {
            val qSnap = runCatching { quotesCol(uid).document(resolvedQuoteId).get().await() }.getOrNull()
            resolvedWorkOrderId = qSnap?.getString("linkedOsId")?.takeIf { it.isNotBlank() }
            if (resolvedDate.isBlank()) resolvedDate = qSnap?.getString("scheduledDate").orEmpty().trim()
            if (resolvedTime.isBlank()) resolvedTime = qSnap?.getString("scheduledTime").orEmpty().trim()
        }

        val slotLabel = if (resolvedDate.isNotBlank() && resolvedTime.isNotBlank()) "${resolvedDate}_${resolvedTime}" else ""
        val builtKey = if (slotKey.isNotBlank()) slotKey else if (resolvedDate.isNotBlank() && resolvedTime.isNotBlank()) BrazilUtils.buildSlotKey(resolvedDate, resolvedTime) else ""
        val keysToRemove = setOf(slotKey, builtKey, slotLabel).filter { it.isNotBlank() }.toSet()

        // 2. Reset publicQuotes FIRST so MainViewModel auto-sync never sees (local=PENDING, public=APPROVED) and re-approves!
        val pubSnap = runCatching {
            publicQuotesCol().whereEqualTo("ownerUid", uid).get().await()
        }.onFailure {
            Log.w(TAG, "Falha ao buscar publicQuotes na liberação de horário: ${it.message}")
        }.getOrNull()

        pubSnap?.documents?.forEach { doc ->
            val docQuoteId = doc.getString("quoteId")
            val existingBooked = (doc.get("bookedSlots") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val updatedBooked = existingBooked.filterNot { it in keysToRemove }

            if (resolvedQuoteId != null && docQuoteId == resolvedQuoteId) {
                runCatching {
                    doc.reference.update(
                        mapOf(
                            "status" to QuoteStatus.PENDING.name,
                            "scheduledDate" to "",
                            "scheduledTime" to "",
                            "advancePaymentPercent" to 0,
                            "advancePaymentAmount" to 0.0,
                            "advancePaymentMethod" to "",
                            "advanceReceiptStatus" to "",
                            "advanceReceiptName" to "",
                            "advanceReceiptMime" to "",
                            "completedAtMillis" to 0L,
                            "paidAmount" to 0.0,
                            "paymentStatus" to PaymentStatus.PENDING.name,
                            "finalPaymentMethod" to "",
                            "finalPaymentAmount" to 0.0,
                            "finalReceiptStatus" to "",
                            "finalReceiptName" to "",
                            "finalReceiptMime" to "",
                            "bookedSlots" to updatedBooked.take(200),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao resetar publicQuotes/${doc.id} para PENDING: ${it.message}")
                }
            } else if (updatedBooked != existingBooked) {
                runCatching {
                    doc.reference.update(
                        mapOf(
                            "bookedSlots" to updatedBooked.take(200),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao liberar slot em publicQuotes/${doc.id}: ${it.message}")
                }
            }
        }

        // 3. Reset the private quote back to PENDING and clear schedule / OS links
        if (resolvedQuoteId != null) {
            runCatching {
                val qRef = quotesCol(uid).document(resolvedQuoteId)
                val qSnap = qRef.get().await()
                if (qSnap.exists()) {
                    val hasScheduleOrLink = qSnap.getString("status") == QuoteStatus.APPROVED.name ||
                        !qSnap.getString("linkedOsId").isNullOrBlank() ||
                        !qSnap.getString("linkedOsNumber").isNullOrBlank() ||
                        !qSnap.getString("scheduledDate").isNullOrBlank() ||
                        !qSnap.getString("scheduledTime").isNullOrBlank()
                    if (hasScheduleOrLink) {
                        qRef.update(
                            mapOf(
                                "status" to QuoteStatus.PENDING.name,
                                "linkedOsId" to "",
                                "linkedOsNumber" to "",
                                "scheduledDate" to "",
                                "scheduledTime" to "",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            }.onFailure {
                Log.w(TAG, "Falha ao resetar orçamento $resolvedQuoteId: ${it.message}")
            }
        }

        // 4. Clean up unworked OS (SCHEDULED or IN_PROGRESS with zero photos, signature, or payment)
        if (deleteUnworkedOs && resolvedWorkOrderId != null) {
            runCatching {
                val osRef = workOrdersCol(uid).document(resolvedWorkOrderId)
                val osSnap = osRef.get().await()
                if (osSnap.exists()) {
                    val osStatus = osSnap.getString("status")
                    val osPaid = osSnap.getDouble("paidAmount") ?: 0.0
                    val osPayStatus = osSnap.getString("paymentStatus")
                    val hasBefore = (osSnap.get("beforePhotoPaths") as? List<*>)?.isNotEmpty() == true
                    val hasAfter = (osSnap.get("afterPhotoPaths") as? List<*>)?.isNotEmpty() == true
                    val hasSig = !osSnap.getString("signaturePath").isNullOrBlank()
                    val isUnworked = (osStatus == WorkOrderStatus.SCHEDULED.name || osStatus == WorkOrderStatus.IN_PROGRESS.name) &&
                        osPaid <= 0.0 && osPayStatus == PaymentStatus.PENDING.name &&
                        !hasBefore && !hasAfter && !hasSig
                    if (isUnworked) {
                        osRef.delete().await()
                    }
                }
            }.onFailure {
                Log.w(TAG, "Falha ao limpar OS $resolvedWorkOrderId: ${it.message}")
            }
        }

        return resolvedQuoteId
    }

    suspend fun deleteAppointment(appointmentId: String): Result<String?> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/appointments/$appointmentId"
        return try {
            val uid = requireUserId()
            val ref = appointmentsCol(uid).document(appointmentId)
            path = ref.path

            val snap = ref.get().await()
            val slotKey = snap.getString("slotKey").orEmpty()
            val scheduledDate = snap.getString("scheduledDate").orEmpty()
            val scheduledTime = snap.getString("scheduledTime").orEmpty()
            val quoteId = snap.getString("quoteId")
            val workOrderId = snap.getString("workOrderId")

            ref.delete().await()

            val resolvedQuoteId = releaseSlotAndResetLinks(
                uid = uid,
                slotKey = slotKey,
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                initialQuoteId = quoteId,
                initialWorkOrderId = workOrderId,
                deleteUnworkedOs = true,
            )

            Result.success(resolvedQuoteId)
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
                        .sortedBy { it.displayName().lowercase() }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveClient(client: Client): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/clients"
        return try {
            val uid = requireUserId()
            val resolvedType = ClientType.fromRaw(client.clientType)
            val docDigits = BrazilUtils.onlyDigits(client.cpf)
            if (docDigits.isNotEmpty()) {
                if (resolvedType == ClientType.PJ) {
                    require(BrazilUtils.isValidCnpj(docDigits)) {
                        "CNPJ inválido. Confira os 14 dígitos ou deixe em branco."
                    }
                } else {
                    require(BrazilUtils.isValidCpf(docDigits)) {
                        "CPF inválido. Confira os 11 dígitos ou deixe em branco."
                    }
                }
            }
            val formattedDoc = when {
                docDigits.isEmpty() -> ""
                resolvedType == ClientType.PJ -> BrazilUtils.formatCnpj(docDigits).take(18)
                else -> BrazilUtils.formatCpf(docDigits).take(14)
            }
            val primaryPhoneDigits = BrazilUtils.onlyDigits(client.phone).take(11)
            val formattedPrimaryPhone = if (primaryPhoneDigits.isNotEmpty()) {
                BrazilUtils.formatPhone(primaryPhoneDigits).take(20)
            } else {
                client.phone.trim().take(20)
            }
            val secondaryPhoneDigits = BrazilUtils.onlyDigits(client.secondaryPhone).take(11)
            val formattedSecondaryPhone = if (secondaryPhoneDigits.isNotEmpty()) {
                BrazilUtils.formatPhone(secondaryPhoneDigits).take(20)
            } else {
                ""
            }
            val cepDigits = BrazilUtils.onlyDigits(client.cep)
            val isNew = client.id.isBlank()
            val ref = if (isNew) clientsCol(uid).document() else clientsCol(uid).document(client.id)
            path = ref.path

            val base = buildMap<String, Any> {
                put("clientType", resolvedType.name)
                put("fullName", client.fullName.trim().take(120))
                put("tradeName", if (resolvedType == ClientType.PJ) client.tradeName.trim().take(120) else "")
                put("cpf", formattedDoc)
                put("stateRegistration", if (resolvedType == ClientType.PJ) client.stateRegistration.trim().take(30) else "")
                put("contactPerson", if (resolvedType == ClientType.PJ) client.contactPerson.trim().take(120) else "")
                put("phone", formattedPrimaryPhone)
                put("secondaryPhone", formattedSecondaryPhone)
                put("cep", if (cepDigits.isNotEmpty()) BrazilUtils.formatCep(cepDigits).take(10) else "")
                put("street", client.street.trim().take(160))
                put("number", client.number.trim().take(20))
                put("neighborhood", client.neighborhood.trim().take(100))
                put("city", client.city.trim().take(100))
                put("state", client.state.trim().uppercase().take(2))
                put("email", client.email.trim().take(160))
                put("photoPath", client.photoPath?.trim().orEmpty().take(500))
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
        showMaterialPrices: Boolean = true,
        showTravelFee: Boolean = true,
        showLaborValue: Boolean = true,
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

            val publicMaterials = if (showMaterialPrices) {
                quote.materials.take(2000)
            } else {
                com.example.util.WhatsAppHelper.formatMaterialsList(quote, showPrices = false).take(2000)
            }

            val payload = mapOf(
                "ownerUid" to uid,
                "quoteId" to quote.id,
                "quoteNumber" to quote.quoteNumber.coerceAtLeast(1L),
                "businessName" to profile.businessName.ifBlank { profile.ownerName.ifBlank { "Lidaly" } }.take(120),
                "businessTrade" to profile.trade.take(80),
                "businessPhone" to profile.phone.take(25),
                "clientName" to quote.clientName.take(120),
                "serviceType" to quote.serviceType.take(100),
                "description" to quote.description.take(2000),
                "materials" to publicMaterials,
                "materialsTotal" to if (showMaterialPrices) quote.materialsTotal.coerceAtLeast(0.0) else 0.0,
                "laborValue" to quote.laborValue.coerceAtLeast(0.0),
                "travelFee" to if (showTravelFee) quote.travelFee.coerceAtLeast(0.0) else 0.0,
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
                "showMaterialPrices" to showMaterialPrices,
                "showTravelFee" to showTravelFee,
                "showLaborValue" to true,
                "businessPixKey" to profile.pixKey.trim().take(140),
                "businessPixKeyType" to profile.pixKeyType.trim().take(30),
                "businessSectors" to profile.sectors.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(3),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            pubRef.set(payload, SetOptions.merge()).await()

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
        showMaterialPrices: Boolean = true,
        showTravelFee: Boolean = true,
        showLaborValue: Boolean = true,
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
                "requestPhotoPaths" to quote.requestPhotoPaths.filter { it.isNotBlank() }.take(4),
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
                syncPublicQuoteSnapshot(
                    profile = profile,
                    quote = savedQuote,
                    scheduleConfig = scheduleConfig,
                    bookedSlots = bookedSlots,
                    showMaterialPrices = showMaterialPrices,
                    showTravelFee = showTravelFee,
                    showLaborValue = showLaborValue,
                )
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
        advancePaymentPercent: Int = 0,
        advancePaymentAmount: Double = 0.0,
        advancePaymentMethod: String = "",
        advanceReceiptStatus: String = "",
        paymentReceiptPath: String? = null,
        paymentReceiptName: String? = null,
        paymentReceiptMime: String? = null,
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
            val safeAdvPercent = advancePaymentPercent.coerceIn(0, 100)
            val safeAdvAmount = advancePaymentAmount.coerceIn(0.0, quote.totalValue.coerceAtLeast(0.0))
            val safeAdvMethod = advancePaymentMethod.trim().take(30)
            val safeAdvReceiptStatus = advanceReceiptStatus.trim().take(30)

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
                if (safeAdvPercent > 0 && safeAdvAmount > 0.0) {
                    put("advancePaymentPercent", safeAdvPercent)
                    put("advancePaymentAmount", safeAdvAmount)
                    if (safeAdvMethod.isNotBlank()) put("advancePaymentMethod", safeAdvMethod)
                    if (safeAdvReceiptStatus.isNotBlank()) put("advanceReceiptStatus", safeAdvReceiptStatus)
                }
                if (!paymentReceiptPath.isNullOrBlank()) put("paymentReceiptPath", paymentReceiptPath.trim().take(500))
                if (!paymentReceiptName.isNullOrBlank()) put("paymentReceiptName", paymentReceiptName.trim().take(160))
                if (!paymentReceiptMime.isNullOrBlank()) put("paymentReceiptMime", paymentReceiptMime.trim().take(100))
                put("serviceMode", WorkOrderServiceMode.PREVENTIVE.name)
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
                            put("workOrderStatus", WorkOrderStatus.SCHEDULED.name)
                            if (cleanDate.isNotBlank()) put("scheduledDate", cleanDate)
                            if (hasTime) put("scheduledTime", cleanTime)
                            put("updatedAt", FieldValue.serverTimestamp())
                        }
                    ).await()
                }
            }

            if (cleanDate.isNotBlank() && hasTime) {
                updateBookedSlotsOnPublicQuotes(
                    uid = uid,
                    removeEntries = emptySet(),
                    addEntry = "${cleanDate}_${cleanTime}",
                    excludeToken = quote.publicToken,
                )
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
        existingWarrantyExpiresAt: String? = null,
        existingCompletedDate: String? = null,
        existingCompletedAtMillis: Long = 0L,
        currentPaidAmount: Double = 0.0,
        currentPaymentStatus: String = PaymentStatus.PENDING.name,
        warrantyTerm: String = "",
        publicToken: String? = null,
        serviceMode: WorkOrderServiceMode = WorkOrderServiceMode.PREVENTIVE,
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

            val cleanExistingExpiry = existingWarrantyExpiresAt?.trim().orEmpty()
            val cleanExistingCompleted = existingCompletedDate?.trim().orEmpty()
            val effectiveCompletedDate = if (status == WorkOrderStatus.COMPLETED) {
                if (cleanExistingExpiry.isNotBlank() && cleanExistingCompleted.isNotBlank()) {
                    cleanExistingCompleted
                } else {
                    completedDate?.trim()?.takeIf { it.isNotBlank() } ?: BrazilUtils.currentDateBr()
                }
            } else {
                completedDate?.trim().orEmpty()
            }
            val effectiveCompletedAtMillis = if (status == WorkOrderStatus.COMPLETED) {
                if (existingCompletedAtMillis > 0L) existingCompletedAtMillis else System.currentTimeMillis()
            } else {
                0L
            }
            // NON-RENEWING WARRANTY: once computed on original completion, NEVER reset or extend warrantyExpiresAt
            val effectiveWarrantyExpiresAt = if (status == WorkOrderStatus.COMPLETED) {
                if (cleanExistingExpiry.isNotBlank()) {
                    cleanExistingExpiry
                } else {
                    BrazilUtils.computeWarrantyCountdown(
                        effectiveCompletedDate,
                        warrantyTerm.ifBlank { "90 dias" },
                    ).expiresDateBr
                }
            } else {
                cleanExistingExpiry
            }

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
                    if (effectiveCompletedDate.isNotBlank()) put("completedDate", effectiveCompletedDate.take(30))
                    if (effectiveCompletedAtMillis > 0L) put("completedAtMillis", effectiveCompletedAtMillis)
                    if (effectiveWarrantyExpiresAt.isNotBlank()) put("warrantyExpiresAt", effectiveWarrantyExpiresAt.take(30))
                    put("serviceMode", serviceMode.name)
                    put("beforePhotoPaths", beforePhotoPaths.take(6))
                    put("afterPhotoPaths", afterPhotoPaths.take(6))
                    if (cleanSig.isNotEmpty()) {
                        put("signaturePath", cleanSig.take(500))
                        put("signatureUnavailableReason", "")
                    } else {
                        put("signaturePath", "")
                        put("signatureUnavailableReason", cleanReason.take(500))
                    }
                    put("finalNotes", finalNotes?.trim().orEmpty().take(2000))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            }
            ref.update(payload).await()

            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    val pubPayload = buildMap<String, Any> {
                        put("workOrderStatus", status.name)
                        if (effectiveCompletedDate.isNotBlank()) put("completedDate", effectiveCompletedDate.take(30))
                        if (effectiveCompletedAtMillis > 0L) put("completedAtMillis", effectiveCompletedAtMillis)
                        if (effectiveWarrantyExpiresAt.isNotBlank()) put("warrantyExpiresAt", effectiveWarrantyExpiresAt.take(30))
                        if (status == WorkOrderStatus.COMPLETED) {
                            put("paidAmount", currentPaidAmount.coerceAtLeast(0.0))
                            put("paymentStatus", currentPaymentStatus.ifBlank { PaymentStatus.PENDING.name })
                        }
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    publicQuotesCol().document(publicToken).update(pubPayload).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao espelhar status da OS em publicQuotes/$publicToken: ${it.message}")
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

    /** Reopens a COMPLETED WorkOrder for warranty repair WITHOUT touching completedDate or warrantyExpiresAt. */
    suspend fun reopenWorkOrderForWarranty(
        os: WorkOrder,
        publicToken: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            val ref = workOrdersCol(uid).document(os.id)
            path = ref.path
            // Matches Firestore rule: COMPLETED -> ['SCHEDULED', 'IN_PROGRESS'] touching only ['status', 'updatedAt']
            ref.update(
                mapOf(
                    "status" to WorkOrderStatus.IN_PROGRESS.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    val pubUpdate = buildMap<String, Any> {
                        put("workOrderStatus", WorkOrderStatus.IN_PROGRESS.name)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    publicQuotesCol().document(publicToken).update(pubUpdate).await()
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

    /** Syncs a client-side reschedule from publicQuotes/{token} to the linked WorkOrder and Agenda appointments. */
    suspend fun syncClientReschedule(
        quote: Quote,
        os: WorkOrder,
        newDate: String,
        newTime: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            val cleanNewDate = newDate.trim()
            val cleanNewTime = newTime.trim()
            require(cleanNewDate.isNotBlank() && cleanNewTime.isNotBlank()) { "Data ou horário inválido." }

            val oldDate = os.scheduledDate.trim()
            val oldTime = os.scheduledTime.orEmpty().trim()
            val newSlotKey = BrazilUtils.buildSlotKey(cleanNewDate, cleanNewTime)
            val newApptRef = appointmentsCol(uid).document(newSlotKey)

            val existingNew = newApptRef.get().await()
            if (existingNew.exists() &&
                existingNew.getString("status") != AppointmentStatus.CANCELLED.name &&
                existingNew.getString("workOrderId") != os.id
            ) {
                throw IllegalStateException("O novo horário $cleanNewDate às $cleanNewTime já está ocupado.")
            }

            // Delete old appointment(s) linked to this OS
            val oldAppts = runCatching {
                appointmentsCol(uid).whereEqualTo("workOrderId", os.id).get().await()
            }.getOrNull()
            val removedSlotLabels = mutableSetOf<String>()
            if (oldDate.isNotBlank() && oldTime.isNotBlank()) {
                removedSlotLabels.add("${oldDate}_${oldTime}")
            }
            oldAppts?.documents?.forEach { doc ->
                val d = doc.getString("scheduledDate").orEmpty()
                val t = doc.getString("scheduledTime").orEmpty()
                if (d.isNotBlank() && t.isNotBlank()) removedSlotLabels.add("${d}_${t}")
                if (doc.id != newSlotKey) {
                    runCatching { doc.reference.delete().await() }
                }
            }

            // Book new slot
            newApptRef.set(
                mapOf(
                    "userId" to uid,
                    "slotKey" to newSlotKey,
                    "clientId" to os.clientId,
                    "clientName" to os.clientName,
                    "clientPhone" to os.clientPhone,
                    "clientAddress" to os.clientAddress,
                    "serviceType" to os.serviceType,
                    "scheduledDate" to cleanNewDate,
                    "scheduledTime" to cleanNewTime,
                    "quoteId" to quote.id,
                    "workOrderId" to os.id,
                    "osNumber" to os.osNumber,
                    "status" to AppointmentStatus.SCHEDULED.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Update WorkOrder date & time
            workOrdersCol(uid).document(os.id).update(
                mapOf(
                    "scheduledDate" to cleanNewDate,
                    "scheduledTime" to cleanNewTime,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Update bookedSlots across all publicQuotes owned by uid
            updateBookedSlotsOnPublicQuotes(
                uid = uid,
                removeEntries = removedSlotLabels,
                addEntry = "${cleanNewDate}_${cleanNewTime}",
                excludeToken = null,
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Releases the current OS schedule slot, resets OS status to SCHEDULED with empty date/time
     * (clearing overdue alerts while keeping the OS open), and unlocks rescheduling on the
     * existing public quote link while preserving its token and 5-digit PIN.
     */
    suspend fun releaseOsForClientReschedule(
        os: WorkOrder,
        linkedQuote: Quote?,
        profile: UserProfile,
        scheduleConfig: ScheduleConfig,
        bookedSlots: List<String>,
    ): Result<Pair<String, String>?> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            require(os.statusEnum != WorkOrderStatus.COMPLETED && os.statusEnum != WorkOrderStatus.CANCELLED) {
                "Não é possível liberar reagendamento de uma OS concluída ou cancelada."
            }

            // 1. Delete appointment(s) linked to this OS and collect slot keys to free
            val removedSlotLabels = mutableSetOf<String>()
            val oldDate = os.scheduledDate.trim()
            val oldTime = os.scheduledTime.orEmpty().trim()
            if (oldDate.isNotBlank() && oldTime.isNotBlank()) {
                removedSlotLabels.add("${oldDate}_${oldTime}")
                val fallbackSlotKey = BrazilUtils.buildSlotKey(oldDate, oldTime)
                runCatching {
                    val slotDoc = appointmentsCol(uid).document(fallbackSlotKey).get().await()
                    if (slotDoc.exists() && slotDoc.getString("workOrderId") == os.id) {
                        slotDoc.reference.delete().await()
                    }
                }
            }
            val linkedAppts = runCatching {
                appointmentsCol(uid).whereEqualTo("workOrderId", os.id).get().await()
            }.getOrNull()
            linkedAppts?.documents?.forEach { doc ->
                val d = doc.getString("scheduledDate").orEmpty().trim()
                val t = doc.getString("scheduledTime").orEmpty().trim()
                if (d.isNotBlank() && t.isNotBlank()) removedSlotLabels.add("${d}_${t}")
                runCatching { doc.reference.delete().await() }
            }

            // 2. Reset WorkOrder schedule while keeping it in SCHEDULED (pending client new slot)
            workOrdersCol(uid).document(os.id).update(
                mapOf(
                    "status" to WorkOrderStatus.SCHEDULED.name,
                    "scheduledDate" to "",
                    "scheduledTime" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // 3. Free the slot in bookedSlots across all publicQuotes
            val cleanedBookedSlots = bookedSlots.filterNot { it in removedSlotLabels }
            if (removedSlotLabels.isNotEmpty()) {
                updateBookedSlotsOnPublicQuotes(
                    uid = uid,
                    removeEntries = removedSlotLabels,
                    addEntry = "",
                    excludeToken = null,
                )
            }

            // 4. Preserve existing public link & 5-digit PIN and unlock rescheduling on it
            var tokenAndPin: Pair<String, String>? = null
            if (linkedQuote != null) {
                val existingToken = linkedQuote.publicToken?.takeIf { it.isNotBlank() }
                val existingPin = linkedQuote.accessCode?.takeIf { it.matches(Regex("^\\d{5}$")) }
                val (token, pin) = if (existingToken != null && existingPin != null) {
                    val pubDoc = runCatching { publicQuotesCol().document(existingToken).get().await() }.getOrNull()
                    if (pubDoc == null || !pubDoc.exists()) {
                        syncPublicQuoteSnapshot(
                            profile = profile,
                            quote = linkedQuote,
                            scheduleConfig = scheduleConfig,
                            bookedSlots = cleanedBookedSlots,
                        ).getOrThrow()
                    } else {
                        existingToken to existingPin
                    }
                } else {
                    syncPublicQuoteSnapshot(
                        profile = profile,
                        quote = linkedQuote,
                        scheduleConfig = scheduleConfig,
                        bookedSlots = cleanedBookedSlots,
                    ).getOrThrow()
                }
                path = "publicQuotes/$token"
                publicQuotesCol().document(token).update(
                    mapOf(
                        "workOrderStatus" to WorkOrderStatus.SCHEDULED.name,
                        "scheduledDate" to "",
                        "scheduledTime" to "",
                        "rescheduleUnlocked" to true,
                        "bookedSlots" to cleanedBookedSlots.take(200),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                tokenAndPin = token to pin
            }

            Result.success(tokenAndPin)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Backfills workOrderStatus, completedDate, and warrantyExpiresAt onto an existing publicQuote snapshot. */
    suspend fun syncPublicWorkOrderState(
        publicToken: String,
        os: WorkOrder,
        warrantyTerm: String,
    ): Result<Unit> {
        val path = "publicQuotes/$publicToken"
        return try {
            val issuedDate = os.completedDate?.takeIf { it.isNotBlank() } ?: os.scheduledDate
            val effectiveExpiry = when {
                !os.warrantyExpiresAt.isNullOrBlank() -> os.warrantyExpiresAt.trim()
                os.statusEnum == WorkOrderStatus.COMPLETED && issuedDate.isNotBlank() ->
                    BrazilUtils.computeWarrantyCountdown(issuedDate, warrantyTerm.ifBlank { "90 dias" }).expiresDateBr
                else -> ""
            }
            val payload = buildMap<String, Any> {
                put("workOrderStatus", os.status)
                if (os.statusEnum == WorkOrderStatus.COMPLETED && issuedDate.isNotBlank()) {
                    put("completedDate", issuedDate.take(30))
                }
                if (os.completedAtMillis > 0L) {
                    put("completedAtMillis", os.completedAtMillis)
                }
                if (effectiveExpiry.isNotBlank()) {
                    put("warrantyExpiresAt", effectiveExpiry.take(30))
                }
                put("paidAmount", os.effectivePaidAmount.coerceAtLeast(0.0))
                put("paymentStatus", os.paymentStatus.ifBlank { PaymentStatus.PENDING.name })
                put("updatedAt", FieldValue.serverTimestamp())
            }
            publicQuotesCol().document(publicToken).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Loads up to 4 base64 JPEG data URLs submitted by the client for a warranty claim. */
    suspend fun fetchWarrantyClaimPhotos(token: String): Result<List<String>> {
        val path = "publicQuotes/$token/warrantyPhotos"
        return try {
            val snap = publicQuotesCol()
                .document(token)
                .collection("warrantyPhotos")
                .get()
                .await()
            val urls = snap.documents
                .sortedBy { it.id.toIntOrNull() ?: 99 }
                .mapNotNull { it.getString("dataUrl")?.takeIf { u -> u.startsWith("data:image/") } }
            Result.success(urls)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /** Updates the status of a client warranty claim (IN_PROGRESS or RESOLVED). */
    suspend fun updateWarrantyClaimStatus(token: String, status: String): Result<Unit> {
        val path = "publicQuotes/$token"
        return try {
            publicQuotesCol().document(token).update(
                mapOf(
                    "warrantyClaimStatus" to status.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Loads up to 4 base64 JPEG data URLs submitted by the client for a new quote request. */
    suspend fun fetchQuoteRequestPhotos(token: String): Result<List<String>> {
        val path = "publicQuotes/$token/quoteRequestPhotos"
        return try {
            val snap = publicQuotesCol()
                .document(token)
                .collection("quoteRequestPhotos")
                .get()
                .await()
            val urls = snap.documents
                .sortedBy { it.id.toIntOrNull() ?: 99 }
                .mapNotNull { it.getString("dataUrl")?.takeIf { u -> u.startsWith("data:image/") } }
            Result.success(urls)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /** Updates the status of a client-submitted quote request (APPROVED or REJECTED). */
    suspend fun updateQuoteRequestStatus(token: String, status: String): Result<Unit> {
        val path = "publicQuotes/$token"
        return try {
            publicQuotesCol().document(token).update(
                mapOf(
                    "quoteRequestStatus" to status.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /** Deletes temporary photos in publicQuotes/{token}/quoteRequestPhotos after local download or rejection. */
    suspend fun deleteQuoteRequestPhotos(token: String): Result<Int> {
        val path = "publicQuotes/$token/quoteRequestPhotos"
        return try {
            requireUserId()
            val snap = publicQuotesCol()
                .document(token)
                .collection("quoteRequestPhotos")
                .get()
                .await()
            if (snap.isEmpty) return Result.success(0)
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao limpar fotos em $path: ${e.message}")
            Result.failure(e)
        }
    }

    /** Deletes temporary photos in publicQuotes/{token}/warrantyPhotos after claim resolution. */
    suspend fun deleteWarrantyClaimPhotos(token: String): Result<Int> {
        val path = "publicQuotes/$token/warrantyPhotos"
        return try {
            requireUserId()
            val snap = publicQuotesCol()
                .document(token)
                .collection("warrantyPhotos")
                .get()
                .await()
            if (snap.isEmpty) return Result.success(0)
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao limpar fotos em $path: ${e.message}")
            Result.failure(e)
        }
    }

    /** Deletes a temporary client-uploaded receipt from publicQuotes/{token}/advanceReceipts/{receiptId}. */
    suspend fun deleteAdvanceReceipt(token: String, receiptId: String = "receipt"): Result<Boolean> {
        val path = "publicQuotes/$token/advanceReceipts/$receiptId"
        return try {
            requireUserId()
            val ref = publicQuotesCol()
                .document(token)
                .collection("advanceReceipts")
                .document(receiptId)
            val exists = ref.get().await().exists()
            if (!exists) return Result.success(false)
            ref.delete().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao limpar comprovante em $path: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun registerWorkOrderPayment(
        os: WorkOrder,
        amountPaidNow: Double,
        paymentDate: String,
        publicToken: String? = null,
    ): Result<PaymentStatus> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            require(os.statusEnum == WorkOrderStatus.COMPLETED) {
                "O pagamento só pode ser registrado após a conclusão da OS."
            }
            require(os.paymentEnum != PaymentStatus.RECEIVED) {
                "Esta OS já está quitada e não pode ser alterada."
            }
            require(amountPaidNow > 0.0) {
                "Informe um valor pago maior que zero."
            }
            val total = os.closedValue.coerceAtLeast(0.0)
            val newPaid = (os.effectivePaidAmount + amountPaidNow).coerceAtMost(total)
            val newStatus = if (total - newPaid <= 0.01) PaymentStatus.RECEIVED else PaymentStatus.PARTIAL
            val finalPaid = if (newStatus == PaymentStatus.RECEIVED) total else newPaid

            val ref = workOrdersCol(uid).document(os.id)
            path = ref.path
            val markFinalConfirmed = newStatus == PaymentStatus.RECEIVED &&
                (os.finalPaymentAmount > 0.0 || os.finalReceiptStatus.isNotBlank())
            val payload = buildMap<String, Any> {
                put("paymentStatus", newStatus.name)
                put("paidAmount", finalPaid)
                put("paymentDate", paymentDate.trim().take(30))
                if (markFinalConfirmed) put("finalReceiptStatus", AdvanceReceiptStatus.CONFIRMED.name)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    val pubUpdate = buildMap<String, Any> {
                        put("paidAmount", finalPaid)
                        put("paymentStatus", newStatus.name)
                        if (markFinalConfirmed) put("finalReceiptStatus", AdvanceReceiptStatus.CONFIRMED.name)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    publicQuotesCol().document(publicToken).update(pubUpdate).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao espelhar pagamento em publicQuotes/$publicToken: ${it.message}")
                }
            }
            Result.success(newStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    data class AdvanceReceiptData(
        val dataUrl: String,
        val fileName: String,
        val mimeType: String,
    )

    /** Loads the client-uploaded receipt (advance "receipt" or remaining balance "final_receipt") from publicQuotes/{token}/advanceReceipts/{receiptId}. */
    suspend fun fetchAdvanceReceipt(token: String, receiptId: String = "receipt"): Result<AdvanceReceiptData?> {
        val path = "publicQuotes/$token/advanceReceipts/$receiptId"
        return try {
            val snap = publicQuotesCol()
                .document(token)
                .collection("advanceReceipts")
                .document(receiptId)
                .get()
                .await()
            if (!snap.exists()) return Result.success(null)
            val dataUrl = snap.getString("dataUrl").orEmpty()
            if (!dataUrl.startsWith("data:")) return Result.success(null)
            val fileName = snap.getString("fileName").orEmpty().ifBlank { "comprovante" }
            val mimeType = snap.getString("mimeType").orEmpty()
            Result.success(AdvanceReceiptData(dataUrl = dataUrl, fileName = fileName, mimeType = mimeType))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun confirmWorkOrderAdvancePayment(
        os: WorkOrder,
        publicToken: String?,
        paymentDate: String = BrazilUtils.currentDateBr(),
    ): Result<PaymentStatus> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            require(os.statusEnum != WorkOrderStatus.CANCELLED) {
                "Não é possível confirmar sinal em uma OS cancelada."
            }
            require(os.advancePaymentAmount > 0.0) {
                "Esta OS não possui adiantamento informado."
            }
            require(os.advanceReceiptEnum != AdvanceReceiptStatus.CONFIRMED) {
                "Este sinal já foi conferido e confirmado."
            }
            val total = os.closedValue.coerceAtLeast(0.0)
            val targetPaid = if (os.effectivePaidAmount <= 0.01) {
                os.advancePaymentAmount
            } else {
                os.effectivePaidAmount + os.advancePaymentAmount
            }.coerceAtMost(total)
            val newStatus = if (total - targetPaid <= 0.01) PaymentStatus.RECEIVED else PaymentStatus.PARTIAL
            val finalPaid = if (newStatus == PaymentStatus.RECEIVED) total else targetPaid

            val ref = workOrdersCol(uid).document(os.id)
            path = ref.path
            ref.update(
                mapOf(
                    "paymentStatus" to newStatus.name,
                    "paidAmount" to finalPaid,
                    "paymentDate" to paymentDate.trim().take(30),
                    "advanceReceiptStatus" to AdvanceReceiptStatus.CONFIRMED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    publicQuotesCol().document(publicToken).update(
                        mapOf(
                            "paidAmount" to finalPaid,
                            "paymentStatus" to newStatus.name,
                            "advanceReceiptStatus" to AdvanceReceiptStatus.CONFIRMED.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao espelhar confirmação do sinal em publicQuotes/$publicToken: ${it.message}")
                }
            }
            Result.success(newStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectWorkOrderAdvanceReceipt(
        os: WorkOrder,
        publicToken: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            require(os.statusEnum != WorkOrderStatus.CANCELLED) {
                "Não é possível recusar comprovante em uma OS cancelada."
            }
            val ref = workOrdersCol(uid).document(os.id)
            path = ref.path
            ref.update(
                mapOf(
                    "advanceReceiptStatus" to AdvanceReceiptStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    publicQuotesCol().document(publicToken).update(
                        mapOf(
                            "advanceReceiptStatus" to AdvanceReceiptStatus.REJECTED.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao espelhar recusa do comprovante em publicQuotes/$publicToken: ${it.message}")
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

    suspend fun attachSyncedAdvanceReceipt(
        workOrderId: String,
        receiptPath: String,
        receiptName: String,
        receiptMime: String,
        preserveStatus: AdvanceReceiptStatus? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            val payload = buildMap<String, Any> {
                if (preserveStatus != null) {
                    put("advanceReceiptStatus", preserveStatus.name)
                } else {
                    put("advanceReceiptStatus", AdvanceReceiptStatus.PENDING_REVIEW.name)
                }
                put("paymentReceiptPath", receiptPath.trim().take(500))
                put("paymentReceiptName", receiptName.trim().take(160))
                put("paymentReceiptMime", receiptMime.trim().take(100))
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

    suspend fun confirmWorkOrderFinalPayment(
        os: WorkOrder,
        publicToken: String?,
        paymentDate: String = BrazilUtils.currentDateBr(),
    ): Result<PaymentStatus> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            require(os.statusEnum == WorkOrderStatus.COMPLETED) {
                "A OS precisa estar concluída para confirmar o pagamento restante."
            }
            require(os.paymentEnum != PaymentStatus.RECEIVED) {
                "Esta OS já está quitada."
            }
            val total = os.closedValue.coerceAtLeast(0.0)
            val amount = if (os.finalPaymentAmount > 0.0) os.finalPaymentAmount else (total - os.effectivePaidAmount).coerceAtLeast(0.0)
            require(amount > 0.0) {
                "Não há saldo restante pendente para confirmar."
            }
            val newPaid = (os.effectivePaidAmount + amount).coerceAtMost(total)
            val newStatus = if (total - newPaid <= 0.01) PaymentStatus.RECEIVED else PaymentStatus.PARTIAL
            val finalPaid = if (newStatus == PaymentStatus.RECEIVED) total else newPaid

            val ref = workOrdersCol(uid).document(os.id)
            path = ref.path
            ref.update(
                mapOf(
                    "paymentStatus" to newStatus.name,
                    "paidAmount" to finalPaid,
                    "paymentDate" to paymentDate.trim().take(30),
                    "finalReceiptStatus" to AdvanceReceiptStatus.CONFIRMED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    publicQuotesCol().document(publicToken).update(
                        mapOf(
                            "paidAmount" to finalPaid,
                            "paymentStatus" to newStatus.name,
                            "finalReceiptStatus" to AdvanceReceiptStatus.CONFIRMED.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao espelhar confirmação do restante em publicQuotes/$publicToken: ${it.message}")
                }
            }
            Result.success(newStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectWorkOrderFinalReceipt(
        os: WorkOrder,
        publicToken: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/${os.id}"
        return try {
            val uid = requireUserId()
            require(os.statusEnum != WorkOrderStatus.CANCELLED) {
                "Não é possível recusar comprovante em uma OS cancelada."
            }
            val ref = workOrdersCol(uid).document(os.id)
            path = ref.path
            ref.update(
                mapOf(
                    "finalReceiptStatus" to AdvanceReceiptStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (!publicToken.isNullOrBlank()) {
                runCatching {
                    publicQuotesCol().document(publicToken).update(
                        mapOf(
                            "finalReceiptStatus" to AdvanceReceiptStatus.REJECTED.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }.onFailure {
                    Log.w(TAG, "Falha ao espelhar recusa do restante em publicQuotes/$publicToken: ${it.message}")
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

    suspend fun attachSyncedFinalPayment(
        workOrderId: String,
        finalPaymentMethod: String,
        finalPaymentAmount: Double,
        finalReceiptStatus: String,
        finalReceiptPath: String? = null,
        finalReceiptName: String? = null,
        finalReceiptMime: String? = null,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            val payload = buildMap<String, Any> {
                put("finalPaymentMethod", finalPaymentMethod.trim().take(30))
                put("finalPaymentAmount", finalPaymentAmount.coerceAtLeast(0.0))
                put("finalReceiptStatus", finalReceiptStatus.trim().take(30))
                if (finalReceiptPath != null) put("finalReceiptPath", finalReceiptPath.trim().take(500))
                if (finalReceiptName != null) put("finalReceiptName", finalReceiptName.trim().take(160))
                if (finalReceiptMime != null) put("finalReceiptMime", finalReceiptMime.trim().take(100))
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

    suspend fun updateWorkOrderReceipt(
        workOrderId: String,
        receiptPath: String?,
        receiptName: String?,
        receiptMime: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            ref.update(
                mapOf(
                    "paymentReceiptPath" to receiptPath?.trim().orEmpty().take(500),
                    "paymentReceiptName" to receiptName?.trim().orEmpty().take(160),
                    "paymentReceiptMime" to receiptMime?.trim().orEmpty().take(100),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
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
            val osSnap = ref.get().await()
            val quoteId = osSnap.getString("quoteId")
            val scheduledDate = osSnap.getString("scheduledDate").orEmpty()
            val scheduledTime = osSnap.getString("scheduledTime").orEmpty()

            // Remove any linked appointment(s) in Agendamento
            val apptsByOs = runCatching {
                appointmentsCol(uid).whereEqualTo("workOrderId", workOrderId).get().await()
            }.getOrNull()
            var slotKey = ""
            apptsByOs?.documents?.forEach { doc ->
                if (slotKey.isBlank()) slotKey = doc.getString("slotKey").orEmpty()
                runCatching { doc.reference.delete().await() }
            }

            ref.delete().await()

            releaseSlotAndResetLinks(
                uid = uid,
                slotKey = slotKey,
                scheduledDate = scheduledDate,
                scheduledTime = scheduledTime,
                initialQuoteId = quoteId,
                initialWorkOrderId = workOrderId,
                deleteUnworkedOs = false,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkOrderMaintenanceDate(
        workOrderId: String,
        nextMaintenanceDate: String?,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workOrders/$workOrderId"
        return try {
            val uid = requireUserId()
            val ref = workOrdersCol(uid).document(workOrderId)
            path = ref.path
            val clean = nextMaintenanceDate?.trim().orEmpty().take(30)
            ref.update(
                mapOf(
                    "nextMaintenanceDate" to clean,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- EXPENSES ----

    fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        val path = "users/$userId/expenses"
        emitAll(
            expensesCol(userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    suspend fun saveExpense(expense: Expense): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val isNew = expense.id.isBlank()
            val ref = if (isNew) expensesCol(uid).document() else expensesCol(uid).document(expense.id)
            path = ref.path
            val cleanDate = expense.dateBr.trim().ifBlank { BrazilUtils.currentDateBr() }.take(30)
            val cal = BrazilUtils.parseDateBr(cleanDate)
            val ym = if (cal != null) {
                String.format(
                    java.util.Locale.US,
                    "%04d-%02d",
                    cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH) + 1,
                )
            } else expense.yearMonth.ifBlank { BrazilUtils.currentYearMonth() }
            val base = mapOf(
                "description" to expense.description.trim().take(160),
                "amount" to expense.amount.coerceAtLeast(0.01),
                "category" to expense.categoryEnum.name,
                "dateBr" to cleanDate,
                "yearMonth" to ym,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isNew) {
                ref.set(base + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(base).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (expense.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val ref = expensesCol(uid).document(expenseId)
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
                if (isNew) {
                    if (!visit.findings.isNullOrBlank()) put("findings", visit.findings.trim().take(2000))
                    if (!visit.actionsTaken.isNullOrBlank()) put("actionsTaken", visit.actionsTaken.trim().take(2000))
                } else {
                    put("findings", visit.findings?.trim()?.take(2000).orEmpty())
                    put("actionsTaken", visit.actionsTaken?.trim()?.take(2000).orEmpty())
                }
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

    companion object {
        private const val TAG = "AppRepository"
    }
}
