package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AMhomecareRepository
import com.example.data.LocationWebSocketManager
import com.example.data.OWNER_ADMIN_EMAIL
import com.example.data.PreferencesManager
import com.example.data.WsConnectionState
import com.example.model.AppNotification
import com.example.model.AppRole
import com.example.model.BookingMessage
import com.example.model.BookingStatus
import com.example.model.PlatformSettings
import com.example.model.PromoOffer
import com.example.model.ServiceBooking
import com.example.model.ServiceCategory
import com.example.model.ServiceItem
import com.example.model.SparePartItem
import com.example.model.SubscriptionPlan
import com.example.model.TechnicianLocationPacket
import com.example.model.TechnicianProfile
import com.example.model.TechnicianSubscription
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repo: AMhomecareRepository,
    private val locationWsManager: LocationWebSocketManager,
    private val prefsManager: PreferencesManager,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    val isOwnerAdmin: Boolean = currentUserEmail.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)

    private fun <T> Flow<T>.asUiState(tagName: String, initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w("MainViewModel", "Error observing $tagName", root)
                emit(UiState.Error(root.message ?: "Failed to load $tagName"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val languageState: StateFlow<String> = prefsManager.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "en")

    val darkModeState: StateFlow<Boolean> = prefsManager.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val activeRoleState: StateFlow<AppRole> = prefsManager.activeRoleFlow
        .map { raw ->
            val parsed = AppRole.entries.firstOrNull { it.name == raw } ?: AppRole.CUSTOMER
            if (parsed == AppRole.ADMIN && !isOwnerAdmin) AppRole.CUSTOMER else parsed
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppRole.CUSTOMER)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repo.observeUserProfile(currentUserId).asUiState("userProfile")

    val technicianProfile: StateFlow<UiState<TechnicianProfile?>> =
        repo.observeTechnicianProfile(currentUserId).asUiState("technicianProfile")

    val categories: StateFlow<UiState<List<ServiceCategory>>> =
        repo.observeCategories().asUiState("categories")

    val services: StateFlow<UiState<List<ServiceItem>>> =
        repo.observeServices().asUiState("services")

    val promos: StateFlow<UiState<List<PromoOffer>>> =
        repo.observePromos().asUiState("promos")

    val platformSettings: StateFlow<PlatformSettings> =
        repo.observePlatformSettings()
            .catch { emit(PlatformSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    val customerBookings: StateFlow<UiState<List<ServiceBooking>>> =
        repo.observeCustomerBookings(currentUserId).asUiState("customerBookings")

    val technicianBookings: StateFlow<UiState<List<ServiceBooking>>> =
        repo.observeTechnicianBookings(currentUserId).asUiState("technicianBookings")

    val technicianSubscriptions: StateFlow<UiState<List<TechnicianSubscription>>> =
        repo.observeTechnicianSubscriptions(currentUserId).asUiState("technicianSubscriptions")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        combine(
            repo.observeNotifications(currentUserId),
            if (isOwnerAdmin) repo.observeNotifications("ADMIN") else flowOf(emptyList())
        ) { personal, adminNotes ->
            (personal + adminNotes).distinctBy { it.id }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }.asUiState("notifications")

    // Owner Admin-only streams
    val allBookings: StateFlow<UiState<List<ServiceBooking>>> =
        if (isOwnerAdmin) repo.observeAllBookings().asUiState("allBookings")
        else MutableStateFlow(UiState.Success(emptyList()))

    val allTechnicians: StateFlow<UiState<List<TechnicianProfile>>> =
        if (isOwnerAdmin) repo.observeAllTechnicians().asUiState("allTechnicians")
        else MutableStateFlow(UiState.Success(emptyList()))

    val allCustomers: StateFlow<UiState<List<UserProfile>>> =
        if (isOwnerAdmin) repo.observeAllUsers().asUiState("allCustomers")
        else MutableStateFlow(UiState.Success(emptyList()))

    val allSubscriptions: StateFlow<UiState<List<TechnicianSubscription>>> =
        if (isOwnerAdmin) repo.observeAllSubscriptions().asUiState("allSubscriptions")
        else MutableStateFlow(UiState.Success(emptyList()))

    // Booking chat & spare parts observation
    private val _selectedChatBookingId = MutableStateFlow<String?>(null)
    val bookingMessages: StateFlow<List<BookingMessage>> = _selectedChatBookingId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(emptyList()) else repo.observeBookingMessages(id) }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedPartsBookingId = MutableStateFlow<String?>(null)
    val bookingParts: StateFlow<List<SparePartItem>> = _selectedPartsBookingId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(emptyList()) else repo.observeBookingParts(id) }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // WebSocket Live GPS State
    val wsConnectionState: StateFlow<WsConnectionState> = locationWsManager.wsState
    val wsLocationPacket: StateFlow<TechnicianLocationPacket?> = locationWsManager.incomingLocation

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var gpsBroadcastJob: Job? = null
    private var customerWsListenJob: Job? = null

    init {
        viewModelScope.launch {
            if (isOwnerAdmin) {
                repo.seedInitialCatalogIfNeeded()
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun setToast(msg: String) {
        _toastMessage.value = msg
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (languageState.value == "hi") "en" else "hi"
            prefsManager.setLanguage(next)
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            prefsManager.setDarkMode(!darkModeState.value)
        }
    }

    fun switchRole(role: AppRole) {
        if (role == AppRole.ADMIN && !isOwnerAdmin) {
            _toastMessage.value = "Admin panel is restricted exclusively to the single business owner."
            return
        }
        viewModelScope.launch {
            prefsManager.setActiveRole(role.name)
        }
    }

    fun selectChatBooking(bookingId: String?) {
        _selectedChatBookingId.value = bookingId
    }

    fun selectPartsBooking(bookingId: String?) {
        _selectedPartsBookingId.value = bookingId
    }

    // --- LIVE WEBSOCKET + GPS TRACKING ---

    fun startCustomerLiveTracking(booking: ServiceBooking) {
        locationWsManager.connectForBooking(platformSettings.value.wsRelayUrl, booking.id)
        customerWsListenJob?.cancel()
        customerWsListenJob = viewModelScope.launch {
            // Keep WebSocket open while tracking sheet is visible
        }
    }

    fun stopCustomerLiveTracking() {
        customerWsListenJob?.cancel()
        locationWsManager.disconnect()
    }

    fun startTechnicianGpsBroadcast(booking: ServiceBooking, hasLocationPermission: Boolean) {
        locationWsManager.connectForBooking(platformSettings.value.wsRelayUrl, booking.id)
        gpsBroadcastJob?.cancel()
        gpsBroadcastJob = viewModelScope.launch {
            if (hasLocationPermission) {
                locationWsManager.observeDeviceGps().collectLatest { (lat, lng) ->
                    val packet = TechnicianLocationPacket(
                        bookingId = booking.id,
                        techUid = currentUserId,
                        lat = lat,
                        lng = lng,
                        speedKmh = 26.0,
                        bearing = 45f,
                        source = "WEBSOCKET",
                        timestampMs = System.currentTimeMillis()
                    )
                    locationWsManager.sendLocationFrame(packet)
                    repo.pushLiveGpsToBooking(booking.id, lat, lng)
                }
            } else {
                // If GPS permission is denied on emulator, let tech still step coordinates cleanly
                var step = 0
                val startLat = if (booking.technicianLat != 0.0) booking.technicianLat else booking.customerLat + 0.025
                val startLng = if (booking.technicianLng != 0.0) booking.technicianLng else booking.customerLng + 0.025
                while (true) {
                    val t = ((step % 15) / 15.0)
                    val curLat = startLat + (booking.customerLat - startLat) * t + 0.0005 * sin(step.toDouble())
                    val curLng = startLng + (booking.customerLng - startLng) * t + 0.0005 * cos(step.toDouble())
                    val packet = TechnicianLocationPacket(
                        bookingId = booking.id,
                        techUid = currentUserId,
                        lat = curLat,
                        lng = curLng,
                        speedKmh = 24.0,
                        bearing = 210f,
                        source = "WEBSOCKET",
                        timestampMs = System.currentTimeMillis()
                    )
                    locationWsManager.sendLocationFrame(packet)
                    repo.pushLiveGpsToBooking(booking.id, curLat, curLng)
                    step++
                    delay(4000L)
                }
            }
        }
    }

    fun stopTechnicianGpsBroadcast() {
        gpsBroadcastJob?.cancel()
        gpsBroadcastJob = null
        locationWsManager.disconnect()
    }

    // --- CUSTOMER ACTIONS ---

    fun saveCustomerProfile(
        fullName: String,
        phone: String,
        phoneVerified: Boolean,
        address: String,
        city: String,
        pincode: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.ensureOrSaveUserProfile(
                fullName = fullName,
                email = currentUserEmail,
                phone = phone,
                phoneVerified = phoneVerified,
                address = address,
                city = city,
                pincode = pincode,
                language = languageState.value
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Profile saved" else res.exceptionOrNull()?.message
        }
    }

    fun createBooking(
        service: ServiceItem,
        address: String,
        phone: String,
        problemDescription: String,
        photoUris: List<String>,
        date: String,
        timeSlot: String,
        promoOffer: PromoOffer?,
        onCreated: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (userProfile.value as? UiState.Success)?.data
            val name = profile?.fullName?.ifBlank { currentUserName } ?: currentUserName.ifBlank { "Customer" }
            val res = repo.createBooking(
                customerName = name,
                customerPhone = phone.ifBlank { profile?.phone ?: "" },
                serviceAddress = address,
                customerLat = 28.5677,
                customerLng = 77.2433,
                service = service,
                problemDescription = problemDescription,
                problemPhotoUris = photoUris,
                scheduledDate = date,
                scheduledTimeSlot = timeSlot,
                promoOffer = promoOffer,
                defaultCommissionRate = platformSettings.value.defaultCommissionRate
            )
            _isBusy.value = false
            if (res.isSuccess) {
                _toastMessage.value = "Booking submitted! Owner Admin will assign a verified technician."
                onCreated()
            } else {
                _toastMessage.value = res.exceptionOrNull()?.message ?: "Failed to create booking"
            }
        }
    }

    fun cancelBooking(booking: ServiceBooking, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.cancelBooking(booking, reason)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Booking cancelled" else res.exceptionOrNull()?.message
        }
    }

    fun payBookingBill(booking: ServiceBooking, method: String, paymentRef: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.payBookingBill(booking, method, paymentRef)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Payment updated ($method)" else res.exceptionOrNull()?.message
        }
    }

    fun submitBookingReview(booking: ServiceBooking, rating: Int, reviewText: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitBookingReview(booking, rating, reviewText)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Thank you for your $rating★ review!" else res.exceptionOrNull()?.message
        }
    }

    fun sendChatMessage(booking: ServiceBooking, text: String) {
        viewModelScope.launch {
            val role = activeRoleState.value.name
            val senderName = when (activeRoleState.value) {
                AppRole.ADMIN -> "Owner Admin"
                AppRole.TECHNICIAN -> (technicianProfile.value as? UiState.Success)?.data?.fullName ?: currentUserName
                AppRole.CUSTOMER -> (userProfile.value as? UiState.Success)?.data?.fullName ?: currentUserName
            }
            val res = repo.sendBookingMessage(booking, senderName, role, text)
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    // --- TECHNICIAN ACTIONS ---

    fun saveTechnicianProfile(
        fullName: String,
        phone: String,
        bio: String,
        photoUri: String,
        skills: List<String>,
        categoryIds: List<String>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.registerOrUpdateTechnicianProfile(
                fullName = fullName,
                phone = phone,
                email = currentUserEmail,
                bio = bio,
                photoUri = photoUri,
                skills = skills,
                categoryIds = categoryIds,
                defaultCommissionRate = platformSettings.value.defaultCommissionRate
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Technician profile saved" else res.exceptionOrNull()?.message
        }
    }

    fun toggleTechnicianOnline(tech: TechnicianProfile, online: Boolean) {
        viewModelScope.launch {
            val res = repo.toggleTechnicianOnline(tech, online, tech.currentLat, tech.currentLng)
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun purchaseSubscription(
        tech: TechnicianProfile,
        plan: SubscriptionPlan,
        paymentMethod: String,
        transactionRef: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.purchaseTechnicianSubscription(tech, plan, paymentMethod, transactionRef)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "${plan.titleEn} activated!"
            } else {
                res.exceptionOrNull()?.message ?: "Subscription payment failed"
            }
        }
    }

    fun respondToJob(tech: TechnicianProfile, booking: ServiceBooking, accept: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.respondToAssignedJob(tech, booking, accept, tech.currentLat, tech.currentLng)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                if (accept) "Job accepted" else "Job declined"
            } else {
                res.exceptionOrNull()?.message
            }
        }
    }

    fun advanceJobStatus(
        booking: ServiceBooking,
        nextStatus: BookingStatus,
        hasLocationPermission: Boolean,
        beforePhotos: List<String> = booking.beforePhotoUris,
        afterPhotos: List<String> = booking.afterPhotoUris,
        extraCharge: Double = booking.extraServiceCharge
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val lat = if (booking.technicianLat != 0.0) booking.technicianLat else booking.customerLat + 0.018
            val lng = if (booking.technicianLng != 0.0) booking.technicianLng else booking.customerLng + 0.018
            val res = repo.updateBookingStatusAndGps(
                booking = booking,
                newStatus = nextStatus,
                lat = lat,
                lng = lng,
                beforePhotoUris = beforePhotos,
                afterPhotoUris = afterPhotos,
                extraServiceCharge = extraCharge
            )
            _isBusy.value = false
            if (res.isSuccess) {
                if (nextStatus == BookingStatus.ON_THE_WAY) {
                    startTechnicianGpsBroadcast(booking.copy(technicianLat = lat, technicianLng = lng), hasLocationPermission)
                } else {
                    stopTechnicianGpsBroadcast()
                }
                _toastMessage.value = "Job status updated to ${nextStatus.labelEn}"
            } else {
                _toastMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun addSparePart(booking: ServiceBooking, name: String, quantity: Long, unitPrice: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.addSparePartAndUpdateBill(booking, name, quantity, unitPrice)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Spare part added to bill" else res.exceptionOrNull()?.message
        }
    }

    fun collectCash(booking: ServiceBooking) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.collectCashPayment(booking)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Cash payment confirmed" else res.exceptionOrNull()?.message
        }
    }

    // --- OWNER ADMIN ACTIONS ---

    fun saveCategory(id: String?, nameEn: String, nameHi: String, iconKey: String, active: Boolean, sortOrder: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.saveCategory(id, nameEn, nameHi, iconKey, active, sortOrder)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Category saved" else res.exceptionOrNull()?.message
        }
    }

    fun saveService(
        id: String?,
        categoryId: String,
        nameEn: String,
        nameHi: String,
        descriptionEn: String,
        descriptionHi: String,
        basePrice: Double,
        estimatedMinutes: Long,
        active: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.saveServiceItem(id, categoryId, nameEn, nameHi, descriptionEn, descriptionHi, basePrice, estimatedMinutes, active)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Service saved & live for all users" else res.exceptionOrNull()?.message
        }
    }

    fun deleteService(serviceId: String) {
        viewModelScope.launch {
            val res = repo.deleteServiceItem(serviceId)
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.message
        }
    }

    fun adminUpdateTechnician(techUid: String, approvalStatus: String, commissionRate: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminUpdateTechnician(techUid, approvalStatus, commissionRate)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Technician updated ($approvalStatus)" else res.exceptionOrNull()?.message
        }
    }

    fun adminManageSubscription(tech: TechnicianProfile, plan: SubscriptionPlan?, expireNow: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminGrantOrExpireSubscription(tech, plan, expireNow)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                if (expireNow) "Subscription expired & job acceptance restricted" else "Granted ${plan?.titleEn}"
            } else res.exceptionOrNull()?.message
        }
    }

    fun adminAssignBooking(booking: ServiceBooking, tech: TechnicianProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.assignTechnicianToBooking(booking, tech)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Assigned to ${tech.fullName}" else res.exceptionOrNull()?.message
        }
    }

    fun adminUpdateBookingPaymentOrCancel(
        booking: ServiceBooking,
        status: String? = null,
        paymentStatus: String? = null,
        reason: String? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminUpdateBookingPaymentOrStatus(booking, status, paymentStatus, reason)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Booking updated" else res.exceptionOrNull()?.message
        }
    }

    fun adminToggleBlockCustomer(userUid: String, blocked: Boolean) {
        viewModelScope.launch {
            val res = repo.toggleBlockCustomer(userUid, blocked)
            _toastMessage.value = if (res.isSuccess) (if (blocked) "Customer blocked" else "Customer unblocked") else res.exceptionOrNull()?.message
        }
    }

    fun adminSavePromo(code: String, titleEn: String, titleHi: String, pct: Long, maxDisc: Double, minOrder: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.savePromoOffer(code, titleEn, titleHi, pct, maxDisc, minOrder, true)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Offer $code published" else res.exceptionOrNull()?.message
        }
    }

    fun adminSaveSettings(settings: PlatformSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.savePlatformSettings(settings)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) "Platform settings updated" else res.exceptionOrNull()?.message
        }
    }

    fun adminSendNotification(recipientUid: String, title: String, body: String) {
        viewModelScope.launch {
            val res = repo.sendNotification(recipientUid, title, body, "SYSTEM", "")
            _toastMessage.value = if (res.isSuccess) "Notification sent" else res.exceptionOrNull()?.message
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repo.markNotificationRead(id)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopTechnicianGpsBroadcast()
        stopCustomerLiveTracking()
    }
}
