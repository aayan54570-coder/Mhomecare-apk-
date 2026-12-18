package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.localization.AppStrings
import com.example.model.BookingStatus
import com.example.model.PlatformSettings
import com.example.model.PromoOffer
import com.example.model.ServiceBooking
import com.example.model.ServiceCategory
import com.example.model.ServiceItem
import com.example.model.UserProfile
import com.example.model.formatInr
import com.example.ui.components.InvoiceDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryIconFor
import com.example.ui.components.dialPhone
import com.example.ui.theme.StatusSuccess
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

@Composable
fun CustomerServicesTab(
    categories: List<ServiceCategory>,
    services: List<ServiceItem>,
    promos: List<PromoOffer>,
    userProfile: UserProfile?,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var bookingService by remember { mutableStateOf<ServiceItem?>(null) }

    val activeServices = remember(services, selectedCategoryId, searchQuery) {
        services.filter { svc ->
            svc.active &&
                (selectedCategoryId == null || svc.categoryId == selectedCategoryId) &&
                (searchQuery.isBlank() ||
                    svc.nameEn.contains(searchQuery, ignoreCase = true) ||
                    svc.nameHi.contains(searchQuery, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(146.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_services_1797595482850),
                    contentDescription = strings.tagline,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = "AMhomecare",
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.tagline,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        if (promos.any { it.active }) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(promos.filter { it.active }, key = { it.id }) { promo ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(promo.code, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(if (strings.isHindi) promo.titleHi else promo.titleEn, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(strings.t("Search AC, plumber, electrician...", "एसी, प्लंबर, इलेक्ट्रीशियन खोजें...")) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("service_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text(strings.t("All", "सभी")) }
                    )
                }
                items(categories.filter { it.active }, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id },
                        leadingIcon = { Icon(categoryIconFor(cat.iconKey), contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (strings.isHindi) cat.nameHi else cat.nameEn) }
                    )
                }
            }
        }

        if (activeServices.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_bookings_1797595484276),
                            contentDescription = null,
                            modifier = Modifier.size(120.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            strings.t("No services published yet.", "अभी कोई सेवा उपलब्ध नहीं है।"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            strings.t(
                                "Owner Admin can add services and prices dynamically in the Admin Console.",
                                "मालिक एडमिन पैनल से सेवाएं और कीमतें जोड़ सकते हैं।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(activeServices, key = { it.id }) { svc ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isHindi) svc.nameHi else svc.nameEn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (strings.isHindi) svc.descriptionHi else svc.descriptionEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = formatInr(svc.basePrice),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "~${svc.estimatedMinutes} min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { bookingService = svc },
                            modifier = Modifier.testTag("book_service_${svc.id}")
                        ) {
                            Text(strings.bookNow)
                        }
                    }
                }
            }
        }
    }

    bookingService?.let { svc ->
        CreateBookingDialog(
            service = svc,
            userProfile = userProfile,
            promos = promos.filter { it.active },
            strings = strings,
            onDismiss = { bookingService = null },
            onSubmit = { addr, phone, desc, photos, date, slot, promo ->
                viewModel.createBooking(
                    service = svc,
                    address = addr,
                    phone = phone,
                    problemDescription = desc,
                    photoUris = photos,
                    date = date,
                    timeSlot = slot,
                    promoOffer = promo,
                    onCreated = { bookingService = null }
                )
            }
        )
    }
}

@Composable
private fun CreateBookingDialog(
    service: ServiceItem,
    userProfile: UserProfile?,
    promos: List<PromoOffer>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, List<String>, String, String, PromoOffer?) -> Unit
) {
    val defaultDate = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()) }
    var address by remember { mutableStateOf(userProfile?.address ?: "") }
    var phone by remember { mutableStateOf(userProfile?.phone ?: "") }
    var problemDesc by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(defaultDate) }
    var selectedSlot by remember { mutableStateOf("10:00 AM - 12:00 PM") }
    var selectedPromo by remember { mutableStateOf<PromoOffer?>(null) }
    var photoUris by remember { mutableStateOf<List<String>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3),
        onResult = { uris -> photoUris = uris.map { it.toString() } }
    )

    val timeSlots = listOf("09:00 AM - 11:00 AM", "10:00 AM - 12:00 PM", "02:00 PM - 04:00 PM", "05:00 PM - 07:00 PM")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "${strings.bookNow}: ${if (strings.isHindi) service.nameHi else service.nameEn}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.t("Mobile Number", "मोबाइल नंबर")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("booking_phone_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.t("Service Address", "सेवा का पता")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("booking_address_input")
                )
                OutlinedTextField(
                    value = problemDesc,
                    onValueChange = { problemDesc = it },
                    label = { Text(strings.t("Describe the problem", "समस्या का विवरण लिखें")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("booking_problem_input")
                )
                OutlinedTextField(
                    value = selectedDate,
                    onValueChange = { selectedDate = it },
                    label = { Text(strings.t("Preferred Date", "पसंदीदा तारीख")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(strings.t("Time Slot", "समय स्लॉट"), style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(timeSlots) { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_problem_photos_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (photoUris.isEmpty()) strings.t("Upload Problem Photos", "समस्या की फ़ोटो अपलोड करें")
                        else strings.t("${photoUris.size} photo(s) attached", "${photoUris.size} फ़ोटो संलग्न")
                    )
                }

                if (photoUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(photoUris) { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = strings.t("Problem photo", "समस्या फ़ोटो"),
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                if (promos.isNotEmpty()) {
                    Text(strings.t("Apply Promo Offer", "ऑफ़र लागू करें"), style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(promos, key = { it.id }) { promo ->
                            FilterChip(
                                selected = selectedPromo?.id == promo.id,
                                onClick = { selectedPromo = if (selectedPromo?.id == promo.id) null else promo },
                                label = { Text("${promo.code} (${promo.discountPercent}% off)") }
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val estDiscount = selectedPromo?.let {
                        if (service.basePrice >= it.minOrderInr) minOf(service.basePrice * it.discountPercent / 100.0, it.maxDiscountInr) else 0.0
                    } ?: 0.0
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.t("Estimated Visit Price", "अनुमानित शुल्क"), style = MaterialTheme.typography.bodyMedium)
                        Text(formatInr((service.basePrice - estDiscount).coerceAtLeast(0.0)), fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (address.trim().length >= 3) {
                        onSubmit(address, phone, problemDesc, photoUris, selectedDate, selectedSlot, selectedPromo)
                    }
                },
                enabled = address.trim().length >= 3,
                modifier = Modifier.testTag("confirm_booking_button")
            ) {
                Text(strings.t("Confirm Booking", "बुकिंग कन्फर्म करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelBooking)
            }
        }
    )
}

@Composable
fun CustomerBookingsTab(
    bookings: List<ServiceBooking>,
    settings: PlatformSettings,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    var trackingBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var invoiceBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var chatBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var payBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var cancelBookingTarget by remember { mutableStateOf<ServiceBooking?>(null) }
    var reviewBookingTarget by remember { mutableStateOf<ServiceBooking?>(null) }

    val wsState by viewModel.wsConnectionState.collectAsStateWithLifecycle()
    val wsPacket by viewModel.wsLocationPacket.collectAsStateWithLifecycle()
    val chatMessages by viewModel.bookingMessages.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bookings.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_bookings_1797595484276),
                            contentDescription = null,
                            modifier = Modifier.size(130.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(strings.t("No bookings yet", "अभी कोई बुकिंग नहीं है"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            strings.t("Pick a home service from the Services tab to book.", "बुकिंग करने के लिए सेवाएं टैब से सेवा चुनें।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(bookings, key = { it.id }) { booking ->
            val status = BookingStatus.fromRaw(booking.status)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(booking.serviceName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${booking.scheduledDate} • ${booking.scheduledTimeSlot}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(status, strings)
                    }

                    Text(booking.serviceAddress, style = MaterialTheme.typography.bodySmall)

                    if (booking.technicianName.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        "${strings.t("Technician", "टेक्नीशियन")}: ${booking.technicianName}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(booking.technicianPhone, style = MaterialTheme.typography.bodySmall)
                                }
                                Row {
                                    OutlinedButton(onClick = { dialPhone(context, booking.technicianPhone) }) {
                                        Icon(Icons.Default.Call, contentDescription = strings.callTech, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.callTech)
                                    }
                                }
                            }
                        }
                    }

                    if (status == BookingStatus.ON_THE_WAY) {
                        Button(
                            onClick = { trackingBooking = booking },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.fillMaxWidth().testTag("live_track_${booking.id}")
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.trackLive)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatInr(booking.totalAmount)} • ${booking.paymentStatus}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (booking.technicianUid.isNotBlank() && status != BookingStatus.CANCELLED) {
                                OutlinedButton(onClick = {
                                    viewModel.selectChatBooking(booking.id)
                                    chatBooking = booking
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.chat)
                                }
                            }
                            OutlinedButton(onClick = { invoiceBooking = booking }) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.t("Bill", "बिल"))
                            }
                        }
                    }

                    if (status in listOf(BookingStatus.PENDING_ADMIN, BookingStatus.ASSIGNED, BookingStatus.ACCEPTED)) {
                        TextButton(
                            onClick = { cancelBookingTarget = booking },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (status == BookingStatus.ACCEPTED && !settings.allowFreeCancelBeforeAccept)
                                    "${strings.cancelBooking} (${formatInr(settings.cancellationFeeInr)} fee)"
                                else strings.cancelBooking
                            )
                        }
                    }

                    if (status == BookingStatus.WORK_COMPLETED) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (booking.paymentStatus == "PENDING") {
                                Button(
                                    onClick = { payBooking = booking },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.payBill)
                                }
                            }
                            if (booking.rating == 0L) {
                                OutlinedButton(
                                    onClick = { reviewBookingTarget = booking },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.rateService)
                                }
                            } else {
                                Text(
                                    text = "★ ${booking.rating}/5 ${booking.reviewText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusSuccess
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    trackingBooking?.let { bk ->
        val latest = bookings.firstOrNull { it.id == bk.id } ?: bk
        LiveTrackingDialog(
            booking = latest,
            wsState = wsState,
            wsPacket = wsPacket,
            strings = strings,
            onStartTracking = { viewModel.startCustomerLiveTracking(latest) },
            onStopTracking = { viewModel.stopCustomerLiveTracking() },
            onOpenChat = {
                viewModel.selectChatBooking(latest.id)
                chatBooking = latest
            },
            onDismiss = { trackingBooking = null }
        )
    }

    invoiceBooking?.let { bk ->
        InvoiceDialog(booking = bk, strings = strings, onDismiss = { invoiceBooking = null })
    }

    chatBooking?.let { bk ->
        com.example.ui.components.BookingChatDialog(
            booking = bk,
            messages = chatMessages,
            currentUid = viewModel.currentUserId,
            strings = strings,
            onSendMessage = { text -> viewModel.sendChatMessage(bk, text) },
            onDismiss = {
                viewModel.selectChatBooking(null)
                chatBooking = null
            }
        )
    }

    payBooking?.let { bk ->
        PaymentCheckoutDialog(
            booking = bk,
            settings = settings,
            strings = strings,
            onPay = { method, ref ->
                if (method == "UPI") {
                    val uri = Uri.parse(
                        "upi://pay?pa=${Uri.encode(settings.merchantUpiId)}&pn=AMhomecare&am=${bk.totalAmount}&cu=INR&tn=${Uri.encode("Booking ${bk.id.take(6)}")}"
                    )
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    try { context.startActivity(intent) } catch (_: Exception) {}
                }
                viewModel.payBookingBill(bk, method, ref)
                payBooking = null
            },
            onDismiss = { payBooking = null }
        )
    }

    cancelBookingTarget?.let { bk ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { cancelBookingTarget = null },
            title = { Text(strings.t("Cancel Booking?", "बुकिंग रद्द करें?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (BookingStatus.fromRaw(bk.status) == BookingStatus.ACCEPTED)
                            strings.t("Cancellation fee rule: ${formatInr(settings.cancellationFeeInr)} may apply.", "नियम: ${formatInr(settings.cancellationFeeInr)} शुल्क लागू हो सकता है।")
                        else strings.t("Free cancellation before technician accepts.", "टेक्नीशियन स्वीकार करने से पहले निःशुल्क रद्दीकरण।")
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(strings.t("Reason", "कारण")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.cancelBooking(bk, reason.ifBlank { "Customer cancelled" })
                    cancelBookingTarget = null
                }) {
                    Text(strings.t("Confirm Cancel", "रद्द करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelBookingTarget = null }) { Text(strings.t("Back", "वापस")) }
            }
        )
    }

    reviewBookingTarget?.let { bk ->
        var stars by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewBookingTarget = null },
            title = { Text(strings.rateService) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { s ->
                            FilterChip(
                                selected = stars >= s,
                                onClick = { stars = s },
                                label = { Text("$s★") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text(strings.t("Share feedback", "अपना अनुभव लिखें")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.submitBookingReview(bk, stars, comment)
                    reviewBookingTarget = null
                }) {
                    Text(strings.t("Submit Review", "रिव्यू भेजें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewBookingTarget = null }) { Text(strings.cancelBooking) }
            }
        )
    }
}

@Composable
private fun PaymentCheckoutDialog(
    booking: ServiceBooking,
    settings: PlatformSettings,
    strings: AppStrings,
    onPay: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMethod by remember {
        mutableStateOf(
            when {
                settings.upiEnabled -> "UPI"
                settings.onlineEnabled -> "ONLINE"
                else -> "CASH"
            }
        )
    }
    var txnRef by remember { mutableStateOf("PAY-${booking.id.take(6).uppercase()}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.payBill}: ${formatInr(booking.totalAmount)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (settings.upiEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { selectedMethod = "UPI" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedMethod == "UPI", onClick = { selectedMethod = "UPI" })
                        Text("UPI (${settings.merchantUpiId})")
                    }
                }
                if (settings.onlineEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { selectedMethod = "ONLINE" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedMethod == "ONLINE", onClick = { selectedMethod = "ONLINE" })
                        Text(strings.t("Online Card / NetBanking", "ऑनलाइन कार्ड / नेटबैंकिंग"))
                    }
                }
                if (settings.cashEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { selectedMethod = "CASH" },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedMethod == "CASH", onClick = { selectedMethod = "CASH" })
                        Text(strings.t("Cash to Technician", "टेक्नीशियन को नकद भुगतान"))
                    }
                }
                OutlinedTextField(
                    value = txnRef,
                    onValueChange = { txnRef = it },
                    label = { Text(strings.t("Reference / UTR", "रेफरेंस / UTR")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onPay(selectedMethod, txnRef) }) {
                Text(strings.t("Confirm Payment", "भुगतान कन्फर्म करें"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelBooking) }
        }
    )
}

@Composable
fun CustomerProfileTab(
    userProfile: UserProfile?,
    currentEmail: String,
    currentName: String,
    isDarkMode: Boolean,
    strings: AppStrings,
    viewModel: MainViewModel,
    onSignOut: () -> Unit
) {
    var fullName by remember(userProfile) { mutableStateOf(userProfile?.fullName?.ifBlank { currentName } ?: currentName) }
    var phone by remember(userProfile) { mutableStateOf(userProfile?.phone ?: "") }
    var phoneVerified by remember(userProfile) { mutableStateOf(userProfile?.phoneVerified ?: false) }
    var address by remember(userProfile) { mutableStateOf(userProfile?.address ?: "") }
    var city by remember(userProfile) { mutableStateOf(userProfile?.city ?: "New Delhi") }
    var pincode by remember(userProfile) { mutableStateOf(userProfile?.pincode ?: "") }

    // Mobile OTP verification dialog state
    var showOtpDialog by remember { mutableStateOf(false) }
    var generatedOtp by remember { mutableStateOf("") }
    var enteredOtp by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(strings.t("Account & Preferences", "खाता और प्राथमिकताएं"), style = MaterialTheme.typography.headlineSmall)
        Text(currentEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text(strings.t("Full Name", "पूरा नाम")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = phone,
                onValueChange = {
                    phone = it
                    phoneVerified = false
                },
                label = { Text(strings.t("Mobile Number", "मोबाइल नंबर")) },
                leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            if (phoneVerified) {
                Surface(color = StatusSuccess.copy(alpha = 0.14f), shape = RoundedCornerShape(10.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("OTP", color = StatusSuccess, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        if (phone.trim().length >= 10) {
                            generatedOtp = Random.nextInt(100000, 999999).toString()
                            enteredOtp = ""
                            otpError = null
                            showOtpDialog = true
                        } else {
                            viewModel.setToast(strings.t("Enter a valid 10-digit mobile number", "मान्य 10-अंकीय मोबाइल नंबर दर्ज करें"))
                        }
                    }
                ) {
                    Text(strings.t("Verify OTP", "OTP सत्यापित करें"))
                }
            }
        }

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(strings.t("Default Address", "पता")) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text(strings.t("City", "शहर")) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = pincode,
                onValueChange = { pincode = it },
                label = { Text(strings.t("Pincode", "पिनकोड")) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = { viewModel.saveCustomerProfile(fullName, phone, phoneVerified, address, city, pincode) },
            modifier = Modifier.fillMaxWidth().testTag("save_customer_profile_button")
        ) {
            Text(strings.t("Save Profile", "प्रोफ़ाइल सहेजें"))
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.t("Hindi / English", "हिन्दी / English"))
                    }
                    Switch(checked = strings.isHindi, onCheckedChange = { viewModel.toggleLanguage() })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DarkMode, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.t("Dark Mode", "डार्क मोड"))
                    }
                    Switch(checked = isDarkMode, onCheckedChange = { viewModel.toggleDarkMode() })
                }
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
        ) {
            Text(strings.signOut)
        }
    }

    if (showOtpDialog) {
        AlertDialog(
            onDismissRequest = { showOtpDialog = false },
            title = { Text(strings.t("Mobile OTP Verification", "मोबाइल OTP सत्यापन")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        strings.t(
                            "Verification OTP for $phone: $generatedOtp",
                            "$phone के लिए OTP कोड: $generatedOtp"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = enteredOtp,
                        onValueChange = { enteredOtp = it },
                        label = { Text("6-digit OTP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    otpError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (enteredOtp.trim() == generatedOtp) {
                        phoneVerified = true
                        showOtpDialog = false
                        viewModel.saveCustomerProfile(fullName, phone, true, address, city, pincode)
                    } else {
                        otpError = strings.t("Invalid OTP code", "गलत OTP कोड")
                    }
                }) {
                    Text(strings.t("Verify", "सत्यापित करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOtpDialog = false }) { Text(strings.cancelBooking) }
            }
        )
    }
}
