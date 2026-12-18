package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.localization.AppStrings
import com.example.model.ApprovalStatus
import com.example.model.BookingStatus
import com.example.model.PlatformSettings
import com.example.model.ServiceBooking
import com.example.model.ServiceCategory
import com.example.model.SubscriptionPlan
import com.example.model.TechnicianProfile
import com.example.model.TechnicianSubscription
import com.example.model.UserProfile
import com.example.model.formatDateTimeMs
import com.example.model.formatInr
import com.example.ui.components.BookingChatDialog
import com.example.ui.components.InvoiceDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.dialPhone
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.MainViewModel

@Composable
fun TechnicianJobsTab(
    techProfile: TechnicianProfile?,
    userProfile: UserProfile?,
    categories: List<ServiceCategory>,
    bookings: List<ServiceBooking>,
    strings: AppStrings,
    viewModel: MainViewModel,
    onNavigateToSubscription: () -> Unit
) {
    val context = LocalContext.current
    if (techProfile == null) {
        TechnicianProfileEditor(
            techProfile = null,
            userProfile = userProfile,
            categories = categories,
            strings = strings,
            viewModel = viewModel
        )
        return
    }

    val approval = ApprovalStatus.fromRaw(techProfile.approvalStatus)
    val subActive = techProfile.hasActiveSubscription()
    var pendingOnTheWayBooking by remember { mutableStateOf<ServiceBooking?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        pendingOnTheWayBooking?.let { bk ->
            viewModel.advanceJobStatus(bk, BookingStatus.ON_THE_WAY, granted)
        }
        pendingOnTheWayBooking = null
    }

    var addPartBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var extraChargeBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var invoiceBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var chatBooking by remember { mutableStateOf<ServiceBooking?>(null) }
    var photoUpdateTarget by remember { mutableStateOf<Pair<ServiceBooking, Boolean>?>(null) } // true=before, false=after
    val chatMessages by viewModel.bookingMessages.collectAsStateWithLifecycle()

    val workPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3)
    ) { uris ->
        val target = photoUpdateTarget ?: return@rememberLauncherForActivityResult
        val (bk, isBefore) = target
        val uriStrings = uris.map { it.toString() }
        if (uriStrings.isNotEmpty()) {
            viewModel.advanceJobStatus(
                booking = bk,
                nextStatus = BookingStatus.fromRaw(bk.status),
                hasLocationPermission = false,
                beforePhotos = if (isBefore) (bk.beforePhotoUris + uriStrings).take(5) else bk.beforePhotoUris,
                afterPhotos = if (!isBefore) (bk.afterPhotoUris + uriStrings).take(5) else bk.afterPhotoUris
            )
        }
        photoUpdateTarget = null
    }

    val activeJobs = bookings.filter {
        it.status !in listOf(BookingStatus.WORK_COMPLETED.raw, BookingStatus.CANCELLED.raw)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Approval & Online Control Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(techProfile.fullName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (strings.isHindi) approval.labelHi else approval.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (approval == ApprovalStatus.APPROVED) StatusSuccess else StatusWarning
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (techProfile.online) strings.goOnline else strings.offlineNow,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Switch(
                                checked = techProfile.online && subActive && approval == ApprovalStatus.APPROVED,
                                enabled = approval == ApprovalStatus.APPROVED && subActive,
                                onCheckedChange = { checked -> viewModel.toggleTechnicianOnline(techProfile, checked) },
                                modifier = Modifier.testTag("tech_online_switch")
                            )
                        }
                    }

                    if (approval != ApprovalStatus.APPROVED) {
                        Surface(
                            color = StatusWarning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.t(
                                    "Waiting for Owner Admin approval before accepting jobs.",
                                    "काम स्वीकार करने से पहले मालिक एडमिन के अनुमोदन की प्रतीक्षा है।"
                                ),
                                color = StatusWarning,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!subActive) {
                        Surface(
                            color = StatusError.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = StatusError)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = strings.subscriptionExpiredLock,
                                        color = StatusError,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Button(
                                    onClick = onNavigateToSubscription,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.fillMaxWidth().testTag("renew_subscription_cta")
                                ) {
                                    Text(strings.t("Activate Plan (₹299 – ₹7,500)", "प्लान सक्रिय करें (₹299 – ₹7,500)"))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeJobs.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_bookings_1797595484276),
                            contentDescription = null,
                            modifier = Modifier.size(120.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(strings.t("No active job requests", "कोई सक्रिय काम नहीं है"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            strings.t(
                                "Assigned jobs from the Owner Admin will appear here in real time.",
                                "मालिक एडमिन द्वारा दिए गए काम यहाँ तुरंत दिखेंगे।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(activeJobs, key = { it.id }) { booking ->
            val status = BookingStatus.fromRaw(booking.status)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(booking.serviceName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${booking.customerName} • ${booking.scheduledDate} ${booking.scheduledTimeSlot}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(status, strings)
                    }

                    Text("${strings.t("Address", "पता")}: ${booking.serviceAddress}", style = MaterialTheme.typography.bodySmall)
                    if (booking.problemDescription.isNotBlank()) {
                        Text("${strings.t("Issue", "समस्या")}: ${booking.problemDescription}", style = MaterialTheme.typography.bodySmall)
                    }

                    if (booking.problemPhotoUris.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(booking.problemPhotoUris) { uri ->
                                AsyncImage(
                                    model = uri,
                                    contentDescription = strings.t("Customer photo", "ग्राहक फ़ोटो"),
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { dialPhone(context, booking.customerPhone) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.callCustomer)
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.selectChatBooking(booking.id)
                                chatBooking = booking
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.chat)
                        }
                    }

                    HorizontalDivider()

                    // Job workflow buttons
                    when (status) {
                        BookingStatus.ASSIGNED -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.respondToJob(techProfile, booking, accept = false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.t("Reject", "अस्वीकार"))
                                }
                                Button(
                                    onClick = { viewModel.respondToJob(techProfile, booking, accept = true) },
                                    enabled = subActive && approval == ApprovalStatus.APPROVED,
                                    modifier = Modifier.weight(1f).testTag("accept_job_${booking.id}")
                                ) {
                                    Text(if (subActive) strings.t("Accept Job", "काम स्वीकार करें") else strings.t("Plan Expired", "प्लान समाप्त"))
                                }
                            }
                        }

                        BookingStatus.ACCEPTED -> {
                            Button(
                                onClick = {
                                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (fine || coarse) {
                                        viewModel.advanceJobStatus(booking, BookingStatus.ON_THE_WAY, true)
                                    } else {
                                        pendingOnTheWayBooking = booking
                                        locationPermissionLauncher.launch(
                                            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                                        )
                                    }
                                },
                                enabled = subActive,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.fillMaxWidth().testTag("start_on_the_way_${booking.id}")
                            ) {
                                Icon(Icons.Default.GpsFixed, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.t("On the Way (Start Live GPS)", "रास्ते में (लाइव GPS शुरू करें)"))
                            }
                        }

                        BookingStatus.ON_THE_WAY -> {
                            Button(
                                onClick = { viewModel.advanceJobStatus(booking, BookingStatus.ARRIVED, false) },
                                enabled = subActive,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(strings.t("Mark Arrived at Customer", "ग्राहक के पास पहुंच गए"))
                            }
                        }

                        BookingStatus.ARRIVED -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoUpdateTarget = booking to true
                                        workPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.t("Before Photo", "पहले की फ़ोटो"))
                                }
                                Button(
                                    onClick = { viewModel.advanceJobStatus(booking, BookingStatus.WORK_STARTED, false) },
                                    enabled = subActive,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.t("Start Work", "काम शुरू करें"))
                                }
                            }
                        }

                        BookingStatus.WORK_STARTED -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { addPartBooking = booking },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.t("Spare Part", "स्पेयर पार्ट"))
                                    }
                                    OutlinedButton(
                                        onClick = { extraChargeBooking = booking },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(strings.t("Extra Charge", "अतिरिक्त शुल्क"))
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            photoUpdateTarget = booking to false
                                            workPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.t("After Photo", "बाद की फ़ोटो"))
                                    }
                                    OutlinedButton(
                                        onClick = { invoiceBooking = booking },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.t("Preview Bill", "बिल देखें"))
                                    }
                                }
                                Button(
                                    onClick = { viewModel.advanceJobStatus(booking, BookingStatus.WORK_COMPLETED, false) },
                                    enabled = subActive,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.t("Complete Work & Send Bill (${formatInr(booking.totalAmount)})", "काम पूरा करें और बिल भेजें (${formatInr(booking.totalAmount)})"))
                                }
                            }
                        }

                        else -> {}
                    }
                }
            }
        }
    }

    addPartBooking?.let { bk ->
        var partName by remember { mutableStateOf("") }
        var qtyText by remember { mutableStateOf("1") }
        var priceText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addPartBooking = null },
            title = { Text(strings.t("Add Spare Part", "स्पेयर पार्ट जोड़ें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = partName, onValueChange = { partName = it }, label = { Text(strings.t("Part Name", "पार्ट का नाम")) }, singleLine = true)
                    OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text(strings.t("Quantity", "मात्रा")) }, singleLine = true)
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text(strings.t("Unit Price (₹)", "कीमत (₹)")) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val qty = qtyText.toLongOrNull() ?: 1L
                    val unit = priceText.toDoubleOrNull() ?: 0.0
                    viewModel.addSparePart(bk, partName, qty, unit)
                    addPartBooking = null
                }) { Text(strings.t("Add to Bill", "बिल में जोड़ें")) }
            },
            dismissButton = { TextButton(onClick = { addPartBooking = null }) { Text(strings.cancelBooking) } }
        )
    }

    extraChargeBooking?.let { bk ->
        var chargeText by remember { mutableStateOf(bk.extraServiceCharge.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { extraChargeBooking = null },
            title = { Text(strings.t("Extra Service Charge (₹)", "अतिरिक्त सेवा शुल्क (₹)")) },
            text = {
                OutlinedTextField(value = chargeText, onValueChange = { chargeText = it }, label = { Text("₹") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    val extra = chargeText.toDoubleOrNull() ?: 0.0
                    viewModel.advanceJobStatus(bk, BookingStatus.fromRaw(bk.status), false, extraCharge = extra)
                    extraChargeBooking = null
                }) { Text(strings.t("Update Bill", "बिल अपडेट करें")) }
            },
            dismissButton = { TextButton(onClick = { extraChargeBooking = null }) { Text(strings.cancelBooking) } }
        )
    }

    invoiceBooking?.let { bk ->
        InvoiceDialog(booking = bk, strings = strings, onDismiss = { invoiceBooking = null })
    }

    chatBooking?.let { bk ->
        BookingChatDialog(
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
}

@Composable
fun TechnicianSubscriptionTab(
    techProfile: TechnicianProfile?,
    subscriptions: List<TechnicianSubscription>,
    settings: PlatformSettings,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    var checkoutPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }

    if (techProfile == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                strings.t("Register your Technician Profile in the Jobs tab first.", "पहले काम टैब में अपना टेक्नीशियन प्रोफ़ाइल पंजीकृत करें।"),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        return
    }

    val isActive = techProfile.hasActiveSubscription()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_tech_pro_banner_1797595482389),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFF4A261))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isActive) strings.t("Subscription Active", "सब्सक्रिप्शन सक्रिय है")
                            else strings.t("Subscription Inactive / Expired", "सब्सक्रिप्शन निष्क्रिय / समाप्त"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(
                            text = if (isActive) "${strings.t("Plan", "प्लान")}: ${techProfile.subscriptionPlanId}"
                            else strings.t("Choose a plan below to accept jobs", "काम स्वीकार करने के लिए प्लान चुनें"),
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (techProfile.subscriptionExpiresAtMs > 0L) {
                            Text(
                                text = "${strings.t("Expires", "समाप्ति")}: ${formatDateTimeMs(techProfile.subscriptionExpiresAtMs)}",
                                color = Color(0xFFF4A261),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = strings.t("Technician Subscription Plans (INR)", "टेक्नीशियन सब्सक्रिप्शन प्लान (₹)"),
                style = MaterialTheme.typography.titleLarge
            )
        }

        items(SubscriptionPlan.entries, key = { it.id }) { plan ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (strings.isHindi) plan.titleHi else plan.titleEn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(99.dp)) {
                                Text(
                                    text = if (strings.isHindi) plan.badgeHi else plan.badgeEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${plan.durationDays} ${strings.t("day(s) full job acceptance access", "दिन पूर्ण कार्य स्वीकृति एक्सेस")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatInr(plan.priceInr),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { checkoutPlan = plan },
                            modifier = Modifier.testTag("buy_plan_${plan.id}")
                        ) {
                            Text(strings.t("Activate", "सक्रिय करें"))
                        }
                    }
                }
            }
        }

        item {
            Text(strings.t("Subscription Billing History", "बिलिंग इतिहास"), style = MaterialTheme.typography.titleMedium)
        }

        items(subscriptions, key = { it.id }) { sub ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${sub.planLabel} (${sub.paymentMethod})", style = MaterialTheme.typography.titleSmall)
                        Text("${sub.transactionRef} • ${formatDateTimeMs(sub.expiresAtMs)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(formatInr(sub.amountInr), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    checkoutPlan?.let { plan ->
        var method by remember(plan.id) { mutableStateOf("UPI") }
        var txnRef by remember(plan.id) { mutableStateOf("SUB-${plan.id}-${System.currentTimeMillis().toString().takeLast(4)}") }
        AlertDialog(
            onDismissRequest = { checkoutPlan = null },
            title = { Text("${plan.titleEn} — ${formatInr(plan.priceInr)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().clickable { method = "UPI" }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = method == "UPI", onClick = { method = "UPI" })
                        Text("UPI (${settings.merchantUpiId})")
                    }
                    Row(modifier = Modifier.fillMaxWidth().clickable { method = "ONLINE" }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = method == "ONLINE", onClick = { method = "ONLINE" })
                        Text(strings.t("Online Card / NetBanking", "ऑनलाइन कार्ड / नेटबैंकिंग"))
                    }
                    OutlinedTextField(
                        value = txnRef,
                        onValueChange = { txnRef = it },
                        label = { Text(strings.t("Transaction / UTR Ref", "लेनदेन संदर्भ")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (method == "UPI") {
                        val uri = Uri.parse("upi://pay?pa=${Uri.encode(settings.merchantUpiId)}&pn=AMhomecare&am=${plan.priceInr}&cu=INR&tn=${Uri.encode(plan.titleEn)}")
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                    }
                    viewModel.purchaseSubscription(techProfile, plan, method, txnRef)
                    checkoutPlan = null
                }) {
                    Text(strings.t("Pay & Activate", "भुगतान और सक्रिय करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { checkoutPlan = null }) { Text(strings.cancelBooking) }
            }
        )
    }
}

@Composable
fun TechnicianEarningsTab(
    techProfile: TechnicianProfile?,
    bookings: List<ServiceBooking>,
    categories: List<ServiceCategory>,
    userProfile: UserProfile?,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    var showProfileEdit by remember { mutableStateOf(false) }
    val completed = bookings.filter { it.status == BookingStatus.WORK_COMPLETED.raw }
    val totalNet = completed.sumOf { it.technicianNetEarning }

    if (showProfileEdit || techProfile == null) {
        TechnicianProfileEditor(
            techProfile = techProfile,
            userProfile = userProfile,
            categories = categories,
            strings = strings,
            viewModel = viewModel,
            onDone = { showProfileEdit = false }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.t("Net Technician Earnings", "टेक्नीशियन की शुद्ध कमाई"), style = MaterialTheme.typography.labelLarge)
                    Text(formatInr(totalNet), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${completed.size} ${strings.t("completed jobs", "पूर्ण कार्य")} • ${(techProfile.commissionRate * 100).toInt()}% ${strings.t("platform fee", "प्लेटफ़ॉर्म शुल्क")}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = { showProfileEdit = true }) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.t("Edit Tech Profile & Skills", "प्रोफ़ाइल और कौशल बदलें"))
                    }
                }
            }
        }

        items(completed, key = { it.id }) { bk ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(bk.serviceName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(formatInr(bk.technicianNetEarning), fontWeight = FontWeight.Bold, color = StatusSuccess)
                    }
                    Text("${bk.customerName} • ${bk.scheduledDate}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${strings.t("Gross Bill", "कुल बिल")}: ${formatInr(bk.totalAmount)} | ${strings.t("Payment", "भुगतान")}: ${bk.paymentStatus} (${bk.paymentMethod})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (bk.paymentStatus == "PENDING") {
                        Button(onClick = { viewModel.collectCash(bk) }) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.t("Confirm Cash Collected", "नकद भुगतान प्राप्त"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TechnicianProfileEditor(
    techProfile: TechnicianProfile?,
    userProfile: UserProfile?,
    categories: List<ServiceCategory>,
    strings: AppStrings,
    viewModel: MainViewModel,
    onDone: () -> Unit = {}
) {
    var fullName by remember(techProfile) { mutableStateOf(techProfile?.fullName ?: userProfile?.fullName ?: viewModel.currentUserName) }
    var phone by remember(techProfile) { mutableStateOf(techProfile?.phone ?: userProfile?.phone ?: "") }
    var bio by remember(techProfile) { mutableStateOf(techProfile?.bio ?: "") }
    var photoUri by remember(techProfile) { mutableStateOf(techProfile?.photoUri ?: "") }
    var skillsText by remember(techProfile) { mutableStateOf(techProfile?.skills?.joinToString(", ") ?: "AC Service, Electrical, Plumbing") }
    var selectedCategories by remember(techProfile) { mutableStateOf(techProfile?.categoryIds?.toSet() ?: emptySet()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (techProfile == null) strings.t("Technician Registration", "टेक्नीशियन पंजीकरण")
            else strings.t("Edit Technician Profile", "टेक्नीशियन प्रोफ़ाइल संपादित करें"),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = strings.t(
                "Uses your single central AMhomecare account. Owner Admin approval is required before becoming active.",
                "आपके एकल केंद्रीय AMhomecare खाते का उपयोग करता है। सक्रिय होने से पहले मालिक की स्वीकृति आवश्यक है।"
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (photoUri.isNotBlank()) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = strings.t("Technician avatar", "टेक्नीशियन फ़ोटो"),
                    modifier = Modifier.size(64.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(strings.t("Upload Profile Photo", "प्रोफ़ाइल फ़ोटो अपलोड करें"))
            }
        }

        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(strings.t("Full Name", "पूरा नाम")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.t("Mobile Number", "मोबाइल नंबर")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text(strings.t("Experience & Bio", "अनुभव और विवरण")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = skillsText, onValueChange = { skillsText = it }, label = { Text(strings.t("Skills (comma separated)", "कौशल (कॉमा से अलग)")) }, modifier = Modifier.fillMaxWidth())

        Text(strings.t("Service Categories", "सेवा श्रेणियाँ"), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories, key = { it.id }) { cat ->
                FilterChip(
                    selected = selectedCategories.contains(cat.id),
                    onClick = {
                        selectedCategories = if (selectedCategories.contains(cat.id)) selectedCategories - cat.id
                        else selectedCategories + cat.id
                    },
                    label = { Text(if (strings.isHindi) cat.nameHi else cat.nameEn) }
                )
            }
        }

        Button(
            onClick = {
                val skillsList = skillsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                viewModel.saveTechnicianProfile(fullName, phone, bio, photoUri, skillsList, selectedCategories.toList())
                onDone()
            },
            modifier = Modifier.fillMaxWidth().testTag("save_tech_profile_button")
        ) {
            Text(strings.t("Submit Technician Profile", "टेक्नीशियन प्रोफ़ाइल सबमिट करें"))
        }
    }
}
