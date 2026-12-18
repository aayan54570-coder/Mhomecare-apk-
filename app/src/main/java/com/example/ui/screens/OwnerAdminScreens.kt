package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AppStrings
import com.example.model.BookingStatus
import com.example.model.PlatformSettings
import com.example.model.PromoOffer
import com.example.model.ServiceBooking
import com.example.model.ServiceCategory
import com.example.model.ServiceItem
import com.example.model.SubscriptionPlan
import com.example.model.TechnicianProfile
import com.example.model.TechnicianSubscription
import com.example.model.UserProfile
import com.example.model.formatDateTimeMs
import com.example.model.formatInr
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AdminDashboardTab(
    bookings: List<ServiceBooking>,
    technicians: List<TechnicianProfile>,
    customers: List<UserProfile>,
    subscriptions: List<TechnicianSubscription>,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    var assignBookingTarget by remember { mutableStateOf<ServiceBooking?>(null) }

    val bookingRevenue = bookings.filter { it.paymentStatus == "PAID" }.sumOf { it.totalAmount }
    val ownerCommission = bookings.filter { it.paymentStatus == "PAID" }.sumOf { it.commissionAmount }
    val subRevenue = subscriptions.filter { it.paymentStatus == "PAID" }.sumOf { it.amountInr }

    val filteredBookings = remember(bookings, statusFilter) {
        when (statusFilter) {
            "PENDING" -> bookings.filter { it.status == BookingStatus.PENDING_ADMIN.raw }
            "ACTIVE" -> bookings.filter { it.status in listOf("ASSIGNED", "ACCEPTED", "ON_THE_WAY", "ARRIVED", "WORK_STARTED") }
            "COMPLETED" -> bookings.filter { it.status == BookingStatus.WORK_COMPLETED.raw }
            else -> bookings
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.t("Owner Business Console", "मालिक व्यवसाय डैशबोर्ड"), style = MaterialTheme.typography.headlineSmall)
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(strings.t("Gross Service", "कुल सेवा आय"), formatInr(bookingRevenue), Modifier.weight(1f))
                KpiCard(strings.t("Owner Fee + Subs", "कमीशन + प्लान"), formatInr(ownerCommission + subRevenue), Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(strings.t("Bookings", "बुकिंग"), "${bookings.size}", Modifier.weight(1f))
                KpiCard(strings.t("Techs / Users", "टेक्नीशियन / ग्राहक"), "${technicians.size} / ${customers.size}", Modifier.weight(1f))
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    "ALL" to strings.t("All", "सभी"),
                    "PENDING" to strings.t("Pending Assign", "नियुक्ति बाकी"),
                    "ACTIVE" to strings.t("In Progress", "प्रगति पर"),
                    "COMPLETED" to strings.t("Completed", "पूर्ण")
                )
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        items(filteredBookings, key = { it.id }) { bk ->
            val st = BookingStatus.fromRaw(bk.status)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bk.serviceName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${bk.customerName} (${bk.customerPhone}) • ${bk.scheduledDate}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(st, strings)
                    }
                    Text(bk.serviceAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${strings.t("Amount", "राशि")}: ${formatInr(bk.totalAmount)} | ${strings.t("Tech", "टेक्नीशियन")}: ${bk.technicianName.ifBlank { "Unassigned" }} | ${bk.paymentStatus}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (bk.rating > 0) {
                        Text("Customer Review: ★ ${bk.rating}/5 - ${bk.reviewText}", style = MaterialTheme.typography.bodySmall, color = StatusSuccess)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (st != BookingStatus.WORK_COMPLETED && st != BookingStatus.CANCELLED) {
                            Button(
                                onClick = { assignBookingTarget = bk },
                                modifier = Modifier.weight(1f).testTag("admin_assign_${bk.id}")
                            ) {
                                Icon(Icons.Default.AssignmentInd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bk.technicianUid.isBlank()) strings.t("Assign Tech", "नियुक्त करें") else strings.t("Reassign", "बदलें"))
                            }
                        }
                        if (bk.paymentStatus == "PAID") {
                            OutlinedButton(
                                onClick = {
                                    viewModel.adminUpdateBookingPaymentOrCancel(
                                        bk,
                                        status = BookingStatus.CANCELLED.raw,
                                        paymentStatus = "REFUNDED",
                                        reason = "Refund processed by Owner Admin"
                                    )
                                }
                            ) {
                                Text(strings.t("Refund", "रिफंड"))
                            }
                        } else if (st != BookingStatus.CANCELLED) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.adminUpdateBookingPaymentOrCancel(
                                        bk,
                                        status = BookingStatus.CANCELLED.raw,
                                        reason = "Cancelled by Owner Admin"
                                    )
                                }
                            ) {
                                Text(strings.cancelBooking)
                            }
                        }
                    }
                }
            }
        }
    }

    assignBookingTarget?.let { bk ->
        AlertDialog(
            onDismissRequest = { assignBookingTarget = null },
            title = { Text(strings.t("Assign Technician", "टेक्नीशियन चुनें")) },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val approvedTechs = technicians.filter { it.approvalStatus == "APPROVED" }
                    if (approvedTechs.isEmpty()) {
                        item {
                            Text(strings.t("No approved technicians available. Approve a technician in the Techs tab.", "कोई स्वीकृत टेक्नीशियन उपलब्ध नहीं है।"))
                        }
                    }
                    items(approvedTechs, key = { it.uid }) { tech ->
                        val activePlan = tech.hasActiveSubscription()
                        Card(
                            onClick = {
                                viewModel.adminAssignBooking(bk, tech)
                                assignBookingTarget = null
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tech.fullName, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${if (tech.online) "Online" else "Offline"} • Plan: ${if (activePlan) tech.subscriptionPlanId else "EXPIRED"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (activePlan) StatusSuccess else StatusError
                                    )
                                }
                                Text(strings.t("Select", "चुनें"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assignBookingTarget = null }) { Text(strings.t("Close", "बंद करें")) }
            }
        )
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AdminTeamTab(
    technicians: List<TechnicianProfile>,
    customers: List<UserProfile>,
    subscriptions: List<TechnicianSubscription>,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    var section by remember { mutableIntStateOf(0) } // 0=Technicians, 1=Subscriptions, 2=Customers
    var subManageTech by remember { mutableStateOf<TechnicianProfile?>(null) }
    var commissionEditTech by remember { mutableStateOf<TechnicianProfile?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = section == 0, onClick = { section = 0 }, label = { Text(strings.t("Technicians (${technicians.size})", "टेक्नीशियन")) })
                FilterChip(selected = section == 1, onClick = { section = 1 }, label = { Text(strings.t("Subscriptions (${subscriptions.size})", "सब्सक्रिप्शन")) })
                FilterChip(selected = section == 2, onClick = { section = 2 }, label = { Text(strings.t("Customers (${customers.size})", "ग्राहक")) })
            }
        }

        when (section) {
            0 -> {
                items(technicians, key = { it.uid }) { tech ->
                    val subActive = tech.hasActiveSubscription()
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tech.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${tech.phone} • ${tech.email}", style = MaterialTheme.typography.bodySmall)
                                }
                                Surface(
                                    color = if (tech.approvalStatus == "APPROVED") StatusSuccess.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(99.dp)
                                ) {
                                    Text(
                                        tech.approvalStatus,
                                        color = if (tech.approvalStatus == "APPROVED") StatusSuccess else StatusWarning,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Skills: ${tech.skills.joinToString(", ")} | Fee: ${(tech.commissionRate * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = if (subActive) "Plan: ${tech.subscriptionPlanId} (Expires ${formatDateTimeMs(tech.subscriptionExpiresAtMs)})"
                                else "Subscription: INACTIVE / EXPIRED (Job acceptance auto-blocked)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (subActive) StatusSuccess else StatusError
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (tech.approvalStatus != "APPROVED") {
                                    Button(
                                        onClick = { viewModel.adminUpdateTechnician(tech.uid, "APPROVED", tech.commissionRate) },
                                        modifier = Modifier.testTag("approve_tech_${tech.uid}")
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.t("Approve", "स्वीकृत करें"))
                                    }
                                }
                                if (tech.approvalStatus != "BLOCKED") {
                                    OutlinedButton(onClick = { viewModel.adminUpdateTechnician(tech.uid, "BLOCKED", tech.commissionRate) }) {
                                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.t("Block", "ब्लॉक"))
                                    }
                                }
                                OutlinedButton(onClick = { commissionEditTech = tech }) {
                                    Text("${(tech.commissionRate * 100).toInt()}%")
                                }
                                OutlinedButton(onClick = { subManageTech = tech }) {
                                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.t("Plan", "प्लान"))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    val totalSubRev = subscriptions.filter { it.paymentStatus == "PAID" }.sumOf { it.amountInr }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.t("Total Subscription Revenue", "कुल सब्सक्रिप्शन राजस्व"), fontWeight = FontWeight.Bold)
                            Text(formatInr(totalSubRev), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                items(subscriptions, key = { it.id }) { sub ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sub.techName} • ${sub.planLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${sub.paymentMethod} • ${sub.transactionRef} • Exp: ${formatDateTimeMs(sub.expiresAtMs)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(formatInr(sub.amountInr), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            else -> {
                items(customers, key = { it.uid }) { cust ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cust.fullName.ifBlank { cust.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${cust.phone} • ${cust.city} ${if (cust.phoneVerified) "(OTP ✓)" else ""}", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(onClick = { viewModel.adminToggleBlockCustomer(cust.uid, !cust.blocked) }) {
                                Text(if (cust.blocked) strings.t("Unblock", "अनलॉक") else strings.t("Block", "ब्लॉक"))
                            }
                        }
                    }
                }
            }
        }
    }

    subManageTech?.let { tech ->
        AlertDialog(
            onDismissRequest = { subManageTech = null },
            title = { Text("${strings.t("Manage Plan", "प्लान प्रबंधन")}: ${tech.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubscriptionPlan.entries.forEach { plan ->
                        OutlinedButton(
                            onClick = {
                                viewModel.adminManageSubscription(tech, plan, expireNow = false)
                                subManageTech = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${plan.titleEn} — ${formatInr(plan.priceInr)}")
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.adminManageSubscription(tech, null, expireNow = true)
                            subManageTech = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.t("Expire Subscription Now (Restrict Jobs)", "अभी समाप्त करें (काम रोकें)"))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { subManageTech = null }) { Text(strings.t("Close", "बंद करें")) } }
        )
    }

    commissionEditTech?.let { tech ->
        var pctText by remember(tech.uid) { mutableStateOf(((tech.commissionRate * 100).toInt()).toString()) }
        AlertDialog(
            onDismissRequest = { commissionEditTech = null },
            title = { Text("${strings.t("Commission %", "कमीशन %")}: ${tech.fullName}") },
            text = {
                OutlinedTextField(value = pctText, onValueChange = { pctText = it }, label = { Text("Percent (0 - 80)") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    val rate = ((pctText.toDoubleOrNull() ?: 20.0) / 100.0).coerceIn(0.0, 0.8)
                    viewModel.adminUpdateTechnician(tech.uid, tech.approvalStatus, rate)
                    commissionEditTech = null
                }) { Text(strings.t("Save", "सहेजें")) }
            },
            dismissButton = { TextButton(onClick = { commissionEditTech = null }) { Text(strings.cancelBooking) } }
        )
    }
}

@Composable
fun AdminCatalogTab(
    categories: List<ServiceCategory>,
    services: List<ServiceItem>,
    promos: List<PromoOffer>,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    var editingService by remember { mutableStateOf<ServiceItem?>(null) }
    var showNewService by remember { mutableStateOf(false) }
    var showNewCategory by remember { mutableStateOf(false) }
    var showNewPromo by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showNewService = true }, modifier = Modifier.weight(1f).testTag("admin_add_service_button")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.t("Service", "सेवा"))
                }
                OutlinedButton(onClick = { showNewCategory = true }, modifier = Modifier.weight(1f)) {
                    Text(strings.t("+ Category", "+ श्रेणी"))
                }
                OutlinedButton(onClick = { showNewPromo = true }, modifier = Modifier.weight(1f)) {
                    Text(strings.t("+ Promo", "+ ऑफ़र"))
                }
            }
        }

        item {
            Text(
                strings.t("Live Services & Dynamic ₹ Prices", "लाइव सेवाएं और ₹ कीमतें"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(services, key = { it.id }) { svc ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${svc.nameEn} / ${svc.nameHi}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${formatInr(svc.basePrice)} • ${svc.estimatedMinutes} min • ${if (svc.active) "Active" else "Hidden"}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { editingService = svc }) {
                        Icon(Icons.Default.Edit, contentDescription = strings.t("Edit service", "सेवा संपादित करें"))
                    }
                    IconButton(onClick = { viewModel.deleteService(svc.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.t("Delete service", "हटाएं"), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            Text(strings.t("Active Promo Offers", "सक्रिय ऑफ़र"), style = MaterialTheme.typography.titleMedium)
        }
        items(promos, key = { it.id }) { promo ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${promo.code} — ${promo.discountPercent}% off (Max ${formatInr(promo.maxDiscountInr)})", fontWeight = FontWeight.SemiBold)
                    Text("Min ${formatInr(promo.minOrderInr)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showNewService || editingService != null) {
        val target = editingService
        var nameEn by remember(target?.id, showNewService) { mutableStateOf(target?.nameEn ?: "") }
        var nameHi by remember(target?.id, showNewService) { mutableStateOf(target?.nameHi ?: "") }
        var descEn by remember(target?.id, showNewService) { mutableStateOf(target?.descriptionEn ?: "Verified AMhomecare technician service.") }
        var priceText by remember(target?.id, showNewService) { mutableStateOf(target?.basePrice?.toInt()?.toString() ?: "499") }
        var catId by remember(target?.id, showNewService) { mutableStateOf(target?.categoryId ?: categories.firstOrNull()?.id ?: "cat_ac") }
        var active by remember(target?.id, showNewService) { mutableStateOf(target?.active ?: true) }

        AlertDialog(
            onDismissRequest = {
                showNewService = false
                editingService = null
            },
            title = { Text(if (target == null) strings.t("Add Service", "नई सेवा जोड़ें") else strings.t("Edit Service & Price", "सेवा और कीमत बदलें")) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Name (English)") }, singleLine = true)
                    OutlinedTextField(value = nameHi, onValueChange = { nameHi = it }, label = { Text("Name (Hindi)") }, singleLine = true)
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Price (₹ INR)") }, singleLine = true)
                    OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text("Description") })
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(selected = catId == cat.id, onClick = { catId = cat.id }, label = { Text(cat.nameEn) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = active, onCheckedChange = { active = it })
                        Spacer(Modifier.width(8.dp))
                        Text(strings.t("Visible to Customers", "ग्राहकों को दिखाएं"))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val price = priceText.toDoubleOrNull() ?: 299.0
                    viewModel.saveService(target?.id, catId, nameEn, nameHi, descEn, descEn, price, 60L, active)
                    showNewService = false
                    editingService = null
                }) { Text(strings.t("Save Live", "सहेजें")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewService = false
                    editingService = null
                }) { Text(strings.cancelBooking) }
            }
        )
    }

    if (showNewCategory) {
        var nameEn by remember { mutableStateOf("") }
        var nameHi by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategory = false },
            title = { Text(strings.t("New Category", "नई श्रेणी")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Name (English)") }, singleLine = true)
                    OutlinedTextField(value = nameHi, onValueChange = { nameHi = it }, label = { Text("Name (Hindi)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCategory(null, nameEn, nameHi, "build", true, (categories.size + 1).toLong())
                    showNewCategory = false
                }) { Text(strings.t("Add", "जोड़ें")) }
            },
            dismissButton = { TextButton(onClick = { showNewCategory = false }) { Text(strings.cancelBooking) } }
        )
    }

    if (showNewPromo) {
        var code by remember { mutableStateOf("SAVE15") }
        var title by remember { mutableStateOf("15% Off Home Repairs") }
        var pctText by remember { mutableStateOf("15") }
        var maxDiscText by remember { mutableStateOf("300") }
        AlertDialog(
            onDismissRequest = { showNewPromo = false },
            title = { Text(strings.t("Create Promo Offer", "प्रोमो ऑफ़र बनाएं")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true)
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = pctText, onValueChange = { pctText = it }, label = { Text("Discount %") }, singleLine = true)
                    OutlinedTextField(value = maxDiscText, onValueChange = { maxDiscText = it }, label = { Text("Max Discount (₹)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.adminSavePromo(code, title, title, pctText.toLongOrNull() ?: 10L, maxDiscText.toDoubleOrNull() ?: 200.0, 299.0)
                    showNewPromo = false
                }) { Text(strings.t("Publish", "प्रकाशित करें")) }
            },
            dismissButton = { TextButton(onClick = { showNewPromo = false }) { Text(strings.cancelBooking) } }
        )
    }
}

@Composable
fun AdminControlsTab(
    settings: PlatformSettings,
    bookings: List<ServiceBooking>,
    subscriptions: List<TechnicianSubscription>,
    technicians: List<TechnicianProfile>,
    strings: AppStrings,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    var commissionPct by remember(settings) { mutableStateOf(((settings.defaultCommissionRate * 100).toInt()).toString()) }
    var cancelFee by remember(settings) { mutableStateOf(settings.cancellationFeeInr.toInt().toString()) }
    var freeCancelBeforeAccept by remember(settings) { mutableStateOf(settings.allowFreeCancelBeforeAccept) }
    var cashEnabled by remember(settings) { mutableStateOf(settings.cashEnabled) }
    var upiEnabled by remember(settings) { mutableStateOf(settings.upiEnabled) }
    var onlineEnabled by remember(settings) { mutableStateOf(settings.onlineEnabled) }
    var merchantUpi by remember(settings) { mutableStateOf(settings.merchantUpiId) }
    var supportPhone by remember(settings) { mutableStateOf(settings.supportPhone) }
    var wsRelayUrl by remember(settings) { mutableStateOf(settings.wsRelayUrl) }

    var notifyTitle by remember { mutableStateOf("") }
    var notifyBody by remember { mutableStateOf("") }
    var notifyTargetUid by remember { mutableStateOf(technicians.firstOrNull()?.uid ?: "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(strings.t("Platform Controls & Reports", "प्लेटफ़ॉर्म नियंत्रण और रिपोर्ट"), style = MaterialTheme.typography.headlineSmall)

        // Export CSV Financial Report
        Button(
            onClick = {
                val csv = buildString {
                    appendLine("BookingId,Service,Customer,Technician,Status,TotalINR,OwnerCommissionINR,TechNetINR,PaymentStatus,PaymentMethod")
                    bookings.forEach { b ->
                        appendLine("${b.id},\"${b.serviceName}\",\"${b.customerName}\",\"${b.technicianName}\",${b.status},${b.totalAmount},${b.commissionAmount},${b.technicianNetEarning},${b.paymentStatus},${b.paymentMethod}")
                    }
                    appendLine()
                    appendLine("SubscriptionId,TechName,Plan,AmountINR,Method,Status,ExpiresAt")
                    subscriptions.forEach { s ->
                        appendLine("${s.id},\"${s.techName}\",${s.planId},${s.amountInr},${s.paymentMethod},${s.paymentStatus},${formatDateTimeMs(s.expiresAtMs)}")
                    }
                }
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_SUBJECT, "AMhomecare Financial & Bookings Report")
                    putExtra(Intent.EXTRA_TEXT, csv)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(share, "Export AMhomecare Report"))
            },
            modifier = Modifier.fillMaxWidth().testTag("export_reports_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.t("Export Complete CSV Report", "पूरी CSV रिपोर्ट एक्सपोर्ट करें"))
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.t("Commission, Payments & WebSocket Settings", "कमीशन, भुगतान और WebSocket सेटिंग्स"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = commissionPct, onValueChange = { commissionPct = it }, label = { Text("Commission %") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cancelFee, onValueChange = { cancelFee = it }, label = { Text("Cancel Fee ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = merchantUpi, onValueChange = { merchantUpi = it }, label = { Text("Merchant UPI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = supportPhone, onValueChange = { supportPhone = it }, label = { Text("Owner Support Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = wsRelayUrl, onValueChange = { wsRelayUrl = it }, label = { Text("GPS WebSocket URL (wss://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                SettingToggleRow(strings.t("Free Cancel Before Accept", "स्वीकृति से पहले मुफ़्त रद्द"), freeCancelBeforeAccept) { freeCancelBeforeAccept = it }
                SettingToggleRow("Cash Payments", cashEnabled) { cashEnabled = it }
                SettingToggleRow("UPI Payments", upiEnabled) { upiEnabled = it }
                SettingToggleRow("Online Gateway", onlineEnabled) { onlineEnabled = it }

                Button(
                    onClick = {
                        viewModel.adminSaveSettings(
                            PlatformSettings(
                                id = "platform",
                                defaultCommissionRate = ((commissionPct.toDoubleOrNull() ?: 20.0) / 100.0).coerceIn(0.0, 0.8),
                                cancellationFeeInr = cancelFee.toDoubleOrNull() ?: 99.0,
                                allowFreeCancelBeforeAccept = freeCancelBeforeAccept,
                                cashEnabled = cashEnabled,
                                upiEnabled = upiEnabled,
                                onlineEnabled = onlineEnabled,
                                merchantUpiId = merchantUpi,
                                supportPhone = supportPhone,
                                wsRelayUrl = wsRelayUrl
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_platform_settings_button")
                ) {
                    Text(strings.t("Save Platform Settings", "सेटिंग्स सहेजें"))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.t("Send Targeted Notification", "सूचना भेजें"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (technicians.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(technicians, key = { it.uid }) { tech ->
                            FilterChip(
                                selected = notifyTargetUid == tech.uid,
                                onClick = { notifyTargetUid = tech.uid },
                                label = { Text(tech.fullName) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = notifyTargetUid, onValueChange = { notifyTargetUid = it }, label = { Text("Recipient UID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notifyTitle, onValueChange = { notifyTitle = it }, label = { Text(strings.t("Title", "शीर्षक")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notifyBody, onValueChange = { notifyBody = it }, label = { Text(strings.t("Message", "संदेश")) }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = {
                        if (notifyTargetUid.isNotBlank() && notifyTitle.isNotBlank() && notifyBody.isNotBlank()) {
                            viewModel.adminSendNotification(notifyTargetUid, notifyTitle, notifyBody)
                            notifyTitle = ""
                            notifyBody = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.t("Send Notification", "सूचना भेजें"))
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
