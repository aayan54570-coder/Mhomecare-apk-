package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppNotification
import com.example.model.BookingMessage
import com.example.model.BookingStatus
import com.example.model.PlatformSettings
import com.example.model.PromoOffer
import com.example.model.ServiceBooking
import com.example.model.ServiceCategory
import com.example.model.ServiceItem
import com.example.model.SparePartItem
import com.example.model.SubscriptionPlan
import com.example.model.TechnicianProfile
import com.example.model.TechnicianSubscription
import com.example.model.UserProfile
import com.example.model.formatInr
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AMhomecareRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isOwnerAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, expectedUid: String): Flow<T> =
        this.catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val toLog = fsErr ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- REALTIME STREAMS ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid || isOwnerAdmin()) { "Unauthorized profile access" }
        val path = "users/$uid"
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, path, activeUid)
            .collect { emit(it) }
    }

    fun observeTechnicianProfile(uid: String): Flow<TechnicianProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid || isOwnerAdmin()) { "Unauthorized technician access" }
        val path = "technicians/$uid"
        db.collection("technicians").document(uid)
            .snapshots()
            .map { it.toObject(TechnicianProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, path, activeUid)
            .collect { emit(it) }
    }

    fun observeCategories(): Flow<List<ServiceCategory>> = flow {
        val activeUid = requireUserId()
        db.collection("categories")
            .snapshots()
            .map { snap ->
                snap.toObjects(ServiceCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .logAndRethrow(OperationType.LIST, "categories", activeUid)
            .collect { emit(it) }
    }

    fun observeServices(): Flow<List<ServiceItem>> = flow {
        val activeUid = requireUserId()
        db.collection("services")
            .snapshots()
            .map { snap ->
                snap.toObjects(ServiceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.nameEn }
            }
            .logAndRethrow(OperationType.LIST, "services", activeUid)
            .collect { emit(it) }
    }

    fun observePromos(): Flow<List<PromoOffer>> = flow {
        val activeUid = requireUserId()
        db.collection("promos")
            .snapshots()
            .map { snap ->
                snap.toObjects(PromoOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.LIST, "promos", activeUid)
            .collect { emit(it) }
    }

    fun observePlatformSettings(): Flow<PlatformSettings> = flow {
        val activeUid = requireUserId()
        db.collection("settings").document("platform")
            .snapshots()
            .map { snap ->
                snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: PlatformSettings(id = "platform")
            }
            .logAndRethrow(OperationType.GET, "settings/platform", activeUid)
            .collect { emit(it) }
    }

    fun observeCustomerBookings(uid: String): Flow<List<ServiceBooking>> = flow {
        val activeUid = requireUserId()
        db.collection("bookings")
            .whereEqualTo("customerUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ServiceBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "bookings", activeUid)
            .collect { emit(it) }
    }

    fun observeTechnicianBookings(uid: String): Flow<List<ServiceBooking>> = flow {
        val activeUid = requireUserId()
        db.collection("bookings")
            .whereEqualTo("technicianUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ServiceBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "bookings", activeUid)
            .collect { emit(it) }
    }

    fun observeTechnicianSubscriptions(techUid: String): Flow<List<TechnicianSubscription>> = flow {
        val activeUid = requireUserId()
        db.collection("subscriptions")
            .whereEqualTo("techUid", techUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(TechnicianSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.startsAtMs }
            }
            .logAndRethrow(OperationType.LIST, "subscriptions", activeUid)
            .collect { emit(it) }
    }

    fun observeNotifications(recipientUid: String): Flow<List<AppNotification>> = flow {
        val activeUid = requireUserId()
        db.collection("notifications")
            .whereEqualTo("recipientUid", recipientUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "notifications", activeUid)
            .collect { emit(it) }
    }

    fun observeBookingMessages(bookingId: String): Flow<List<BookingMessage>> = flow {
        val activeUid = requireUserId()
        val bookingSnap = db.collection("bookings").document(bookingId).get().await()
        val booking = bookingSnap.toObject(ServiceBooking::class.java)
            ?: return@flow
        val query = when {
            isOwnerAdmin() -> db.collection("bookings").document(bookingId).collection("messages")
            booking.customerUid == activeUid ->
                db.collection("bookings").document(bookingId).collection("messages")
                    .whereEqualTo("customerUid", activeUid)
            else ->
                db.collection("bookings").document(bookingId).collection("messages")
                    .whereEqualTo("technicianUid", activeUid)
        }
        query.snapshots()
            .map { snap ->
                snap.toObjects(BookingMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .logAndRethrow(OperationType.LIST, "bookings/$bookingId/messages", activeUid)
            .collect { emit(it) }
    }

    fun observeBookingParts(bookingId: String): Flow<List<SparePartItem>> = flow {
        val activeUid = requireUserId()
        val bookingSnap = db.collection("bookings").document(bookingId).get().await()
        val booking = bookingSnap.toObject(ServiceBooking::class.java)
            ?: return@flow
        val query = when {
            isOwnerAdmin() -> db.collection("bookings").document(bookingId).collection("parts")
            booking.customerUid == activeUid ->
                db.collection("bookings").document(bookingId).collection("parts")
                    .whereEqualTo("customerUid", activeUid)
            else ->
                db.collection("bookings").document(bookingId).collection("parts")
                    .whereEqualTo("technicianUid", activeUid)
        }
        query.snapshots()
            .map { snap ->
                snap.toObjects(SparePartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "bookings/$bookingId/parts", activeUid)
            .collect { emit(it) }
    }

    // --- OWNER ADMIN STREAMS ---

    fun observeAllBookings(): Flow<List<ServiceBooking>> = flow {
        val activeUid = requireUserId()
        check(isOwnerAdmin()) { "Owner Admin required" }
        db.collection("bookings")
            .snapshots()
            .map { snap ->
                snap.toObjects(ServiceBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "bookings", activeUid)
            .collect { emit(it) }
    }

    fun observeAllTechnicians(): Flow<List<TechnicianProfile>> = flow {
        val activeUid = requireUserId()
        check(isOwnerAdmin()) { "Owner Admin required" }
        db.collection("technicians")
            .snapshots()
            .map { snap ->
                snap.toObjects(TechnicianProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
            }
            .logAndRethrow(OperationType.LIST, "technicians", activeUid)
            .collect { emit(it) }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val activeUid = requireUserId()
        check(isOwnerAdmin()) { "Owner Admin required" }
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
            }
            .logAndRethrow(OperationType.LIST, "users", activeUid)
            .collect { emit(it) }
    }

    fun observeAllSubscriptions(): Flow<List<TechnicianSubscription>> = flow {
        val activeUid = requireUserId()
        check(isOwnerAdmin()) { "Owner Admin required" }
        db.collection("subscriptions")
            .snapshots()
            .map { snap ->
                snap.toObjects(TechnicianSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.startsAtMs }
            }
            .logAndRethrow(OperationType.LIST, "subscriptions", activeUid)
            .collect { emit(it) }
    }

    // --- CUSTOMER MUTATIONS ---

    suspend fun ensureOrSaveUserProfile(
        fullName: String,
        email: String,
        phone: String,
        phoneVerified: Boolean,
        address: String,
        city: String,
        pincode: String,
        language: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "fullName" to fullName.trim().take(100),
                    "email" to email.trim().take(160),
                    "phone" to phone.trim().take(24),
                    "phoneVerified" to phoneVerified,
                    "address" to address.trim().take(300),
                    "city" to city.trim().take(80),
                    "pincode" to pincode.trim().take(16),
                    "language" to (if (language == "hi") "hi" else "en"),
                    "blocked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.trim().take(24),
                        "phoneVerified" to phoneVerified,
                        "address" to address.trim().take(300),
                        "city" to city.trim().take(80),
                        "pincode" to pincode.trim().take(16),
                        "language" to (if (language == "hi") "hi" else "en"),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createBooking(
        customerName: String,
        customerPhone: String,
        serviceAddress: String,
        customerLat: Double,
        customerLng: Double,
        service: ServiceItem,
        problemDescription: String,
        problemPhotoUris: List<String>,
        scheduledDate: String,
        scheduledTimeSlot: String,
        promoOffer: PromoOffer?,
        defaultCommissionRate: Double
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("bookings").document()
        return try {
            require(serviceAddress.trim().length >= 3) { "Please enter a complete service address" }
            val discount = if (promoOffer != null && promoOffer.active && service.basePrice >= promoOffer.minOrderInr) {
                val pct = (service.basePrice * promoOffer.discountPercent / 100.0)
                minOf(pct, promoOffer.maxDiscountInr)
            } else {
                0.0
            }
            val total = (service.basePrice - discount).coerceAtLeast(0.0)
            val commission = total * defaultCommissionRate
            val techNet = (total - commission).coerceAtLeast(0.0)

            val payload = mapOf(
                "customerUid" to uid,
                "customerName" to customerName.trim().ifBlank { "Customer" }.take(100),
                "customerPhone" to customerPhone.trim().take(24),
                "serviceAddress" to serviceAddress.trim().take(350),
                "customerLat" to customerLat,
                "customerLng" to customerLng,
                "serviceId" to service.id,
                "serviceName" to service.nameEn.take(120),
                "categoryId" to service.categoryId,
                "basePrice" to service.basePrice,
                "problemDescription" to problemDescription.trim().take(1000),
                "problemPhotoUris" to problemPhotoUris.take(5),
                "scheduledDate" to scheduledDate.take(40),
                "scheduledTimeSlot" to scheduledTimeSlot.take(50),
                "status" to BookingStatus.PENDING_ADMIN.raw,
                "technicianUid" to "",
                "technicianName" to "",
                "technicianPhone" to "",
                "technicianLat" to 0.0,
                "technicianLng" to 0.0,
                "beforePhotoUris" to emptyList<String>(),
                "afterPhotoUris" to emptyList<String>(),
                "extraServiceCharge" to 0.0,
                "sparePartsSummary" to "",
                "sparePartsTotal" to 0.0,
                "promoCode" to (promoOffer?.code ?: ""),
                "discountAmount" to discount,
                "totalAmount" to total,
                "commissionRate" to defaultCommissionRate,
                "commissionAmount" to commission,
                "technicianNetEarning" to techNet,
                "paymentMethod" to "UNPAID",
                "paymentStatus" to "PENDING",
                "paymentRef" to "",
                "rating" to 0L,
                "reviewText" to "",
                "cancellationReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            sendNotification(
                recipientUid = "ADMIN",
                title = "New Booking: ${service.nameEn}",
                body = "${customerName.ifBlank { "Customer" }} booked ${service.nameEn} for $scheduledDate ($scheduledTimeSlot) - ${formatInr(total)}",
                type = "BOOKING",
                bookingId = docRef.id
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(booking: ServiceBooking, reason: String): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            requireUserId()
            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "status" to BookingStatus.CANCELLED.raw,
                    "cancellationReason" to reason.trim().ifBlank { "Cancelled by user" }.take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (booking.technicianUid.isNotBlank()) {
                sendNotification(
                    recipientUid = booking.technicianUid,
                    title = "Booking Cancelled",
                    body = "${booking.serviceName} booking was cancelled: $reason",
                    type = "BOOKING",
                    bookingId = booking.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun payBookingBill(
        booking: ServiceBooking,
        method: String,
        paymentRef: String
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            requireUserId()
            val status = if (method == "CASH") "PENDING" else "PAID"
            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "paymentMethod" to method,
                    "paymentStatus" to status,
                    "paymentRef" to paymentRef.take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientUid = "ADMIN",
                title = "Payment Update (${formatInr(booking.totalAmount)})",
                body = "${booking.serviceName} marked $status via $method",
                type = "PAYMENT",
                bookingId = booking.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitBookingReview(
        booking: ServiceBooking,
        rating: Int,
        reviewText: String
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            requireUserId()
            require(rating in 1..5) { "Rating must be 1 to 5" }
            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "rating" to rating.toLong(),
                    "reviewText" to reviewText.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun sendBookingMessage(
        booking: ServiceBooking,
        senderName: String,
        senderRole: String,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("bookings").document(booking.id).collection("messages").document()
        return try {
            require(text.isNotBlank()) { "Message cannot be empty" }
            docRef.set(
                mapOf(
                    "senderUid" to uid,
                    "senderName" to senderName.trim().ifBlank { "User" }.take(100),
                    "senderRole" to senderRole,
                    "text" to text.trim().take(1000),
                    "customerUid" to booking.customerUid,
                    "technicianUid" to booking.technicianUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- TECHNICIAN MUTATIONS ---

    suspend fun registerOrUpdateTechnicianProfile(
        fullName: String,
        phone: String,
        email: String,
        bio: String,
        photoUri: String,
        skills: List<String>,
        categoryIds: List<String>,
        defaultCommissionRate: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "technicians/$uid"
        return try {
            require(fullName.trim().length >= 2) { "Enter full name" }
            require(phone.trim().length >= 6) { "Enter valid mobile number" }
            val docRef = db.collection("technicians").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "fullName" to fullName.trim().take(100),
                    "phone" to phone.trim().take(24),
                    "email" to email.trim().take(160),
                    "bio" to bio.trim().take(500),
                    "photoUri" to photoUri.take(500),
                    "skills" to skills.take(15),
                    "categoryIds" to categoryIds.take(10),
                    "approvalStatus" to "PENDING",
                    "online" to false,
                    "commissionRate" to defaultCommissionRate,
                    "subscriptionPlanId" to "NONE",
                    "subscriptionStatus" to "INACTIVE",
                    "subscriptionExpiresAtMs" to 0L,
                    "lastSubscriptionId" to "",
                    "ratingAvg" to 0.0,
                    "ratingCount" to 0L,
                    "completedJobsCount" to 0L,
                    "totalEarnings" to 0.0,
                    "currentLat" to 28.6139,
                    "currentLng" to 77.2090,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                sendNotification(
                    recipientUid = "ADMIN",
                    title = "New Technician Application",
                    body = "$fullName ($phone) applied for technician approval.",
                    type = "SYSTEM",
                    bookingId = ""
                )
            } else {
                docRef.update(
                    mapOf(
                        "fullName" to fullName.trim().take(100),
                        "phone" to phone.trim().take(24),
                        "bio" to bio.trim().take(500),
                        "photoUri" to photoUri.take(500),
                        "skills" to skills.take(15),
                        "categoryIds" to categoryIds.take(10),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTechnicianOnline(
        tech: TechnicianProfile,
        online: Boolean,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "technicians/$uid"
        return try {
            if (online) {
                require(tech.approvalStatus == "APPROVED") { "Owner approval required before going online." }
                require(tech.hasActiveSubscription()) { "Active subscription required. Purchase a plan to go online." }
            }
            db.collection("technicians").document(uid).update(
                mapOf(
                    "online" to online,
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun purchaseTechnicianSubscription(
        tech: TechnicianProfile,
        plan: SubscriptionPlan,
        paymentMethod: String,
        transactionRef: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val subRef = db.collection("subscriptions").document()
        val techRef = db.collection("technicians").document(uid)
        return try {
            val nowMs = System.currentTimeMillis()
            val baseStartMs = if (tech.hasActiveSubscription(nowMs)) tech.subscriptionExpiresAtMs else nowMs
            val expiresAtMs = baseStartMs + plan.durationDays * 86_400_000L

            val batch = db.batch()
            batch.set(
                subRef,
                mapOf(
                    "techUid" to uid,
                    "techName" to tech.fullName.take(100),
                    "planId" to plan.id,
                    "planLabel" to plan.titleEn,
                    "amountInr" to plan.priceInr,
                    "durationDays" to plan.durationDays,
                    "paymentMethod" to paymentMethod,
                    "paymentStatus" to "PAID",
                    "transactionRef" to transactionRef.ifBlank { "TXN-${UUID.randomUUID().toString().take(8).uppercase()}" },
                    "startsAtMs" to nowMs,
                    "expiresAtMs" to expiresAtMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                techRef,
                mapOf(
                    "subscriptionPlanId" to plan.id,
                    "subscriptionStatus" to "ACTIVE",
                    "subscriptionExpiresAtMs" to expiresAtMs,
                    "lastSubscriptionId" to subRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            sendNotification(
                recipientUid = "ADMIN",
                title = "Tech Subscription Paid (${formatInr(plan.priceInr)})",
                body = "${tech.fullName} activated ${plan.titleEn} via $paymentMethod",
                type = "SUBSCRIPTION",
                bookingId = ""
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, subRef.path)
            Result.failure(e)
        }
    }

    suspend fun respondToAssignedJob(
        tech: TechnicianProfile,
        booking: ServiceBooking,
        accept: Boolean,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            requireUserId()
            if (accept) {
                require(tech.approvalStatus == "APPROVED") { "Admin approval required to accept jobs." }
                require(tech.hasActiveSubscription()) {
                    "Your subscription has expired. Renew (₹299/day or ₹999/mo) to accept jobs."
                }
                db.collection("bookings").document(booking.id).update(
                    mapOf(
                        "status" to BookingStatus.ACCEPTED.raw,
                        "technicianLat" to lat,
                        "technicianLng" to lng,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                sendNotification(
                    recipientUid = booking.customerUid,
                    title = "Technician Accepted Job",
                    body = "${tech.fullName} accepted your ${booking.serviceName} booking.",
                    type = "BOOKING",
                    bookingId = booking.id
                )
            } else {
                db.collection("bookings").document(booking.id).update(
                    mapOf(
                        "status" to BookingStatus.PENDING_ADMIN.raw,
                        "technicianUid" to "",
                        "technicianName" to "",
                        "technicianPhone" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                sendNotification(
                    recipientUid = "ADMIN",
                    title = "Job Rejected by Technician",
                    body = "${tech.fullName} declined ${booking.serviceName}. Please reassign.",
                    type = "BOOKING",
                    bookingId = booking.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatusAndGps(
        booking: ServiceBooking,
        newStatus: BookingStatus,
        lat: Double,
        lng: Double,
        beforePhotoUris: List<String> = booking.beforePhotoUris,
        afterPhotoUris: List<String> = booking.afterPhotoUris,
        extraServiceCharge: Double = booking.extraServiceCharge
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            val total = (booking.basePrice + extraServiceCharge + booking.sparePartsTotal - booking.discountAmount)
                .coerceAtLeast(0.0)
            val commission = total * booking.commissionRate
            val techNet = (total - commission).coerceAtLeast(0.0)

            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "status" to newStatus.raw,
                    "technicianLat" to lat,
                    "technicianLng" to lng,
                    "beforePhotoUris" to beforePhotoUris.take(5),
                    "afterPhotoUris" to afterPhotoUris.take(5),
                    "extraServiceCharge" to extraServiceCharge,
                    "sparePartsSummary" to booking.sparePartsSummary,
                    "sparePartsTotal" to booking.sparePartsTotal,
                    "totalAmount" to total,
                    "commissionAmount" to commission,
                    "technicianNetEarning" to techNet,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Mirror technician current location cleanly
            db.collection("technicians").document(uid).update(
                mapOf(
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (newStatus != BookingStatus.fromRaw(booking.status)) {
                sendNotification(
                    recipientUid = booking.customerUid,
                    title = "Booking Update: ${newStatus.labelEn}",
                    body = "${booking.serviceName} is now ${newStatus.labelEn}.",
                    type = "BOOKING",
                    bookingId = booking.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushLiveGpsToBooking(
        bookingId: String,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val path = "bookings/$bookingId"
        return try {
            val uid = requireUserId()
            db.collection("bookings").document(bookingId).update(
                mapOf(
                    "technicianLat" to lat,
                    "technicianLng" to lng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("technicians").document(uid).update(
                mapOf(
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun addSparePartAndUpdateBill(
        booking: ServiceBooking,
        partName: String,
        quantity: Long,
        unitPrice: Double
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val partRef = db.collection("bookings").document(booking.id).collection("parts").document()
        val bookingRef = db.collection("bookings").document(booking.id)
        return try {
            require(partName.isNotBlank()) { "Enter spare part name" }
            require(quantity >= 1 && unitPrice >= 0.0) { "Invalid quantity or price" }
            val itemTotal = quantity * unitPrice
            val newPartsTotal = booking.sparePartsTotal + itemTotal
            val partLine = "$partName x$quantity (${formatInr(itemTotal)})"
            val newSummary = if (booking.sparePartsSummary.isBlank()) partLine else "${booking.sparePartsSummary}, $partLine"
            val newTotal = (booking.basePrice + booking.extraServiceCharge + newPartsTotal - booking.discountAmount)
                .coerceAtLeast(0.0)
            val newCommission = newTotal * booking.commissionRate
            val newTechNet = (newTotal - newCommission).coerceAtLeast(0.0)

            val batch = db.batch()
            batch.set(
                partRef,
                mapOf(
                    "name" to partName.trim().take(120),
                    "quantity" to quantity,
                    "unitPrice" to unitPrice,
                    "totalPrice" to itemTotal,
                    "customerUid" to booking.customerUid,
                    "technicianUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                bookingRef,
                mapOf(
                    "status" to booking.status,
                    "technicianLat" to booking.technicianLat,
                    "technicianLng" to booking.technicianLng,
                    "beforePhotoUris" to booking.beforePhotoUris,
                    "afterPhotoUris" to booking.afterPhotoUris,
                    "extraServiceCharge" to booking.extraServiceCharge,
                    "sparePartsSummary" to newSummary.take(1000),
                    "sparePartsTotal" to newPartsTotal,
                    "totalAmount" to newTotal,
                    "commissionAmount" to newCommission,
                    "technicianNetEarning" to newTechNet,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, partRef.path)
            Result.failure(e)
        }
    }

    suspend fun collectCashPayment(booking: ServiceBooking): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            requireUserId()
            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "paymentMethod" to "CASH",
                    "paymentStatus" to "PAID",
                    "paymentRef" to "CASH-${booking.id.take(6).uppercase()}",
                    "updatedAt" to FieldValue.serverTimestamp()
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

    // --- OWNER ADMIN MUTATIONS ---

    suspend fun seedInitialCatalogIfNeeded(): Result<Unit> {
        if (!isOwnerAdmin()) return Result.success(Unit)
        return try {
            val catsSnap = db.collection("categories").limit(1).get().await()
            if (catsSnap.isEmpty) {
                val batch = db.batch()
                val categories = listOf(
                    "cat_ac" to Triple("AC & Cooling", "एसी और कूलिंग", "ac_unit"),
                    "cat_elec" to Triple("Electrician", "इलेक्ट्रीशियन", "bolt"),
                    "cat_plumb" to Triple("Plumbing", "प्लंबिंग", "water_drop"),
                    "cat_appl" to Triple("Appliance Repair", "उपकरण मरम्मत", "kitchen"),
                    "cat_carp" to Triple("Carpentry", "बढ़ईगीरी", "carpenter"),
                    "cat_paint" to Triple("Home Painting", "पेंटिंग सेवा", "format_paint")
                )
                categories.forEachIndexed { idx, (id, meta) ->
                    batch.set(
                        db.collection("categories").document(id),
                        mapOf(
                            "nameEn" to meta.first,
                            "nameHi" to meta.second,
                            "iconKey" to meta.third,
                            "active" to true,
                            "sortOrder" to idx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val services = listOf(
                    Triple("svc_ac_jet", "cat_ac", Triple("AC Foam Jet Service", "एसी फोम जेट सर्विस", 599.0)),
                    Triple("svc_ac_gas", "cat_ac", Triple("AC Gas Refill & Check", "एसी गैस रिफिल और जांच", 1499.0)),
                    Triple("svc_elec_mcb", "cat_elec", Triple("MCB & Wiring Fault Repair", "एमसीबी और वायरिंग मरम्मत", 349.0)),
                    Triple("svc_elec_fan", "cat_elec", Triple("Ceiling Fan Installation", "सीलिंग फैन इंस्टॉलेशन", 299.0)),
                    Triple("svc_plumb_tap", "cat_plumb", Triple("Tap & Pipe Leakage Fix", "नल और पाइप लीकेज मरम्मत", 249.0)),
                    Triple("svc_plumb_drain", "cat_plumb", Triple("Drain Blockage Clearing", "नाली जाम सफाई", 499.0)),
                    Triple("svc_appl_wash", "cat_appl", Triple("Washing Machine Repair", "वॉशिंग मशीन मरम्मत", 449.0)),
                    Triple("svc_appl_fridge", "cat_appl", Triple("Refrigerator Cooling Fix", "फ्रिज कूलिंग मरम्मत", 549.0)),
                    Triple("svc_carp_lock", "cat_carp", Triple("Door Lock & Hinge Repair", "दरवाजा लॉक और कब्जा मरम्मत", 399.0)),
                    Triple("svc_paint_room", "cat_paint", Triple("Room Wall Touch-Up", "कमरा दीवार टच-अप पेंटिंग", 1299.0))
                )
                services.forEach { (id, catId, info) ->
                    batch.set(
                        db.collection("services").document(id),
                        mapOf(
                            "categoryId" to catId,
                            "nameEn" to info.first,
                            "nameHi" to info.second,
                            "descriptionEn" to "Verified AMhomecare specialist with 30-day service warranty.",
                            "descriptionHi" to "30 दिनों की सेवा वारंटी के साथ सत्यापित AMhomecare विशेषज्ञ।",
                            "basePrice" to info.third,
                            "estimatedMinutes" to 60L,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                batch.set(
                    db.collection("promos").document("promo_welcome10"),
                    mapOf(
                        "code" to "WELCOME10",
                        "titleEn" to "10% Off First Service (up to ₹200)",
                        "titleHi" to "पहली सेवा पर 10% छूट (₹200 तक)",
                        "discountPercent" to 10L,
                        "maxDiscountInr" to 200.0,
                        "minOrderInr" to 299.0,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                batch.set(
                    db.collection("settings").document("platform"),
                    mapOf(
                        "defaultCommissionRate" to 0.20,
                        "cancellationFeeInr" to 99.0,
                        "allowFreeCancelBeforeAccept" to true,
                        "cashEnabled" to true,
                        "upiEnabled" to true,
                        "onlineEnabled" to true,
                        "merchantUpiId" to "amhomecare@upi",
                        "supportPhone" to "+919876543210",
                        "wsRelayUrl" to "wss://echo.websocket.events",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "categories")
            Result.failure(e)
        }
    }

    suspend fun saveCategory(
        id: String?,
        nameEn: String,
        nameHi: String,
        iconKey: String,
        active: Boolean,
        sortOrder: Long
    ): Result<Unit> {
        val docRef = if (id.isNullOrBlank()) db.collection("categories").document() else db.collection("categories").document(id)
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            if (id.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "nameEn" to nameEn.trim().take(80),
                        "nameHi" to nameHi.trim().ifBlank { nameEn.trim() }.take(80),
                        "iconKey" to iconKey,
                        "active" to active,
                        "sortOrder" to sortOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "nameEn" to nameEn.trim().take(80),
                        "nameHi" to nameHi.trim().ifBlank { nameEn.trim() }.take(80),
                        "iconKey" to iconKey,
                        "active" to active,
                        "sortOrder" to sortOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveServiceItem(
        id: String?,
        categoryId: String,
        nameEn: String,
        nameHi: String,
        descriptionEn: String,
        descriptionHi: String,
        basePrice: Double,
        estimatedMinutes: Long,
        active: Boolean
    ): Result<Unit> {
        val docRef = if (id.isNullOrBlank()) db.collection("services").document() else db.collection("services").document(id)
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            if (id.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "categoryId" to categoryId,
                        "nameEn" to nameEn.trim().take(100),
                        "nameHi" to nameHi.trim().ifBlank { nameEn.trim() }.take(100),
                        "descriptionEn" to descriptionEn.trim().take(400),
                        "descriptionHi" to descriptionHi.trim().ifBlank { descriptionEn.trim() }.take(400),
                        "basePrice" to basePrice,
                        "estimatedMinutes" to estimatedMinutes.coerceAtLeast(5L),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "categoryId" to categoryId,
                        "nameEn" to nameEn.trim().take(100),
                        "nameHi" to nameHi.trim().ifBlank { nameEn.trim() }.take(100),
                        "descriptionEn" to descriptionEn.trim().take(400),
                        "descriptionHi" to descriptionHi.trim().ifBlank { descriptionEn.trim() }.take(400),
                        "basePrice" to basePrice,
                        "estimatedMinutes" to estimatedMinutes.coerceAtLeast(5L),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteServiceItem(serviceId: String): Result<Unit> {
        val path = "services/$serviceId"
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            db.collection("services").document(serviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateTechnician(
        techUid: String,
        approvalStatus: String,
        commissionRate: Double,
        online: Boolean? = null
    ): Result<Unit> {
        val path = "technicians/$techUid"
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            val updates = mutableMapOf<String, Any>(
                "approvalStatus" to approvalStatus,
                "commissionRate" to commissionRate.coerceIn(0.0, 0.8),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (online != null) updates["online"] = online
            if (approvalStatus != "APPROVED") updates["online"] = false
            db.collection("technicians").document(techUid).update(updates).await()
            sendNotification(
                recipientUid = techUid,
                title = "Technician Account Status: $approvalStatus",
                body = "Owner updated your profile status to $approvalStatus (Commission ${(commissionRate * 100).toInt()}%).",
                type = "SYSTEM",
                bookingId = ""
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminGrantOrExpireSubscription(
        tech: TechnicianProfile,
        plan: SubscriptionPlan?,
        expireNow: Boolean,
        paymentMethod: String = "ADMIN_GRANT"
    ): Result<Unit> {
        val techRef = db.collection("technicians").document(tech.uid)
        val subRef = db.collection("subscriptions").document()
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            if (expireNow || plan == null) {
                techRef.update(
                    mapOf(
                        "subscriptionStatus" to "EXPIRED",
                        "subscriptionExpiresAtMs" to (System.currentTimeMillis() - 1000L),
                        "online" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                sendNotification(
                    recipientUid = tech.uid,
                    title = "Subscription Expired",
                    body = "Your technician subscription has expired. Renew to continue accepting jobs.",
                    type = "SUBSCRIPTION",
                    bookingId = ""
                )
            } else {
                val nowMs = System.currentTimeMillis()
                val startMs = if (tech.hasActiveSubscription(nowMs)) tech.subscriptionExpiresAtMs else nowMs
                val expiresAtMs = startMs + plan.durationDays * 86_400_000L
                val batch = db.batch()
                batch.set(
                    subRef,
                    mapOf(
                        "techUid" to tech.uid,
                        "techName" to tech.fullName.take(100),
                        "planId" to plan.id,
                        "planLabel" to plan.titleEn,
                        "amountInr" to plan.priceInr,
                        "durationDays" to plan.durationDays,
                        "paymentMethod" to paymentMethod,
                        "paymentStatus" to "PAID",
                        "transactionRef" to "ADM-${UUID.randomUUID().toString().take(8).uppercase()}",
                        "startsAtMs" to nowMs,
                        "expiresAtMs" to expiresAtMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    techRef,
                    mapOf(
                        "subscriptionPlanId" to plan.id,
                        "subscriptionStatus" to "ACTIVE",
                        "subscriptionExpiresAtMs" to expiresAtMs,
                        "lastSubscriptionId" to subRef.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                sendNotification(
                    recipientUid = tech.uid,
                    title = "Subscription Activated: ${plan.titleEn}",
                    body = "Owner activated ${plan.titleEn} (${formatInr(plan.priceInr)}) on your account.",
                    type = "SUBSCRIPTION",
                    bookingId = ""
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, techRef.path)
            Result.failure(e)
        }
    }

    suspend fun assignTechnicianToBooking(
        booking: ServiceBooking,
        tech: TechnicianProfile
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            val commission = booking.totalAmount * tech.commissionRate
            val techNet = (booking.totalAmount - commission).coerceAtLeast(0.0)
            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "status" to BookingStatus.ASSIGNED.raw,
                    "technicianUid" to tech.uid,
                    "technicianName" to tech.fullName.take(100),
                    "technicianPhone" to tech.phone.take(24),
                    "technicianLat" to tech.currentLat,
                    "technicianLng" to tech.currentLng,
                    "commissionRate" to tech.commissionRate,
                    "commissionAmount" to commission,
                    "technicianNetEarning" to techNet,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientUid = tech.uid,
                title = "New Job Assigned",
                body = "${booking.serviceName} at ${booking.serviceAddress} (${booking.scheduledDate})",
                type = "BOOKING",
                bookingId = booking.id
            )
            sendNotification(
                recipientUid = booking.customerUid,
                title = "Technician Assigned",
                body = "${tech.fullName} has been assigned to your ${booking.serviceName} booking.",
                type = "BOOKING",
                bookingId = booking.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateBookingPaymentOrStatus(
        booking: ServiceBooking,
        status: String? = null,
        paymentStatus: String? = null,
        refundReason: String? = null
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (status != null) updates["status"] = status
            if (paymentStatus != null) updates["paymentStatus"] = paymentStatus
            if (refundReason != null) updates["cancellationReason"] = refundReason.take(400)
            db.collection("bookings").document(booking.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockCustomer(userUid: String, blocked: Boolean): Result<Unit> {
        val path = "users/$userUid"
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            db.collection("users").document(userUid).update(
                mapOf(
                    "blocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun savePromoOffer(
        code: String,
        titleEn: String,
        titleHi: String,
        discountPercent: Long,
        maxDiscountInr: Double,
        minOrderInr: Double,
        active: Boolean
    ): Result<Unit> {
        val docRef = db.collection("promos").document()
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            docRef.set(
                mapOf(
                    "code" to code.trim().uppercase().take(30),
                    "titleEn" to titleEn.trim().take(100),
                    "titleHi" to titleHi.trim().ifBlank { titleEn.trim() }.take(100),
                    "discountPercent" to discountPercent.coerceIn(1L, 90L),
                    "maxDiscountInr" to maxDiscountInr.coerceAtLeast(0.0),
                    "minOrderInr" to minOrderInr.coerceAtLeast(0.0),
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        val path = "settings/platform"
        return try {
            require(isOwnerAdmin()) { "Owner Admin required" }
            db.document(path).set(
                mapOf(
                    "defaultCommissionRate" to settings.defaultCommissionRate.coerceIn(0.0, 0.8),
                    "cancellationFeeInr" to settings.cancellationFeeInr.coerceAtLeast(0.0),
                    "allowFreeCancelBeforeAccept" to settings.allowFreeCancelBeforeAccept,
                    "cashEnabled" to settings.cashEnabled,
                    "upiEnabled" to settings.upiEnabled,
                    "onlineEnabled" to settings.onlineEnabled,
                    "merchantUpiId" to settings.merchantUpiId.trim().take(100),
                    "supportPhone" to settings.supportPhone.trim().take(24),
                    "wsRelayUrl" to settings.wsRelayUrl.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        recipientUid: String,
        title: String,
        body: String,
        type: String,
        bookingId: String
    ): Result<Unit> {
        val docRef = db.collection("notifications").document()
        return try {
            requireUserId()
            docRef.set(
                mapOf(
                    "recipientUid" to recipientUid.take(128),
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(500),
                    "type" to type,
                    "bookingId" to bookingId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
