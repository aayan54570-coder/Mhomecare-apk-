package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppRole(val labelEn: String, val labelHi: String) {
    CUSTOMER("Customer", "ग्राहक"),
    TECHNICIAN("Technician", "टेक्नीशियन"),
    ADMIN("Owner Admin", "मालिक एडमिन")
}

enum class BookingStatus(val raw: String, val labelEn: String, val labelHi: String) {
    PENDING_ADMIN("PENDING_ADMIN", "Pending Assignment", "असाइनमेंट लंबित"),
    ASSIGNED("ASSIGNED", "Tech Assigned", "टेक्नीशियन नियुक्त"),
    ACCEPTED("ACCEPTED", "Accepted", "स्वीकृत"),
    ON_THE_WAY("ON_THE_WAY", "On the Way", "रास्ते में"),
    ARRIVED("ARRIVED", "Arrived", "पहुंच गए"),
    WORK_STARTED("WORK_STARTED", "Work Started", "काम शुरू"),
    WORK_COMPLETED("WORK_COMPLETED", "Work Completed", "काम पूरा"),
    CANCELLED("CANCELLED", "Cancelled", "रद्द");

    companion object {
        fun fromRaw(raw: String): BookingStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING_ADMIN
    }
}

enum class ApprovalStatus(val raw: String, val labelEn: String, val labelHi: String) {
    PENDING("PENDING", "Pending Owner Approval", "अनुमोदन लंबित"),
    APPROVED("APPROVED", "Approved", "स्वीकृत"),
    REJECTED("REJECTED", "Rejected", "अस्वीकृत"),
    BLOCKED("BLOCKED", "Blocked", "ब्लॉक किया गया");

    companion object {
        fun fromRaw(raw: String): ApprovalStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

enum class SubscriptionPlan(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val durationDays: Long,
    val priceInr: Double,
    val badgeEn: String,
    val badgeHi: String
) {
    ONE_DAY("1_DAY", "1 Day Pass", "1 दिन पास", 1L, 299.0, "Quick Trial", "त्वरित पास"),
    ONE_MONTH("1_MONTH", "1 Month Pro", "1 महीना प्रो", 30L, 999.0, "Popular", "लोकप्रिय"),
    THREE_MONTHS("3_MONTHS", "3 Months Growth", "3 महीने ग्रोथ", 90L, 2500.0, "Save ₹497", "₹497 बचत"),
    ONE_YEAR("1_YEAR", "1 Year Business", "1 साल बिजनेस", 365L, 7500.0, "Best Value", "सर्वश्रेष्ठ वैल्यू");

    companion object {
        fun fromId(id: String): SubscriptionPlan? = entries.firstOrNull { it.id == id }
    }
}

fun formatInr(amount: Double): String {
    val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
    format.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    format.minimumFractionDigits = 0
    return "₹${format.format(amount)}"
}

fun formatDateTimeMs(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(Date(epochMs))
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val phoneVerified: Boolean = false,
    val address: String = "",
    val city: String = "",
    val pincode: String = "",
    val language: String = "en",
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TechnicianProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val bio: String = "",
    val photoUri: String = "",
    val skills: List<String> = emptyList(),
    val categoryIds: List<String> = emptyList(),
    val approvalStatus: String = "PENDING",
    val online: Boolean = false,
    val commissionRate: Double = 0.20,
    val subscriptionPlanId: String = "NONE",
    val subscriptionStatus: String = "INACTIVE",
    val subscriptionExpiresAtMs: Long = 0L,
    val lastSubscriptionId: String = "",
    val ratingAvg: Double = 0.0,
    val ratingCount: Long = 0L,
    val completedJobsCount: Long = 0L,
    val totalEarnings: Double = 0.0,
    val currentLat: Double = 28.6139,
    val currentLng: Double = 77.2090,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasActiveSubscription(nowMs: Long = System.currentTimeMillis()): Boolean {
        return subscriptionStatus == "ACTIVE" && subscriptionExpiresAtMs > nowMs
    }

    fun isApprovedAndActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        return approvalStatus == "APPROVED" && hasActiveSubscription(nowMs)
    }
}

@Keep
@IgnoreExtraProperties
data class TechnicianSubscription(
    @DocumentId val id: String = "",
    val techUid: String = "",
    val techName: String = "",
    val planId: String = "1_MONTH",
    val planLabel: String = "",
    val amountInr: Double = 0.0,
    val durationDays: Long = 0L,
    val paymentMethod: String = "UPI",
    val paymentStatus: String = "PAID",
    val transactionRef: String = "",
    val startsAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceCategory(
    @DocumentId val id: String = "",
    val nameEn: String = "",
    val nameHi: String = "",
    val iconKey: String = "build",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceItem(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val nameEn: String = "",
    val nameHi: String = "",
    val descriptionEn: String = "",
    val descriptionHi: String = "",
    val basePrice: Double = 0.0,
    val estimatedMinutes: Long = 60L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceBooking(
    @DocumentId val id: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val serviceAddress: String = "",
    val customerLat: Double = 28.5677,
    val customerLng: Double = 77.2433,
    val serviceId: String = "",
    val serviceName: String = "",
    val categoryId: String = "",
    val basePrice: Double = 0.0,
    val problemDescription: String = "",
    val problemPhotoUris: List<String> = emptyList(),
    val scheduledDate: String = "",
    val scheduledTimeSlot: String = "",
    val status: String = "PENDING_ADMIN",
    val technicianUid: String = "",
    val technicianName: String = "",
    val technicianPhone: String = "",
    val technicianLat: Double = 0.0,
    val technicianLng: Double = 0.0,
    val beforePhotoUris: List<String> = emptyList(),
    val afterPhotoUris: List<String> = emptyList(),
    val extraServiceCharge: Double = 0.0,
    val sparePartsSummary: String = "",
    val sparePartsTotal: Double = 0.0,
    val promoCode: String = "",
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val commissionRate: Double = 0.20,
    val commissionAmount: Double = 0.0,
    val technicianNetEarning: Double = 0.0,
    val paymentMethod: String = "UNPAID",
    val paymentStatus: String = "PENDING",
    val paymentRef: String = "",
    val rating: Long = 0L,
    val reviewText: String = "",
    val cancellationReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookingMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "CUSTOMER",
    val text: String = "",
    val customerUid: String = "",
    val technicianUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SparePartItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val totalPrice: Double = 0.0,
    val customerUid: String = "",
    val technicianUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "BOOKING",
    val bookingId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PromoOffer(
    @DocumentId val id: String = "",
    val code: String = "",
    val titleEn: String = "",
    val titleHi: String = "",
    val discountPercent: Long = 10L,
    val maxDiscountInr: Double = 200.0,
    val minOrderInr: Double = 299.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val defaultCommissionRate: Double = 0.20,
    val cancellationFeeInr: Double = 99.0,
    val allowFreeCancelBeforeAccept: Boolean = true,
    val cashEnabled: Boolean = true,
    val upiEnabled: Boolean = true,
    val onlineEnabled: Boolean = true,
    val merchantUpiId: String = "amhomecare@upi",
    val supportPhone: String = "+919876543210",
    val wsRelayUrl: String = "wss://echo.websocket.events",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TechnicianLocationPacket(
    val bookingId: String,
    val techUid: String,
    val lat: Double,
    val lng: Double,
    val speedKmh: Double,
    val bearing: Float,
    val source: String, // "WEBSOCKET" or "FIRESTORE"
    val timestampMs: Long
)
